package com.example.features.code

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.JetBrainsMonoFontFamily
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CodeStudioScreen(
    viewModel: CommandCenterViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val fm = viewModel.workspaceFileManager

    val studioTabs = listOf("Editor", "Explorer", "AI Code", "Terminal", "Preview", "Git", "Build")
    var selectedTab by remember { mutableStateOf("Editor") }

    var currentDir by remember { mutableStateOf(fm.workspaceRoot) }
    var dirFiles by remember { mutableStateOf(fm.listFiles(currentDir)) }
    val openTabs = remember { mutableStateListOf<File>() }
    var activeFile by remember { mutableStateOf<File?>(null) }
    var editorContent by remember { mutableStateOf("") }

    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }

    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }
    var isCreatingFolder by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameValue by remember { mutableStateOf("") }

    var aiTaskMode by remember { mutableStateOf("Code Generator") }
    var aiCodePrompt by remember { mutableStateOf("") }
    var aiProposedCode by remember { mutableStateOf("") }
    var isAiBusy by remember { mutableStateOf(false) }

    var terminalInput by remember { mutableStateOf("") }
    val terminalLog = remember {
        mutableStateListOf(
            "AI Infinity Controlled Terminal v1.0",
            "Working Dir: /workspaces/default_project (sandboxed)",
            "Type 'help' for permitted diagnostic commands."
        )
    }
    var terminalJob by remember { mutableStateOf<Job?>(null) }

    var currentBranch by remember { mutableStateOf("main") }
    var commitMessage by remember { mutableStateOf("") }
    var snapshots by remember { mutableStateOf(fm.listSnapshots()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun refreshFiles() {
        dirFiles = fm.listFiles(currentDir)
        snapshots = fm.listSnapshots()
    }

    fun openFileInEditor(file: File) {
        if (file.isDirectory) {
            currentDir = file
            refreshFiles()
            return
        }
        if (openTabs.none { it.absolutePath == file.absolutePath }) {
            openTabs.add(file)
        }
        activeFile = file
        editorContent = fm.readFile(file)
        undoStack.clear()
        redoStack.clear()
        selectedTab = "Editor"
    }

    LaunchedEffect(Unit) {
        fm.ensureStarterProjectIfEmpty()
        refreshFiles()
        val starter = fm.listFiles(fm.workspaceRoot).firstOrNull { it.name == "index.html" }
            ?: fm.listFiles(fm.workspaceRoot).firstOrNull { it.isFile }
        if (starter != null && activeFile == null) {
            openFileInEditor(starter)
        }
    }

    // Auto-save debounce
    LaunchedEffect(editorContent, activeFile, prefs.editorAutoSave) {
        val target = activeFile ?: return@LaunchedEffect
        if (prefs.editorAutoSave) {
            delay(900)
            target.writeText(editorContent)
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (content != null) {
                    val fileName = "imported_${System.currentTimeMillis() % 10000}.txt"
                    val created = File(currentDir, fileName).apply { writeText(content) }
                    refreshFiles()
                    openFileInEditor(created)
                    statusMessage = "Imported into workspace as $fileName"
                }
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(editorContent.toByteArray(Charsets.UTF_8))
                }
                statusMessage = "Exported ${activeFile?.name ?: "file"}"
            }.onFailure { statusMessage = "Export failed: ${it.message}" }
        }
    }

    val bracketErrors = remember(editorContent, activeFile) {
        val issues = mutableListOf<String>()
        var round = 0
        var curly = 0
        var square = 0
        editorContent.forEach { ch ->
            when (ch) {
                '(' -> round++
                ')' -> round--
                '{' -> curly++
                '}' -> curly--
                '[' -> square++
                ']' -> square--
            }
        }
        if (round != 0) issues.add("Unbalanced parentheses '()' (delta $round)")
        if (curly != 0) issues.add("Unbalanced braces '{}' (delta $curly)")
        if (square != 0) issues.add("Unbalanced brackets '[]' (delta $square)")
        issues
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "CODE STUDIO IDE",
            subtitle = activeFile?.name ?: "Workspace Ready",
            onBack = onBack,
            statusLabel = if (bracketErrors.isEmpty()) "SYNTAX OK" else "${bracketErrors.size} WARN",
            statusColor = if (bracketErrors.isEmpty()) colors.success else colors.warning
        )

        // Studio Sub-navigation Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            studioTabs.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab) },
                    modifier = Modifier.testTag("code_tab_${tab.lowercase()}")
                )
            }
        }

        if (statusMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = statusMessage!!, color = colors.cyberCyan)
                TextButton(onClick = { statusMessage = null }) { Text("OK") }
            }
        }

        when (selectedTab) {
            "Editor" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    // Open File Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        openTabs.forEach { file ->
                            val isSelected = activeFile?.absolutePath == file.absolutePath
                            Surface(
                                color = if (isSelected) colors.cyberCyan.copy(alpha = 0.2f) else colors.cardBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (isSelected) colors.cyberCyan else colors.borderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { openFileInEditor(file) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        file.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) colors.cyberCyan else colors.softWhite
                                    )
                                    if (openTabs.size > 1) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Close tab",
                                            tint = colors.mutedText,
                                            modifier = Modifier
                                                .height(14.dp)
                                                .clickable {
                                                    openTabs.remove(file)
                                                    if (isSelected) {
                                                        openTabs.firstOrNull()?.let { openFileInEditor(it) }
                                                    }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Editor Toolbar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (undoStack.isNotEmpty()) {
                                redoStack.add(editorContent)
                                editorContent = undoStack.removeAt(undoStack.lastIndex)
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", tint = colors.softWhite)
                        }
                        IconButton(onClick = {
                            if (redoStack.isNotEmpty()) {
                                undoStack.add(editorContent)
                                editorContent = redoStack.removeAt(redoStack.lastIndex)
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", tint = colors.softWhite)
                        }
                        IconButton(onClick = { showFindReplace = !showFindReplace }) {
                            Icon(Icons.Outlined.Search, contentDescription = "Find & Replace", tint = colors.cyberCyan)
                        }
                        IconButton(onClick = {
                            activeFile?.writeText(editorContent)
                            statusMessage = "Saved ${activeFile?.name}"
                        }) {
                            Icon(Icons.Outlined.Save, contentDescription = "Manual Save", tint = colors.success)
                        }
                        IconButton(onClick = { exportFileLauncher.launch(activeFile?.name ?: "code.txt") }) {
                            Icon(Icons.Outlined.Download, contentDescription = "Export file", tint = colors.goldenCircuit)
                        }
                        TextButton(onClick = {
                            val nextSize = if (prefs.editorFontSizeSp >= 17) 11 else prefs.editorFontSizeSp + 2
                            scope.launch {
                                viewModel.preferencesManager.updateEditorPrefs(
                                    nextSize, prefs.editorWordWrap, prefs.editorAutoSave, prefs.editorDarkTheme
                                )
                            }
                        }) {
                            Text("${prefs.editorFontSizeSp}sp")
                        }
                        TextButton(onClick = {
                            scope.launch {
                                viewModel.preferencesManager.updateEditorPrefs(
                                    prefs.editorFontSizeSp, !prefs.editorWordWrap, prefs.editorAutoSave, prefs.editorDarkTheme
                                )
                            }
                        }) {
                            Text(if (prefs.editorWordWrap) "Wrap:ON" else "Wrap:OFF")
                        }
                    }

                    if (showFindReplace) {
                        HolographicPanel(accentColor = colors.cyberCyan, modifier = Modifier.padding(bottom = 6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = findQuery,
                                    onValueChange = { findQuery = it },
                                    label = { Text("Find") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = replaceQuery,
                                    onValueChange = { replaceQuery = it },
                                    label = { Text("Replace") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val matches = if (findQuery.isNotBlank()) {
                                    Regex(Regex.escape(findQuery)).findAll(editorContent).count()
                                } else 0
                                Text("$matches match(es)", style = MaterialTheme.typography.labelSmall, color = colors.cyberCyan, modifier = Modifier.align(Alignment.CenterVertically))
                                Spacer(modifier = Modifier.weight(1f))
                                Button(
                                    onClick = {
                                        if (findQuery.isNotBlank()) {
                                            undoStack.add(editorContent)
                                            editorContent = editorContent.replace(findQuery, replaceQuery)
                                            statusMessage = "Replaced $matches occurrence(s)."
                                        }
                                    },
                                    enabled = findQuery.isNotBlank()
                                ) { Text("Replace All") }
                            }
                        }
                    }

                    // Code Editor with Line Numbers & Syntax Highlighting
                    val editorBg = if (prefs.editorDarkTheme) Color(0xFF060A12) else Color(0xFFF8FAFC)
                    val editorTextColor = if (prefs.editorDarkTheme) Color(0xFFEAF4FF) else Color(0xFF0F172A)
                    val linesCount = editorContent.lines().size.coerceAtLeast(1)
                    val lineNumbersText = (1..linesCount).joinToString("\n")
                    val syntaxTransformer = remember(prefs.editorDarkTheme) {
                        SyntaxHighlightVisualTransformation(
                            keywordColor = Color(0xFFB66CFF),
                            stringColor = Color(0xFF00E5A8),
                            commentColor = Color(0xFF64748B),
                            numberColor = Color(0xFFFFB84D),
                            tagColor = Color(0xFF00D9FF)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(editorBg)
                            .border(1.dp, colors.borderGlow, RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = lineNumbersText,
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = prefs.editorFontSizeSp.sp,
                                    lineHeight = (prefs.editorFontSizeSp + 6).sp,
                                    color = colors.mutedText.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier.padding(end = 10.dp)
                            )
                            val fieldModifier = if (prefs.editorWordWrap) {
                                Modifier.weight(1f)
                            } else {
                                Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                            }
                            BasicTextField(
                                value = editorContent,
                                onValueChange = { next ->
                                    if (next != editorContent) {
                                        if (undoStack.size > 40) undoStack.removeAt(0)
                                        undoStack.add(editorContent)
                                        redoStack.clear()
                                        editorContent = next
                                    }
                                },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = prefs.editorFontSizeSp.sp,
                                    lineHeight = (prefs.editorFontSizeSp + 6).sp,
                                    color = editorTextColor
                                ),
                                cursorBrush = SolidColor(colors.cyberCyan),
                                visualTransformation = syntaxTransformer,
                                modifier = fieldModifier.testTag("code_editor_textfield")
                            )
                        }
                    }

                    if (bracketErrors.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill(label = bracketErrors.first(), color = colors.warning)
                    }
                }
            }

            "Explorer" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        HolographicPanel(accentColor = colors.cyberCyan) {
                            Text(
                                "Path: /${currentDir.relativeTo(fm.workspaceRoot.parentFile ?: currentDir).path}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.cyberCyan
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        isCreatingFolder = false
                                        newFileName = ""
                                        showNewFileDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("File")
                                }
                                OutlinedButton(
                                    onClick = {
                                        isCreatingFolder = true
                                        newFileName = ""
                                        showNewFileDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Folder")
                                }
                                OutlinedButton(
                                    onClick = { importFileLauncher.launch(arrayOf("text/*", "application/json")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.FileOpen, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Import")
                                }
                            }
                            if (currentDir != fm.workspaceRoot) {
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(onClick = {
                                    currentDir = currentDir.parentFile ?: fm.workspaceRoot
                                    refreshFiles()
                                }) { Text("<- Up to parent folder") }
                            }
                        }
                    }

                    items(dirFiles, key = { it.absolutePath }) { file ->
                        HolographicPanel(
                            accentColor = if (file.isDirectory) colors.goldenCircuit else colors.electricViolet,
                            onClick = { openFileInEditor(file) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (file.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Code,
                                    contentDescription = null,
                                    tint = if (file.isDirectory) colors.goldenCircuit else colors.cyberCyan
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                                    Text(
                                        if (file.isDirectory) "Directory" else "${file.length()} bytes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText
                                    )
                                }
                                IconButton(onClick = {
                                    renameTarget = file
                                    renameValue = file.name
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Rename", tint = colors.cyberCyan)
                                }
                                if (!file.isDirectory) {
                                    IconButton(onClick = {
                                        fm.copyFile(file, "copy_${file.name}")
                                        refreshFiles()
                                        statusMessage = "Copied ${file.name}"
                                    }) {
                                        Icon(Icons.Outlined.FileCopy, contentDescription = "Copy", tint = colors.electricViolet)
                                    }
                                }
                                IconButton(onClick = {
                                    fm.deleteFile(file)
                                    openTabs.removeAll { it.absolutePath == file.absolutePath }
                                    refreshFiles()
                                    statusMessage = "Deleted ${file.name}"
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = colors.error)
                                }
                            }
                        }
                    }
                }
            }

            "AI Code" -> {
                val aiModes = listOf(
                    "Code Generator", "Code Explainer", "Code Debugger",
                    "Code Optimizer", "Code Reviewer", "Code Translator",
                    "Test Generator", "Doc Generator", "Security Analyzer"
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        HolographicPanel(accentColor = colors.electricViolet) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                aiModes.forEach { m ->
                                    FilterChip(selected = aiTaskMode == m, onClick = { aiTaskMode = m }, label = { Text(m) })
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = aiCodePrompt,
                                onValueChange = { aiCodePrompt = it },
                                label = { Text("Task / Instructions (Active File: ${activeFile?.name ?: "None"})") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        isAiBusy = true
                                        viewModel.setTaskStatus("Code Assistant: $aiTaskMode", 1, true)
                                        val res = viewModel.aiEngine.generateText(
                                            prompt = "Task: $aiTaskMode\nFile: ${activeFile?.name}\nInstructions: $aiCodePrompt\n\nCurrent Code:\n${editorContent.take(3000)}",
                                            systemInstruction = "Act as a senior Kotlin/Web software engineer executing $aiTaskMode.",
                                            prefs = prefs
                                        )
                                        when (res) {
                                            is AiExecutionResult.Success -> aiProposedCode = res.text
                                            is AiExecutionResult.ConsentRequired -> statusMessage = res.reason
                                            is AiExecutionResult.OfflineOrUnavailable -> statusMessage = res.reason
                                            is AiExecutionResult.Error -> statusMessage = res.message
                                        }
                                        viewModel.setTaskStatus("Idle — Standby", -1)
                                        isAiBusy = false
                                    }
                                },
                                enabled = !isAiBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Run $aiTaskMode")
                            }
                            if (isAiBusy) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    if (aiProposedCode.isNotBlank()) {
                        item {
                            HolographicPanel(accentColor = colors.goldenCircuit) {
                                StatusPill(label = "AI CHANGE PREVIEW (APPROVAL REQUIRED)", color = colors.goldenCircuit)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    aiProposedCode,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = colors.softWhite
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            undoStack.add(editorContent)
                                            editorContent = aiProposedCode
                                            activeFile?.writeText(aiProposedCode)
                                            aiProposedCode = ""
                                            selectedTab = "Editor"
                                            statusMessage = "AI changes accepted and applied."
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.success, contentColor = colors.primaryBg),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Accept Changes") }
                                    OutlinedButton(
                                        onClick = {
                                            aiProposedCode = ""
                                            statusMessage = "AI changes rejected."
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Reject") }
                                }
                            }
                        }
                    }
                }
            }

            "Terminal" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HolographicPanel(
                        accentColor = colors.success,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(label = "SANDBOXED TERMINAL", color = colors.success)
                            if (terminalJob?.isActive == true) {
                                TextButton(onClick = {
                                    terminalJob?.cancel()
                                    terminalLog.add("^C Cancelled by user")
                                }) { Text("Cancel", color = colors.error) }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(terminalLog) { line ->
                                Text(
                                    line,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        color = if (line.startsWith("$")) colors.cyberCyan else colors.softWhite
                                    )
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = terminalInput,
                            onValueChange = { terminalInput = it },
                            placeholder = { Text("ls, cat index.html, wc app.js, grep HUD, help") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("terminal_command_input")
                        )
                        Button(onClick = {
                            val cmd = terminalInput.trim()
                            if (cmd.isBlank()) return@Button
                            terminalInput = ""
                            terminalLog.add("$ $cmd")
                            terminalJob = scope.launch {
                                val output = withTimeoutOrNull(4000L) {
                                    executeSandboxedCommand(cmd, currentDir, fm.workspaceRoot) {
                                        terminalLog.clear()
                                    }
                                } ?: "Error: Command timed out after 4000ms"
                                if (output.isNotBlank()) terminalLog.addAll(output.lines())
                                refreshFiles()
                            }
                        }) {
                            Icon(Icons.Outlined.Terminal, contentDescription = "Run command")
                        }
                    }
                }
            }

            "Preview" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val htmlFile = File(fm.workspaceRoot, "index.html")
                    val cssFile = File(fm.workspaceRoot, "styles.css")
                    val jsFile = File(fm.workspaceRoot, "app.js")
                    val composedHtml = remember(editorContent, activeFile, selectedTab) {
                        val rawHtml = if (htmlFile.exists()) htmlFile.readText() else "<h2>No index.html in workspace</h2>"
                        val css = if (cssFile.exists()) "<style>${cssFile.readText()}</style>" else ""
                        val js = if (jsFile.exists()) "<script>${jsFile.readText()}</script>" else ""
                        rawHtml
                            .replace("<link rel=\"stylesheet\" href=\"styles.css\" />", css)
                            .replace("<script src=\"app.js\"></script>", js)
                    }
                    StatusPill(label = "LIVE HTML / CSS / JS SANDBOX PREVIEW", color = colors.cyberCyan)
                    @SuppressLint("SetJavaScriptEnabled")
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.allowFileAccess = false
                                webViewClient = WebViewClient()
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(
                                "https://localhost.aiinfinity.local/",
                                composedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, colors.borderGlow, RoundedCornerShape(14.dp))
                    )
                }
            }

            "Git" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        HolographicPanel(accentColor = colors.electricViolet) {
                            Text("Local Snapshot Repository • Branch: $currentBranch", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("main", "feature/ai-core", "experimental").forEach { br ->
                                    FilterChip(selected = currentBranch == br, onClick = { currentBranch = br }, label = { Text(br) })
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = commitMessage,
                                onValueChange = { commitMessage = it },
                                label = { Text("Commit Snapshot Message") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val msg = commitMessage.ifBlank { "Workspace snapshot" }
                                    fm.createCommitSnapshot(msg, currentBranch)
                                    commitMessage = ""
                                    refreshFiles()
                                    statusMessage = "Created local snapshot commit on $currentBranch."
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Commit Snapshot")
                            }
                        }
                    }

                    item {
                        val latestSnap = snapshots.firstOrNull()
                        HolographicPanel(accentColor = colors.cyberCyan) {
                            Text("Repository Status & Diff vs Latest Commit", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(6.dp))
                            val currentFiles = fm.listFiles(fm.workspaceRoot).filter { it.isFile }
                            if (latestSnap == null) {
                                Text("${currentFiles.size} untracked workspace files (no commit snapshots yet).", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            } else {
                                currentFiles.forEach { cur ->
                                    val prev = File(latestSnap, cur.name)
                                    val state = when {
                                        !prev.exists() -> "ADDED"
                                        prev.readText() != cur.readText() -> "MODIFIED"
                                        else -> "CLEAN"
                                    }
                                    Text("${cur.name}: $state", style = MaterialTheme.typography.labelSmall, color = if (state == "CLEAN") colors.success else colors.goldenCircuit)
                                }
                            }
                        }
                    }

                    items(snapshots) { snap ->
                        val meta = File(snap, ".commit_meta").takeIf { it.exists() }?.readText() ?: snap.name
                        val fmt = SimpleDateFormat("MMM dd HH:mm", Locale.getDefault())
                        HolographicPanel(accentColor = colors.goldenCircuit) {
                            Text(fmt.format(Date(snap.lastModified())), style = MaterialTheme.typography.labelSmall, color = colors.goldenCircuit)
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.softWhite)
                        }
                    }
                }
            }

            "Build" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        HolographicPanel(accentColor = colors.goldenCircuit) {
                            Text("Build & Verification Manager", style = MaterialTheme.typography.titleMedium, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Local syntax diagnostics verify all workspace files honestly. Native Android APK/AAB compilation requires a Gradle SDK toolchain or configured remote CI build server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val workspaceFiles = fm.workspaceRoot.walkTopDown().filter { it.isFile }.toList()
                            var validationLog by remember { mutableStateOf("Tap Run Local Verification to inspect ${workspaceFiles.size} file(s).") }
                            Button(
                                onClick = {
                                    val report = buildString {
                                        appendLine("[Verification Started]")
                                        var errors = 0
                                        workspaceFiles.forEach { f ->
                                            val txt = f.readText()
                                            var c = 0
                                            txt.forEach { if (it == '{') c++ else if (it == '}') c-- }
                                            if (c != 0) {
                                                errors++
                                                appendLine("WARN: ${f.name} has unbalanced braces (delta=$c)")
                                            } else {
                                                appendLine("PASS: ${f.name} (${txt.lines().size} lines)")
                                            }
                                        }
                                        appendLine("Summary: ${workspaceFiles.size} checked, $errors warning(s).")
                                        appendLine("Remote APK/AAB Builder: Not connected (offline/local sandbox).")
                                    }
                                    validationLog = report
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Build, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Run Local Verification")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                validationLog,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = colors.softWhite
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text(if (isCreatingFolder) "Create Folder" else "Create File") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    label = { Text(if (isCreatingFolder) "Folder name" else "File name (e.g. App.kt)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = newFileName.trim().replace("/", "_")
                    if (clean.isNotBlank()) {
                        val target = File(currentDir, clean)
                        if (isCreatingFolder) target.mkdirs() else {
                            target.writeText("// $clean\n")
                            openFileInEditor(target)
                        }
                        refreshFiles()
                    }
                    showNewFileDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") } }
        )
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename ${renameTarget?.name}") },
            text = {
                OutlinedTextField(value = renameValue, onValueChange = { renameValue = it }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    renameTarget?.let { fm.renameFile(it, renameValue) }
                    refreshFiles()
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}

private suspend fun executeSandboxedCommand(
    cmd: String,
    currentDir: File,
    workspaceRoot: File,
    onClear: () -> Unit
): String = withContext(Dispatchers.IO) {
    val parts = cmd.trim().split(Regex("\\s+"))
    when (parts.firstOrNull()?.lowercase()) {
        "help" -> "Permitted commands: help, pwd, ls, cat <file>, wc <file>, grep <term>, touch <file>, mkdir <dir>, clear"
        "clear" -> {
            onClear()
            ""
        }
        "pwd" -> "/${currentDir.relativeTo(workspaceRoot.parentFile ?: workspaceRoot).path}"
        "ls" -> currentDir.listFiles()?.joinToString("\n") { if (it.isDirectory) "[DIR] ${it.name}" else "${it.name} (${it.length()}B)" } ?: "(empty)"
        "cat" -> {
            val name = parts.getOrNull(1) ?: return@withContext "Usage: cat <filename>"
            val f = File(currentDir, name.replace("..", ""))
            if (f.exists() && f.isFile) f.readText().take(2000) else "File not found: $name"
        }
        "wc" -> {
            val name = parts.getOrNull(1) ?: return@withContext "Usage: wc <filename>"
            val f = File(currentDir, name.replace("..", ""))
            if (f.exists() && f.isFile) {
                val txt = f.readText()
                "${txt.lines().size} lines, ${txt.split(Regex("\\s+")).count { it.isNotBlank() }} words, ${txt.length} chars"
            } else "File not found: $name"
        }
        "grep" -> {
            val term = parts.getOrNull(1) ?: return@withContext "Usage: grep <term>"
            val hits = mutableListOf<String>()
            currentDir.listFiles()?.filter { it.isFile }?.forEach { f ->
                f.readLines().forEachIndexed { idx, line ->
                    if (line.contains(term, ignoreCase = true)) hits.add("${f.name}:${idx + 1}: $line")
                }
            }
            if (hits.isEmpty()) "No matches for '$term'" else hits.take(30).joinToString("\n")
        }
        "touch" -> {
            val name = parts.getOrNull(1)?.replace("/", "_") ?: return@withContext "Usage: touch <filename>"
            File(currentDir, name).writeText("")
            "Created $name"
        }
        "mkdir" -> {
            val name = parts.getOrNull(1)?.replace("/", "_") ?: return@withContext "Usage: mkdir <dir>"
            if (File(currentDir, name).mkdirs()) "Created directory $name" else "Directory exists or failed"
        }
        else -> "Command '${parts.firstOrNull()}' is blocked or unsupported in sandboxed terminal. Type 'help'."
    }
}

private class SyntaxHighlightVisualTransformation(
    private val keywordColor: Color,
    private val stringColor: Color,
    private val commentColor: Color,
    private val numberColor: Color,
    private val tagColor: Color
) : VisualTransformation {
    private val keywords = Regex("\\b(fun|val|var|class|data|object|interface|return|if|else|when|for|while|import|package|const|let|function|async|await|export|public|private|suspend)\\b")
    private val strings = Regex("\".*?\"|'.*?'")
    private val comments = Regex("//.*|/\\*[\\s\\S]*?\\*/|<!--.*?-->")
    private val numbers = Regex("\\b\\d+(\\.\\d+)?\\b")
    private val htmlTags = Regex("</?[a-zA-Z0-9]+")

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val highlighted = buildAnnotatedString {
            append(raw)
            numbers.findAll(raw).forEach {
                addStyle(SpanStyle(color = numberColor), it.range.first, it.range.last + 1)
            }
            htmlTags.findAll(raw).forEach {
                addStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
            }
            keywords.findAll(raw).forEach {
                addStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1)
            }
            strings.findAll(raw).forEach {
                addStyle(SpanStyle(color = stringColor), it.range.first, it.range.last + 1)
            }
            comments.findAll(raw).forEach {
                addStyle(SpanStyle(color = commentColor), it.range.first, it.range.last + 1)
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}
