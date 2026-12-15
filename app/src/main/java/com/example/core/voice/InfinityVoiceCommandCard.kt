package com.example.core.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun InfinityVoiceCommandCard(
    viewModel: CommandCenterViewModel,
    onNavigate: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onCloseApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()

    var commandText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var isThinking by remember { mutableStateOf(false) }
    var statusLabel by remember { mutableStateOf("SAY \"INFINITY ...\"") }
    var lastHeard by remember { mutableStateOf<String?>(null) }
    var lastReply by remember { mutableStateOf<String?>(null) }
    var lastActionTag by remember { mutableStateOf<String?>(null) }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun runCommand(raw: String) {
        val text = raw.trim()
        if (text.isBlank()) return
        lastHeard = text
        commandText = ""
        viewModel.refreshTelemetry()

        val result = InfinityCommandEngine.execute(
            rawInput = text,
            context = context,
            prefs = prefs,
            telemetry = viewModel.telemetry.value,
            onNavigate = onNavigate
        )

        when (result) {
            is InfinityCommandResult.Handled -> {
                lastReply = result.displayReply
                lastActionTag = result.actionLabel
                statusLabel = result.actionLabel
                onSpeakText(result.spokenReply)
                scope.launch {
                    viewModel.repository.logActivity(
                        studio = "Infinity Voice",
                        title = text.take(40),
                        detail = result.displayReply.take(80),
                        status = "Success"
                    )
                    if (result.shouldCloseAfterSpeak) {
                        delay(1500)
                        onCloseApp()
                    }
                }
            }
            InfinityCommandResult.ForwardToAiChat -> {
                scope.launch {
                    isThinking = true
                    statusLabel = "INFINITY THINKING..."
                    viewModel.setTaskStatus("Infinity Voice Reply", incrementQueue = 1, incrementTotal = true)
                    val userNameHint = if (prefs.userName.isNotBlank()) " The user's name is ${prefs.userName}." else ""
                    val aiResult = viewModel.aiEngine.generateText(
                        prompt = text,
                        systemInstruction = "You are Infinity, a friendly personal AI voice assistant who talks naturally in clear, concise sentences.$userNameHint",
                        prefs = prefs,
                        allowLocalFallback = true
                    )
                    val replyText = when (aiResult) {
                        is AiExecutionResult.Success -> aiResult.text
                        is AiExecutionResult.ConsentRequired -> aiResult.reason
                        is AiExecutionResult.OfflineOrUnavailable -> aiResult.reason
                        is AiExecutionResult.Error -> aiResult.message
                    }
                    lastReply = replyText
                    lastActionTag = "INFINITY REPLY"
                    statusLabel = "SPEAKING"
                    // Speak a concise spoken version (first 320 chars so TTS feels responsive)
                    onSpeakText(replyText.take(320))
                    viewModel.repository.logActivity(
                        studio = "Infinity Voice",
                        title = text.take(40),
                        detail = replyText.take(80),
                        status = "Success"
                    )
                    viewModel.setTaskStatus("Idle — Standby", incrementQueue = -1)
                    isThinking = false
                }
            }
        }
    }

    fun startListening() {
        val sr = speechRecognizer ?: run {
            statusLabel = "MIC SERVICE UNAVAILABLE"
            lastReply = "Speech recognition service is unavailable on this device. You can type your Infinity command below."
            return
        }
        onStopSpeaking()
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusLabel = "LISTENING..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                statusLabel = "TAP MIC TO SPEAK"
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    runCommand(spoken)
                } else {
                    statusLabel = "DID NOT CATCH THAT"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    statusLabel = "HEARING: ${partial.take(26)}"
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        sr.startListening(intent)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening()
        else {
            statusLabel = "ALLOW MIC IN SETTINGS"
            lastReply = "Microphone permission is needed for voice commands. You can allow it in Settings or type below."
        }
    }

    val quickCommands = listOf(
        "Time" to "Infinity time kya hua hai",
        "Date" to "Infinity date kya hai",
        "My Name" to "Infinity mera naam kya hai",
        "Talk to Me" to "Infinity mere se baat karo",
        "Battery" to "Infinity battery kitni hai",
        "Call" to "Infinity call karo",
        "Open Camera" to "Infinity camera open karo",
        "Open YouTube" to "Infinity YouTube open karo",
        "Close App" to "Infinity app close karo"
    )

    HolographicPanel(
        accentColor = if (isListening) colors.error else colors.cyberCyan,
        cornerRadius = 20.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Talk to Infinity",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.softWhite
                )
                Text(
                    text = "Voice commands: Call, Open/Close App, Time, Date, Name & Talk",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = statusLabel,
                color = if (isListening) colors.error else colors.cyberCyan
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (isListening) {
                        speechRecognizer?.stopListening()
                        isListening = false
                        statusLabel = "STOPPED"
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) startListening()
                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) colors.error else colors.electricViolet,
                    contentColor = colors.primaryBg
                ),
                modifier = Modifier
                    .size(50.dp)
                    .testTag("infinity_voice_mic_button")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                    contentDescription = if (isListening) "Stop Listening" else "Speak to Infinity"
                )
            }

            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                placeholder = { Text("Infinity call, open app, time, date...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { runCommand(commandText) }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("infinity_command_input")
            )

            Button(
                onClick = { runCommand(commandText) },
                enabled = commandText.isNotBlank() && !isThinking,
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cyberCyan,
                    contentColor = colors.primaryBg
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("infinity_command_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run Infinity Command")
            }
        }

        if (isThinking) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = colors.cyberCyan
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickCommands.forEach { (chipLabel, command) ->
                AssistChip(
                    onClick = { runCommand(command) },
                    label = { Text(chipLabel) },
                    modifier = Modifier.testTag("infinity_chip_${chipLabel.lowercase().replace(" ", "_")}")
                )
            }
        }

        if (lastReply != null) {
            Spacer(modifier = Modifier.height(10.dp))
            HolographicPanel(
                accentColor = colors.goldenCircuit,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (lastHeard != null) {
                            Text(
                                text = "You: $lastHeard",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.cyberCyan
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                        Text(
                            text = "Infinity: $lastReply",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.softWhite
                        )
                    }
                    IconButton(
                        onClick = { onSpeakText(lastReply!!.take(320)) },
                        modifier = Modifier.testTag("infinity_replay_reply_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = "Replay Infinity reply",
                            tint = colors.goldenCircuit
                        )
                    }
                }
            }
        }
    }
}
