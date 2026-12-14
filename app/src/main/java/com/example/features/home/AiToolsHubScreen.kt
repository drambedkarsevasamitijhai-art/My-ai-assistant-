package com.example.features.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import com.example.core.navigation.Routes

private data class ToolGroup(
    val title: String,
    val accentColorIndex: Int,
    val tools: List<ToolEntry>
)

private data class ToolEntry(
    val name: String,
    val summary: String,
    val route: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun AiToolsHubScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val groups = listOf(
        ToolGroup(
            title = "Intelligence & Creation Studios",
            accentColorIndex = 0,
            tools = listOf(
                ToolEntry("AI Core Laboratory", "Models, neural matrix & provider config", Routes.AI_CORE, Icons.Outlined.Psychology, "CORE"),
                ToolEntry("AI Assistant Studio", "Conversation, voice & file context", Routes.ASSISTANT, Icons.AutoMirrored.Outlined.Chat, "CHAT"),
                ToolEntry("AI Writer Studio", "10 specialized writing modes", Routes.WRITER, Icons.Outlined.EditNote, "WRITE"),
                ToolEntry("AI Research Studio", "Source collection & citation pipeline", Routes.RESEARCH, Icons.Outlined.Science, "RESEARCH")
            )
        ),
        ToolGroup(
            title = "Media, Documents & Voice",
            accentColorIndex = 1,
            tools = listOf(
                ToolEntry("Document Studio", "PDF viewer/converter, CSV, TXT & OCR", Routes.DOCUMENTS, Icons.Outlined.Description, "DOCS"),
                ToolEntry("Image Studio", "Analysis, resize, compress & enhance", Routes.IMAGES, Icons.Outlined.Image, "VISION"),
                ToolEntry("Voice Studio", "Speech-to-Text, TTS & live waveforms", Routes.VOICE, Icons.Outlined.Mic, "AUDIO")
            )
        ),
        ToolGroup(
            title = "Engineering, Agents & Software Factory",
            accentColorIndex = 2,
            tools = listOf(
                ToolEntry("Code Studio IDE", "Editor, explorer, terminal & live preview", Routes.CODE_STUDIO, Icons.Outlined.Code, "IDE"),
                ToolEntry("AI App Builder", "Requirement-to-project factory", Routes.APP_BUILDER, Icons.Outlined.RocketLaunch, "FACTORY"),
                ToolEntry("AI Agent Center", "10-agent orchestration with approvals", Routes.AGENTS, Icons.Outlined.Hub, "AGENTS"),
                ToolEntry("Advanced Engineering Suite", "20 pro labs: API, APK, DB, Security & Docs", Routes.ADVANCED_SUITE, Icons.Outlined.Architecture, "20 LABS")
            )
        ),
        ToolGroup(
            title = "Analytics, Learning & Security",
            accentColorIndex = 0,
            tools = listOf(
                ToolEntry("Data Analyst", "CSV stats, cleaning & interactive charts", Routes.DATA_ANALYST, Icons.Outlined.Analytics, "DATA"),
                ToolEntry("Learning Studio", "Flashcards, MCQs, quizzes & progress", Routes.LEARNING, Icons.Outlined.School, "STUDY"),
                ToolEntry("Smart Planner & Vault", "Local-first notes, tasks & backups", Routes.PROJECTS, Icons.AutoMirrored.Outlined.EventNote, "VAULT"),
                ToolEntry("Privacy & Security Center", "Permissions, Keystore & data controls", Routes.PRIVACY, Icons.Outlined.Security, "PRIVACY")
            )
        )
    )

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "AI TOOLS HUB",
            subtitle = "Expandable Command Module Directory",
            statusLabel = "15 STUDIOS"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            groups.forEachIndexed { idx, group ->
                item {
                    var expanded by remember { mutableStateOf(true) }
                    val accent: Color = when (group.accentColorIndex) {
                        0 -> colors.cyberCyan
                        1 -> colors.electricViolet
                        else -> colors.goldenCircuit
                    }
                    HolographicPanel(accentColor = accent) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.softWhite,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                                tint = accent
                            )
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                group.tools.forEach { tool ->
                                    HolographicPanel(
                                        accentColor = accent.copy(alpha = 0.7f),
                                        cornerRadius = 14.dp,
                                        onClick = { onNavigate(tool.route) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("hub_tool_${tool.route}")
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = tool.icon,
                                                contentDescription = tool.name,
                                                tint = accent
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tool.name, style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                                                Text(tool.summary, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                            }
                                            StatusPill(label = tool.tag, color = accent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
