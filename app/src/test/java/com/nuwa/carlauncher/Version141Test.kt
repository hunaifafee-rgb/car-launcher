package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.*
import com.nuwa.carlauncher.media.MusicAppLauncher
import com.nuwa.carlauncher.update.*
import org.junit.Assert.*
import org.junit.Test

class Version141Test {
    private fun asset(name: String) = ExternalApkAsset(name, "https://github.com/example/repo/releases/download/v1/$name")

    private val pipe = listOf(
        asset("PipePipe_5.7.1-x86_64-release.apk"),
        asset("PipePipe_5.7.1-x86-release.apk"),
        asset("PipePipe_5.7.1-arm64-v8a-release.apk"),
        asset("PipePipe_5.7.1-armeabi-v7a-release.apk")
    )

    @Test fun pipePipeSelectsMatchingAbi() {
        assertEquals("PipePipe_5.7.1-arm64-v8a-release.apk",
            ExternalApkSelector.selectBestAbiApkAsset(pipe, listOf("arm64-v8a", "armeabi-v7a"))?.name)
        assertEquals("PipePipe_5.7.1-armeabi-v7a-release.apk",
            ExternalApkSelector.selectBestAbiApkAsset(pipe, listOf("armeabi-v7a", "armeabi"))?.name)
        assertEquals("PipePipe_5.7.1-x86-release.apk",
            ExternalApkSelector.selectBestAbiApkAsset(pipe, listOf("x86"))?.name)
        assertEquals("PipePipe_5.7.1-x86_64-release.apk",
            ExternalApkSelector.selectBestAbiApkAsset(pipe, listOf("x86_64", "x86"))?.name)
        assertNull(ExternalApkSelector.selectBestAbiApkAsset(listOf(asset("PipePipe-arm64-v8a.apk")), listOf("armeabi-v7a")))
        assertEquals("app-universal.apk",
            ExternalApkSelector.selectBestAbiApkAsset(listOf(asset("app-universal.apk")), listOf("armeabi-v7a"))?.name)
    }

    @Test fun newPipeAndLibreTubeSelectCompatibleApks() {
        val standard = asset("NewPipe_v0.29.3.apk")
        val newer = asset("NewPipe_v0.29.3_apksigner31.apk")
        val abis = listOf("armeabi-v7a")
        assertEquals(standard, ExternalApkSelector.selectForApp(ExternalApp.NEWPIPE, listOf(newer, standard), abis))
        assertEquals(newer, ExternalApkSelector.selectForApp(ExternalApp.NEWPIPE, listOf(newer), abis))
        val libre = asset("app-release.apk")
        assertEquals(libre, ExternalApkSelector.selectForApp(ExternalApp.LIBRETUBE,
            listOf(asset("app-debug.apk"), asset("checksums.txt"), libre), abis))
        val universal = asset("LibreTube-universal.apk")
        assertEquals(universal, ExternalApkSelector.selectForApp(ExternalApp.LIBRETUBE,
            listOf(asset("LibreTube-arm64-v8a.apk"), universal), abis))
    }

    @Test fun externalDownloadsOnlyAllowHttpsGithubHosts() {
        for (host in ExternalApkSelector.ALLOWED_HOSTS) {
            assertTrue(ExternalApkSelector.isAllowedUrl("https://$host/file.apk"))
        }
        assertFalse(ExternalApkSelector.isAllowedUrl("http://github.com/file.apk"))
        assertFalse(ExternalApkSelector.isAllowedUrl("https://github.com.evil.example/file.apk"))
        assertFalse(ExternalApkSelector.isAllowedUrl("https://evil.example/file.apk"))
        assertFalse(ExternalApkSelector.isAllowedUrl("https://user@github.com/file.apk"))
        assertFalse(ExternalApkSelector.isAllowedUrl(null))
    }

    private val radio = InstalledApp("com.factory.car", "วิทยุ", "com.factory.car.Radio")
    private val av = InstalledApp("com.factory.car", "Av In", "com.factory.car.AvIn")
    private val eq = InstalledApp("com.factory.car", "อีควอไลเซอร์", "com.factory.car.Eq")
    private val echo = InstalledApp("com.factory.car", "Echo EQ", "com.factory.car.Echo")
    private val bt = InstalledApp("com.factory.car", "บลูทูธ", "com.factory.car.Bluetooth")
    private val zlink = InstalledApp("com.zjinnova.zlink", "ZLINK5", "com.zjinnova.zlink.Main")

    @Test fun sharedPackageKeepsDistinctActivitiesAndLegacyPreferences() {
        val apps = AppCatalog.deduplicate(listOf(radio, av, eq, echo, bt, radio, radio.copy(activityName = "com.factory.car.RadioAlias")))
        assertEquals(listOf(radio, av, eq, echo, bt), apps)
        assertEquals(radio, AppCatalog.resolve(apps, "com.factory.car"))
        assertEquals(av, AppCatalog.resolve(apps, av.componentKey))
        assertEquals(av, AppCatalog.resolve(apps, "com.factory.car/.AvIn"))
        assertNull(AppCatalog.resolve(apps, "com.factory.car/com.factory.car.Missing"))
        assertEquals(radio, AppCatalog.index(apps)["com.factory.car"])
        assertEquals(eq, AppCatalog.index(apps)[eq.componentKey])

        val slots = listOf("com.factory.car", av.componentKey)
        assertEquals(slots.take(2), FavoriteSlotsCodec.decode(FavoriteSlotsCodec.encode(slots)).take(2))
        assertTrue(AppCatalog.isPinned(apps, slots, radio))
        assertTrue(AppCatalog.isPinned(apps, slots, av))
        assertFalse(AppCatalog.isPinned(apps, slots, eq))

        val hidden = setOf("com.factory.car", av.componentKey)
        assertEquals(2, SmartShortcuts.countInstalledHidden(apps, hidden))
        assertEquals(listOf(eq, echo, bt), SmartShortcuts.filterDrawerApps(apps, hidden, false))
        assertEquals(setOf(av.componentKey), AppCatalog.toggleHidden(apps, hidden, radio.componentKey))
        assertEquals(setOf(eq.componentKey), AppCatalog.toggleHidden(apps, emptySet(), eq.componentKey))
    }

