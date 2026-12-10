package com.example.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    SNOW,
    THUNDER,
    UNKNOWN,
}

data class WeatherState(
    val isLoading: Boolean = false,
    val temperatureText: String = "--",
    val conditionText: String = "Tap to load weather",
    val condition: WeatherCondition = WeatherCondition.UNKNOWN,
    val locationName: String = "",
    val updatedAtMs: Long = 0L,
)

class WeatherRepository(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLocationProbe: () -> Unit,
) {
    private val _weather = MutableStateFlow(WeatherState())
    val weather: StateFlow<WeatherState> = _weather.asStateFlow()

    private var fetchJob: Job? = null

    fun refreshIfNeeded(force: Boolean = false) {
        val current = _weather.value
        val stale = System.currentTimeMillis() - current.updatedAtMs > 10 * 60_000L
        if (!force && current.updatedAtMs > 0L && !stale) return
        if (fetchJob?.isActive == true && !force) return

        fetchJob?.cancel()
        fetchJob = scope.launch {
            _weather.update { it.copy(isLoading = true) }
            val result = withContext(Dispatchers.IO) { fetchLiveWeather() }
            if (result != null) {
                _weather.value = result
            } else {
                _weather.update {
                    if (it.updatedAtMs == 0L) {
                        it.copy(
                            isLoading = false,
                            conditionText = "Weather unavailable",
                        )
                    } else {
                        it.copy(isLoading = false)
                    }
                }
            }
        }
    }

    private fun fetchLiveWeather(): WeatherState? {
        val deviceCoord = resolveDeviceCoarseLocation()
        val coords = if (deviceCoord != null) {
            Triple(deviceCoord.first, deviceCoord.second, resolveCityName(deviceCoord.first, deviceCoord.second))
        } else {
            fetchApproxIpLocation() ?: return null
        }

        val (lat, lon, city) = coords
        val useFahrenheit = Locale.getDefault().country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")
        val unitParam = if (useFahrenheit) "fahrenheit" else "celsius"
        val unitLabel = if (useFahrenheit) "F" else "C"

        val weatherUrl =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&temperature_unit=$unitParam"
        val body = httpGet(weatherUrl) ?: return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val current = json.optJSONObject("current") ?: return null
        val temp = current.optDouble("temperature_2m", Double.NaN)
        if (temp.isNaN()) return null
        val code = current.optInt("weather_code", -1)
        val (cond, label) = mapWmoCode(code)

        return WeatherState(
            isLoading = false,
            temperatureText = "${temp.roundToInt()}°$unitLabel",
            conditionText = label,
            condition = cond,
            locationName = city,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    private fun resolveDeviceCoarseLocation(): Pair<Double, Double>? {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCoarse && !hasFine) return null

        onLocationProbe()
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER,
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        return best?.let { it.latitude to it.longitude }
    }

    @Suppress("DEPRECATION")
    private fun resolveCityName(lat: Double, lon: Double): String {
        return runCatching {
            if (!Geocoder.isPresent()) return@runCatching ""
            val list = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)
            val addr = list?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: ""
        }.getOrDefault("")
    }

    private fun fetchApproxIpLocation(): Triple<Double, Double, String>? {
        val raw = httpGet("https://get.geojs.io/v1/ip/geo.json") ?: return null
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val lat = json.optString("latitude").toDoubleOrNull() ?: return null
        val lon = json.optString("longitude").toDoubleOrNull() ?: return null
        val city = json.optString("city").ifBlank { json.optString("region") }
        return Triple(lat, lon, city)
    }

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun mapWmoCode(code: Int): Pair<WeatherCondition, String> = when (code) {
        0 -> WeatherCondition.CLEAR to "Clear sky"
        1, 2 -> WeatherCondition.PARTLY_CLOUDY to "Partly cloudy"
        3 -> WeatherCondition.CLOUDY to "Cloudy"
        45, 48 -> WeatherCondition.FOG to "Foggy"
        51, 53, 55, 56, 57 -> WeatherCondition.DRIZZLE to "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAIN to "Rain"
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW to "Snow"
        95, 96, 99 -> WeatherCondition.THUNDER to "Thunderstorm"
        else -> WeatherCondition.CLOUDY to "Cloudy"
    }
}
