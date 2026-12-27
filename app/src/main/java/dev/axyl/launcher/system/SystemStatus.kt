package dev.axyl.launcher.system

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import dev.axyl.launcher.Tuning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/** Lightweight live readings shared by the CLI readout, search capsule and previews. */
@Immutable
data class SystemStatus(
    val networkOnline: Boolean? = null,
    val loadAverage: Float? = null,
    val memoryUsedPercent: Int? = null,
)

/** Pure parsing/formatting helpers so the status strip and capsule stay testable. */
object SystemStatusMath {
    fun parseLoadAverage(raw: String?): Float? =
        raw?.trim()?.substringBefore(' ')?.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f }

    fun memoryUsedPercent(totalBytes: Long, availableBytes: Long): Int? {
        if (totalBytes <= 0L || availableBytes < 0L) return null
        val used = (totalBytes - availableBytes).coerceIn(0L, totalBytes)
        return ((used * 100f) / totalBytes).roundToInt().coerceIn(0, 100)
    }

    fun formatLoadAverage(value: Float?): String? =
        value?.takeIf { it.isFinite() && it >= 0f }?.let { String.format(Locale.US, "%.2f", it) }

    fun formatMemory(value: Int?): String? = value?.coerceIn(0, 100)?.let { "RAM $it%" }

    fun networkDescription(online: Boolean?): String = when (online) {
        true -> "online"
        false -> "offline"
        null -> "network unknown"
    }

    /** Short right-hand readout inside the compact search capsule; real value or an em dash. */
    fun capsuleLabel(batteryPercent: Int?, online: Boolean?): String = when {
        batteryPercent != null -> "${batteryPercent.coerceIn(0, 100)}%"
        online == true -> "ON"
        online == false -> "OFF"
        else -> "—"
    }

    /** Spoken description for the whole capsule button. */
    fun capsuleDescription(status: SystemStatus, batteryPercent: Int?): String = buildString {
        append("Search, ")
        append(networkDescription(status.networkOnline))
        if (batteryPercent != null) append(", battery ${batteryPercent.coerceIn(0, 100)} percent")
    }
}

/** Polls real device readings while composition lives; starts with unknown fields, never fake values. */
@Composable
fun rememberSystemStatus(refreshMs: Long = Tuning.SystemStatusRefreshMs): State<SystemStatus> {
    val context = LocalContext.current
    return produceState(initialValue = SystemStatus(), context, refreshMs) {
        while (true) {
            value = SystemStatusReader.read(context)
            delay(refreshMs)
        }
    }
}

/** Reads real device values with graceful null fallbacks; no fabricated metrics. */
object SystemStatusReader {
    suspend fun read(context: Context): SystemStatus = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val load = try {
            SystemStatusMath.parseLoadAverage(File("/proc/loadavg").readText())
        } catch (_: Exception) {
            null
        }
        val memory = try {
            val manager = app.getSystemService(ActivityManager::class.java)
            if (manager == null) {
                null
            } else {
                val info = ActivityManager.MemoryInfo()
                manager.getMemoryInfo(info)
                SystemStatusMath.memoryUsedPercent(info.totalMem, info.availMem)
            }
        } catch (_: Exception) {
            null
        }
        val online = try {
            val manager = app.getSystemService(ConnectivityManager::class.java)
            if (manager == null) {
                null
            } else {
                val network = manager.activeNetwork
                if (network == null) {
                    false
                } else {
                    val capabilities = manager.getNetworkCapabilities(network)
                    capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
                }
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
        SystemStatus(
            networkOnline = online,
            loadAverage = load,
            memoryUsedPercent = memory,
        )
    }
}
