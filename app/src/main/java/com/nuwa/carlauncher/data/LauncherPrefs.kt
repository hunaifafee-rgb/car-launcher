package com.nuwa.carlauncher.data

import android.content.Context
import android.content.SharedPreferences

enum class LauncherThemeMode(val key: String, val labelThai: String) {
    AUTO("auto", "ธีม: อัตโนมัติ"),
    DAY("day", "ธีม: กลางวัน"),
    NIGHT("night", "ธีม: กลางคืน");

    fun next(): LauncherThemeMode = when (this) {
        AUTO -> DAY
        DAY -> NIGHT
        NIGHT -> AUTO
    }

    fun resolveDark(hourOfDay: Int): Boolean = when (this) {
        AUTO -> isNightHour(hourOfDay)
        DAY -> false
        NIGHT -> true
    }

    companion object {
        fun fromKey(key: String?): LauncherThemeMode =
            entries.firstOrNull { it.key == key } ?: AUTO

        fun isNightHour(hourOfDay: Int): Boolean = hourOfDay >= 18 || hourOfDay < 6
    }
}

data class CachedWeather(
    val tempCelsius: Int,
    val weatherCode: Int,
    val timestampMs: Long
)

object FavoriteSlotsCodec {
    const val SLOT_COUNT = 8
    private const val DELIM = "|"

    fun encode(slots: List<String?>): String {
        val normalized = MutableList(SLOT_COUNT) { idx ->
            slots.getOrNull(idx)?.trim().orEmpty()
        }
        return normalized.joinToString(DELIM)
    }

    fun decode(raw: String?): List<String?> {
        if (raw.isNullOrEmpty()) return List(SLOT_COUNT) { null }
        val parts = raw.split(DELIM)
        return List(SLOT_COUNT) { idx ->
            parts.getOrNull(idx)?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    fun moveSlotToFront(slots: List<String?>, fromIndex: Int): List<String?> {
        if (fromIndex !in 1 until SLOT_COUNT) return slots
        val item = slots.getOrNull(fromIndex) ?: return slots
        val mutable = MutableList(SLOT_COUNT) { idx -> slots.getOrNull(idx) }
        mutable.removeAt(fromIndex)
        mutable.add(0, item)
        return mutable
    }
}

object HiddenPackagesCodec {
    private const val DELIM = "|"

    fun encode(packages: Set<String>): String =
        packages.map { it.trim() }.filter { it.isNotEmpty() }.sorted().joinToString(DELIM)

    fun decode(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(DELIM).map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}

class LauncherPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isFavoritesInitialized(): Boolean = prefs.getBoolean(KEY_FAV_INIT, false)

    fun getFavoriteSlots(): List<String?> =
        FavoriteSlotsCodec.decode(prefs.getString(KEY_FAV_SLOTS, null))

    fun setFavoriteSlots(slots: List<String?>) {
        prefs.edit()
            .putString(KEY_FAV_SLOTS, FavoriteSlotsCodec.encode(slots))
            .putBoolean(KEY_FAV_INIT, true)
            .apply()
    }

    fun setFavoriteSlot(index: Int, packageName: String?) {
        if (index !in 0 until FavoriteSlotsCodec.SLOT_COUNT) return
        val current = getFavoriteSlots().toMutableList()
        current[index] = packageName?.takeIf { it.isNotBlank() }
        setFavoriteSlots(current)
    }

    fun moveFavoriteToFront(index: Int): List<String?> {
        val updated = FavoriteSlotsCodec.moveSlotToFront(getFavoriteSlots(), index)
        setFavoriteSlots(updated)
        return updated
    }

    fun isAutoPlayMusic(): Boolean = prefs.getBoolean(KEY_AUTO_PLAY, false)

    fun setAutoPlayMusic(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PLAY, enabled).apply()
    }

    fun getThemeMode(): LauncherThemeMode =
        LauncherThemeMode.fromKey(prefs.getString(KEY_THEME, LauncherThemeMode.AUTO.key))

    fun setThemeMode(mode: LauncherThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
    }

    fun getNavigationPackage(): String? =
        prefs.getString(KEY_NAV_PKG, null)?.takeIf { it.isNotBlank() }

    fun setNavigationPackage(packageName: String?) {
        prefs.edit().putString(KEY_NAV_PKG, packageName).apply()
    }

    fun getLastSeenVersionCode(): Int = prefs.getInt(KEY_LAST_SEEN_VERSION, 0)

    fun setLastSeenVersionCode(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_SEEN_VERSION, versionCode).apply()
    }

    fun getHiddenPackages(): Set<String> =
        HiddenPackagesCodec.decode(prefs.getString(KEY_HIDDEN_PKGS, null))

    fun setHiddenPackages(packages: Set<String>) {
        prefs.edit().putString(KEY_HIDDEN_PKGS, HiddenPackagesCodec.encode(packages)).apply()
    }

    fun getCachedWeather(): CachedWeather? {
        val ts = prefs.getLong(KEY_WEATHER_TS, 0L)
        if (ts <= 0L) return null
        val temp = prefs.getInt(KEY_WEATHER_TEMP, Int.MIN_VALUE)
        val code = prefs.getInt(KEY_WEATHER_CODE, -1)
        if (temp == Int.MIN_VALUE || code < 0) return null
        return CachedWeather(tempCelsius = temp, weatherCode = code, timestampMs = ts)
    }

    fun saveCachedWeather(tempCelsius: Int, weatherCode: Int, timestampMs: Long) {
        prefs.edit()
            .putInt(KEY_WEATHER_TEMP, tempCelsius)
            .putInt(KEY_WEATHER_CODE, weatherCode)
            .putLong(KEY_WEATHER_TS, timestampMs)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "nuwa_car_launcher_prefs"
        private const val KEY_FAV_INIT = "favorites_initialized"
        private const val KEY_FAV_SLOTS = "favorite_slots"
        private const val KEY_AUTO_PLAY = "auto_play_music"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_NAV_PKG = "nav_app_package"
        private const val KEY_LAST_SEEN_VERSION = "last_seen_version_code"
        private const val KEY_HIDDEN_PKGS = "hidden_packages"
        private const val KEY_WEATHER_TEMP = "weather_temp"
        private const val KEY_WEATHER_CODE = "weather_code"
        private const val KEY_WEATHER_TS = "weather_timestamp"
    }
}
