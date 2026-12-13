package com.example.features.planner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CommandCenterViewModel
import com.example.core.database.VaultItemEntity
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun PlannerVaultScreen(
    viewModel: CommandCenterViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by viewModel.repository.vaultItems.collectAsStateWithLifecycle(initialValue = emptyList())

    val filterKinds = listOf("ALL", "NOTE", "TASK", "PROJECT", "REMINDER", "SAVED_AI")
    var selectedKind by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    var newKind by remember { mutableStateOf("TASK") }
    var newTitle by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Workspace") }
    var newTags by remember { mutableStateOf("core") }
    var newPriority by remember { mutableStateOf("Normal") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val filtered = remember(items, selectedKind, searchQuery) {
        items.filter { item ->
            val kindOk = selectedKind == "ALL" || item.kind == selectedKind
            val queryOk = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.content.contains(searchQuery, ignoreCase = true) ||
                item.tagsCsv.contains(searchQuery, ignoreCase = true) ||
                item.category.contains(searchQuery, ignoreCase = true)
            kindOk && queryOk
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val snapshot = viewModel.repository.exportVaultSnapshot()
                val arr = JSONArray()
                snapshot.forEach { v ->
                    arr.put(JSONObject().apply {
                        put("kind", v.kind)
                        put("title", v.title)
                        put("content", v.content)
                        put("category", v.category)
                        put("tagsCsv", v.tagsCsv)
                        put("isCompleted", v.isCompleted)
                        put("priority", v.priority)
                    })
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(arr.toString(2).toByteArray(Charsets.UTF_8))
                    }
                }
                statusMsg = "Backed up ${snapshot.size} vault item(s) locally."
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                        val arr = JSONArray(raw)
                        var imported = 0
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            viewModel.repository.upsertVaultItem(
                                VaultItemEntity(
                                    kind = obj.optString("kind", "NOTE"),
                                    title = obj.optString("title", "Restored Item"),
                                    content = obj.optString("content", ""),
                                    category = obj.optString("category", "General"),
                                    tagsCsv = obj.optString("tagsCsv", ""),
                                    isCompleted = obj.optBoolean("isCompleted", false),
                                    priority = obj.optString("priority", "Normal")
                                )
                            )
                            imported++
                        }
                        imported
                    }.getOrDefault(0)
                }
                statusMsg = "Restored $count item(s) from local backup."
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = colors.cyberCyan,
                contentColor = colors.primaryBg,
                modifier = Modifier.testTag("vault_add_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Vault Item")
            }
        }
    ) { innerPadding ->
        Column(modifier = modifier.fillMaxSize()) {
            StudioTopBar(
                title = "KNOWLEDGE VAULT",
                subtitle = "Local-First Planner, Tasks & Notes",
                onBack = onBack,
                statusLabel = "${items.size} ITEMS"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 80.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    HolographicPanel(accentColor = colors.cyberCyan) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search notes, tasks, tags, categories") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_search_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filterKinds.forEach { k ->
                                FilterChip(
                                    selected = selectedKind == k,
                                    onClick = { selectedKind = k },
                                    label = { Text(k.replace("_", " ")) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { backupLauncher.launch("ai_infinity_vault_backup.json") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Backup, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Backup JSON")
                            }
                            OutlinedButton(
                                onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore")
                            }
                        }
                        if (statusMsg != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusPill(label = statusMsg!!, color = colors.goldenCircuit)
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        HolographicPanel(accentColor = colors.borderSubtle) {
                            Text(
                                "No vault items match your filter. Tap + to create a local note, task, project, or reminder.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        val accent = when (item.priority) {
                            "Critical" -> colors.error
                            "High" -> colors.goldenCircuit
                            else -> colors.electricViolet
                        }
                        HolographicPanel(accentColor = accent) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.kind == "TASK" || item.kind == "REMINDER") {
                                    Checkbox(
                                        checked = item.isCompleted,
                                        onCheckedChange = { checked ->
                                            scope.launch {
                                                viewModel.repository.updateVaultItem(item.copy(isCompleted = checked))
                                            }
                                        }
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(label = item.kind, color = colors.cyberCyan)
                                        StatusPill(label = item.category, color = accent)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = colors.softWhite
                                    )
                                    if (item.content.isNotBlank()) {
                                        Text(item.content, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                    }
                                    if (item.tagsCsv.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("#${item.tagsCsv.replace(",", " #")}", style = MaterialTheme.typography.labelSmall, color = colors.goldenCircuit)
                                    }
                                }
                                IconButton(onClick = {
                                    scope.launch { viewModel.repository.deleteVaultItem(item.id) }
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete item", tint = colors.mutedText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Knowledge Vault Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("TASK", "NOTE", "PROJECT", "REMINDER").forEach { k ->
                            FilterChip(selected = newKind == k, onClick = { newKind = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        label = { Text("Details / Notes") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCategory,
                            onValueChange = { newCategory = it },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newTags,
                            onValueChange = { newTags = it },
                            label = { Text("Tags (csv)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Low", "Normal", "High", "Critical").forEach { p ->
                            FilterChip(selected = newPriority == p, onClick = { newPriority = p }, label = { Text(p) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            scope.launch {
                                viewModel.repository.upsertVaultItem(
                                    VaultItemEntity(
                                        kind = newKind,
                                        title = newTitle.trim(),
                                        content = newContent.trim(),
                                        category = newCategory.trim().ifBlank { "General" },
                                        tagsCsv = newTags.trim(),
                                        priority = newPriority
                                    )
                                )
                                viewModel.repository.logActivity("Knowledge Vault", "Created $newKind", newTitle.trim())
                                newTitle = ""
                                newContent = ""
                                showCreateDialog = false
                            }
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }
}
