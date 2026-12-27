package dev.axyl.launcher.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import dev.axyl.launcher.ClockFormatter
import dev.axyl.launcher.data.ClockHourFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId
import java.util.Locale

/**
 * The single time source for every clock surface. It follows the system minute broadcast,
 * reacts to manual time/time-zone/locale changes and observes the device 12/24-hour setting.
 * Broadcasts and the observer only exist between [start] and [stop].
 */
class ClockTimeSource(private val context: Context) {
    private val appContext = context.applicationContext
    private var hourFormat: ClockHourFormat = ClockHourFormat.System
    private val handler = Handler(Looper.getMainLooper())
    private var started = false

    private val _state = MutableStateFlow(currentState())
    val state: StateFlow<ClockTimeState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refresh()
        }
    }

    private val formatObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    fun start() {
        if (started) return
        started = true
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        appContext.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.TIME_12_24),
            false,
            formatObserver,
        )
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        try {
            appContext.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered with the process.
        }
        appContext.contentResolver.unregisterContentObserver(formatObserver)
    }

    fun setHourFormat(format: ClockHourFormat) {
        if (hourFormat == format) return
        hourFormat = format
        refresh()
    }

    /** Immediate refresh for resume or an explicit setting change; minute cadence stays broadcast-driven. */
    fun refresh() {
        val next = currentState()
        if (next != _state.value) _state.value = next
    }

    private fun currentState(): ClockTimeState {
        val now = System.currentTimeMillis()
        val is24 = ClockFormatter.is24Hour(appContext, hourFormat)
        return ClockTimeState(
            nowMillis = now,
            zone = ZoneId.systemDefault(),
            locale = Locale.getDefault(),
            is24Hour = is24,
        )
    }
}
