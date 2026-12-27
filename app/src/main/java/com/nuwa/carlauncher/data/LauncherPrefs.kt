package com.nuwa.carlauncher.data

import android.content.Context
import android.content.SharedPreferences
import com.nuwa.carlauncher.media.ToneStore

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

object SpeedAlert {
    val PRESET_LIMITS_KMH = listOf(0, 80, 90, 100, 120)

    fun isOverSpeedLimit(speedKmh: Int?, limitKmh: Int): Boolean {
        if (limitKmh <= 0 || speedKmh == null) return false
        return speedKmh > limitKmh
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
        prefs.getString(KEY_NAV_PACKAGE, null)?.takeIf { it.isNotBlank() }

    fun setNavigationPackage(packageName: String?) {
        prefs.edit().putString(KEY_NAV_PACKAGE, packageName).apply()
    }

    var preferredYoutubePackage: String?
        get() = prefs.getString(KEY_PREFERRED_YOUTUBE, null)?.takeIf { it.isNotBlank() }
        set(value) {
            val clean = value?.trim()?.takeIf { it.isNotEmpty() }
            if (clean == null) prefs.edit().remove(KEY_PREFERRED_YOUTUBE).apply()
            else prefs.edit().putString(KEY_PREFERRED_YOUTUBE, clean).apply()
        }

    fun getHiddenPackages(): Set<String> =
        HiddenPackagesCodec.decode(prefs.getString(KEY_HIDDEN_PACKAGES, null))

    fun setHiddenPackages(packages: Set<String>) {
        prefs.edit().putString(KEY_HIDDEN_PACKAGES, HiddenPackagesCodec.encode(packages)).apply()
    }

    fun toggleHiddenPackage(packageName: String): Set<String> {
        val clean = packageName.trim()
        if (clean.isEmpty()) return getHiddenPackages()
        val current = getHiddenPackages().toMutableSet()
        if (!current.add(clean)) {
            current.remove(clean)
        }
        setHiddenPackages(current)
        return current
    }

    fun addHiddenPackages(packages: Collection<String>): Set<String> {
        val current = getHiddenPackages().toMutableSet()
        packages.map { it.trim() }.filter { it.isNotEmpty() }.forEach { current.add(it) }
        setHiddenPackages(current)
        return current
    }

    fun getLastSeenVersionCode(): Int = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)

