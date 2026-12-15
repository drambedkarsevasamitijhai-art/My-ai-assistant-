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
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun InfinityVoiceCommandCard(
    viewModel: CommandCenterViewModel,
    onNavigate: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onCloseApp: () -> Unit,
    isAssistantSpeaking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isScreenResumed by remember { mutableStateOf(true) }
    var commandText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var isDirectManualMode by remember { mutableStateOf(false) }
    var isThinking by remember { mutableStateOf(false) }
    var awakeUntilMillis by remember { mutableLongStateOf(0L) }
    var restartTick by remember { mutableIntStateOf(0) }
    var restartDelayMs by remember { mutableLongStateOf(650L) }
    var restartJob by remember { mutableStateOf<Job?>(null) }

    var statusLabel by remember { mutableStateOf("SAY \"HEY INFINITY\"") }
    var lastHeard by remember { mutableStateOf<String?>(null) }
    var lastReply by remember { mutableStateOf<String?>(null) }

    val speechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    val speechRecognizer = remember(context) {
        if (speechAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    fun cancelListening() {
        restartJob?.cancel()
        restartJob = null
        isListening = false
        runCatching { speechRecognizer?.cancel() }
    }

    fun scheduleHandsFreeRestart(delayMs: Long = 650L) {
        restartJob?.cancel()
        restartDelayMs = delayMs
        restartJob = scope.launch {
            delay(delayMs)
            restartTick += 1
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    isScreenResumed = true
                    restartTick += 1
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isScreenResumed = false
                    isDirectManualMode = false
                    cancelListening()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cancelListening()
            runCatching { speechRecognizer?.destroy() }
        }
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
            onNavigate = onNavigate,
            onSaveUserName = { viewModel.updateUserName(it) }
        )

        when (result) {
            is InfinityCommandResult.Handled -> {
                lastReply = result.displayReply
                statusLabel = result.actionLabel
                if (result.actionLabel == "AWAKE") {
                    awakeUntilMillis = System.currentTimeMillis() + 14_000L
                } else {
                    awakeUntilMillis = 0L
                }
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
                awakeUntilMillis = 0L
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
                    statusLabel = "SPEAKING"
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

    fun startRecognizerPass(directMode: Boolean) {
        val sr = speechRecognizer ?: run {
            statusLabel = "MIC SERVICE UNAVAILABLE"
            return
        }
        if (!hasMicPermission || !isScreenResumed || isThinking) return
        if (!directMode && isAssistantSpeaking) return

        restartJob?.cancel()
        isDirectManualMode = directMode
        if (directMode) {
            onStopSpeaking()
        }

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                val isAwakeNow = System.currentTimeMillis() < awakeUntilMillis
                statusLabel = when {
                    directMode -> "LISTENING..."
                    isAwakeNow -> "AWAKE — SPEAK COMMAND"
                    else -> "HEY INFINITY ACTIVE"
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
                isDirectManualMode = false
                if (!directMode && prefs.heyInfinityHandsFreeEnabled && isScreenResumed && hasMicPermission) {
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            statusLabel = if (System.currentTimeMillis() < awakeUntilMillis) {
                                "AWAKE — SPEAK COMMAND"
                            } else {
                                "HEY INFINITY ACTIVE"
                            }
                            scheduleHandsFreeRestart(550L)
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            hasMicPermission = false
                            statusLabel = "ALLOW MIC PERMISSION"
                        }
                        else -> {
                            statusLabel = "HEY INFINITY STANDBY"
                            scheduleHandsFreeRestart(1500L)
                        }
                    }
                } else {
                    statusLabel = "TAP MIC OR SAY HEY INFINITY"
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val wasDirect = isDirectManualMode
                isDirectManualMode = false
                val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val primary = candidates.firstOrNull()?.trim().orEmpty()

                if (primary.isBlank()) {
                    if (!wasDirect && prefs.heyInfinityHandsFreeEnabled) {
                        scheduleHandsFreeRestart(550L)
                    }
                    return
                }

                // Prefer any recognition hypothesis that contains "Hey/Hai Infinity"
                val wakeMatch = candidates.firstOrNull { InfinityCommandEngine.containsWakeWord(it) }
                val isAwakeNow = System.currentTimeMillis() < awakeUntilMillis

                when {
                    wasDirect -> {
                        runCommand(wakeMatch ?: primary)
                    }
                    wakeMatch != null -> {
                        val afterWake = InfinityCommandEngine.stripWakeWord(wakeMatch)
                        if (afterWake.isBlank()) {
                            // User said just "Hey Infinity" -> wake up & listen for next command!
                            awakeUntilMillis = System.currentTimeMillis() + 14_000L
                            lastHeard = wakeMatch
                            val userName = prefs.userName.trim()
                            val greet = if (userName.isNotBlank()) {
                                "Yes $userName, I am listening!"
                            } else {
                                "Yes, I am listening!"
                            }
                            lastReply = greet
                            statusLabel = "AWAKE — SPEAK COMMAND"
                            onSpeakText(greet)
                        } else {
                            // User said "Hey Infinity call karo" in one phrase!
                            runCommand(wakeMatch)
                        }
                    }
                    isAwakeNow -> {
                        // Already woken by "Hey Infinity" -> execute follow-up command immediately!
                        runCommand(primary)
                    }
                    else -> {
                        // Ignore unrelated ambient speech and keep listening hands-free
                        if (prefs.heyInfinityHandsFreeEnabled) {
                            statusLabel = "HEY INFINITY ACTIVE"
                            scheduleHandsFreeRestart(550L)
                        }
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    if (directMode || InfinityCommandEngine.containsWakeWord(partial) || System.currentTimeMillis() < awakeUntilMillis) {
                        statusLabel = "HEARING: ${partial.take(24)}"
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
        }
        runCatching { sr.startListening(intent) }.onFailure {
            isListening = false
            isDirectManualMode = false
            if (!directMode && prefs.heyInfinityHandsFreeEnabled) {
                scheduleHandsFreeRestart(1500L)
            }
        }
    }

    // Hands-Free "Hey Infinity" Auto-Listening Loop (foreground only, pauses during TTS)
    LaunchedEffect(
        prefs.heyInfinityHandsFreeEnabled,
        hasMicPermission,
        isScreenResumed,
        isAssistantSpeaking,
        isThinking,
        restartTick
    ) {
        if (!speechAvailable) return@LaunchedEffect

        if (isAssistantSpeaking) {
            if (!isDirectManualMode) {
                cancelListening()
                statusLabel = "INFINITY SPEAKING..."
            }
            return@LaunchedEffect
        }

        if (!prefs.heyInfinityHandsFreeEnabled || !hasMicPermission || !isScreenResumed || isThinking) {
            if (!isDirectManualMode) {
                cancelListening()
                statusLabel = if (!hasMicPermission) "ALLOW MIC FOR HEY INFINITY" else "TAP MIC TO SPEAK"
            }
            return@LaunchedEffect
        }

        if (!isListening && !isDirectManualMode) {
            // Wait a brief moment after TTS ends so speaker tail doesn't echo into the mic
            delay(450L)
            if (prefs.heyInfinityHandsFreeEnabled && hasMicPermission && isScreenResumed && !isAssistantSpeaking && !isThinking && !isListening) {
                startRecognizerPass(directMode = false)
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPermission) {
            if (prefs.heyInfinityHandsFreeEnabled) {
                restartTick += 1
            } else {
                startRecognizerPass(directMode = true)
            }
        } else {
            statusLabel = "ALLOW MIC IN SETTINGS"
            lastReply = "Microphone permission is needed for 'Hey Infinity' voice commands. You can allow it here or in Settings."
        }
    }

    val quickCommands = listOf(
        "Hey Infinity Call" to "Hey Infinity call karo",
        "Paryavaran" to "Hey Infinity paryavaran kya hai",
        "Science" to "Hey Infinity photosynthesis kya hai",
        "English" to "Hey Infinity english tenses batao",
        "Maths" to "Hey Infinity 25 * 14 kitna hota hai",
        "My Name" to "Hey Infinity mera naam kya hai",
        "Time" to "Hey Infinity time kya hua hai",
        "Date" to "Hey Infinity date kya hai",
        "Talk to Me" to "Hey Infinity mere se baat karo",
        "Open Camera" to "Hey Infinity camera open karo",
        "Open YouTube" to "Hey Infinity YouTube open karo",
        "Close App" to "Hey Infinity app close karo"
    )

    val isAwakeHighlight = isListening && (isDirectManualMode || System.currentTimeMillis() < awakeUntilMillis)

    HolographicPanel(
        accentColor = when {
            isAwakeHighlight -> colors.goldenCircuit
            isListening -> colors.success
            else -> colors.cyberCyan
        },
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
                    text = "Hey Infinity Voice Assistant",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.softWhite
                )
                Text(
                    text = "Say \"Hey Infinity call karo\", \"Open YouTube\", \"Time\", or talk",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = statusLabel,
                color = when {
                    isAwakeHighlight -> colors.goldenCircuit
                    isListening -> colors.success
                    isAssistantSpeaking -> colors.electricViolet
                    else -> colors.cyberCyan
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Hands-Free "Hey Infinity" Switch Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.GraphicEq,
                contentDescription = null,
                tint = if (prefs.heyInfinityHandsFreeEnabled && hasMicPermission) colors.success else colors.mutedText
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hands-Free \"Hey Infinity\" on Home",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.softWhite
                )
                Text(
                    text = if (hasMicPermission) {
                        if (prefs.heyInfinityHandsFreeEnabled) "Listening automatically while Home is open"
                        else "Paused — turn on to wake by saying Hey Infinity"
                    } else {
                        "Tap below to allow Microphone for Hey Infinity"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
            Switch(
                checked = prefs.heyInfinityHandsFreeEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setHeyInfinityHandsFreeEnabled(enabled)
                    if (enabled && !hasMicPermission) {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else if (!enabled) {
                        cancelListening()
                    } else {
                        restartTick += 1
                    }
                },
                modifier = Modifier.testTag("hey_infinity_hands_free_switch")
            )
        }

        if (!hasMicPermission) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("enable_hey_infinity_mic_button")
            ) {
                Icon(Icons.Outlined.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Allow Microphone for \"Hey Infinity\"")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (isListening && isDirectManualMode) {
                        cancelListening()
                        isDirectManualMode = false
                        statusLabel = "STOPPED"
                        if (prefs.heyInfinityHandsFreeEnabled) scheduleHandsFreeRestart(800L)
                    } else if (hasMicPermission) {
                        cancelListening()
                        startRecognizerPass(directMode = true)
                    } else {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDirectManualMode && isListening) colors.error else colors.electricViolet,
                    contentColor = colors.primaryBg
                ),
                modifier = Modifier
                    .size(50.dp)
                    .testTag("infinity_voice_mic_button")
            ) {
                Icon(
                    imageVector = if (isDirectManualMode && isListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                    contentDescription = if (isDirectManualMode && isListening) "Stop Listening" else "Speak to Infinity"
                )
            }

            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                placeholder = { Text("Hey Infinity call karo, time, date...") },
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
