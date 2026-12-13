package com.example.features.agents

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.database.AgentTaskEntity
import com.example.core.design.AiBrainHologram
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AgentsScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val tasks by viewModel.repository.agentTasks.collectAsStateWithLifecycle(initialValue = emptyList())

    val agentRoles = listOf(
        "Planner Agent", "Architect Agent", "UI Designer Agent", "Developer Agent",
        "Database Agent", "Debugger Agent", "Security Reviewer Agent", "Testing Agent",
        "Build Agent", "Documentation Agent"
    )
    val operatingModes = listOf("Manual Developer Mode", "AI Co-Developer Mode", "Autonomous Developer Mode")

    var selectedRole by remember { mutableStateOf(agentRoles.first()) }
    var selectedMode by remember { mutableStateOf(operatingModes[1]) }
    var directive by remember { mutableStateOf("") }
    var isDispatching by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "AI AGENT CENTER",
            subtitle = "Multi-Role Orchestration & Approval Gate",
            onBack = onBack,
            statusLabel = selectedMode.substringBefore(" ")
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Central AI Brain & 10 Connected Agent Nodes
            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val r = size.minDimension * 0.44f
                            for (i in 0 until 10) {
                                val rad = Math.toRadians(i * 36.0)
                                val pt = Offset(center.x + (r * cos(rad)).toFloat(), center.y + (r * sin(rad)).toFloat())
                                val isSel = agentRoles[i] == selectedRole
                                drawLine(
                                    color = if (isSel) colors.goldenCircuit else colors.cyberCyan.copy(alpha = 0.35f),
                                    start = center,
                                    end = pt,
                                    strokeWidth = if (isSel) 3.dp.toPx() else 1.5.dp.toPx()
                                )
                                drawCircle(
                                    color = if (isSel) colors.goldenCircuit else colors.electricViolet,
                                    radius = if (isSel) 6.dp.toPx() else 4.dp.toPx(),
                                    center = pt
                                )
                            }
                        }
                        AiBrainHologram(
                            size = 160.dp,
                            animationIntensity = prefs.animationIntensity,
                            isProcessing = isDispatching,
                            coreLabel = selectedRole.uppercase(),
                            statusSubLabel = "${tasks.count { it.status == "Awaiting Approval" }} PENDING"
                        )
                    }
                }
            }

            // Operating Modes & Role Dispatch
            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Text("Operating Mode", style = MaterialTheme.typography.labelMedium, color = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        operatingModes.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Select Orchestrated Agent Role", style = MaterialTheme.typography.labelMedium, color = colors.goldenCircuit)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            agentRoles.take(5).forEach { r ->
                                FilterChip(
                                    selected = selectedRole == r,
                                    onClick = { selectedRole = r },
                                    label = { Text(r.removeSuffix(" Agent")) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            agentRoles.drop(5).forEach { r ->
                                FilterChip(
                                    selected = selectedRole == r,
                                    onClick = { selectedRole = r },
                                    label = { Text(r.removeSuffix(" Agent")) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = directive,
                        onValueChange = { directive = it },
                        label = { Text("Agent Task Directive") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("agent_directive_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (directive.isBlank()) return@Button
                            scope.launch {
                                isDispatching = true
                                viewModel.setTaskStatus("Agent: $selectedRole", 1, true)
                                val res = viewModel.aiEngine.generateText(
                                    prompt = "Role: $selectedRole\nOperating Mode: $selectedMode\nDirective: $directive\nProvide a concise actionable proposal.",
                                    systemInstruction = "You are the $selectedRole inside AI Infinity.",
                                    prefs = prefs
                                )
                                val summary = when (res) {
                                    is AiExecutionResult.Success -> res.text
                                    is AiExecutionResult.ConsentRequired -> res.reason
                                    is AiExecutionResult.OfflineOrUnavailable -> res.reason
                                    is AiExecutionResult.Error -> res.message
                                }
                                viewModel.repository.addAgentTask(
                                    AgentTaskEntity(
                                        roleName = selectedRole,
                                        title = directive.trim(),
                                        mode = selectedMode,
                                        status = "Awaiting Approval",
                                        proposalSummary = summary
                                    )
                                )
                                directive = ""
                                viewModel.setTaskStatus("Idle — Standby", -1)
                                isDispatching = false
                            }
                        },
                        enabled = directive.isNotBlank() && !isDispatching,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Hub, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Dispatch to $selectedRole")
                    }
                }
            }

            // Approval Requests & Task History
            item {
                SectionHeader(title = "Approval Requests & Task History (${tasks.size})", accent = colors.goldenCircuit)
            }

            if (tasks.isEmpty()) {
                item {
                    HolographicPanel(accentColor = colors.borderSubtle) {
                        Text(
                            "No agent tasks queued. Autonomous and Co-Dev actions require explicit user approval here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                }
            } else {
                items(tasks, key = { it.id }) { task ->
                    val statusColor = when (task.status) {
                        "Completed" -> colors.success
                        "Rejected" -> colors.error
                        else -> colors.goldenCircuit
                    }
                    HolographicPanel(accentColor = statusColor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatusPill(label = task.roleName, color = colors.electricViolet)
                            StatusPill(label = task.status, color = statusColor)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(task.title, style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(task.proposalSummary.take(400), style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        if (task.status == "Awaiting Approval") {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            viewModel.repository.updateAgentTask(task.copy(status = "Completed"))
                                            viewModel.repository.logActivity("Agent Center", "Approved ${task.roleName}", task.title)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.success, contentColor = colors.primaryBg),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.repository.updateAgentTask(task.copy(status = "Rejected"))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reject") }
                            }
                        }
                    }
                }
            }
        }
    }
}
