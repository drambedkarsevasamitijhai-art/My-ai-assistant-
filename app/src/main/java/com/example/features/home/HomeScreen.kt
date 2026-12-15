package com.example.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.CommandCenterViewModel
import com.example.core.datastore.AiProviderType
import com.example.core.design.AiBrainHologram
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.MetricChip
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.navigation.Routes
import com.example.core.voice.InfinityVoiceCommandCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class QuickModuleItem(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val route: String,
    val accentIndex: Int
)

@Composable
fun HomeScreen(
    viewModel: CommandCenterViewModel,
    onNavigate: (String) -> Unit,
    onReplayWelcome: () -> Unit = {},
    onSpeakText: (String) -> Unit = {},
    onStopSpeaking: () -> Unit = {},
    onCloseApp: () -> Unit = {},
    isAssistantSpeaking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val currentTask by viewModel.currentAiTask.collectAsStateWithLifecycle()
    val recentActivity by viewModel.recentActivity.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshTelemetry()
    }

    val modules = listOf(
        QuickModuleItem("AI Assistant", "Multimodal holographic chat", Icons.AutoMirrored.Outlined.Chat, Routes.ASSISTANT, 0),
        QuickModuleItem("AI Writer", "Articles, resumes & rewrites", Icons.Outlined.EditNote, Routes.WRITER, 1),
        QuickModuleItem("AI Research", "Source pipeline & citations", Icons.Outlined.Science, Routes.RESEARCH, 2),
        QuickModuleItem("Document Studio", "PDF, CSV, TXT & OCR viewer", Icons.Outlined.Description, Routes.DOCUMENTS, 0),
        QuickModuleItem("Image Studio", "Analyze, enhance & convert", Icons.Outlined.Image, Routes.IMAGES, 1),
        QuickModuleItem("Voice Studio", "Speech, TTS & waveforms", Icons.Outlined.Mic, Routes.VOICE, 2),
        QuickModuleItem("Code Studio", "IDE, terminal & live preview", Icons.Outlined.Code, Routes.CODE_STUDIO, 0),
        QuickModuleItem("AI App Builder", "Software factory pipeline", Icons.Outlined.RocketLaunch, Routes.APP_BUILDER, 1),
        QuickModuleItem("Data Analyst", "Stats, cleaning & charts", Icons.Outlined.Analytics, Routes.DATA_ANALYST, 2),
        QuickModuleItem("Learning Studio", "Flashcards, quizzes & notes", Icons.Outlined.School, Routes.LEARNING, 0),
        QuickModuleItem("Smart Planner", "Knowledge vault & tasks", Icons.AutoMirrored.Outlined.EventNote, Routes.PROJECTS, 1),
        QuickModuleItem("AI Agent Center", "Multi-role agent orchestration", Icons.Outlined.Hub, Routes.AGENTS, 2)
    )

    val isEffectivelyOnline = prefs.isOnlineModeEnabled &&
        telemetry.isNetworkConnected &&
        prefs.providerType != AiProviderType.LOCAL_ENGINE

    val modelAvailability = when {
        prefs.providerType == AiProviderType.LOCAL_ENGINE || !prefs.isOnlineModeEnabled -> "On-Device Core Ready"
        !telemetry.isNetworkConnected -> "Cloud Unavailable (No Net)"
        !viewModel.hasConfiguredCloudKey() -> "API Key Required"
        !prefs.hasExternalAiConsent -> "Consent Required"
        else -> "Cloud Model Ready"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // TOP HEADER
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, colors.cyberCyan, CircleShape)
                        .clickable { onNavigate(Routes.AI_CORE) }
                        .testTag("home_ai_core_shortcut"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_brain_1797087718512),
                        contentDescription = "Open AI Core",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI INFINITY",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.softWhite
                    )
                    Text(
                        text = "Beyond Intelligence. Beyond Limits.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.cyberCyan
                    )
                }
                StatusPill(
                    label = if (isEffectivelyOnline) "ONLINE" else "OFFLINE",
                    color = if (isEffectivelyOnline) colors.success else colors.warning,
                    modifier = Modifier
                        .clickable { onNavigate(Routes.AI_CORE) }
                        .testTag("home_online_status_pill")
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { onNavigate(Routes.PRIVACY) },
                    modifier = Modifier.testTag("home_notifications_privacy_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Activity and Privacy Alerts",
                        tint = colors.softWhite
                    )
                }
                IconButton(
                    onClick = { onNavigate(Routes.SETTINGS) },
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Open Settings",
                        tint = colors.softWhite
                    )
                }
            }
        }

        // MAIN AI BRAIN HERO SECTION
        item {
            HolographicPanel(
                accentColor = colors.electricViolet,
                cornerRadius = 24.dp,
                onClick = { onNavigate(Routes.AI_CORE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_ai_brain_hero")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AiBrainHologram(
                        size = 216.dp,
                        animationIntensity = prefs.animationIntensity,
                        isProcessing = currentTask != "Idle — Standby",
                        coreLabel = "AI CORE",
                        statusSubLabel = if (isEffectivelyOnline) "CLOUD + LOCAL" else "LOCAL ENGINE"
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (prefs.userName.isNotBlank()) "Welcome, ${prefs.userName}" else "Welcome to AI INFINITY",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.softWhite,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Your Personal Intelligence Command Center",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(label = "Tap for AI Core Lab", color = colors.goldenCircuit)
                        StatusPill(
                            label = "Play Welcome Voice",
                            color = colors.cyberCyan,
                            modifier = Modifier
                                .clickable { onReplayWelcome() }
                                .testTag("home_replay_welcome_voice")
                        )
                    }
                }
            }
        }

        // TALK TO INFINITY VOICE COMMAND PANEL
        item {
            InfinityVoiceCommandCard(
                viewModel = viewModel,
                onNavigate = onNavigate,
                onSpeakText = onSpeakText,
                onStopSpeaking = onStopSpeaking,
                onCloseApp = onCloseApp,
                isAssistantSpeaking = isAssistantSpeaking
            )
        }

        // AI STATUS PANEL
        item {
            SectionHeader(title = "AI Status Matrix", accent = colors.cyberCyan)
            Spacer(modifier = Modifier.height(8.dp))
            HolographicPanel(accentColor = colors.cyberCyan) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricChip(
                            label = "Engine Mode",
                            value = if (prefs.isOnlineModeEnabled) prefs.providerType.displayName else "Offline Mode",
                            icon = Icons.Outlined.Psychology,
                            accent = colors.electricViolet,
                            modifier = Modifier.weight(1f)
                        )
                        MetricChip(
                            label = "Active Model",
                            value = if (prefs.providerType == AiProviderType.LOCAL_ENGINE || !prefs.isOnlineModeEnabled) {
                                "On-Device Core"
                            } else {
                                prefs.activeModelId
                            },
                            icon = Icons.Outlined.AutoAwesome,
                            accent = colors.cyberCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricChip(
                            label = "Availability",
                            value = modelAvailability,
                            icon = Icons.Outlined.Hub,
                            accent = colors.goldenCircuit,
                            modifier = Modifier.weight(1f)
                        )
                        MetricChip(
                            label = "Current Task",
                            value = currentTask,
                            icon = Icons.Outlined.Memory,
                            accent = colors.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // SYSTEM INTELLIGENCE PANEL (REAL ANDROID TELEMETRY ONLY)
        item {
            SectionHeader(
                title = "System Intelligence",
                accent = colors.goldenCircuit,
                trailing = {
                    IconButton(
                        onClick = { viewModel.refreshTelemetry() },
                        modifier = Modifier.testTag("refresh_telemetry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh device telemetry",
                            tint = colors.goldenCircuit
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            HolographicPanel(accentColor = colors.goldenCircuit) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricChip(
                            label = "Available RAM",
                            value = "${telemetry.availableRamLabel} / ${telemetry.totalRamLabel}",
                            icon = Icons.Outlined.Memory,
                            accent = colors.cyberCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MetricChip(
                            label = "Device Storage",
                            value = "${telemetry.availableStorageLabel} free",
                            icon = Icons.Outlined.Storage,
                            accent = colors.electricViolet,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricChip(
                            label = "Battery Status",
                            value = telemetry.batteryLabel,
                            icon = if (telemetry.isCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                            accent = colors.goldenCircuit,
                            modifier = Modifier.weight(1f)
                        )
                        MetricChip(
                            label = "Network Link",
                            value = telemetry.networkTransportLabel,
                            icon = if (telemetry.isNetworkConnected) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
                            accent = if (telemetry.isNetworkConnected) colors.success else colors.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    MetricChip(
                        label = "Local Workspace & Model Storage",
                        value = telemetry.localWorkspaceLabel,
                        icon = Icons.Outlined.Security,
                        accent = colors.neuralBlue,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // QUICK ACCESS MODULES (12 CORE STUDIOS + ENGINEERING SUITE)
        item {
            SectionHeader(
                title = "Command Modules",
                accent = colors.electricViolet,
                trailing = {
                    Text(
                        text = "All Tools ->",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.cyberCyan,
                        modifier = Modifier
                            .clickable { onNavigate(Routes.AI_TOOLS) }
                            .padding(8.dp)
                    )
                }
            )
        }

        items(modules.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { module ->
                    val accent = when (module.accentIndex) {
                        0 -> colors.cyberCyan
                        1 -> colors.electricViolet
                        else -> colors.goldenCircuit
                    }
                    QuickModuleCard(
                        item = module,
                        accent = accent,
                        onClick = { onNavigate(module.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // ADVANCED SUITE & PRIVACY QUICK BANNERS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HolographicPanel(
                    accentColor = colors.goldenCircuit,
                    onClick = { onNavigate(Routes.ADVANCED_SUITE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_advanced_suite_card")
                ) {
                    Icon(Icons.Outlined.Architecture, contentDescription = null, tint = colors.goldenCircuit)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Advanced Suite", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                    Text("20 Pro Engineering Labs", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
                HolographicPanel(
                    accentColor = colors.success,
                    onClick = { onNavigate(Routes.PRIVACY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_privacy_center_card")
                ) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.success)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Privacy Center", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                    Text("Permissions & Keystore", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
            }
        }

        // RECENT ACTIVITY
        item {
            SectionHeader(title = "Recent Command Activity", accent = colors.cyberCyan)
            Spacer(modifier = Modifier.height(6.dp))
            if (recentActivity.isEmpty()) {
                HolographicPanel(accentColor = colors.borderSubtle) {
                    Text(
                        text = "No recorded studio activity yet.",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.softWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Open AI Assistant, Code Studio, Document Studio, or Knowledge Vault to see real-time saved actions here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentActivity.take(6).forEach { log ->
                        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                        HolographicPanel(accentColor = colors.cyberCyan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${log.studio} • ${log.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.softWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = log.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    StatusPill(
                                        label = log.status,
                                        color = when (log.status) {
                                            "Error" -> colors.error
                                            "Offline" -> colors.warning
                                            else -> colors.success
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = fmt.format(Date(log.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuickModuleCard(
    item: QuickModuleItem,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.cardBg.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("module_card_${item.route}")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.softWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
