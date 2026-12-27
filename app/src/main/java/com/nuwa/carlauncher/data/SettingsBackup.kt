package com.nuwa.carlauncher.data

import org.json.JSONArray
import org.json.JSONObject

data class LauncherBackupData(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersionName: String = "1.4.0",
    val favoriteSlots: List<String?> = List(FavoriteSlotsCodec.SLOT_COUNT) { null },
    val hiddenPackages: Set<String> = emptySet(),
    val themeMode: LauncherThemeMode = LauncherThemeMode.AUTO,
    val autoPlayMusic: Boolean = false,
    val navPackage: String? = null,
    val nightDimmerPercent: Int = 0,
    val speedAlertLimitKmh: Int = 0,
    val autoCheckUpdates: Boolean = true,
    val autoDownloadWifi: Boolean = true,
    val preferredYoutubePackage: String? = null,
    val driveModeAuto: Boolean = true,
    val speedVolumeLevel: SpeedVolumeLevel = SpeedVolumeLevel.OFF
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/**
 * Pure JSON serializer/deserializer for Car Launcher settings backup & restore
 * via Android Storage Access Framework (zero storage permissions needed).
 */
object SettingsBackup {

    fun fromPrefs(prefs: LauncherPrefs, appVersionName: String): LauncherBackupData =
        LauncherBackupData(
            schemaVersion = LauncherBackupData.CURRENT_SCHEMA_VERSION,
            appVersionName = appVersionName,
            favoriteSlots = prefs.getFavoriteSlots(),
            hiddenPackages = prefs.getHiddenPackages(),
            themeMode = prefs.getThemeMode(),
            autoPlayMusic = prefs.isAutoPlayMusic(),
            navPackage = prefs.getNavigationPackage(),
            nightDimmerPercent = prefs.getNightDimmerPercent(),
            speedAlertLimitKmh = prefs.getSpeedAlertLimitKmh(),
            autoCheckUpdates = prefs.isAutoCheckUpdates(),
            autoDownloadWifi = prefs.isAutoDownloadWifi(),
            preferredYoutubePackage = prefs.preferredYoutubePackage,
            driveModeAuto = prefs.driveModeAuto,
            speedVolumeLevel = prefs.speedVolumeLevel
        )

    fun applyToPrefs(prefs: LauncherPrefs, data: LauncherBackupData) {
        prefs.setFavoriteSlots(data.favoriteSlots)
        prefs.setHiddenPackages(data.hiddenPackages)
        prefs.setThemeMode(data.themeMode)
        prefs.setAutoPlayMusic(data.autoPlayMusic)
        prefs.setNavigationPackage(data.navPackage)
        prefs.setNightDimmerPercent(data.nightDimmerPercent)
        prefs.setSpeedAlertLimitKmh(data.speedAlertLimitKmh)
        prefs.setAutoCheckUpdates(data.autoCheckUpdates)
        prefs.setAutoDownloadWifi(data.autoDownloadWifi)
        prefs.preferredYoutubePackage = data.preferredYoutubePackage
        prefs.driveModeAuto = data.driveModeAuto
        prefs.speedVolumeLevel = data.speedVolumeLevel
    }

    fun encode(data: LauncherBackupData): String {
        val root = JSONObject()
        root.put("format", "nuwa-carlauncher-backup")
        root.put("schemaVersion", data.schemaVersion)
        root.put("appVersionName", data.appVersionName)

        val favArr = JSONArray()
        for (i in 0 until FavoriteSlotsCodec.SLOT_COUNT) {
            val pkg = data.favoriteSlots.getOrNull(i)?.trim()?.takeIf { it.isNotEmpty() }
            if (pkg != null) favArr.put(pkg) else favArr.put(JSONObject.NULL)
        }
        root.put("favoriteSlots", favArr)

        val hiddenArr = JSONArray()
        data.hiddenPackages.map { it.trim() }.filter { it.isNotEmpty() }.sorted().forEach {
            hiddenArr.put(it)
        }
        root.put("hiddenPackages", hiddenArr)

        root.put("themeMode", data.themeMode.key)
        root.put("autoPlayMusic", data.autoPlayMusic)
        if (!data.navPackage.isNullOrBlank()) {
            root.put("navPackage", data.navPackage.trim())
        } else {
            root.put("navPackage", JSONObject.NULL)
        }
        root.put("nightDimmerPercent", data.nightDimmerPercent.coerceIn(0, LauncherPrefs.MAX_DIMMER_PERCENT))
        root.put("speedAlertLimitKmh", data.speedAlertLimitKmh.coerceIn(0, LauncherPrefs.MAX_SPEED_LIMIT_KMH))
        root.put("autoCheckUpdates", data.autoCheckUpdates)
        root.put("autoDownloadWifi", data.autoDownloadWifi)
        root.put("preferredYoutubePackage", data.preferredYoutubePackage?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        root.put("driveModeAuto", data.driveModeAuto)
        root.put("speedVolume", data.speedVolumeLevel.key)
        return root.toString(2)
    }

    /** Returns null when [rawJson] is invalid, corrupt, or not a Car Launcher backup. */
    fun decode(rawJson: String): LauncherBackupData? {
        if (rawJson.isBlank()) return null
        return try {
            val root = JSONObject(rawJson.trim())
            val format = root.optString("format", "")
            val hasKnownKeys = root.has("favoriteSlots") || root.has("hiddenPackages") || root.has("themeMode")
            if (format.isNotEmpty() && format != "nuwa-carlauncher-backup") return null
            if (format.isEmpty() && !hasKnownKeys) return null

            val schemaVersion = root.optInt("schemaVersion", LauncherBackupData.CURRENT_SCHEMA_VERSION)
            if (schemaVersion <= 0) return null

            val favArr = root.optJSONArray("favoriteSlots")
            val favoriteSlots = List(FavoriteSlotsCodec.SLOT_COUNT) { idx ->
                if (favArr != null && idx < favArr.length() && !favArr.isNull(idx)) {
                    favArr.optString(idx, "").trim().takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            }

            val hiddenArr = root.optJSONArray("hiddenPackages")
            val hiddenPackages = buildSet {
                if (hiddenArr != null) {
                    for (i in 0 until hiddenArr.length()) {
                        if (!hiddenArr.isNull(i)) {
                            val pkg = hiddenArr.optString(i, "").trim()
                            if (pkg.isNotEmpty()) add(pkg)
                        }
                    }
                }
            }

            val themeMode = LauncherThemeMode.fromKey(root.optString("themeMode", LauncherThemeMode.AUTO.key))
            val autoPlayMusic = root.optBoolean("autoPlayMusic", false)
            val navPackage = if (root.isNull("navPackage")) {
                null
            } else {
                root.optString("navPackage", "").trim().takeIf { it.isNotEmpty() }
            }
            val dimmer = root.optInt("nightDimmerPercent", 0)
                .coerceIn(0, LauncherPrefs.MAX_DIMMER_PERCENT)
            val speedLimit = root.optInt("speedAlertLimitKmh", 0)
                .coerceIn(0, LauncherPrefs.MAX_SPEED_LIMIT_KMH)
            val autoCheck = root.optBoolean("autoCheckUpdates", true)
            val autoWifi = root.optBoolean("autoDownloadWifi", true)

            LauncherBackupData(
                schemaVersion = schemaVersion,
                appVersionName = root.optString("appVersionName", "1.4.0"),
                favoriteSlots = favoriteSlots,
                hiddenPackages = hiddenPackages,
                themeMode = themeMode,
                autoPlayMusic = autoPlayMusic,
                navPackage = navPackage,
                nightDimmerPercent = dimmer,
                speedAlertLimitKmh = speedLimit,
                autoCheckUpdates = autoCheck,
                autoDownloadWifi = autoWifi,
                preferredYoutubePackage = if (root.isNull("preferredYoutubePackage")) null
                    else root.optString("preferredYoutubePackage", "").trim().takeIf { it.isNotEmpty() },
                driveModeAuto = root.optBoolean("driveModeAuto", true),
                speedVolumeLevel = SpeedVolumeLevel.fromKey(root.optString("speedVolume", ""))
            )
        } catch (_: Exception) {
            null
        }
    }
}
