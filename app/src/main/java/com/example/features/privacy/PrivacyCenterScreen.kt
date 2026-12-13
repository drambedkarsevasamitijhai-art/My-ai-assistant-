package com.example.features.privacy

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.MetricChip
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import com.example.core.security.KeystoreSecretManager
import kotlinx.coroutines.launch

@Composable
fun PrivacyCenterScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val localModels by viewModel.localModels.collectAsStateWithLifecycle()
    var feedback by remember { mutableStateOf<String?>(null) }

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
    val hasGeminiKey = viewModel.secretManager.hasSecret(KeystoreSecretManager.SLOT_GEMINI_API_KEY)
    val hasCustomKey = viewModel.secretManager.hasSecret(KeystoreSecretManager.SLOT_CUSTOM_API_KEY)

    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        cameraGranted = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        micGranted = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        feedback = when {
            cameraGranted && micGranted -> "Camera & Microphone permissions are granted."
            cameraGranted -> "Camera granted. Microphone permission denied."
            micGranted -> "Microphone granted. Camera permission denied."
            else -> "Permissions denied. You can also grant them in Android App Settings."
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "PRIVACY & SECURITY",
            subtitle = "Permissions, Biometrics & Keystore",
            onBack = onBack,
            statusLabel = "LOCAL-FIRST",
            statusColor = colors.success
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (feedback != null) {
                item { StatusPill(label = feedback!!, color = colors.cyberCyan) }
            }

            // CAMERA, MICROPHONE & SYSTEM PERMISSIONS
            item {
                SectionHeader(title = "Camera, Microphone & Permissions", accent = colors.cyberCyan)
                Spacer(modifier = Modifier.height(6.dp))
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricChip(
                            label = "Camera Permission",
                            value = if (cameraGranted) "Allowed (Face Reticle & Camera Capture)" else "Not Granted",
                            icon = Icons.Outlined.CameraAlt,
                            accent = if (cameraGranted) colors.success else colors.warning,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MetricChip(
                            label = "Microphone Permission",
                            value = if (micGranted) "Allowed (Voice Studio & Assistant)" else "Not Granted",
                            icon = Icons.Outlined.Mic,
                            accent = if (micGranted) colors.success else colors.warning,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MetricChip(
                            label = "File & Media Access",
                            value = "Zero-Permission Photo Picker & SAF Only",
                            icon = Icons.Outlined.Storage,
                            accent = colors.success,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MetricChip(
                            label = "Network Connection",
                            value = "${telemetry.networkTransportLabel} • Mode: ${if (prefs.isOnlineModeEnabled) "Online" else "Offline"}",
                            icon = Icons.Outlined.Wifi,
                            accent = colors.electricViolet,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                permissionsLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.cyberCyan,
                                contentColor = colors.primaryBg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("privacy_allow_camera_mic_button")
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Outlined.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (cameraGranted && micGranted) "Camera & Microphone Allowed"
                                else "Allow Camera & Microphone"
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Android App Permission Settings")
                        }
                    }
                }
            }

            // FACE SCAN LOCK GATE CONTROLS
            item {
                SectionHeader(title = "Biometric Face Scan Gate", accent = colors.goldenCircuit)
                Spacer(modifier = Modifier.height(6.dp))
                HolographicPanel(accentColor = colors.goldenCircuit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require Face / Biometric Scan on Launch", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                "Locks AI Infinity behind Android Face Unlock / biometrics at startup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Switch(
                            checked = prefs.faceLockEnabled,
                            onCheckedChange = { viewModel.setFaceLockEnabled(it) },
                            modifier = Modifier.testTag("privacy_face_lock_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Start Face Scan on Launch", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                "Automatically opens the biometric prompt when the lock gate appears.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Switch(
                            checked = prefs.autoTriggerFaceScan,
                            onCheckedChange = { viewModel.setAutoTriggerFaceScan(it) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.lockSession() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.electricViolet,
                            contentColor = colors.primaryBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_lock_now_button")
                    ) {
                        Icon(Icons.Outlined.Face, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Access / Face Gate")
                    }
                }
            }

            // DATA SHARING & CONSENT CONTROLS
            item {
                SectionHeader(title = "Data Sharing & Consent Controls", accent = colors.electricViolet)
                Spacer(modifier = Modifier.height(6.dp))
                HolographicPanel(accentColor = colors.electricViolet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Explicit External AI Consent", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                "Required before any prompt or snippet is sent to an online AI provider.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Switch(
                            checked = prefs.hasExternalAiConsent,
                            onCheckedChange = { viewModel.grantExternalAiConsent(it) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Include Workspace Context in Prompts", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                "Controls whether attached snippets are included in AI requests.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Switch(
                            checked = prefs.shareContextWithAi,
                            onCheckedChange = { viewModel.setShareContext(it) }
                        )
                    }
                }
            }

            // ANDROID KEYSTORE & LOCAL STORAGE
            item {
                SectionHeader(title = "Android Keystore & Local Storage", accent = colors.goldenCircuit)
                Spacer(modifier = Modifier.height(6.dp))
                HolographicPanel(accentColor = colors.goldenCircuit) {
                    Text(
                        "• Firebase SDK: Disabled (No telemetry, no mandatory accounts)\n" +
                            "• Local Database: Room SQLite (Device-only)\n" +
                            "• Workspace & Model Storage: ${telemetry.localWorkspaceLabel}\n" +
                            "• Local Models Installed: ${localModels.count { it.status.startsWith("Installed") }}\n" +
                            "• Keystore Gemini Slot: ${if (hasGeminiKey) "Encrypted & Stored" else "Empty"}\n" +
                            "• Keystore Custom Provider Slot: ${if (hasCustomKey) "Encrypted & Stored" else "Empty"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.softWhite
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.secretManager.clearSecret(KeystoreSecretManager.SLOT_GEMINI_API_KEY)
                                viewModel.secretManager.clearSecret(KeystoreSecretManager.SLOT_CUSTOM_API_KEY)
                                feedback = "Cleared API keys from Android Keystore."
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Wipe Keystore Keys")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    viewModel.repository.clearActivity()
                                    feedback = "Cleared local activity logs."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Logs")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
