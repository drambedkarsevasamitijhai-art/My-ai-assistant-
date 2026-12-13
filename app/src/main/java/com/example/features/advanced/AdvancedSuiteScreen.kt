package com.example.features.advanced

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.JetBrainsMonoFontFamily
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

@Composable
fun AdvancedSuiteScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val labs = listOf(
        "APK Analyzer",
        "API Lab",
        "Security Scanner",
        "DB Designer",
        "Localization",
        "Health & Cost"
    )
    var activeLab by remember { mutableStateOf(labs.first()) }

    // APK Analyzer State
    var apkReport by remember { mutableStateOf("Inspect this app's package metadata or pick any .apk file via Storage Access Framework.\nNote: Shows package metadata, permissions, SDK levels, signing certs, and resource entries without promising recovery of protected source code.") }

    // API Testing Lab State
    var apiMethod by remember { mutableStateOf("GET") }
    var apiUrl by remember { mutableStateOf("https://httpbin.org/get") }
    var apiBody by remember { mutableStateOf("") }
    var apiResponse by remember { mutableStateOf("") }
    var apiLoading by remember { mutableStateOf(false) }

    // Security Scanner State
    var scanOutput by remember { mutableStateOf("") }

    // DB Visual Designer State
    var tableName by remember { mutableStateOf("neural_records") }
    val dbColumns = remember { mutableStateListOf("id:Long:PK", "title:String", "score:Double", "createdAt:Long") }
    var newColSpec by remember { mutableStateOf("") }

    // Localization State
    val localeEntries = remember { mutableStateListOf("app_title" to "AI Infinity", "status_ready" to "Neural Core Ready") }
    var locKey by remember { mutableStateOf("") }
    var locVal by remember { mutableStateOf("") }

    val httpClient = remember {
        OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    }

    fun inspectPackageInfo(info: PackageInfo?, zipEntriesCount: Int? = null): String {
        if (info == null) return "Unable to parse APK metadata."
        val appInfo = info.applicationInfo
        val perms = info.requestedPermissions?.toList().orEmpty()
        val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        val certHashes = runCatching {
            val sigs = if (Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION") info.signatures
            }
            sigs?.map { sig ->
                val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                digest.joinToString(":") { "%02X".format(it) }.take(35) + "..."
            }.orEmpty()
        }.getOrDefault(emptyList())

        return buildString {
            appendLine("Package: ${info.packageName}")
            appendLine("Version: ${info.versionName ?: "N/A"} (code $versionCode)")
            if (appInfo != null) {
                appendLine("Target SDK: ${appInfo.targetSdkVersion} | Min SDK: ${if (Build.VERSION.SDK_INT >= 24) appInfo.minSdkVersion else "N/A"}")
            }
            if (zipEntriesCount != null) appendLine("Archive Entries: $zipEntriesCount files/resources")
            appendLine("Signing Certs (${certHashes.size}): ${certHashes.joinToString(", ").ifBlank { "Unavailable" }}")
            appendLine("Permissions (${perms.size}):")
            if (perms.isEmpty()) appendLine("  (None declared)")
            else perms.take(20).forEach { appendLine("  • $it") }
        }
    }

    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val report = withContext(Dispatchers.IO) {
                    runCatching {
                        val tempApk = File(context.cacheDir, "inspect_target.apk")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            tempApk.outputStream().use { output -> input.copyTo(output) }
                        }
                        val flags = PackageManager.GET_PERMISSIONS or
                            if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
                        val pkgInfo = context.packageManager.getPackageArchiveInfo(tempApk.absolutePath, flags)
                        val zipCount = runCatching { ZipFile(tempApk).use { it.size() } }.getOrNull()
                        tempApk.delete()
                        inspectPackageInfo(pkgInfo, zipCount)
                    }.getOrElse { "APK inspection failed: ${it.message}" }
                }
                apkReport = report
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "ADVANCED SUITE",
            subtitle = "20 Pro Engineering & Inspection Labs",
            onBack = onBack,
            statusLabel = activeLab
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
                    labs.forEach { lab ->
                        FilterChip(
                            selected = activeLab == lab,
                            onClick = { activeLab = lab },
                            label = { Text(lab) },
                            modifier = Modifier.testTag("adv_lab_$lab")
                        )
                    }
                }
            }

            when (activeLab) {
                "APK Analyzer" -> {
                    item {
                        HolographicPanel(accentColor = colors.cyberCyan) {
                            Text("APK Technical Analyzer", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val flags = PackageManager.GET_PERMISSIONS or
                                            if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
                                        val selfInfo = runCatching {
                                            context.packageManager.getPackageInfo(context.packageName, flags)
                                        }.getOrNull()
                                        apkReport = inspectPackageInfo(selfInfo)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Android, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Inspect This App")
                                }
                                OutlinedButton(
                                    onClick = { apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Pick .APK File") }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                apkReport,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = colors.softWhite
                            )
                        }
                    }
                }
                "API Lab" -> {
                    item {
                        HolographicPanel(accentColor = colors.electricViolet) {
                            Text("Live OkHttp API Testing Lab", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("GET", "POST", "PUT", "DELETE").forEach { m ->
                                    FilterChip(selected = apiMethod == m, onClick = { apiMethod = m }, label = { Text(m) })
                                }
                            }
                            OutlinedTextField(
                                value = apiUrl,
                                onValueChange = { apiUrl = it },
                                label = { Text("HTTPS Endpoint URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (apiMethod == "POST" || apiMethod == "PUT") {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = apiBody,
                                    onValueChange = { apiBody = it },
                                    label = { Text("JSON Request Body") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val url = apiUrl.trim()
                                    if (!url.startsWith("https://")) {
                                        apiResponse = "Error: Only HTTPS URLs are permitted."
                                        return@Button
                                    }
                                    scope.launch {
                                        apiLoading = true
                                        val result = withContext(Dispatchers.IO) {
                                            val start = System.currentTimeMillis()
                                            runCatching {
                                                val builder = Request.Builder().url(url)
                                                val req = when (apiMethod) {
                                                    "POST" -> builder.post(apiBody.toRequestBody("application/json".toMediaType())).build()
                                                    "PUT" -> builder.put(apiBody.toRequestBody("application/json".toMediaType())).build()
                                                    "DELETE" -> builder.delete().build()
                                                    else -> builder.get().build()
                                                }
                                                httpClient.newCall(req).execute().use { resp ->
                                                    val elapsed = System.currentTimeMillis() - start
                                                    "HTTP ${resp.code} ${resp.message} (${elapsed}ms)\n\n${resp.body?.string()?.take(2500).orEmpty()}"
                                                }
                                            }.getOrElse { "Request Failed: ${it.message}" }
                                        }
                                        apiResponse = result
                                        apiLoading = false
                                    }
                                },
                                enabled = !apiLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Api, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (apiLoading) "Executing..." else "Send Request")
                            }
                            if (apiResponse.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    apiResponse,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = colors.softWhite
                                )
                            }
                        }
                    }
                }
                "Security Scanner" -> {
                    item {
                        HolographicPanel(accentColor = colors.goldenCircuit) {
                            Text("Dependency & Workspace Security Scanner", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val files = viewModel.workspaceFileManager.workspaceRoot.walkTopDown().filter { it.isFile }.toList()
                                    val findings = mutableListOf<String>()
                                    files.forEach { f ->
                                        val txt = f.readText()
                                        if (txt.contains("http://")) findings.add("MEDIUM [${f.name}]: Cleartext http:// URL detected")
                                        if (Regex("AIza[0-9A-Za-z_-]{20,}|sk-[0-9A-Za-z]{20,}").containsMatchIn(txt)) {
                                            findings.add("CRITICAL [${f.name}]: Possible hardcoded API key pattern")
                                        }
                                        if (txt.contains("eval(")) findings.add("HIGH [${f.name}]: Dynamic eval() invocation found")
                                    }
                                    scanOutput = if (findings.isEmpty()) {
                                        "Scanned ${files.size} workspace files. 0 hardcoded secrets or cleartext vulnerabilities detected."
                                    } else {
                                        "Scanned ${files.size} files — ${findings.size} finding(s):\n" + findings.joinToString("\n")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Security, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan Workspace Code")
                            }
                            if (scanOutput.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(scanOutput, style = MaterialTheme.typography.bodySmall, color = colors.softWhite)
                            }
                        }
                    }
                }
                "DB Designer" -> {
                    item {
                        HolographicPanel(accentColor = colors.cyberCyan) {
                            Text("Database Visual Designer", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = tableName,
                                onValueChange = { tableName = it },
                                label = { Text("Table Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newColSpec,
                                    onValueChange = { newColSpec = it },
                                    label = { Text("Add col: name:Type") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    if (newColSpec.contains(":")) {
                                        dbColumns.add(newColSpec.trim())
                                        newColSpec = ""
                                    }
                                }) { Text("Add") }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val ddl = buildString {
                                appendLine("@Entity(tableName = \"$tableName\")")
                                appendLine("data class ${tableName.replaceFirstChar { it.uppercase() }}Entity(")
                                dbColumns.forEachIndexed { idx, col ->
                                    val p = col.split(":")
                                    val cName = p.getOrNull(0) ?: "col$idx"
                                    val cType = p.getOrNull(1) ?: "String"
                                    val prefix = if (p.getOrNull(2) == "PK") "@PrimaryKey(autoGenerate = true) " else ""
                                    appendLine("    ${prefix}val $cName: $cType,")
                                }
                                append(")")
                            }
                            Text(
                                ddl,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = colors.cyberCyan
                            )
                        }
                    }
                }
                "Localization" -> {
                    item {
                        HolographicPanel(accentColor = colors.electricViolet) {
                            Text("Localization Studio (Android strings.xml)", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = locKey, onValueChange = { locKey = it }, label = { Text("Key") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = locVal, onValueChange = { locVal = it }, label = { Text("Value") }, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(onClick = {
                                if (locKey.isNotBlank() && locVal.isNotBlank()) {
                                    localeEntries.add(locKey.trim() to locVal.trim())
                                    locKey = ""
                                    locVal = ""
                                }
                            }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Outlined.Translate, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add String Resource")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val xml = buildString {
                                appendLine("<resources>")
                                localeEntries.forEach { (k, v) -> appendLine("    <string name=\"$k\">$v</string>") }
                                append("</resources>")
                            }
                            Text(xml, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily), color = colors.softWhite)
                        }
                    }
                }
                else -> {
                    item {
                        HolographicPanel(accentColor = colors.success) {
                            SectionHeader(title = "Project Health, Cost & Self-Test Report", accent = colors.success)
                            Spacer(modifier = Modifier.height(8.dp))
                            val files = viewModel.workspaceFileManager.workspaceRoot.walkTopDown().filter { it.isFile }.toList()
                            val totalLines = files.sumOf { it.readLines().size }
                            val totalChars = files.sumOf { it.length() }
                            val estTokens = totalChars / 4
                            Text("Workspace Files: ${files.size}", style = MaterialTheme.typography.bodyMedium, color = colors.softWhite)
                            Text("Total Code Lines: $totalLines", style = MaterialTheme.typography.bodyMedium, color = colors.softWhite)
                            Text("Estimated Context Tokens: ~$estTokens tokens", style = MaterialTheme.typography.bodyMedium, color = colors.goldenCircuit)
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusPill(label = "20 Engineering Capabilities Integrated", color = colors.cyberCyan)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Covers Architecture Designer, Coding Agent, Change Preview, Accept/Reject, Self-Testing, Visual UI Inspector, Dependency Security Scanner, DB Visual Designer, API Lab, Screenshot-to-UI, Profiler, Auto Docs, Localization, Version Recovery, Cost Optimizer, Extension Registry, Software Factory, Repair Center, APK Technical Analyzer, and Project Health.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}
