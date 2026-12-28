package dev.axyl.launcher.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.axyl.launcher.Tuning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Fetches local weather from Open-Meteo after a single coarse/fine location fix. No API key and
 * no extra SDK; all network and location work runs off the main thread.
 */
class WeatherRepository(context: Context) {
    private val appContext = context.applicationContext

    var state by mutableStateOf(WeatherUiState())
        private set

    private var job: Job? = null
    private var lastAttemptElapsedMs: Long = 0L

    fun refresh(scope: CoroutineScope, force: Boolean = true) {
        val now = SystemClock.elapsedRealtime()
        if (!force && state.snapshot != null && lastAttemptElapsedMs > 0L &&
            now - lastAttemptElapsedMs < Tuning.WeatherMinRefreshGapMs
        ) {
            return
        }
        if (job?.isActive == true) return
        val previous = state
        lastAttemptElapsedMs = now
        state = previous.copy(loading = true, error = null)
        job = scope.launch {
            try {
                val coordinates = withContext(Dispatchers.IO) { LocationFetcher.current(appContext) }
                if (coordinates == null) {
                    state = previous.copy(loading = false, error = "Location unavailable")
                    return@launch
                }
                val snapshot = withContext(Dispatchers.IO) {
                    fetchOpenMeteo(coordinates.first, coordinates.second, System.currentTimeMillis())
                }
                state = WeatherUiState(loading = false, snapshot = snapshot, error = null)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: SecurityException) {
                state = previous.copy(loading = false, error = "Location permission needed")
            } catch (_: Exception) {
                state = previous.copy(loading = false, error = "Weather unavailable")
            }
        }
    }

    fun markPermissionMissing() {
        state = state.copy(loading = false, error = "Location permission needed")
    }

    /** Stops in-flight work and hides the error while retaining the last snapshot in memory. */
    fun clear() {
        job?.cancel()
        job = null
        lastAttemptElapsedMs = 0L
        state = WeatherUiState(snapshot = state.snapshot)
    }
}

private fun fetchOpenMeteo(latitude: Double, longitude: Double, nowMillis: Long): WeatherSnapshot {
    val url = URL(
        String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m,dew_point_2m" +
                "&hourly=temperature_2m,weather_code,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
                "&forecast_days=%d&timezone=auto",
            latitude,
            longitude,
            Tuning.TodayForecastDays,
        ),
    )
    val connection = url.openConnection() as HttpURLConnection
    connection.connectTimeout = Tuning.WeatherConnectTimeoutMs
    connection.readTimeout = Tuning.WeatherReadTimeoutMs
    connection.requestMethod = "GET"
    connection.setRequestProperty("Accept", "application/json")
    connection.setRequestProperty("User-Agent", "Axyl/0.1")
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("HTTP $code")
        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return WeatherMath.parseOpenMeteo(body, nowMillis) ?: throw IOException("Malformed weather")
    } finally {
        connection.disconnect()
    }
}

private object LocationFetcher {
    suspend fun current(context: Context): Pair<Double, Double>? {
        val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!coarse && !fine) throw SecurityException("Location permission missing")
        val manager = context.getSystemService(LocationManager::class.java) ?: return null

        val lastKnown = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        ).mapNotNull { provider ->
            try {
                manager.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }

        val now = System.currentTimeMillis()
        if (lastKnown != null && now - lastKnown.time in 0..Tuning.LocationMaxAgeMs) {
            return lastKnown.latitude to lastKnown.longitude
        }

        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).filter { provider ->
            try {
                manager.isProviderEnabled(provider)
            } catch (_: Exception) {
                false
            }
        }
        for (provider in providers) {
            val fresh = try {
                withTimeoutOrNull(Tuning.LocationTimeoutMs) {
                    requestSingle(context, manager, provider)
                }
            } catch (_: Exception) {
                null
            }
            if (fresh != null) return fresh.latitude to fresh.longitude
        }
        return lastKnown?.let { it.latitude to it.longitude }
    }

    private suspend fun requestSingle(
        context: Context,
        manager: LocationManager,
        provider: String,
    ): Location? = suspendCancellableCoroutine { continuation ->
        val cancellation = android.os.CancellationSignal()
        continuation.invokeOnCancellation { cancellation.cancel() }
        try {
            manager.getCurrentLocation(provider, cancellation, context.mainExecutor) { location ->
                if (continuation.isActive) continuation.resume(location)
            }
        } catch (_: SecurityException) {
            if (continuation.isActive) continuation.resume(null)
        } catch (_: Exception) {
            if (continuation.isActive) continuation.resume(null)
        }
    }
}
