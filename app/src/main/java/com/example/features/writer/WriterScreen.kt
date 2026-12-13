package com.example.features.writer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.database.VaultItemEntity
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.launch

@Composable
fun WriterScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val modes = listOf(
        "Article Writer",
        "Email Writer",
        "Application Writer",
        "Letter Writer",
        "Resume Builder",
        "Content Rewriter",
        "Grammar Correction",
        "Summarizer",
        "Professional Writing",
        "Creative Writing"
    )
    val tones = listOf("Executive", "Technical", "Persuasive", "Concise", "Warm")

    var selectedMode by remember { mutableStateOf(modes.first()) }
    var selectedTone by remember { mutableStateOf(tones.first()) }
    var topicOrDraft by remember { mutableStateOf("") }
    var documentOutput by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri != null && documentOutput.isNotBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(documentOutput.toByteArray(Charsets.UTF_8))
                }
                statusMsg = "Exported document successfully."
            }.onFailure { statusMsg = "Export error: ${it.message}" }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "AI WRITER STUDIO",
            subtitle = "Precision Document Workspace",
            onBack = onBack,
            statusLabel = selectedMode
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    Text("Writing Mode", style = MaterialTheme.typography.labelMedium, color = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modes.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Tone", style = MaterialTheme.typography.labelMedium, color = colors.goldenCircuit)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tones.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone) }
                            )
                        }
                    }
                }
            }

            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    OutlinedTextField(
                        value = topicOrDraft,
                        onValueChange = { topicOrDraft = it },
                        label = { Text("Topic, Brief, or Source Text") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("writer_input_field")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (topicOrDraft.isBlank()) return@Button
                            scope.launch {
                                isWorking = true
                                statusMsg = null
                                viewModel.setTaskStatus("Writer: $selectedMode", 1, true)
                                val res = viewModel.aiEngine.generateText(
                                    prompt = "Mode: $selectedMode\nTone: $selectedTone\nInput:\n$topicOrDraft",
                                    systemInstruction = "Act as an expert $selectedMode using a $selectedTone tone.",
                                    prefs = prefs
                                )
                                when (res) {
                                    is AiExecutionResult.Success -> {
                                        documentOutput = res.text
                                        statusMsg = "Generated via ${res.providerLabel}"
                                        viewModel.repository.logActivity("AI Writer", selectedMode, topicOrDraft.take(40))
                                    }
                                    is AiExecutionResult.ConsentRequired -> statusMsg = res.reason
                                    is AiExecutionResult.OfflineOrUnavailable -> statusMsg = res.reason
                                    is AiExecutionResult.Error -> statusMsg = res.message
                                }
                                viewModel.setTaskStatus("Idle — Standby", -1)
                                isWorking = false
                            }
                        },
                        enabled = topicOrDraft.isNotBlank() && !isWorking,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("writer_generate_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate with $selectedMode")
                    }
                    if (isWorking) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.cyberCyan)
                    }
                    if (statusMsg != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill(label = statusMsg!!, color = colors.goldenCircuit)
                    }
                }
            }

            item {
                val words = documentOutput.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                HolographicPanel(accentColor = colors.goldenCircuit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Editable Document Canvas", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                        Text("$words words • ${documentOutput.length} chars", style = MaterialTheme.typography.labelSmall, color = colors.cyberCyan)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = documentOutput,
                        onValueChange = { documentOutput = it },
                        placeholder = { Text("Generated document appears here for editing...") },
                        minLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(documentOutput))
                                statusMsg = "Copied document to clipboard."
                            },
                            enabled = documentOutput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = { exportLauncher.launch("ai_writer_draft.md") },
                            enabled = documentOutput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    viewModel.repository.upsertVaultItem(
                                        VaultItemEntity(
                                            kind = "NOTE",
                                            title = "$selectedMode Draft",
                                            content = documentOutput,
                                            category = "AI Writer",
                                            tagsCsv = selectedMode.lowercase()
                                        )
                                    )
                                    statusMsg = "Saved to Knowledge Vault."
                                }
                            },
                            enabled = documentOutput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Vault")
                        }
                    }
                }
            }
        }
    }
}
