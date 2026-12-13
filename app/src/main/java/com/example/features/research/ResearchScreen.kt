package com.example.features.research

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.database.VaultItemEntity
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ResearchSource(
    val title: String,
    val origin: String,
    val excerpt: String,
    val isFetchedWeb: Boolean
)

@Composable
fun ResearchScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()

    val stages = listOf("Question", "Sources", "Analysis", "Summary", "Citations", "Report")
    var activeStage by remember { mutableIntStateOf(0) }
    var researchQuestion by remember { mutableStateOf("") }
    var urlToFetch by remember { mutableStateOf("") }
    val sources = remember { mutableStateListOf<ResearchSource>() }
    var aiSynthesis by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "AI RESEARCH STUDIO",
            subtitle = "Source-Verified Intelligence Pipeline",
            onBack = onBack,
            statusLabel = if (telemetry.isNetworkConnected) "WEB READY" else "OFFLINE"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Visual Pipeline
            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Text("Research Pipeline", style = MaterialTheme.typography.labelMedium, color = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        stages.forEachIndexed { idx, label ->
                            StatusPill(
                                label = "${idx + 1}. $label",
                                color = if (idx <= activeStage) colors.cyberCyan else colors.mutedText
                            )
                        }
                    }
                }
            }

            // Question & Web Source Fetch
            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    OutlinedTextField(
                        value = researchQuestion,
                        onValueChange = { researchQuestion = it },
                        label = { Text("Research Question or Topic") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("research_question_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlToFetch,
                        onValueChange = { urlToFetch = it },
                        label = { Text("HTTPS Source URL (Requires Internet)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val targetUrl = urlToFetch.trim()
                                if (!targetUrl.startsWith("https://")) {
                                    statusText = "Enter a valid https:// URL to fetch."
                                    return@OutlinedButton
                                }
                                if (!telemetry.isNetworkConnected || !prefs.isOnlineModeEnabled) {
                                    statusText = "Web research requires an active internet connection and Online Mode."
                                    return@OutlinedButton
                                }
                                scope.launch {
                                    isBusy = true
                                    activeStage = 1
                                    val fetched = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val req = Request.Builder().url(targetUrl).build()
                                            httpClient.newCall(req).execute().use { resp ->
                                                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                                                val raw = resp.body?.string().orEmpty()
                                                val title = Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE)
                                                    .find(raw)?.groupValues?.getOrNull(1)?.trim() ?: targetUrl
                                                val clean = raw
                                                    .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                                                    .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                                                    .replace(Regex("<[^>]+>"), " ")
                                                    .replace(Regex("\\s+"), " ")
                                                    .trim()
                                                    .take(1500)
                                                ResearchSource(title, targetUrl, clean, true)
                                            }
                                        }
                                    }
                                    fetched.onSuccess {
                                        sources.add(it)
                                        urlToFetch = ""
                                        statusText = "Retrieved source: ${it.title}"
                                    }.onFailure {
                                        statusText = "Web fetch failed: ${it.message}"
                                    }
                                    isBusy = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AddLink, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fetch Source")
                        }

                        Button(
                            onClick = {
                                if (researchQuestion.isBlank()) return@Button
                                scope.launch {
                                    isBusy = true
                                    activeStage = 2
                                    viewModel.setTaskStatus("Research Analysis", 1, true)
                                    val sourceText = if (sources.isEmpty()) {
                                        "(No external web sources attached yet.)"
                                    } else {
                                        sources.mapIndexed { i, s -> "[${i + 1}] ${s.title} (${s.origin}): ${s.excerpt}" }
                                            .joinToString("\n\n")
                                    }
                                    val res = viewModel.aiEngine.generateText(
                                        prompt = "Research Question: $researchQuestion\n\nRetrieved Sources:\n$sourceText\n\nProvide:\n1. Evidence Summary\n2. Analysis (clearly separate retrieved facts vs AI analysis)\n3. Citations",
                                        systemInstruction = "You are a rigorous research analyst. Cite sources with [1], [2] and never fabricate citations.",
                                        prefs = prefs
                                    )
                                    when (res) {
                                        is AiExecutionResult.Success -> {
                                            aiSynthesis = res.text
                                            activeStage = 5
                                            statusText = "Synthesis completed via ${res.providerLabel}"
                                            viewModel.repository.logActivity("AI Research", researchQuestion.take(36), "${sources.size} sources analyzed")
                                        }
                                        is AiExecutionResult.ConsentRequired -> statusText = res.reason
                                        is AiExecutionResult.OfflineOrUnavailable -> statusText = res.reason
                                        is AiExecutionResult.Error -> statusText = res.message
                                    }
                                    viewModel.setTaskStatus("Idle — Standby", -1)
                                    isBusy = false
                                }
                            },
                            enabled = researchQuestion.isNotBlank() && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Science, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Synthesize")
                        }
                    }

                    if (isBusy) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.cyberCyan)
                    }
                    if (statusText != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill(label = statusText!!, color = colors.goldenCircuit)
                    }
                }
            }

            // Retrieved Sources Section (clearly separated)
            item {
                SectionHeader(title = "Retrieved Sources (${sources.size})", accent = colors.goldenCircuit)
                Spacer(modifier = Modifier.height(6.dp))
                if (sources.isEmpty()) {
                    HolographicPanel(accentColor = colors.borderSubtle) {
                        Text(
                            "No retrieved sources yet. Add an HTTPS URL above to retrieve verifiable source excerpts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sources.forEachIndexed { idx, src ->
                            HolographicPanel(accentColor = colors.goldenCircuit) {
                                StatusPill(label = "RETRIEVED SOURCE [${idx + 1}]", color = colors.goldenCircuit)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(src.title, style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                                Text(src.origin, style = MaterialTheme.typography.labelSmall, color = colors.cyberCyan)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(src.excerpt.take(280) + if (src.excerpt.length > 280) "..." else "", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            }
                        }
                    }
                }
            }

            // AI-Generated Analysis Section
            if (aiSynthesis.isNotBlank()) {
                item {
                    SectionHeader(title = "AI-Generated Analysis & Report", accent = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    HolographicPanel(accentColor = colors.cyberCyan) {
                        StatusPill(label = "AI SYNTHESIS (DISTINCT FROM RAW SOURCES)", color = colors.electricViolet)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(aiSynthesis, style = MaterialTheme.typography.bodyMedium, color = colors.softWhite)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    viewModel.repository.upsertVaultItem(
                                        VaultItemEntity(
                                            kind = "NOTE",
                                            title = "Research: ${researchQuestion.take(40)}",
                                            content = "$aiSynthesis\n\nSources:\n" + sources.joinToString("\n") { "- ${it.title}: ${it.origin}" },
                                            category = "AI Research",
                                            tagsCsv = "research,report"
                                        )
                                    )
                                    statusText = "Research report saved to Knowledge Vault."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Report to Knowledge Vault")
                        }
                    }
                }
            }
        }
    }
}
