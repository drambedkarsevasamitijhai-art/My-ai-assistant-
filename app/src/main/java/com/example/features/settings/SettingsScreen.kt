package com.example.features.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.AnimationIntensity
import com.example.core.design.AppThemeMode
import com.example.core.design.FontSizePreference
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import com.example.core.navigation.Routes

@Composable
fun SettingsScreen(
    viewModel: CommandCenterViewModel,
    onNavigate: (String) -> Unit,
    onReplayWelcome: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionFeedback by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cameraGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                micGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        permissionFeedback = if (cameraGranted) "Camera permission allowed." else "Camera permission denied."
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        permissionFeedback = if (micGranted) "Microphone permission allowed." else "Microphone permission denied."
    }

    val bothPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        cameraGranted = grants[Manifest.permission.CAMERA] == true || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        micGranted = grants[Manifest.permission.RECORD_AUDIO] == true || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        permissionFeedback = when {
            cameraGranted && micGranted -> "Camera & Microphone permissions allowed."
            cameraGranted -> "Camera allowed. Microphone denied."
            micGranted -> "Microphone allowed. Camera denied."
            else -> "Permissions denied. You can enable them in Android App Settings."
        }
    }

    fun openAppPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "SETTINGS",
            subtitle = "Permissions, Voice, Theme & Privacy",
            onBack = onBack,
            statusLabel = prefs.themeMode.displayName
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // CAMERA & MICROPHONE PERMISSIONS (MOVED FROM OPENING INTERFACE TO SETTINGS)
            item {
                SectionHeader(title = "Camera & Microphone", accent = colors.cyberCyan)
                Spacer(modifier = Modifier.height(8.dp))
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Text(
                        text = "Manage Camera and Microphone permissions for Voice Assistant, Voice Studio, and Image Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Camera Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = "Camera Permission",
                            tint = if (cameraGranted) colors.success else colors.cyberCyan
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Camera", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                if (cameraGranted) "Allowed" else "Not Allowed",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (cameraGranted) colors.success else colors.warning
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (cameraGranted) {
                                    openAppPermissionSettings()
                                } else {
                                    cameraLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.testTag("settings_camera_permission_button")
                        ) {
                            Text(if (cameraGranted) "Manage" else "Allow")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Microphone Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = "Microphone Permission",
                            tint = if (micGranted) colors.success else colors.electricViolet
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Microphone", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                if (micGranted) "Allowed" else "Not Allowed",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (micGranted) colors.success else colors.warning
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (micGranted) {
                                    openAppPermissionSettings()
                                } else {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("settings_mic_permission_button")
                        ) {
                            Text(if (micGranted) "Manage" else "Allow")
                        }
                    }

                    if (permissionFeedback != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        StatusPill(label = permissionFeedback!!, color = colors.goldenCircuit)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (!cameraGranted || !micGranted) {
                        Button(
                            onClick = {
                                bothPermissionsLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.cyberCyan,
                                contentColor = colors.primaryBg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_allow_both_camera_mic_button")
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Outlined.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Allow Camera & Microphone")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedButton(
                        onClick = { openAppPermissionSettings() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_android_perms_button")
                    ) {
                        Text("Open Android App Permission Settings")
                    }
                }
            }

            // VOICE GREETING, PROFILE & SECURITY
            item {
                HolographicPanel(accentColor = colors.goldenCircuit) {
                    Text("Voice Assistant Greeting & Access", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Speak \"Welcome to my assistant\" on Open", style = MaterialTheme.typography.bodyMedium, color = colors.softWhite)
                            Text("Automatically speaks the voice greeting when the app opens", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                        Switch(
                            checked = prefs.welcomeVoiceEnabled,
                            onCheckedChange = { viewModel.setWelcomeVoiceEnabled(it) },
                            modifier = Modifier.testTag("settings_welcome_voice_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onReplayWelcome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_replay_welcome_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Play \"Welcome to my assistant\" Now")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (prefs.userName.isNotBlank() || prefs.userMobileNumber.isNotBlank()) {
                        Text(
                            text = "Profile: ${prefs.userName.ifBlank { "Not set" }} • Mobile: ${prefs.userMobileNumber.ifBlank { "Not set" }} • DOB: ${prefs.userDateOfBirth.ifBlank { "Not set" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.cyberCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = { viewModel.reopenAccessGate() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_reopen_access_button")
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Update Profile Details")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Face Scan to Open App", style = MaterialTheme.typography.bodyMedium, color = colors.softWhite)
                            Text("Optional Face Unlock / biometrics on launch (no PIN)", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                        Switch(
                            checked = prefs.faceLockEnabled,
                            onCheckedChange = { viewModel.setFaceLockEnabled(it) },
                            modifier = Modifier.testTag("settings_face_lock_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onNavigate(Routes.AI_CORE) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Psychology, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AI Provider, Models & Online/Offline Mode")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onNavigate(Routes.PRIVACY) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy Center & Keystore Security")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onNavigate(Routes.PROJECTS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Backup & Restore Knowledge Vault (SAF)")
                    }
                }
            }

            // THREE VISUAL THEMES
            item {
                SectionHeader(title = "Command Center Visual Theme", accent = colors.electricViolet)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = prefs.themeMode == mode
                        val swatchColors = when (mode) {
                            AppThemeMode.AI_BRAIN -> listOf(Color(0xFF03050A), Color(0xFF8B5CF6), Color(0xFF00D9FF), Color(0xFFFFB84D))
                            AppThemeMode.CYBER_COMMAND -> listOf(Color(0xFF040B14), Color(0xFF00E5A8), Color(0xFF00E5FF), Color(0xFFFFC857))
                            AppThemeMode.CLEAN_LIGHT -> listOf(Color(0xFFF4F6FB), Color(0xFF6D28D9), Color(0xFF0284C7), Color(0xFFD97706))
                        }
                        HolographicPanel(
                            accentColor = if (selected) colors.cyberCyan else colors.borderSubtle,
                            onClick = { viewModel.setThemeMode(mode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_option_${mode.name}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Palette, contentDescription = null, tint = swatchColors[1])
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.displayName, style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                                    Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                }
                                if (selected) {
                                    StatusPill(label = "ACTIVE", color = colors.success)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                swatchColors.forEach { sc ->
                                    Surface(
                                        color = sc,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, colors.softWhite.copy(alpha = 0.25f)),
                                        modifier = Modifier.size(20.dp)
                                    ) {}
                                }
                            }
                        }
                    }
                }
            }

            // ANIMATION INTENSITY & TYPOGRAPHY SCALE
            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Text("Holographic Animation Intensity", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimationIntensity.entries.forEach { intensity ->
                            FilterChip(
                                selected = prefs.animationIntensity == intensity,
                                onClick = { viewModel.setAnimationIntensity(intensity) },
                                label = { Text(intensity.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Interface Font Scale", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontSizePreference.entries.forEach { sz ->
                            FilterChip(
                                selected = prefs.fontSize == sz,
                                onClick = { viewModel.setFontSize(sz) },
                                label = { Text(sz.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Preferred Language", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("English", "Hindi", "Spanish", "French", "Japanese").forEach { lang ->
                            FilterChip(
                                selected = prefs.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text(lang) }
                            )
                        }
                    }
                }
            }

            // ABOUT AI INFINITY
            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    Text("About AI INFINITY", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tagline: Beyond Intelligence. Beyond Limits.", style = MaterialTheme.typography.labelSmall, color = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Architecture: Local-First Clean MVVM • Room SQLite • Jetpack DataStore • Android Keystore AES-GCM • Zero Firebase / Zero Mandatory Accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "App Workspace & Model Usage: ${telemetry.localWorkspaceLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.goldenCircuit
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
