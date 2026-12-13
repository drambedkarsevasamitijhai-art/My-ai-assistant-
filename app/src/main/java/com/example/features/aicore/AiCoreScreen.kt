package com.example.features.aicore

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CommandCenterViewModel
import com.example.core.datastore.AiProviderType
import com.example.core.design.AiBrainHologram
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.MetricChip
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import com.example.core.security.KeystoreSecretManager
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AiCoreScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val currentTask by viewModel.currentAiTask.collectAsStateWithLifecycle()
    val queueCount by viewModel.requestQueueCount.collectAsStateWithLifecycle()
    val totalRequests by viewModel.totalRequestsThisSession.collectAsStateWithLifecycle()
    val localModels by viewModel.localModels.collectAsStateWithLifecycle()
    val recentActivity by viewModel.recentActivity.collectAsStateWithLifecycle()

    var showKeyDialog by remember { mutableStateOf(false) }
    var geminiKeyInput by remember { mutableStateOf("") }
    var customKeyInput by remember { mutableStateOf("") }
    var customEndpointInput by remember { mutableStateOf(prefs.customEndpointUrl) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val modelFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val destDir = File(context.filesDir, "local_models").apply { mkdirs() }
                val destFile = File(destDir, "imported_local_model.bin")
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    val target = localModels.firstOrNull { it.id == "local-compact-nlp" }
                    if (target != null) {
                        viewModel.repository.updateLocalModel(
                            target.copy(
                                status = "Installed (${destFile.length() / 1024} KB)",
                                storagePath = destFile.absolutePath
                            )
                        )
                    }
                    viewModel.repository.logActivity(
                        "AI Core",
                        "Local Model Imported",
                        "Saved ${destFile.name} to private storage",
                        "Saved"
                    )
                    viewModel.refreshTelemetry()
                    statusBanner = "Local model file imported (${destFile.length() / 1024} KB)."
                }.onFailure {
                    statusBanner = "Failed to import local model: ${it.message}"
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "AI CORE LAB",
            subtitle = "Central Neural Intelligence Control",
            onBack = onBack,
            statusLabel = if (prefs.isOnlineModeEnabled && telemetry.isNetworkConnected) "ONLINE" else "OFFLINE",
            statusColor = if (prefs.isOnlineModeEnabled && telemetry.isNetworkConnected) colors.success else colors.warning
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (statusBanner != null) {
                item {
                    HolographicPanel(accentColor = colors.cyberCyan) {
                        Text(statusBanner!!, style = MaterialTheme.typography.bodySmall, color = colors.softWhite)
                    }
                }
            }

            // CENTRAL AI BRAIN LABORATORY
            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Connected Neural Pathway Visualization
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension * 0.44f
                            for (i in 0 until 6) {
                                val angle = Math.toRadians((i * 60).toDouble())
                                val node = Offset(
                                    center.x + (radius * cos(angle)).toFloat(),
                                    center.y + (radius * sin(angle)).toFloat()
                                )
                                val lineColor = when (i % 3) {
                                    0 -> colors.cyberCyan
                                    1 -> colors.electricViolet
                                    else -> colors.goldenCircuit
                                }
                                drawLine(
                                    color = lineColor.copy(alpha = 0.45f),
                                    start = center,
                                    end = node,
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawCircle(
                                    color = lineColor,
                                    radius = 5.dp.toPx(),
                                    center = node
                                )
                            }
                        }
                        AiBrainHologram(
                            size = 196.dp,
                            animationIntensity = prefs.animationIntensity,
                            isProcessing = queueCount > 0,
                            coreLabel = prefs.providerType.displayName,
                            statusSubLabel = if (prefs.isOnlineModeEnabled) "ACTIVE" else "ISOLATED"
                        )
                    }
                }
            }

            // LIVE ENGINE TELEMETRY
            item {
                SectionHeader(title = "Engine & Queue Telemetry", accent = colors.cyberCyan)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricChip(
                        label = "Current Task",
                        value = currentTask,
                        icon = Icons.Outlined.Memory,
                        accent = colors.cyberCyan,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChip(
                        label = "Queue / Requests",
                        value = "$queueCount queued • $totalRequests run",
                        icon = Icons.Outlined.CloudQueue,
                        accent = colors.goldenCircuit,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ONLINE / OFFLINE & CONSENT CONTROLS
            item {
                SectionHeader(title = "Mode & Provider Controls", accent = colors.electricViolet)
                Spacer(modifier = Modifier.height(8.dp))
                HolographicPanel(accentColor = colors.electricViolet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (prefs.isOnlineModeEnabled) Icons.Outlined.CloudQueue else Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = if (prefs.isOnlineModeEnabled) colors.success else colors.warning
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Online AI Mode", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                if (prefs.isOnlineModeEnabled) "Cloud providers allowed when network & consent active" else "Strict offline mode: cloud requests blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Switch(
                            checked = prefs.isOnlineModeEnabled,
                            onCheckedChange = { viewModel.setOnlineMode(it) },
                            modifier = Modifier.testTag("aicore_online_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = colors.cyberCyan
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("External AI Data Consent", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                "Explicit permission before sending prompts to external providers",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Switch(
                            checked = prefs.hasExternalAiConsent,
                            onCheckedChange = { viewModel.grantExternalAiConsent(it) },
                            modifier = Modifier.testTag("aicore_consent_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Select Active AI Provider", style = MaterialTheme.typography.labelMedium, color = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiProviderType.entries.forEach { provider ->
                            val selected = prefs.providerType == provider
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val defaultModel = when (provider) {
                                        AiProviderType.LOCAL_ENGINE -> "local-heuristic-core"
                                        AiProviderType.GEMINI_REST -> "gemini-2.5-flash"
                                        AiProviderType.OPENAI_COMPATIBLE -> "gpt-4o-mini"
                                    }
                                    viewModel.setProvider(provider, defaultModel)
                                },
                                label = {
                                    Text(
                                        "${provider.displayName} ${if (provider.isCloud) "(Cloud)" else "(Offline Safe)"}"
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (prefs.providerType == AiProviderType.GEMINI_REST) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Gemini Model", style = MaterialTheme.typography.labelMedium, color = colors.goldenCircuit)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("gemini-2.5-flash", "gemini-2.5-pro").forEach { modelId ->
                                FilterChip(
                                    selected = prefs.activeModelId == modelId,
                                    onClick = { viewModel.setProvider(AiProviderType.GEMINI_REST, modelId) },
                                    label = { Text(modelId) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            geminiKeyInput = viewModel.secretManager.readSecret(KeystoreSecretManager.SLOT_GEMINI_API_KEY).orEmpty()
                            customKeyInput = viewModel.secretManager.readSecret(KeystoreSecretManager.SLOT_CUSTOM_API_KEY).orEmpty()
                            customEndpointInput = prefs.customEndpointUrl
                            showKeyDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("configure_provider_keys_button")
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Configure Provider API Keys (Android Keystore)")
                    }
                }
            }

            // LOCAL MODELS MANAGER
            item {
                SectionHeader(title = "Local AI Models", accent = colors.goldenCircuit)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    localModels.forEach { model ->
                        HolographicPanel(accentColor = colors.goldenCircuit) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(model.name, style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                                    Text(model.capability, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Size: ${model.sizeLabel}", style = MaterialTheme.typography.labelSmall, color = colors.goldenCircuit)
                                }
                                StatusPill(
                                    label = model.status,
                                    color = if (model.status.startsWith("Installed")) colors.success else colors.mutedText
                                )
                            }
                            if (model.id == "local-compact-nlp") {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { modelFilePicker.launch(arrayOf("*/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Import Local Model File via Storage Picker")
                                }
                            }
                        }
                    }
                }
            }

            // AI ACTIVITY LOG
            item {
                SectionHeader(title = "Recent AI Core Activity", accent = colors.cyberCyan)
                Spacer(modifier = Modifier.height(6.dp))
                HolographicPanel(accentColor = colors.cyberCyan) {
                    if (recentActivity.isEmpty()) {
                        Text("No AI operations logged yet.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentActivity.take(5).forEach { log ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.studio}: ${log.title}", style = MaterialTheme.typography.bodySmall, color = colors.softWhite)
                                    Text(log.status, style = MaterialTheme.typography.labelSmall, color = colors.cyberCyan)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            title = { Text("Android Keystore Credentials") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Keys are encrypted using AES-256-GCM inside Android Keystore and never transmitted except to your selected provider when consent is active.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = geminiKeyInput,
                        onValueChange = { geminiKeyInput = it },
                        label = { Text("Gemini API Key (Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customEndpointInput,
                        onValueChange = { customEndpointInput = it },
                        label = { Text("OpenAI-Compatible HTTPS URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customKeyInput,
                        onValueChange = { customKeyInput = it },
                        label = { Text("Custom Provider API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.secretManager.saveSecret(KeystoreSecretManager.SLOT_GEMINI_API_KEY, geminiKeyInput.trim())
                    viewModel.secretManager.saveSecret(KeystoreSecretManager.SLOT_CUSTOM_API_KEY, customKeyInput.trim())
                    viewModel.setCustomEndpoint(customEndpointInput.trim())
                    statusBanner = "Credentials encrypted and stored in Android Keystore."
                    showKeyDialog = false
                }) {
                    Text("Save Securely")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeyDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
