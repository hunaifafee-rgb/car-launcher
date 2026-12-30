package com.nuwa.carlauncher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

data class WeatherDisplay(
    val tempCelsius: Int,
    val conditionThai: String
) {
    fun format(): String = "${tempCelsius}° $conditionThai"
}

object WeatherFormatter {
    fun wmoCodeToThai(code: Int): String = when (code) {
        0 -> "แจ่มใส"
        1, 2 -> "มีเมฆบางส่วน"
        3 -> "มีเมฆ"
        45, 48 -> "มีหมอก"
        51, 53, 55, 56, 57 -> "ฝนปรอย"
        61, 63, 66, 80, 81 -> "ฝนตก"
        65, 67, 82 -> "ฝนตกหนัก"
        71, 73, 75, 77, 85, 86 -> "หิมะ"
        95, 96, 99 -> "พายุฝน"
        else -> "มีเมฆ"
    }

    fun parseOpenMeteoResponse(jsonBody: String): Pair<Int, Int>? {
        return try {
            val root = JSONObject(jsonBody)
            val current = root.optJSONObject("current") ?: return null
            if (!current.has("temperature_2m") || !current.has("weather_code")) return null
            val temp = current.getDouble("temperature_2m").roundToInt()
            val code = current.getInt("weather_code")
            temp to code
        } catch (_: Exception) {
            null
        }
    }
}

class WeatherService(private val prefs: LauncherPrefs) {
    companion object {
        private const val CACHE_TTL_MS = WeatherCachePolicy.DEFAULT_TTL_MS // 25 minutes
        private const val CONNECT_TIMEOUT_MS = 7000
        private const val READ_TIMEOUT_MS = 7000
        private const val BACKOFF_BASE_MS = 30_000L
        private const val BACKOFF_MAX_MS = 10 * 60_000L
    }

    @Volatile private var memDisplay: WeatherDisplay? = null
    @Volatile private var memTimestampMs: Long? = null
    @Volatile private var memLat: Double? = null
    @Volatile private var memLon: Double? = null
    private val backoff = BackoffPolicy(BACKOFF_BASE_MS, BACKOFF_MAX_MS)

    fun resetBackoff() {
        backoff.reset()
    }

    fun getValidCachedWeather(nowMs: Long = System.currentTimeMillis()): WeatherDisplay? {
        val mDisp = memDisplay
        val mTs = memTimestampMs
        if (mDisp != null && mTs != null && nowMs - mTs <= CACHE_TTL_MS) {
            return mDisp
        }
        val cached = prefs.getCachedWeather() ?: return null
        if (nowMs - cached.timestampMs > CACHE_TTL_MS) return null
        val display = WeatherDisplay(
            tempCelsius = cached.tempCelsius,
            conditionThai = WeatherFormatter.wmoCodeToThai(cached.weatherCode)
        )
        memDisplay = display
        memTimestampMs = cached.timestampMs
        return display
    }

    /** Returns last known weather even if stale, so offline trips still show the latest reading. */
    fun getLastKnownWeather(): WeatherDisplay? {
        memDisplay?.let { return it }
        val cached = prefs.getCachedWeather() ?: return null
        val display = WeatherDisplay(
            tempCelsius = cached.tempCelsius,
            conditionThai = WeatherFormatter.wmoCodeToThai(cached.weatherCode)
        )
        memDisplay = display
        memTimestampMs = cached.timestampMs
        return display
    }

    /** Fast pure-memory gate called from GPS callbacks to avoid coroutine/SharedPrefs churn. */
    fun shouldAttemptFetch(
        lat: Double,
        lon: Double,
        isOnline: Boolean,
        nowWallMs: Long = System.currentTimeMillis(),
        nowElapsedMs: Long
    ): Boolean {
        if (!isOnline) return false
        if (!backoff.canAttempt(nowElapsedMs)) return false
        return WeatherCachePolicy.shouldFetch(
            cachedAtMs = memTimestampMs,
            cachedLat = memLat,
            cachedLon = memLon,
            lat = lat,
            lon = lon,
            nowMs = nowWallMs,
            ttlMs = CACHE_TTL_MS
        )
    }

    suspend fun fetchIfNeeded(
        lat: Double,
        lon: Double,
        isOnline: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        nowElapsedMs: Long = nowMs
    ): WeatherDisplay? {
        val cached = getValidCachedWeather(nowMs)
        val needFetch = WeatherCachePolicy.shouldFetch(
            cachedAtMs = memTimestampMs,
            cachedLat = memLat,
            cachedLon = memLon,
            lat = lat,
            lon = lon,
            nowMs = nowMs,
            ttlMs = CACHE_TTL_MS
        )
        if (cached != null && !needFetch) return cached
        if (!isOnline) return cached ?: getLastKnownWeather()
        if (!backoff.canAttempt(nowElapsedMs)) return cached

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val urlStr = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code&timezone=auto",
                    lat,
                    lon
                )
                connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/json")
                }
                if (connection.responseCode !in 200..299) {
                    backoff.recordFailure(nowElapsedMs)
                    return@withContext cached
                }
                val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
                val parsed = WeatherFormatter.parseOpenMeteoResponse(body)
                if (parsed == null) {
                    backoff.recordFailure(nowElapsedMs)
                    return@withContext cached
                }
                prefs.saveCachedWeather(parsed.first, parsed.second, nowMs)
                val display = WeatherDisplay(
                    tempCelsius = parsed.first,
                    conditionThai = WeatherFormatter.wmoCodeToThai(parsed.second)
                )
                memDisplay = display
                memTimestampMs = nowMs
                memLat = lat
                memLon = lon
                backoff.recordSuccess()
                display
            } catch (_: Exception) {
                backoff.recordFailure(nowElapsedMs)
                cached
            } finally {
                connection?.disconnect()
            }
        }
    }
}
