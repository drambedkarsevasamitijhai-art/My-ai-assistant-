package com.example.features.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.database.ChatMessageEntity
import com.example.core.database.VaultItemEntity
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import com.example.core.voice.InfinityCommandEngine
import com.example.core.voice.InfinityCommandResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AssistantScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {},
    onSpeakText: (String) -> Unit = {},
    onStopSpeaking: () -> Unit = {},
    onCloseApp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val messages by remember { viewModel.repository.observeChat("default") }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var promptText by remember { mutableStateOf("") }
    var attachedName by remember { mutableStateOf<String?>(null) }
    var attachedType by remember { mutableStateOf<String?>(null) }
    var attachedContextSnippet by remember { mutableStateOf<String?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var generationJob by remember { mutableStateOf<Job?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }
    var isListeningVoice by remember { mutableStateOf(false) }
    var autoSpeakReplies by remember { mutableStateOf(true) }

    var pendingVoiceCommand by remember { mutableStateOf<String?>(null) }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun startVoiceInput() {
        val sr = speechRecognizer ?: run {
            feedbackBanner = "On-device speech recognition service is unavailable on this device."
            return
        }
        onStopSpeaking()
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListeningVoice = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListeningVoice = false }
            override fun onError(error: Int) {
                isListeningVoice = false
                feedbackBanner = "Voice input ended (code $error)."
            }
            override fun onResults(results: Bundle?) {
                isListeningVoice = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    pendingVoiceCommand = spoken
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        }
        sr.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceInput()
        else feedbackBanner = "Microphone permission is required for voice input."
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryFileName(context, uri) ?: "selected_image.jpg"
            attachedName = name
            attachedType = "image"
            attachedContextSnippet = "[Attached Image: $name (URI: $uri)]"
            feedbackBanner = "Image attached: $name"
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryFileName(context, uri) ?: "document.txt"
            val preview = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    reader.readText().take(2500)
                }
            }.getOrNull().orEmpty()
            attachedName = name
            attachedType = "document"
            attachedContextSnippet = "[Attached Document: $name]\n${preview.ifBlank { "(Binary/non-plain-text file attached)" }}"
            feedbackBanner = "Document attached: $name"
        }
    }

    val exportDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val textToWrite = pendingExportText
        if (uri != null && !textToWrite.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(textToWrite.toByteArray(Charsets.UTF_8))
                }
                feedbackBanner = "Response exported successfully."
            }.onFailure {
                feedbackBanner = "Export failed: ${it.message}"
            }
        }
        pendingExportText = null
    }

    fun sendPrompt(overridePrompt: String? = null) {
        val rawText = (overridePrompt ?: promptText).trim()
        if (rawText.isBlank() || isGenerating) return

        val combinedContext = buildString {
            if (!attachedContextSnippet.isNullOrBlank()) {
                append(attachedContextSnippet).append("\n\n")
            }
            append(rawText)
        }
        val currentAttachName = attachedName
        val currentAttachType = attachedType

        if (overridePrompt == null) {
            promptText = ""
            attachedName = null
            attachedType = null
            attachedContextSnippet = null
        }

        generationJob = scope.launch {
            isGenerating = true
            feedbackBanner = null
            viewModel.setTaskStatus("Assistant Processing", incrementQueue = 1, incrementTotal = true)

            if (overridePrompt == null) {
                viewModel.repository.addChatMessage(
                    ChatMessageEntity(
                        sessionId = "default",
                        role = "user",
                        content = rawText,
                        attachmentName = currentAttachName,
                        attachmentType = currentAttachType
                    )
                )
            }

            // First check Infinity local voice/action commands (Call, Open App, Close App, Time, Date, Name, Talk)
            viewModel.refreshTelemetry()
            val commandResult = if (currentAttachName == null) {
                InfinityCommandEngine.execute(
                    rawInput = rawText,
                    context = context,
                    prefs = prefs,
                    telemetry = viewModel.telemetry.value,
                    onNavigate = onNavigate,
                    onSaveUserName = { viewModel.updateUserName(it) }
                )
            } else {
                InfinityCommandResult.ForwardToAiChat
            }

            if (commandResult is InfinityCommandResult.Handled) {
                viewModel.repository.addChatMessage(
                    ChatMessageEntity(
                        sessionId = "default",
                        role = "assistant",
                        content = commandResult.displayReply,
                        providerLabel = "Infinity • ${commandResult.actionLabel}"
                    )
                )
                viewModel.repository.logActivity(
                    studio = "AI Assistant",
                    title = rawText.take(36),
                    detail = commandResult.displayReply.take(80),
                    status = "Success"
                )
                if (autoSpeakReplies) {
                    onSpeakText(commandResult.spokenReply)
                }
                viewModel.setTaskStatus("Idle — Standby", incrementQueue = -1)
                isGenerating = false
                if (commandResult.shouldCloseAfterSpeak) {
                    delay(1500)
                    onCloseApp()
                }
                return@launch
            }

            val userNameHint = if (prefs.userName.isNotBlank()) " The user's name is ${prefs.userName}." else ""
            val result = viewModel.aiEngine.generateText(
                prompt = combinedContext,
                systemInstruction = "You are Infinity, a helpful, natural-speaking personal AI assistant.$userNameHint",
                prefs = prefs,
                allowLocalFallback = true
            )

            when (result) {
                is AiExecutionResult.Success -> {
                    viewModel.repository.addChatMessage(
                        ChatMessageEntity(
                            sessionId = "default",
                            role = "assistant",
                            content = result.text,
                            providerLabel = result.providerLabel
                        )
                    )
                    if (autoSpeakReplies) {
                        onSpeakText(result.text.take(320))
                    }
                    viewModel.repository.logActivity(
                        studio = "AI Assistant",
                        title = rawText.take(36),
                        detail = "Answered via ${result.providerLabel}",
                        status = if (result.isCloud) "Success" else "Offline"
                    )
                }
                is AiExecutionResult.ConsentRequired -> {
                    feedbackBanner = result.reason
                }
                is AiExecutionResult.OfflineOrUnavailable -> {
                    feedbackBanner = result.reason
                }
                is AiExecutionResult.Error -> {
                    feedbackBanner = result.message
                }
            }

            viewModel.setTaskStatus("Idle — Standby", incrementQueue = -1)
            isGenerating = false
        }
    }

    LaunchedEffect(pendingVoiceCommand) {
        val cmd = pendingVoiceCommand
        if (!cmd.isNullOrBlank()) {
            pendingVoiceCommand = null
            promptText = cmd
            sendPrompt()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        StudioTopBar(
            title = "INFINITY ASSISTANT",
            subtitle = "Voice Commands & Conversational AI",
            onBack = onBack,
            statusLabel = if (autoSpeakReplies) "VOICE ON" else "MUTED",
            trailingAction = {
                Row {
                    IconButton(onClick = {
                        autoSpeakReplies = !autoSpeakReplies
                        if (!autoSpeakReplies) onStopSpeaking()
                    }) {
                        Icon(
                            imageVector = if (autoSpeakReplies) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                            contentDescription = if (autoSpeakReplies) "Mute auto-speak" else "Enable auto-speak",
                            tint = if (autoSpeakReplies) colors.cyberCyan else colors.mutedText
                        )
                    }
                    IconButton(onClick = {
                        onStopSpeaking()
                        scope.launch { viewModel.repository.clearChat("default") }
                    }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear conversation", tint = colors.mutedText)
                    }
                }
            }
        )

        if (!prefs.hasExternalAiConsent && prefs.isOnlineModeEnabled && prefs.providerType.isCloud) {
            HolographicPanel(
                accentColor = colors.warning,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    "External AI Consent Required: Grant permission before sending prompts to ${prefs.providerType.displayName}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.softWhite
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.grantExternalAiConsent(true) }) {
                        Text("Grant Consent")
                    }
                    OutlinedButton(onClick = { viewModel.setOnlineMode(false) }) {
                        Text("Stay Offline")
                    }
                }
            }
        }

        if (feedbackBanner != null) {
            Surface(
                color = colors.cardBgElevated,
                border = BorderStroke(1.dp, colors.cyberCyan.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedbackBanner!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.softWhite,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { feedbackBanner = null }) { Text("Dismiss") }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    HolographicPanel(accentColor = colors.electricViolet) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.img_ai_brain_1797087718512),
                                contentDescription = "AI Brain Assistant",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("AI Infinity Neural Assistant", style = MaterialTheme.typography.titleMedium, color = colors.softWhite)
                                Text(
                                    "Ask technical questions, attach a document or image, or dictate via voice.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                val accent = if (isUser) colors.electricViolet else colors.cyberCyan
                HolographicPanel(
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = if (isUser) "COMMANDER" else msg.providerLabel,
                            color = accent
                        )
                        if (msg.attachmentName != null) {
                            StatusPill(label = "${msg.attachmentType}: ${msg.attachmentName}", color = colors.goldenCircuit)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.softWhite
                    )
                    if (!isUser) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = {
                                onSpeakText(msg.content.take(320))
                            }) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Speak response", tint = colors.goldenCircuit)
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(msg.content))
                                feedbackBanner = "Copied response to clipboard."
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy response", tint = colors.cyberCyan)
                            }
                            IconButton(onClick = {
                                pendingExportText = msg.content
                                exportDocLauncher.launch("ai_infinity_response.txt")
                            }) {
                                Icon(Icons.Outlined.Download, contentDescription = "Export response", tint = colors.electricViolet)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    viewModel.repository.upsertVaultItem(
                                        VaultItemEntity(
                                            kind = "SAVED_AI",
                                            title = msg.content.lineSequence().firstOrNull()?.take(48) ?: "AI Response",
                                            content = msg.content,
                                            category = "AI Assistant",
                                            tagsCsv = "assistant,saved"
                                        )
                                    )
                                    feedbackBanner = "Saved to Knowledge Vault."
                                }
                            }) {
                                Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save as note", tint = colors.goldenCircuit)
                            }
                            IconButton(onClick = {
                                val lastUser = messages.lastOrNull { it.role == "user" }?.content
                                if (!lastUser.isNullOrBlank()) sendPrompt(lastUser)
                            }) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate response", tint = colors.success)
                            }
                        }
                    }
                }
            }
        }

        if (isGenerating) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.cyberCyan)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Processing neural response...", style = MaterialTheme.typography.labelSmall, color = colors.cyberCyan)
                    TextButton(
                        onClick = {
                            viewModel.aiEngine.cancelActiveRequest()
                            generationJob?.cancel()
                            isGenerating = false
                            viewModel.setTaskStatus("Idle — Standby", incrementQueue = -1)
                        },
                        modifier = Modifier.testTag("stop_generation_button")
                    ) {
                        Icon(Icons.Outlined.StopCircle, contentDescription = null, tint = colors.error)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop Generation", color = colors.error)
                    }
                }
            }
        }

        if (attachedName != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = "Attached: $attachedName", color = colors.goldenCircuit)
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = {
                    attachedName = null
                    attachedType = null
                    attachedContextSnippet = null
                }) { Text("Remove") }
            }
        }

        Surface(
            color = colors.secondaryBg,
            border = BorderStroke(1.dp, colors.borderGlow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Outlined.Image, contentDescription = "Attach image", tint = colors.electricViolet)
                    }
                    IconButton(onClick = { docPicker.launch(arrayOf("text/*", "application/json", "application/pdf")) }) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = "Attach document", tint = colors.goldenCircuit)
                    }
                    IconButton(onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        if (granted) startVoiceInput()
                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }) {
                        Icon(
                            Icons.Outlined.Mic,
                            contentDescription = "Voice input",
                            tint = if (isListeningVoice) colors.error else colors.cyberCyan
                        )
                    }
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = { Text(if (isListeningVoice) "Listening..." else "Enter command or question...") },
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assistant_prompt_input")
                    )
                    Button(
                        onClick = { sendPrompt() },
                        enabled = promptText.isNotBlank() && !isGenerating,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
                    }
                }
            }
        }
    }
}

private fun queryFileName(context: android.content.Context, uri: Uri): String? {
    return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}
