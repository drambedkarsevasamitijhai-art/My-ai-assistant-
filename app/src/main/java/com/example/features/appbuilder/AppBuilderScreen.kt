package com.example.features.appbuilder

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
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.RocketLaunch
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
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.launch

@Composable
fun AppBuilderScreen(
    viewModel: CommandCenterViewModel,
    onOpenCodeStudio: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val pipelineStages = listOf(
        "Requirement", "Planning", "Architecture", "Development",
        "Validation", "Testing", "Build", "Export"
    )
    var currentStage by remember { mutableIntStateOf(0) }
    var appIdea by remember { mutableStateOf("") }
    var architecturePlan by remember { mutableStateOf("") }
    val generatedFiles = remember { mutableStateListOf<String>() }
    var isRunning by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "AI APP BUILDER",
            subtitle = "Autonomous Software Factory Pipeline",
            onBack = onBack,
            statusLabel = pipelineStages[currentStage]
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Text("Factory Pipeline", style = MaterialTheme.typography.labelMedium, color = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pipelineStages.forEachIndexed { idx, stage ->
                            StatusPill(
                                label = "${idx + 1}. $stage",
                                color = when {
                                    idx < currentStage -> colors.success
                                    idx == currentStage -> colors.cyberCyan
                                    else -> colors.mutedText
                                }
                            )
                        }
                    }
                }
            }

            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    OutlinedTextField(
                        value = appIdea,
                        onValueChange = { appIdea = it },
                        label = { Text("Describe the Application to Architect & Scaffold") },
                        minLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_builder_prompt")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (appIdea.isBlank()) return@Button
                            scope.launch {
                                isRunning = true
                                currentStage = 1
                                viewModel.setTaskStatus("App Builder: Planning", 1, true)
                                val res = viewModel.aiEngine.generateText(
                                    prompt = "Design an Android/Web application for: $appIdea\nInclude: 1) Requirements, 2) Clean Architecture modules, 3) Database Schema, 4) API Endpoints.",
                                    systemInstruction = "Act as a Principal Software Architect.",
                                    prefs = prefs
                                )
                                currentStage = 3
                                val fm = viewModel.workspaceFileManager
                                generatedFiles.clear()
                                val blueprint = when (res) {
                                    is AiExecutionResult.Success -> {
                                        statusBanner = "Scaffolded project blueprint via ${res.providerLabel}."
                                        res.text
                                    }
                                    is AiExecutionResult.ConsentRequired -> {
                                        statusBanner = res.reason
                                        viewModel.aiEngine.runOnDeviceLocalEngine(appIdea, "Architecture")
                                    }
                                    is AiExecutionResult.OfflineOrUnavailable -> {
                                        statusBanner = "Local Scaffold Mode: ${res.reason}"
                                        viewModel.aiEngine.runOnDeviceLocalEngine(appIdea, "Architecture")
                                    }
                                    is AiExecutionResult.Error -> {
                                        statusBanner = res.message
                                        viewModel.aiEngine.runOnDeviceLocalEngine(appIdea, "Architecture")
                                    }
                                }
                                architecturePlan = blueprint
                                fm.writeFile("generated_app/ARCHITECTURE.md", "# Generated App Blueprint\n\nPrompt: $appIdea\n\n$blueprint")
                                fm.writeFile("generated_app/schema.sql", "CREATE TABLE app_records (\n  id INTEGER PRIMARY KEY AUTOINCREMENT,\n  title TEXT NOT NULL,\n  created_at INTEGER NOT NULL\n);")
                                fm.writeFile("generated_app/AppEntry.kt", "package com.generated.app\n\n// Scaffolded from: ${appIdea.take(60)}\ndata class AppRecord(val id: Long, val title: String)")
                                generatedFiles.addAll(
                                    listOf(
                                        "generated_app/ARCHITECTURE.md",
                                        "generated_app/schema.sql",
                                        "generated_app/AppEntry.kt"
                                    )
                                )
                                currentStage = 5
                                viewModel.repository.logActivity("AI App Builder", "Scaffolded Blueprint", appIdea.take(40))
                                viewModel.setTaskStatus("Idle — Standby", -1)
                                isRunning = false
                            }
                        },
                        enabled = appIdea.isNotBlank() && !isRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_builder_run_button")
                    ) {
                        Icon(Icons.Outlined.RocketLaunch, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Architecture & Project Files")
                    }
                    if (isRunning) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (statusBanner != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill(label = statusBanner!!, color = colors.goldenCircuit)
                    }
                }
            }

            if (generatedFiles.isNotEmpty()) {
                item {
                    HolographicPanel(accentColor = colors.goldenCircuit) {
                        Text("Generated Workspace Artifacts", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                        Spacer(modifier = Modifier.height(6.dp))
                        generatedFiles.forEach { path ->
                            Text("• $path", style = MaterialTheme.typography.labelMedium, color = colors.success)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Note: Project files are written to Code Studio's sandboxed workspace. APK export requires an external Android Gradle build toolchain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenCodeStudio,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Code, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Generated Files in Code Studio")
                        }
                    }
                }
            }

            if (architecturePlan.isNotBlank()) {
                item {
                    HolographicPanel(accentColor = colors.cyberCyan) {
                        Text("Blueprint Specification", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(architecturePlan, style = MaterialTheme.typography.bodySmall, color = colors.softWhite)
                    }
                }
            }
        }
    }
}
