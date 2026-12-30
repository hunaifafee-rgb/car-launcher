package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.DashboardFormatters
import com.nuwa.carlauncher.data.FavoriteSlotsCodec
import com.nuwa.carlauncher.data.HiddenPackagesCodec
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.LauncherThemeMode
import com.nuwa.carlauncher.data.LauncherBackupData
import com.nuwa.carlauncher.data.SettingsBackup
import com.nuwa.carlauncher.data.SmartShortcuts
import com.nuwa.carlauncher.data.SpeedAlert
import com.nuwa.carlauncher.data.WeatherFormatter
import com.nuwa.carlauncher.data.WhatsNew
import com.nuwa.carlauncher.media.MediaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LauncherLogicTest {

    @Test
    fun weatherCodeMappingReturnsThai() {
        assertEquals("แจ่มใส", WeatherFormatter.wmoCodeToThai(0))
        assertEquals("มีเมฆบางส่วน", WeatherFormatter.wmoCodeToThai(2))
        assertEquals("มีเมฆ", WeatherFormatter.wmoCodeToThai(3))
        assertEquals("ฝนตก", WeatherFormatter.wmoCodeToThai(61))
        assertEquals("พายุฝน", WeatherFormatter.wmoCodeToThai(95))
    }

    @Test
    fun speedFormattingHandlesNullNegativeAndValid() {
        assertEquals("— กม./ชม.", DashboardFormatters.formatSpeedKmh(null))
        assertEquals("— กม./ชม.", DashboardFormatters.formatSpeedKmh(-1f))
        assertEquals("0 กม./ชม.", DashboardFormatters.formatSpeedKmh(0f))
        assertEquals("42 กม./ชม.", DashboardFormatters.formatSpeedKmh(42f / 3.6f))
    }

    @Test
    fun thaiDateAndClockFormatCorrectly() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 14, 25, 0)
        }
        assertEquals("14:25", DashboardFormatters.formatClock(cal))
        assertEquals("วันศุกร์ 25 ธันวาคม", DashboardFormatters.formatThaiDate(cal))
    }

    @Test
    fun favoriteSlotsCodecRoundTripsAndMovesToFront() {
        val slots = listOf("pkg.a", null, "pkg.c", "pkg.d", null, null, "pkg.g", null)
        val encoded = FavoriteSlotsCodec.encode(slots)
        val decoded = FavoriteSlotsCodec.decode(encoded)
        assertEquals(slots, decoded)

        val moved = FavoriteSlotsCodec.moveSlotToFront(decoded, 2)
        assertEquals("pkg.c", moved[0])
        assertEquals("pkg.a", moved[1])
        assertEquals(null, moved[2])
        assertEquals("pkg.d", moved[3])
    }

    @Test
    fun autoThemeModeResolvesNightBetween18And06() {
        assertTrue(LauncherThemeMode.AUTO.resolveDark(18))
        assertTrue(LauncherThemeMode.AUTO.resolveDark(23))
        assertTrue(LauncherThemeMode.AUTO.resolveDark(5))
        assertFalse(LauncherThemeMode.AUTO.resolveDark(6))
        assertFalse(LauncherThemeMode.AUTO.resolveDark(14))
        assertFalse(LauncherThemeMode.DAY.resolveDark(22))
        assertTrue(LauncherThemeMode.NIGHT.resolveDark(12))
    }

    @Test
    fun whatsNewShowsOnFreshInstallAndUpgradeOnly() {
        assertTrue(WhatsNew.shouldShowWhatsNew(lastSeenVersionCode = 0, currentVersionCode = 5))
        assertTrue(WhatsNew.shouldShowWhatsNew(lastSeenVersionCode = 4, currentVersionCode = 5))
        assertFalse(WhatsNew.shouldShowWhatsNew(lastSeenVersionCode = 5, currentVersionCode = 5))
        assertFalse(WhatsNew.shouldShowWhatsNew(lastSeenVersionCode = 6, currentVersionCode = 5))
        assertFalse(WhatsNew.shouldShowWhatsNew(lastSeenVersionCode = 0, currentVersionCode = 0))
        assertEquals(11, WhatsNew.CURRENT_RELEASE.versionCode)
        assertEquals("1.6.3-rollback", WhatsNew.CURRENT_RELEASE.versionName)
        assertTrue(WhatsNew.CURRENT_RELEASE.highlights.isNotEmpty())
    }

    @Test
    fun smartShortcutsYoutubePriorityOrder() {
        val yt = InstalledApp("com.google.android.youtube", "YouTube")
        val pureTuber = InstalledApp("free.tube.premium.advanced.tuber", "Pure Tuber")
        val libreTube = InstalledApp("com.github.libretube", "LibreTube")
        val pipePipe = InstalledApp("InfinityLoop1308.NewPipeEnhanced", "PipePipe")
        val newPipe = InstalledApp("org.schabi.newpipe", "NewPipe")
        val ytMusic = InstalledApp("com.google.android.apps.youtube.music", "YT Music")

        assertEquals(pureTuber, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(yt, libreTube, pipePipe, newPipe, pureTuber, ytMusic)))
        assertEquals(newPipe, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(yt, libreTube, pipePipe, newPipe, ytMusic)))
        assertEquals(pipePipe, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(yt, libreTube, pipePipe, ytMusic)))
        assertEquals(libreTube, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(yt, libreTube, ytMusic)))
        assertEquals(yt, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(yt, ytMusic)))
        assertNull(SmartShortcuts.resolveAdFreeYoutubeApp(listOf(ytMusic)))
    }

    @Test
    fun smartShortcutsYoutubeLabelFallback() {
        val clonePure = InstalledApp("com.vendor.customvideo", "Pure Tuber Lite")
        val cloneNewPipe = InstalledApp("com.vendor.np", "NewPipe Car")
        assertEquals(clonePure, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(cloneNewPipe, clonePure)))
        assertEquals(cloneNewPipe, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(cloneNewPipe)))
        assertEquals(clonePure, SmartShortcuts.resolveAdFreeYoutubeApp(listOf(clonePure)))
    }

    @Test
    fun smartShortcutsDetectsMultipleHeadUnitEqualizerApps() {
        val apps = listOf(
            InstalledApp("com.google.android.apps.maps", "Maps"),
            InstalledApp("com.tw.eq", "อีควอไลเซอร์"),
            InstalledApp("com.vendor.echoeq", "Echo EQ"),
            InstalledApp("com.android.settings", "การตั้งค่า")
        )
        val eqApps = SmartShortcuts.findEqualizerApps(apps)
        assertEquals(2, eqApps.size)
        assertTrue(eqApps.any { it.label == "อีควอไลเซอร์" })
        assertTrue(eqApps.any { it.label == "Echo EQ" })
    }

    @Test
    fun hiddenAppsCodecFilterToggleAndStaleCountWorkCleanly() {
        val apps = listOf(
            InstalledApp("com.a.maps", "Maps"),
            InstalledApp("com.vendor.mcu", "อัพเกรด MCU"),
            InstalledApp("com.vendor.can", "อัพเกรดCAN")
        )
        val hidden = SmartShortcuts.toggleHiddenPackage(emptySet(), "com.vendor.mcu")
        val hiddenWithStale = hidden + "com.uninstalled.stale"

        val encoded = HiddenPackagesCodec.encode(hiddenWithStale)
        assertEquals(hiddenWithStale, HiddenPackagesCodec.decode(encoded))

        // Only counts actually installed hidden apps (ignores uninstalled stale pkg)
        assertEquals(1, SmartShortcuts.countInstalledHidden(apps, hiddenWithStale))

        val visible = SmartShortcuts.filterDrawerApps(apps, hiddenWithStale, showHiddenOnly = false)
        assertEquals(2, visible.size)
        assertFalse(visible.any { it.packageName == "com.vendor.mcu" })

        val hiddenList = SmartShortcuts.filterDrawerApps(apps, hiddenWithStale, showHiddenOnly = true)
        assertEquals(1, hiddenList.size)
        assertEquals("com.vendor.mcu", hiddenList[0].packageName)

        val restored = SmartShortcuts.toggleHiddenPackage(hidden, "com.vendor.mcu")
        assertTrue(restored.isEmpty())
    }

    @Test
    fun musicDisplayPreventsDuplicateBluetoothBadgeAndTitle() {
        val dupState = MediaUiState(
            hasPermission = true,
            hasActiveSession = true,
            sourceAppName = "บลูทูธ",
            title = "บลูทูธ",
            artist = "",
            isPlaying = false
        )
        val texts = SmartShortcuts.resolveMusicDisplayTexts(dupState)
        assertEquals("บลูทูธ", texts.badge)
        assertEquals("พร้อมเล่นเพลง", texts.title)
        assertFalse(texts.title.equals(texts.badge, ignoreCase = true))

        val normalState = MediaUiState(
            hasPermission = true,
            hasActiveSession = true,
            sourceAppName = "Spotify",
            title = "เพลงโปรด",
            artist = "ศิลปิน",
            isPlaying = true
        )
        val normalTexts = SmartShortcuts.resolveMusicDisplayTexts(normalState)
        assertEquals("Spotify", normalTexts.badge)
        assertEquals("เพลงโปรด", normalTexts.title)
        assertEquals("ศิลปิน", normalTexts.subtitle)
    }

    @Test
    fun smartShortcutsResolvesZlinkRadioAndAvIn() {
        val apps = listOf(
            InstalledApp("com.google.android.apps.maps", "Maps"),
            InstalledApp("com.zjinnova.zlink", "ZLINK5"),
            InstalledApp("com.tw.radio", "วิทยุ"),
            InstalledApp("com.tw.avin", "Av In")
        )
        assertEquals("com.zjinnova.zlink", SmartShortcuts.findZlinkApp(apps)?.packageName)
        assertEquals("com.tw.radio", SmartShortcuts.findRadioApp(apps)?.packageName)
        assertEquals("com.tw.avin", SmartShortcuts.findAvInApp(apps)?.packageName)
        assertNull(SmartShortcuts.findZlinkApp(emptyList()))
    }

    @Test
    fun smartShortcutsSuggestsDuplicatesAndFactoryClutterWithoutTouchingCoreApps() {
        val apps = listOf(
            InstalledApp("com.android.settings", "การตั้งค่า"),
            InstalledApp("com.vendor.carsettings", "ตั้งค่า"),
            InstalledApp("com.vendor.mcu", "อัพเกรด MCU"),
            InstalledApp("com.vendor.can", "อัพเกรดCAN"),
            InstalledApp("com.vendor.manual", "อธิบาย"),
            InstalledApp("com.vendor.scan", "สแกนเอกสาร"),
            InstalledApp("com.google.android.apps.maps", "Maps"),
            InstalledApp("com.zjinnova.zlink", "ZLINK5"),
            InstalledApp("com.tw.eq", "อีควอไลเซอร์"),
            InstalledApp("com.vendor.echoeq", "Echo EQ"),
            InstalledApp("free.tube.premium.advanced.tuber", "Pure Tuber")
        )
        val suggestions = SmartShortcuts.suggestAppsToHide(apps)
        val pkgs = suggestions.map { it.app.packageName }.toSet()

        assertTrue("com.vendor.carsettings" in pkgs)
        assertTrue("com.vendor.mcu" in pkgs)
        assertTrue("com.vendor.can" in pkgs)
        assertTrue("com.vendor.manual" in pkgs)
        assertTrue("com.vendor.scan" in pkgs)

        // Core apps & primary Android settings must NEVER be flagged
        assertFalse("com.android.settings" in pkgs)
        assertFalse("com.google.android.apps.maps" in pkgs)
        assertFalse("com.zjinnova.zlink" in pkgs)
        assertFalse("com.tw.eq" in pkgs)
        assertFalse("com.vendor.echoeq" in pkgs)
        assertFalse("free.tube.premium.advanced.tuber" in pkgs)

        // Already hidden apps are excluded
        val remaining = SmartShortcuts.suggestAppsToHide(apps, alreadyHidden = setOf("com.vendor.mcu"))
        assertFalse(remaining.any { it.app.packageName == "com.vendor.mcu" })
    }

    @Test
    fun settingsBackupRoundTripsClampsAndRejectsCorruptJson() {
        val input = LauncherBackupData(
            appVersionName = "1.4.0",
            favoriteSlots = listOf("com.google.android.apps.maps", null, "com.zjinnova.zlink", null, null, null, null, null),
            hiddenPackages = setOf("com.vendor.mcu", "com.vendor.manual"),
            themeMode = LauncherThemeMode.NIGHT,
            autoPlayMusic = true,
            navPackage = "com.google.android.apps.maps",
            nightDimmerPercent = 95, // should clamp to 60
            speedAlertLimitKmh = 120,
            autoCheckUpdates = true,
            autoDownloadWifi = false
        )
        val encoded = SettingsBackup.encode(input)
        val decoded = SettingsBackup.decode(encoded)
        assertTrue(decoded != null)
        assertEquals(input.favoriteSlots, decoded!!.favoriteSlots)
        assertEquals(input.hiddenPackages, decoded.hiddenPackages)
        assertEquals(LauncherThemeMode.NIGHT, decoded.themeMode)
        assertTrue(decoded.autoPlayMusic)
        assertEquals("com.google.android.apps.maps", decoded.navPackage)
        assertEquals(60, decoded.nightDimmerPercent)
        assertEquals(120, decoded.speedAlertLimitKmh)
        assertTrue(decoded.autoCheckUpdates)
        assertFalse(decoded.autoDownloadWifi)

        assertNull(SettingsBackup.decode(""))
        assertNull(SettingsBackup.decode("{not-json"))
        assertNull(SettingsBackup.decode("{\"format\":\"other-app\"}"))
    }

    @Test
    fun speedAlertChecksThresholdSafely() {
        assertFalse(SpeedAlert.isOverSpeedLimit(speedKmh = 140, limitKmh = 0))
        assertFalse(SpeedAlert.isOverSpeedLimit(speedKmh = null, limitKmh = 90))
        assertFalse(SpeedAlert.isOverSpeedLimit(speedKmh = 90, limitKmh = 90))
        assertTrue(SpeedAlert.isOverSpeedLimit(speedKmh = 91, limitKmh = 90))
        assertEquals(72, DashboardFormatters.speedMpsToKmh(20f))
        assertNull(DashboardFormatters.speedMpsToKmh(-1f))
    }
}
