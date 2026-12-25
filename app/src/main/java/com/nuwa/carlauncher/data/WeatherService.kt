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
        private const val CACHE_TTL_MS = 25L * 60L * 1000L // 25 minutes
        private const val CONNECT_TIMEOUT_MS = 7000
        private const val READ_TIMEOUT_MS = 7000
    }

    fun getValidCachedWeather(nowMs: Long = System.currentTimeMillis()): WeatherDisplay? {
        val cached = prefs.getCachedWeather() ?: return null
        if (nowMs - cached.timestampMs > CACHE_TTL_MS) return null
        return WeatherDisplay(
            tempCelsius = cached.tempCelsius,
            conditionThai = WeatherFormatter.wmoCodeToThai(cached.weatherCode)
        )
    }

    suspend fun fetchIfNeeded(
        lat: Double,
        lon: Double,
        isOnline: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): WeatherDisplay? {
        val cached = getValidCachedWeather(nowMs)
        if (cached != null) return cached
        if (!isOnline) return null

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
                if (connection.responseCode !in 200..299) return@withContext null
                val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
                val parsed = WeatherFormatter.parseOpenMeteoResponse(body) ?: return@withContext null
                prefs.saveCachedWeather(parsed.first, parsed.second, nowMs)
                WeatherDisplay(
                    tempCelsius = parsed.first,
                    conditionThai = WeatherFormatter.wmoCodeToThai(parsed.second)
                )
            } catch (_: Exception) {
                null
            } finally {
                connection?.disconnect()
            }
        }
    }
}
