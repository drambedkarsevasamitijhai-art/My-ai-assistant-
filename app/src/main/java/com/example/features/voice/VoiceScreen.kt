package com.example.features.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VoiceScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val languages = listOf(
        "English (US)" to Locale.US,
        "English (UK)" to Locale.UK,
        "Spanish" to Locale.forLanguageTag("es-ES"),
        "French" to Locale.FRENCH,
        "Japanese" to Locale.JAPAN
    )
    var selectedLangIndex by remember { mutableStateOf(0) }
    var transcriptText by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var speechRate by remember { mutableFloatStateOf(1.0f) }
    var statusText by remember { mutableStateOf("Microphone idle • Privacy indicator clear") }
    val waveformBars = remember { mutableStateListOf<Float>().apply { repeat(28) { add(0.15f) } } }
    val recordingsHistory = remember { mutableStateListOf<String>() }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
    }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            recognizer?.destroy()
            tts.stop()
            tts.shutdown()
        }
    }

    fun startSpeechCapture() {
        val sr = recognizer ?: run {
            statusText = "Speech recognition service unavailable on this device."
            return
        }
        val locale = languages[selectedLangIndex].second
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isRecording = true
                statusText = "MIC ACTIVE • Listening (${locale.displayLanguage})"
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.1f, 1.0f)
                waveformBars.removeAt(0)
                waveformBars.add(normalized)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isRecording = false
                statusText = "Microphone idle"
            }
            override fun onError(error: Int) {
                isRecording = false
                statusText = "Speech capture finished/error ($error)"
            }
            override fun onResults(results: Bundle?) {
                isRecording = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    transcriptText = if (transcriptText.isBlank()) text else "$transcriptText\n$text"
                    recordingsHistory.add(0, text)
                    scope.launch {
                        viewModel.repository.logActivity("Voice Studio", "Voice Transcription", text.take(48))
                    }
                }
                statusText = "Transcription captured"
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) statusText = "Hearing: $partial"
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        sr.startListening(intent)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startSpeechCapture()
        else statusText = "Microphone permission denied by user."
    }

    val exportTranscriptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null && transcriptText.isNotBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(transcriptText.toByteArray(Charsets.UTF_8))
                }
                statusText = "Transcription exported."
            }.onFailure { statusText = "Export failed: ${it.message}" }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "VOICE STUDIO",
            subtitle = "Speech-to-Text, TTS & Waveforms",
            onBack = onBack,
            statusLabel = if (isRecording) "MIC ACTIVE" else "STANDBY",
            statusColor = if (isRecording) colors.error else colors.cyberCyan
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Audio Waveform Panel
            item {
                HolographicPanel(accentColor = if (isRecording) colors.error else colors.cyberCyan) {
                    StatusPill(
                        label = statusText,
                        color = if (isRecording) colors.error else colors.cyberCyan
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    ) {
                        val step = size.width / waveformBars.size
                        val midY = size.height / 2f
                        waveformBars.forEachIndexed { idx, amp ->
                            val barH = (size.height * 0.8f) * amp
                            val x = idx * step + step / 2f
                            val barColor = when {
                                isRecording -> colors.error
                                idx % 3 == 0 -> colors.cyberCyan
                                idx % 3 == 1 -> colors.electricViolet
                                else -> colors.goldenCircuit
                            }
                            drawLine(
                                color = barColor,
                                start = Offset(x, midY - barH / 2f),
                                end = Offset(x, midY + barH / 2f),
                                strokeWidth = 4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Language", style = MaterialTheme.typography.labelMedium, color = colors.goldenCircuit)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        languages.forEachIndexed { idx, (label, _) ->
                            FilterChip(
                                selected = selectedLangIndex == idx,
                                onClick = { selectedLangIndex = idx },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // Controls & Transcript Editor
            item {
                HolographicPanel(accentColor = colors.electricViolet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (isRecording) {
                                    recognizer?.stopListening()
                                    isRecording = false
                                    statusText = "Capture stopped"
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startSpeechCapture()
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) colors.error else colors.cyberCyan,
                                contentColor = colors.primaryBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_record_button")
                        ) {
                            Icon(if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isRecording) "Stop Mic" else "Dictate")
                        }

                        Button(
                            onClick = {
                                if (ttsReady && transcriptText.isNotBlank()) {
                                    tts.language = languages[selectedLangIndex].second
                                    tts.setSpeechRate(speechRate)
                                    tts.speak(transcriptText, TextToSpeech.QUEUE_FLUSH, null, "ai_infinity_tts")
                                    statusText = "Playing Text-to-Speech"
                                } else {
                                    statusText = "Enter or dictate text to speak."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.electricViolet, contentColor = colors.primaryBg),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_speak_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Speak TTS")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("TTS Speech Rate: ${String.format(Locale.US, "%.1fx", speechRate)}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                    Slider(
                        value = speechRate,
                        onValueChange = { speechRate = it },
                        valueRange = 0.5f..2.0f
                    )

                    OutlinedTextField(
                        value = transcriptText,
                        onValueChange = { transcriptText = it },
                        label = { Text("Transcription / Text-to-Speech Buffer") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { exportTranscriptLauncher.launch("voice_transcription.txt") },
                        enabled = transcriptText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Transcription (.txt)")
                    }
                }
            }

            if (recordingsHistory.isNotEmpty()) {
                item {
                    HolographicPanel(accentColor = colors.goldenCircuit) {
                        Text("Session Captures", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                        Spacer(modifier = Modifier.height(6.dp))
                        recordingsHistory.forEachIndexed { idx, line ->
                            Text("${idx + 1}. $line", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                    }
                }
            }
        }
    }
}
