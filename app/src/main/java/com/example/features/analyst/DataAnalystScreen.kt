package com.example.features.analyst

import android.net.Uri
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
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.sqrt

data class ColumnStats(
    val name: String,
    val count: Int,
    val missing: Int,
    val min: Double?,
    val max: Double?,
    val mean: Double?,
    val stdDev: Double?,
    val numericValues: List<Double>
)

@Composable
fun DataAnalystScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var headers by remember { mutableStateOf(listOf("Month", "Requests", "LatencyMs", "SuccessRate")) }
    var rows by remember {
        mutableStateOf(
            listOf(
                listOf("Jan", "1240", "185", "98.2"),
                listOf("Feb", "1680", "172", "98.7"),
                listOf("Mar", "2190", "164", "99.1"),
                listOf("Apr", "2540", "158", "99.4"),
                listOf("May", "3010", "149", "99.5")
            )
        )
    }
    var selectedChartCol by remember { mutableIntStateOf(1) }
    var statusBanner by remember { mutableStateOf("Loaded built-in sample telemetry CSV (import any CSV via SAF)") }

    val stats = remember(headers, rows) {
        headers.mapIndexed { colIdx, colName ->
            val rawValues = rows.map { it.getOrNull(colIdx)?.trim().orEmpty() }
            val missing = rawValues.count { it.isBlank() }
            val nums = rawValues.mapNotNull { it.toDoubleOrNull() }
            if (nums.isNotEmpty()) {
                val mean = nums.average()
                val variance = nums.map { (it - mean) * (it - mean) }.average()
                ColumnStats(
                    name = colName,
                    count = rawValues.size,
                    missing = missing,
                    min = nums.minOrNull(),
                    max = nums.maxOrNull(),
                    mean = mean,
                    stdDev = sqrt(variance),
                    numericValues = nums
                )
            } else {
                ColumnStats(colName, rawValues.size, missing, null, null, null, null, emptyList())
            }
        }
    }

    val csvPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                            reader.readLines().filter { it.isNotBlank() }.map { line ->
                                line.split(",").map { it.trim().removeSurrounding("\"") }
                            }
                        }.orEmpty()
                    }
                }
                parsed.onSuccess { table ->
                    if (table.size >= 2) {
                        headers = table.first()
                        rows = table.drop(1)
                        selectedChartCol = stats.indexOfFirst { it.numericValues.isNotEmpty() }.coerceAtLeast(0)
                        statusBanner = "Imported CSV: ${rows.size} rows × ${headers.size} columns"
                        viewModel.repository.logActivity("Data Analyst", "CSV Imported", "${rows.size} rows")
                    } else {
                        statusBanner = "CSV must contain at least a header row and 1 data row."
                    }
                }.onFailure {
                    statusBanner = "Import failed: ${it.message}"
                }
            }
        }
    }

    val exportReportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri != null) {
            val report = buildString {
                appendLine("# AI Infinity Statistical Report")
                appendLine("Rows: ${rows.size} | Columns: ${headers.size}")
                appendLine()
                stats.forEach { c ->
                    appendLine("## ${c.name}")
                    appendLine("- Count: ${c.count}, Missing: ${c.missing}")
                    if (c.mean != null) {
                        appendLine("- Min: ${c.min}, Max: ${c.max}, Mean: ${String.format(Locale.US, "%.2f", c.mean)}, StdDev: ${String.format(Locale.US, "%.2f", c.stdDev)}")
                    }
                }
            }
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(report.toByteArray(Charsets.UTF_8)) }
                statusBanner = "Statistical report exported."
            }.onFailure { statusBanner = "Export error: ${it.message}" }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "DATA ANALYST",
            subtitle = "Statistical Engine & Visualization",
            onBack = onBack,
            statusLabel = "${rows.size} ROWS"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    StatusPill(label = statusBanner, color = colors.cyberCyan)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_csv_button")
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                val cleaned = rows
                                    .map { r -> r.map { it.trim() } }
                                    .distinct()
                                rows = cleaned
                                statusBanner = "Cleaned whitespace & removed duplicates (${rows.size} rows remaining)."
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clean Data")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { exportReportLauncher.launch("data_analysis_report.md") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Statistical Report (.md)")
                    }
                }
            }

            // Interactive Bar Chart
            item {
                val numericCols = stats.mapIndexedNotNull { idx, col -> if (col.numericValues.isNotEmpty()) idx to col else null }
                if (numericCols.isNotEmpty()) {
                    val activeCol = stats.getOrNull(selectedChartCol)?.takeIf { it.numericValues.isNotEmpty() }
                        ?: numericCols.first().second
                    HolographicPanel(accentColor = colors.electricViolet) {
                        SectionHeader(title = "Interactive Chart: ${activeCol.name}", accent = colors.electricViolet)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            numericCols.forEach { (idx, col) ->
                                FilterChip(
                                    selected = selectedChartCol == idx,
                                    onClick = { selectedChartCol = idx },
                                    label = { Text(col.name) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val vals = activeCol.numericValues.take(16)
                        val maxV = (vals.maxOrNull() ?: 1.0).coerceAtLeast(0.001)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            val barSpace = size.width / vals.size.coerceAtLeast(1)
                            val barWidth = barSpace * 0.62f
                            vals.forEachIndexed { idx, v ->
                                val ratio = (v / maxV).toFloat().coerceIn(0.02f, 1f)
                                val barH = size.height * 0.86f * ratio
                                val x = idx * barSpace + (barSpace - barWidth) / 2f
                                val barColor = when (idx % 3) {
                                    0 -> colors.cyberCyan
                                    1 -> colors.electricViolet
                                    else -> colors.goldenCircuit
                                }
                                drawRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - barH),
                                    size = Size(barWidth, barH)
                                )
                            }
                        }
                    }
                }
            }

            // Statistical Summary
            item {
                SectionHeader(title = "Statistical Summary", accent = colors.goldenCircuit)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stats.forEach { col ->
                        HolographicPanel(accentColor = colors.goldenCircuit) {
                            Text(col.name, style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Text(
                                if (col.mean != null) {
                                    "Count ${col.count} • Missing ${col.missing} • Min ${col.min} • Max ${col.max} • Mean ${String.format(Locale.US, "%.2f", col.mean)} • σ ${String.format(Locale.US, "%.2f", col.stdDev)}"
                                } else {
                                    "Categorical Column • Count ${col.count} • Missing ${col.missing}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                    }
                }
            }

            // Data Table Preview
            item {
                SectionHeader(title = "Data Preview (First 12 Rows)", accent = colors.cyberCyan)
                Spacer(modifier = Modifier.height(6.dp))
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Column(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            headers.joinToString("  |  "),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.cyberCyan
                        )
                        rows.take(12).forEach { row ->
                            Text(
                                row.joinToString("  |  "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.softWhite
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