    @Test fun youtubeHomePrefersPureTuberAndNeverPicksStockYoutube() {
        val pure = InstalledApp("free.tube.premium.advanced.tuber", "Pure Tuber", "Pure.Main")
        val yt = InstalledApp("com.google.android.youtube", "YouTube", "Yt.Main")
        val np = InstalledApp("org.schabi.newpipe", "NewPipe", "Np.Main")
        val pp = InstalledApp("InfinityLoop1309.NewPipeEnhanced", "PipePipe", "Pp.Main")
        val libre = InstalledApp("com.github.libretube", "LibreTube", "Libre.Main")
        val rv = InstalledApp("com.google.android.youtube", "YouTube ReVanced", "Rv.Main")
        val music = InstalledApp("com.google.android.apps.youtube.music", "YT Music")

        assertNull(SmartShortcuts.resolvePreferredYoutubeApp(emptyList(), null))
        assertNull(SmartShortcuts.resolvePreferredYoutubeApp(listOf(yt, music), null))
        assertEquals(pure, SmartShortcuts.resolvePreferredYoutubeApp(listOf(yt, pp, np, rv, pure), null))
        assertEquals(np, SmartShortcuts.resolvePreferredYoutubeApp(listOf(yt, pp, np), null))
        assertEquals(pp, SmartShortcuts.resolvePreferredYoutubeApp(listOf(pp, libre), null))
        assertEquals(libre, SmartShortcuts.resolvePreferredYoutubeApp(listOf(yt, libre), null))
        assertEquals(rv, SmartShortcuts.resolvePreferredYoutubeApp(listOf(rv, yt), null))
        assertEquals(pure, SmartShortcuts.resolvePreferredYoutubeApp(listOf(pure, np), pure.componentKey))
        assertEquals(yt, SmartShortcuts.resolvePreferredYoutubeApp(listOf(yt, np), yt.packageName))
        assertEquals(pure, SmartShortcuts.resolvePreferredYoutubeApp(listOf(np, pure), "removed.app/Removed"))
        assertNull(SmartShortcuts.resolvePreferredYoutubeApp(listOf(yt), "removed.app"))
    }

    @Test fun detectsActualHeadUnitLabels() {
        val labels = listOf("Chrome", "GPS Test Plus", "Maps", "Play Store", "Pure Tuber", "Pureit player",
            "ScreenSaver", "SWC", "Theme", "YouTube", "การตั้งค่า", "ตัวจัดการไฟล์", "ตั้งค่า", "CarInfo")
        val others = labels.mapIndexed { i, label -> InstalledApp("com.example.app$i", label, "Main$i") }
        val music = InstalledApp("com.factory.music", "ดนตรี", "Music")
        val apps = others + listOf(bt, radio, av, eq, echo, zlink, music)
        assertEquals(radio, SmartShortcuts.findRadioApp(apps))
        assertEquals(av, SmartShortcuts.findAvInApp(apps))
        assertEquals(zlink, SmartShortcuts.findZlinkApp(apps))
        assertEquals(listOf(eq, echo), SmartShortcuts.findEqualizerApps(apps))
        assertEquals(setOf("Pure Tuber", "YouTube"), SmartShortcuts.findAllVideoYoutubeApps(apps).map { it.label }.toSet())
        assertEquals(music, MusicAppLauncher.findLocalMusicApp(apps))
    }

    @Test fun preferredYoutubeSurvivesBackupAndOldBackupsStillRestore() {
        val data = LauncherBackupData(preferredYoutubePackage = "org.schabi.newpipe/org.schabi.newpipe.MainActivity")
        val encoded = SettingsBackup.encode(data)
        assertEquals(data.preferredYoutubePackage, SettingsBackup.decode(encoded)?.preferredYoutubePackage)
        val old = """{"format":"nuwa-carlauncher-backup","schemaVersion":1,"favoriteSlots":["com.factory.car"],"hiddenPackages":[]}"""
        val restored = SettingsBackup.decode(old)
        assertNotNull(restored)
        assertNull(restored!!.preferredYoutubePackage)
        assertEquals("com.factory.car", restored.favoriteSlots[0])
    }

    @Test fun whatsNewVersion141() {
        assertEquals(11, WhatsNew.CURRENT_RELEASE.versionCode)
        assertEquals("1.6.3-rollback", WhatsNew.CURRENT_RELEASE.versionName)
        assertTrue(WhatsNew.shouldShowWhatsNew(7, WhatsNew.CURRENT_RELEASE.versionCode))
        assertFalse(WhatsNew.shouldShowWhatsNew(11, WhatsNew.CURRENT_RELEASE.versionCode))
        assertTrue(WhatsNew.CURRENT_RELEASE.highlights.any { it.contains("โหมดขับ") })
    }
}
