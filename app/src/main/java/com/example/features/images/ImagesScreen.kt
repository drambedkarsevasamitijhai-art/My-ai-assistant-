package com.example.features.images

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

@Composable
fun ImagesScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var analysisStats by remember { mutableStateOf<String?>(null) }
    var quality by remember { mutableFloatStateOf(85f) }
    var scalePercent by remember { mutableFloatStateOf(100f) }
    var exportFormat by remember { mutableStateOf("JPEG") }
    var selectedFilter by remember { mutableStateOf("Original") }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun applyTransform(filter: String, scalePct: Float) {
        val src = sourceBitmap ?: return
        val targetW = ((src.width * (scalePct / 100f)).toInt()).coerceAtLeast(32)
        val targetH = ((src.height * (scalePct / 100f)).toInt()).coerceAtLeast(32)
        val scaled = Bitmap.createScaledBitmap(src, targetW, targetH, true)
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint()
        val matrix = ColorMatrix()
        when (filter) {
            "Grayscale" -> matrix.setSaturation(0f)
            "High Contrast" -> {
                val c = 1.45f
                val t = (-0.5f * c + 0.5f) * 255f
                matrix.set(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            "Cyber Cyan" -> {
                matrix.setScale(0.75f, 1.15f, 1.3f, 1f)
            }
            "Warm Gold" -> {
                matrix.setScale(1.25f, 1.08f, 0.72f, 1f)
            }
        }
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        editedBitmap = out
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                }
                if (loaded != null) {
                    sourceBitmap = loaded
                    editedBitmap = loaded
                    selectedFilter = "Original"
                    scalePercent = 100f
                    val mp = String.format(Locale.US, "%.2f MP", (loaded.width * loaded.height) / 1_000_000.0)
                    analysisStats = "Resolution: ${loaded.width} × ${loaded.height} ($mp) • Config: ${loaded.config}"
                    statusText = "Image loaded via Android Photo Picker"
                    viewModel.repository.logActivity("Image Studio", "Loaded Image", "${loaded.width}x${loaded.height}")
                } else {
                    statusText = "Could not decode selected image."
                }
                isBusy = false
            }
        }
    }

    val saveImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            when (exportFormat) {
                "PNG" -> "image/png"
                "WEBP" -> "image/webp"
                else -> "image/jpeg"
            }
        )
    ) { uri: Uri? ->
        val bmp = editedBitmap
        if (uri != null && bmp != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val fmt = when (exportFormat) {
                            "PNG" -> Bitmap.CompressFormat.PNG
                            "WEBP" -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                            else -> Bitmap.CompressFormat.JPEG
                        }
                        val bytes = ByteArrayOutputStream().apply {
                            bmp.compress(fmt, quality.toInt(), this)
                        }.toByteArray()
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        bytes.size
                    }
                }
                res.onSuccess { sz -> statusText = "Saved $exportFormat (${sz / 1024} KB)" }
                    .onFailure { statusText = "Save error: ${it.message}" }
            }
        }
    }

    val takePicturePreviewLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) {
            sourceBitmap = bmp
            editedBitmap = bmp
            selectedFilter = "Original"
            scalePercent = 100f
            val mp = String.format(Locale.US, "%.2f MP", (bmp.width * bmp.height) / 1_000_000.0)
            analysisStats = "Captured: ${bmp.width} × ${bmp.height} ($mp)"
            statusText = "Photo captured from Camera"
        } else {
            statusText = "Camera capture canceled."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            takePicturePreviewLauncher.launch(null)
        } else {
            statusText = "Camera permission denied. Enable Camera in Privacy Center or App Settings."
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "IMAGE STUDIO",
            subtitle = "On-Device Processing & Vision Lab",
            onBack = onBack,
            statusLabel = exportFormat
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_image_button")
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery")
                        }
                        OutlinedButton(
                            onClick = {
                                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    android.Manifest.permission.CAMERA
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    takePicturePreviewLauncher.launch(null)
                                } else {
                                    cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("capture_camera_image_button")
                        ) {
                            Text("Camera")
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

            if (editedBitmap != null) {
                item {
                    HolographicPanel(accentColor = colors.cyberCyan) {
                        Image(
                            bitmap = editedBitmap!!.asImageBitmap(),
                            contentDescription = "Edited image preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (analysisStats != null) {
                            Text(analysisStats!!, style = MaterialTheme.typography.labelSmall, color = colors.cyberCyan)
                        }
                    }
                }

                item {
                    HolographicPanel(accentColor = colors.goldenCircuit) {
                        Text("Enhancement Filter", style = MaterialTheme.typography.labelMedium, color = colors.goldenCircuit)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Original", "Grayscale", "High Contrast", "Cyber Cyan", "Warm Gold").forEach { f ->
                                FilterChip(
                                    selected = selectedFilter == f,
                                    onClick = {
                                        selectedFilter = f
                                        applyTransform(f, scalePercent)
                                    },
                                    label = { Text(f) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Resize Scale: ${scalePercent.toInt()}%", style = MaterialTheme.typography.labelSmall, color = colors.softWhite)
                        Slider(
                            value = scalePercent,
                            onValueChange = { scalePercent = it },
                            onValueChangeFinished = { applyTransform(selectedFilter, scalePercent) },
                            valueRange = 25f..100f
                        )
                        Text("Compression Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelSmall, color = colors.softWhite)
                        Slider(value = quality, onValueChange = { quality = it }, valueRange = 20f..100f)

                        Text("Output Format", style = MaterialTheme.typography.labelMedium, color = colors.cyberCyan)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("JPEG", "PNG", "WEBP").forEach { fmt ->
                                FilterChip(
                                    selected = exportFormat == fmt,
                                    onClick = { exportFormat = fmt },
                                    label = { Text(fmt) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val ext = exportFormat.lowercase()
                                    saveImageLauncher.launch("ai_infinity_edited.$ext")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export")
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        val res = viewModel.aiEngine.generateText(
                                            prompt = "Analyze image technical telemetry: $analysisStats, filter=$selectedFilter. Suggest optimal compression and web/mobile delivery settings.",
                                            systemInstruction = "Provide concise technical image optimization advice.",
                                            prefs = prefs,
                                            allowLocalFallback = false
                                        )
                                        statusText = when (res) {
                                            is AiExecutionResult.Success -> res.text.take(220)
                                            is AiExecutionResult.ConsentRequired -> res.reason
                                            is AiExecutionResult.OfflineOrUnavailable -> "Online-Only Feature: ${res.reason}"
                                            is AiExecutionResult.Error -> res.message
                                        }
                                        isBusy = false
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cloud Critique")
                            }
                        }
                    }
                }
            }
        }
    }
}
