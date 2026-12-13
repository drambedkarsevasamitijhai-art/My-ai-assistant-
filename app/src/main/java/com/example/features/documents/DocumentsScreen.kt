package com.example.features.documents

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@Composable
fun DocumentsScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val modules = listOf(
        "Viewer & Search",
        "PDF Renderer",
        "Image to PDF",
        "Text/CSV Convert",
        "Batch Queue"
    )
    var activeTab by remember { mutableStateOf(modules.first()) }
    var docName by remember { mutableStateOf("No file opened") }
    var docContent by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfPageIndex by remember { mutableIntStateOf(0) }
    var pdfPageCount by remember { mutableIntStateOf(0) }
    var renderedPdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var pendingPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingTextBytes by remember { mutableStateOf<ByteArray?>(null) }
    val batchFiles = remember { mutableStateListOf<Pair<String, Int>>() }

    fun renderPdfPage(uri: Uri, index: Int) {
        scope.launch {
            isProcessing = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val count = renderer.pageCount
                            val safeIndex = index.coerceIn(0, (count - 1).coerceAtLeast(0))
                            val bmp = if (count > 0) {
                                renderer.openPage(safeIndex).use { page ->
                                    val w = (page.width * 1.5f).toInt().coerceIn(300, 1400)
                                    val h = (page.height * 1.5f).toInt().coerceIn(300, 1800)
                                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bitmap ->
                                        bitmap.eraseColor(Color.WHITE)
                                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    }
                                }
                            } else null
                            Triple(count, safeIndex, bmp)
                        }
                    }
                }
            }
            result.onSuccess { triple ->
                if (triple != null) {
                    pdfPageCount = triple.first
                    pdfPageIndex = triple.second
                    renderedPdfBitmap = triple.third
                    statusMessage = "Rendered PDF page ${pdfPageIndex + 1} of $pdfPageCount"
                }
            }.onFailure {
                statusMessage = "PDF render error: ${it.message}"
            }
            isProcessing = false
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
                } ?: "document"
                docName = name
                val lower = name.lowercase()
                if (lower.endsWith(".pdf")) {
                    pdfUri = uri
                    activeTab = "PDF Renderer"
                    renderPdfPage(uri, 0)
                } else if (lower.endsWith(".docx")) {
                    val extracted = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                ZipInputStream(stream).use { zip ->
                                    var entry = zip.nextEntry
                                    var xmlText = ""
                                    while (entry != null) {
                                        if (entry.name == "word/document.xml") {
                                            xmlText = zip.readBytes().toString(Charsets.UTF_8)
                                            break
                                        }
                                        entry = zip.nextEntry
                                    }
                                    xmlText.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                                }
                            }.orEmpty()
                        }.getOrElse { "Could not parse DOCX: ${it.message}" }
                    }
                    docContent = extracted
                    statusMessage = "Extracted DOCX text (${extracted.length} chars)"
                } else {
                    val text = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                        }.getOrElse { "Read error: ${it.message}" }
                    }
                    docContent = text
                    statusMessage = "Loaded $name (${text.length} chars)"
                }
                viewModel.repository.logActivity("Document Studio", "Opened $name", "Local document inspection")
                isProcessing = false
            }
        }
    }

    val batchOpenLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        scope.launch {
            isProcessing = true
            batchFiles.clear()
            uris.forEach { u ->
                val n = context.contentResolver.query(u, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0 && c.moveToFirst()) c.getString(i) else "file"
                } ?: "file"
                val sizeKb = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(u)?.use { it.readBytes().size / 1024 } ?: 0
                    }.getOrDefault(0)
                }
                batchFiles.add(n to sizeKb)
            }
            statusMessage = "Indexed ${batchFiles.size} documents in batch queue."
            isProcessing = false
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val bytes = pendingPdfBytes
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                statusMessage = "PDF saved (${bytes.size / 1024} KB)."
            }.onFailure { statusMessage = "Save PDF failed: ${it.message}" }
        }
        pendingPdfBytes = null
    }

    val saveTextLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val bytes = pendingTextBytes
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                statusMessage = "Converted text file saved."
            }.onFailure { statusMessage = "Save failed: ${it.message}" }
        }
        pendingTextBytes = null
    }

    val imageToPdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                val pdfBytes = withContext(Dispatchers.IO) {
                    runCatching {
                        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                            ?: error("Cannot decode image")
                        val pdf = PdfDocument()
                        val pageInfo = PdfDocument.PageInfo.Builder(bmp.width.coerceAtLeast(300), bmp.height.coerceAtLeast(300), 1).create()
                        val page = pdf.startPage(pageInfo)
                        page.canvas.drawBitmap(bmp, 0f, 0f, null)
                        pdf.finishPage(page)
                        val out = ByteArrayOutputStream()
                        pdf.writeTo(out)
                        pdf.close()
                        out.toByteArray()
                    }
                }
                pdfBytes.onSuccess {
                    pendingPdfBytes = it
                    savePdfLauncher.launch("image_converted.pdf")
                }.onFailure {
                    statusMessage = "Image-to-PDF failed: ${it.message}"
                }
                isProcessing = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "DOCUMENT STUDIO",
            subtitle = "PDF, DOCX, CSV, TXT & Conversion",
            onBack = onBack,
            statusLabel = docName.take(18)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    modules.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab) }
                        )
                    }
                }
            }

            if (isProcessing) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.cyberCyan) }
            }
            if (statusMessage != null) {
                item { StatusPill(label = statusMessage!!, color = colors.goldenCircuit) }
            }

            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                openDocLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "text/*",
                                        "application/json",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_document_button")
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open File")
                        }
                        OutlinedButton(
                            onClick = {
                                imageToPdfPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Image->PDF")
                        }
                    }
                }
            }

            when (activeTab) {
                "PDF Renderer" -> {
                    item {
                        HolographicPanel(accentColor = colors.electricViolet) {
                            Text("PDF Viewer ($pdfPageCount pages)", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (renderedPdfBitmap != null) {
                                Image(
                                    bitmap = renderedPdfBitmap!!.asImageBitmap(),
                                    contentDescription = "Rendered PDF page ${pdfPageIndex + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { pdfUri?.let { renderPdfPage(it, pdfPageIndex - 1) } },
                                        enabled = pdfPageIndex > 0,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Prev Page") }
                                    OutlinedButton(
                                        onClick = { pdfUri?.let { renderPdfPage(it, pdfPageIndex + 1) } },
                                        enabled = pdfPageIndex < pdfPageCount - 1,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Next Page") }
                                }
                            } else {
                                Text(
                                    "Open any .pdf file to inspect pages with Android PdfRenderer.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                            }
                        }
                    }
                }
                "Batch Queue" -> {
                    item {
                        HolographicPanel(accentColor = colors.goldenCircuit) {
                            Button(
                                onClick = { batchOpenLauncher.launch(arrayOf("text/*", "application/pdf", "application/json")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Select Multiple Documents for Batch Scan")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (batchFiles.isEmpty()) {
                                Text("Batch queue is empty.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            } else {
                                batchFiles.forEach { (name, kb) ->
                                    Text("• $name ($kb KB)", style = MaterialTheme.typography.bodySmall, color = colors.softWhite)
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        HolographicPanel(accentColor = colors.electricViolet) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("Search inside document") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val displayed = if (searchQuery.isBlank()) {
                                docContent
                            } else {
                                docContent.lines().filter { it.contains(searchQuery, ignoreCase = true) }.joinToString("\n")
                            }
                            OutlinedTextField(
                                value = displayed,
                                onValueChange = { if (searchQuery.isBlank()) docContent = it },
                                label = { Text("Document Content ($docName)") },
                                minLines = 7,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val pdf = PdfDocument()
                                        val info = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                                        val page = pdf.startPage(info)
                                        val paint = Paint().apply {
                                            color = Color.BLACK
                                            textSize = 11f
                                        }
                                        var y = 40f
                                        docContent.lines().take(48).forEach { line ->
                                            page.canvas.drawText(line.take(85), 32f, y, paint)
                                            y += 15f
                                        }
                                        pdf.finishPage(page)
                                        val out = ByteArrayOutputStream()
                                        pdf.writeTo(out)
                                        pdf.close()
                                        pendingPdfBytes = out.toByteArray()
                                        savePdfLauncher.launch("converted_document.pdf")
                                    },
                                    enabled = docContent.isNotBlank(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Export PDF")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingTextBytes = docContent.toByteArray(Charsets.UTF_8)
                                        saveTextLauncher.launch("exported_document.txt")
                                    },
                                    enabled = docContent.isNotBlank(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Description, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Export TXT")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
