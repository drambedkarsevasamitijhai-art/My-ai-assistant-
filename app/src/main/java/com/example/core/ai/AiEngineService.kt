package com.example.core.ai

import com.example.core.datastore.AiProviderType
import com.example.core.datastore.AppPreferences
import com.example.core.security.KeystoreSecretManager
import com.example.core.telemetry.DeviceTelemetryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class AiExecutionResult {
    data class Success(val text: String, val providerLabel: String, val isCloud: Boolean) : AiExecutionResult()
    data class ConsentRequired(val reason: String) : AiExecutionResult()
    data class OfflineOrUnavailable(val reason: String) : AiExecutionResult()
    data class Error(val message: String) : AiExecutionResult()
}

class AiEngineService(
    private val secretManager: KeystoreSecretManager,
    private val telemetryProvider: DeviceTelemetryProvider
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var activeCall: okhttp3.Call? = null

    fun cancelActiveRequest() {
        activeCall?.cancel()
        activeCall = null
    }

    suspend fun generateText(
        prompt: String,
        systemInstruction: String,
        prefs: AppPreferences,
        allowLocalFallback: Boolean = true
    ): AiExecutionResult = withContext(Dispatchers.IO) {
        val telemetry = telemetryProvider.snapshot()

        if (prefs.providerType == AiProviderType.LOCAL_ENGINE || !prefs.isOnlineModeEnabled) {
            return@withContext if (allowLocalFallback) {
                AiExecutionResult.Success(
                    text = runOnDeviceLocalEngine(prompt, systemInstruction),
                    providerLabel = "On-Device Local Engine",
                    isCloud = false
                )
            } else {
                AiExecutionResult.OfflineOrUnavailable(
                    "Cloud AI is disabled while Offline Mode or Local Engine is active. Switch to Online Mode in AI Core."
                )
            }
        }

        if (!telemetry.isNetworkConnected) {
            return@withContext if (allowLocalFallback) {
                AiExecutionResult.Success(
                    text = "[Offline Fallback — No Network Detected]\n\n" + runOnDeviceLocalEngine(prompt, systemInstruction),
                    providerLabel = "On-Device Local Engine (Offline)",
                    isCloud = false
                )
            } else {
                AiExecutionResult.OfflineOrUnavailable("No active internet connection detected.")
            }
        }

        if (!prefs.hasExternalAiConsent) {
            return@withContext AiExecutionResult.ConsentRequired(
                "External AI data consent is required before sending your prompt to ${prefs.providerType.displayName}."
            )
        }

        return@withContext when (prefs.providerType) {
            AiProviderType.GEMINI_REST -> callGeminiRest(prompt, systemInstruction, prefs.activeModelId)
            AiProviderType.OPENAI_COMPATIBLE -> callOpenAiCompatible(prompt, systemInstruction, prefs)
            AiProviderType.LOCAL_ENGINE -> AiExecutionResult.Success(
                runOnDeviceLocalEngine(prompt, systemInstruction),
                "On-Device Local Engine",
                false
            )
        }
    }

    private fun callGeminiRest(
        prompt: String,
        systemInstruction: String,
        modelId: String
    ): AiExecutionResult {
        val apiKey = secretManager.resolveGeminiApiKey()
            ?: return AiExecutionResult.OfflineOrUnavailable(
                "No Gemini API key configured. Add your key in Settings -> AI Provider (stored in Android Keystore) or in the AI Studio Secrets panel."
            )

        val cleanModel = modelId.ifBlank { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"

        val bodyJson = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            })
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }))
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return executeHttpRequest(request, "Gemini ($cleanModel)") { raw ->
            val root = JSONObject(raw)
            val candidates = root.optJSONArray("candidates")
            val text = candidates?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
            if (text.isNullOrBlank()) {
                val errMsg = root.optJSONObject("error")?.optString("message") ?: "Empty response from Gemini"
                AiExecutionResult.Error(errMsg)
            } else {
                AiExecutionResult.Success(text.trim(), "Gemini ($cleanModel)", true)
            }
        }
    }

    private fun callOpenAiCompatible(
        prompt: String,
        systemInstruction: String,
        prefs: AppPreferences
    ): AiExecutionResult {
        val apiKey = secretManager.resolveOpenAiCompatibleKey()
            ?: return AiExecutionResult.OfflineOrUnavailable(
                "No custom provider API key configured in Android Keystore. Configure it in AI Core or Settings."
            )
        val endpoint = prefs.customEndpointUrl.trim()
        if (!endpoint.startsWith("https://")) {
            return AiExecutionResult.Error("Provider endpoint must use HTTPS.")
        }

        val bodyJson = JSONObject().apply {
            put("model", prefs.activeModelId.ifBlank { "gpt-4o-mini" })
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemInstruction))
                put(JSONObject().put("role", "user").put("content", prompt))
            })
        }

        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return executeHttpRequest(request, "Custom Provider (${prefs.activeModelId})") { raw ->
            val root = JSONObject(raw)
            val text = root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
            if (text.isNullOrBlank()) {
                val errMsg = root.optJSONObject("error")?.optString("message") ?: "Empty response from provider"
                AiExecutionResult.Error(errMsg)
            } else {
                AiExecutionResult.Success(text.trim(), "Custom Provider (${prefs.activeModelId})", true)
            }
        }
    }

    private fun executeHttpRequest(
        request: Request,
        providerLabel: String,
        parser: (String) -> AiExecutionResult
    ): AiExecutionResult {
        return try {
            val call = client.newCall(request)
            activeCall = call
            call.execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedErr = runCatching {
                        JSONObject(bodyStr).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    AiExecutionResult.Error(parsedErr ?: "HTTP ${response.code}: ${response.message}")
                } else {
                    parser(bodyStr)
                }
            }
        } catch (e: Exception) {
            if (e.message?.contains("Canceled", ignoreCase = true) == true) {
                AiExecutionResult.Error("Generation stopped by user.")
            } else {
                AiExecutionResult.Error(e.message ?: "Network request failed for $providerLabel.")
            }
        } finally {
            activeCall = null
        }
    }

    fun runOnDeviceLocalEngine(prompt: String, contextHint: String): String {
        val trimmed = prompt.trim()
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val sentences = trimmed.split(Regex("[.!?]+")).map { it.trim() }.filter { it.isNotBlank() }
        val lower = trimmed.lowercase()

        return when {
            contextHint.contains("Summarizer", ignoreCase = true) || lower.startsWith("summarize") -> {
                val keySentences = sentences.take(3).joinToString("\n• ")
                "[On-Device Local Summarizer]\n• Word count: ${words.size} | Sentences: ${sentences.size}\n• Key extracts:\n• ${keySentences.ifBlank { trimmed.take(240) }}"
            }
            contextHint.contains("Grammar", ignoreCase = true) -> {
                val normalized = trimmed
                    .replace(Regex("\\s+"), " ")
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    .let { if (it.isNotEmpty() && !it.endsWith(".") && !it.endsWith("!") && !it.endsWith("?")) "$it." else it }
                "[On-Device Local Cleanup]\n$normalized\n\n(Note: Deep semantic rewriting requires Online AI Provider mode.)"
            }
            contextHint.contains("Code", ignoreCase = true) || lower.contains("kotlin") || lower.contains("html") -> {
                "[On-Device Code Scaffold]\n// Generated locally by AI Infinity Offline Core\n// Request: ${trimmed.take(80)}\nfun executeModuleTask(input: String): String {\n    require(input.isNotBlank()) { \"Input must not be empty\" }\n    return \"Processed: \$input\"\n}\n\n(Switch to Online Mode with a configured API key for full multi-file AI generation.)"
            }
            else -> {
                val topKeywords = words
                    .map { it.lowercase().replace(Regex("[^a-z0-9]"), "") }
                    .filter { it.length > 3 }
                    .groupingBy { it }.eachCount()
                    .entries.sortedByDescending { it.value }
                    .take(5)
                    .joinToString(", ") { it.key }
                "[On-Device Local Engine Response]\nMode: Local-First Deterministic Analyzer (No Cloud Call Made)\n\n" +
                    "• Analyzed Input: ${words.size} words, ${sentences.size} sentences\n" +
                    "• Extracted Keywords: ${topKeywords.ifBlank { "none" }}\n" +
                    "• Guidance: Configure an online AI provider key in Settings -> AI Provider & grant external consent to unlock full cloud LLM reasoning for \"$contextHint\"."
            }
        }
    }
}
