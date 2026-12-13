package com.example.core.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.Locale

data class DeviceTelemetry(
    val availableRamLabel: String,
    val totalRamLabel: String,
    val availableStorageLabel: String,
    val totalStorageLabel: String,
    val batteryLabel: String,
    val isCharging: Boolean,
    val isNetworkConnected: Boolean,
    val networkTransportLabel: String,
    val localWorkspaceBytes: Long,
    val localWorkspaceLabel: String
)

class DeviceTelemetryProvider(private val context: Context) {

    fun snapshot(): DeviceTelemetry {
        val (availRam, totalRam) = readRamInfo()
        val (availStorage, totalStorage) = readStorageInfo()
        val (batteryLabel, charging) = readBatteryInfo()
        val (connected, transport) = readNetworkInfo()
        val workspaceBytes = calculateDirSize(File(context.filesDir, "workspaces")) +
            calculateDirSize(File(context.filesDir, "local_models"))

        return DeviceTelemetry(
            availableRamLabel = availRam,
            totalRamLabel = totalRam,
            availableStorageLabel = availStorage,
            totalStorageLabel = totalStorage,
            batteryLabel = batteryLabel,
            isCharging = charging,
            isNetworkConnected = connected,
            networkTransportLabel = transport,
            localWorkspaceBytes = workspaceBytes,
            localWorkspaceLabel = formatBytes(workspaceBytes)
        )
    }

    private fun readRamInfo(): Pair<String, String> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return "Unavailable" to "Unavailable"
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return formatBytes(info.availMem) to formatBytes(info.totalMem)
    }

    private fun readStorageInfo(): Pair<String, String> {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val avail = stat.availableBytes
            val total = stat.totalBytes
            formatBytes(avail) to formatBytes(total)
        }.getOrElse { "Unavailable" to "Unavailable" }
    }

    private fun readBatteryInfo(): Pair<String, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return "Unavailable" to false
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val label = if (pct >= 0) {
            if (charging) "$pct% (Charging)" else "$pct%"
        } else {
            "Unavailable"
        }
        return label to charging
    }

    private fun readNetworkInfo(): Pair<Boolean, String> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false to "Unavailable"
        val network = cm.activeNetwork ?: return false to "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return false to "Offline"
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val transport = when {
            !hasInternet -> "No Internet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        return hasInternet to transport
    }

    private fun calculateDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = 1024.0
            val mb = kb * 1024.0
            val gb = mb * 1024.0
            return when {
                bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
                bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
                bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
                else -> "$bytes B"
            }
        }
    }
}