    fun setLastSeenVersionCode(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, versionCode).apply()
    }

    fun getNightDimmerPercent(): Int = prefs.getInt(KEY_NIGHT_DIMMER_PERCENT, 0).coerceIn(0, MAX_DIMMER_PERCENT)

    fun setNightDimmerPercent(percent: Int) {
        prefs.edit().putInt(KEY_NIGHT_DIMMER_PERCENT, percent.coerceIn(0, MAX_DIMMER_PERCENT)).apply()
    }

    fun getSpeedAlertLimitKmh(): Int = prefs.getInt(KEY_SPEED_ALERT_LIMIT_KMH, 0).coerceIn(0, MAX_SPEED_LIMIT_KMH)

    fun setSpeedAlertLimitKmh(limitKmh: Int) {
        prefs.edit().putInt(KEY_SPEED_ALERT_LIMIT_KMH, limitKmh.coerceIn(0, MAX_SPEED_LIMIT_KMH)).apply()
    }

    val toneStore = object : ToneStore {
        override fun get(key: String): String? = prefs.getString(key, null)
        override fun put(key: String, value: String?) = prefs.edit().putString(key, value).apply()
    }

    var driveModeAuto: Boolean
        get() = prefs.getBoolean(KEY_DRIVE_MODE_AUTO, true)
        set(value) = prefs.edit().putBoolean(KEY_DRIVE_MODE_AUTO, value).apply()

    var speedVolumeLevel: SpeedVolumeLevel
        get() = SpeedVolumeLevel.fromKey(prefs.getString(KEY_SPEED_VOLUME, null))
        set(value) = prefs.edit().putString(KEY_SPEED_VOLUME, value.key).apply()

    /** Volume steps currently added by speed, so a power cut cannot leave them behind. */
    var speedVolumeState: String?
        get() = prefs.getString(KEY_SPEED_VOLUME_STATE, null)
        set(value) = prefs.edit().putString(KEY_SPEED_VOLUME_STATE, value).apply()

    /** Not part of the settings backup: it depends on this particular head unit. */
    var volumeViaMcu: Boolean
        get() = prefs.getBoolean(KEY_VOLUME_VIA_MCU, false)
        set(value) = prefs.edit().putBoolean(KEY_VOLUME_VIA_MCU, value).apply()

    /** Not part of the settings backup: it is a place the driver has been. */
    var carSpot: CarSpot?
        get() = CarSpot.decode(prefs.getString(KEY_CAR_SPOT, null))
        set(value) = prefs.edit().putString(KEY_CAR_SPOT, value?.encode()).apply()

    fun isAutoCheckUpdates(): Boolean = prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true)

    fun setAutoCheckUpdates(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, enabled).apply()
    }

    fun isAutoDownloadWifi(): Boolean = prefs.getBoolean(KEY_AUTO_DOWNLOAD_WIFI, true)

    fun setAutoDownloadWifi(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_WIFI, enabled).apply()
    }

    fun getLastUpdateCheckMs(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)

    fun setLastUpdateCheckMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_MS, timestampMs).apply()
    }

    fun getDismissedUpdateVersionCode(): Int = prefs.getInt(KEY_DISMISSED_UPDATE_VERSION_CODE, 0)

    fun setDismissedUpdateVersionCode(versionCode: Int) {
        prefs.edit().putInt(KEY_DISMISSED_UPDATE_VERSION_CODE, versionCode).apply()
    }

    /** Version whose silent installation was already tried. */
    var silentInstallTried: Int
        get() = prefs.getInt(KEY_SILENT_INSTALL_TRIED, 0)
        // Installing ends this process, so the value must be on disk first.
        set(value) { prefs.edit().putInt(KEY_SILENT_INSTALL_TRIED, value).commit() }

    /** Version whose confirmation screen was already opened automatically. */
    var promptInstallTried: Int
        get() = prefs.getInt(KEY_PROMPT_INSTALL_TRIED, 0)
        set(value) { prefs.edit().putInt(KEY_PROMPT_INSTALL_TRIED, value).commit() }

    fun getReadyApkVersionCode(): Int = prefs.getInt(KEY_READY_APK_VERSION_CODE, 0)

    fun getReadyApkFileName(): String? =
        prefs.getString(KEY_READY_APK_FILE_NAME, null)?.takeIf { it.isNotBlank() }

    fun setReadyApk(versionCode: Int, fileName: String?) {
        prefs.edit()
            .putInt(KEY_READY_APK_VERSION_CODE, versionCode)
            .putString(KEY_READY_APK_FILE_NAME, fileName)
            .apply()
    }

    fun getCachedWeather(): CachedWeather? {
        if (!prefs.contains(KEY_WEATHER_TS)) return null
        val ts = prefs.getLong(KEY_WEATHER_TS, 0L)
        if (ts <= 0L) return null
        return CachedWeather(
            tempCelsius = prefs.getInt(KEY_WEATHER_TEMP, 0),
            weatherCode = prefs.getInt(KEY_WEATHER_CODE, -1),
            timestampMs = ts
        )
    }

    fun saveCachedWeather(tempCelsius: Int, weatherCode: Int, timestampMs: Long) = setCachedWeather(CachedWeather(tempCelsius, weatherCode, timestampMs))

    fun setCachedWeather(weather: CachedWeather) {
        prefs.edit()
            .putInt(KEY_WEATHER_TEMP, weather.tempCelsius)
            .putInt(KEY_WEATHER_CODE, weather.weatherCode)
            .putLong(KEY_WEATHER_TS, weather.timestampMs)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "car_launcher_prefs"
        const val MAX_DIMMER_PERCENT = 60
        const val MAX_SPEED_LIMIT_KMH = 240

        private const val KEY_FAV_INIT = "fav_init_v1"
        private const val KEY_FAV_SLOTS = "fav_slots"
        private const val KEY_AUTO_PLAY = "auto_play_music"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_NAV_PACKAGE = "nav_package"
        private const val KEY_PREFERRED_YOUTUBE = "preferred_youtube_package"
        private const val KEY_HIDDEN_PACKAGES = "hidden_packages"
        private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        private const val KEY_NIGHT_DIMMER_PERCENT = "night_dimmer_percent"
        private const val KEY_SPEED_ALERT_LIMIT_KMH = "speed_alert_limit_kmh"
        private const val KEY_DRIVE_MODE_AUTO = "drive_mode_auto"
        private const val KEY_SPEED_VOLUME = "speed_volume"
        private const val KEY_SPEED_VOLUME_STATE = "speed_volume_state"
        private const val KEY_VOLUME_VIA_MCU = "volume_via_mcu"
        private const val KEY_CAR_SPOT = "car_spot"
        private const val KEY_SILENT_INSTALL_TRIED = "silent_install_tried"
        private const val KEY_PROMPT_INSTALL_TRIED = "prompt_install_tried"
        private const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
        private const val KEY_AUTO_DOWNLOAD_WIFI = "auto_download_wifi"
        private const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"
        private const val KEY_DISMISSED_UPDATE_VERSION_CODE = "dismissed_update_version_code"
        private const val KEY_READY_APK_VERSION_CODE = "ready_apk_version_code"
        private const val KEY_READY_APK_FILE_NAME = "ready_apk_file_name"
        private const val KEY_WEATHER_TEMP = "weather_temp"
        private const val KEY_WEATHER_CODE = "weather_code"
        private const val KEY_WEATHER_TS = "weather_ts"
    }
}
