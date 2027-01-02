package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.SmartShortcuts
import com.nuwa.carlauncher.data.WhatsNew
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Version150Test {
    private val green = InstalledApp("by.green.tuber", "GreenTuber", "by.green.tuber.MainActivity")
    private val greenByLabel = InstalledApp("com.example.video", "Green Tuber", "com.example.video.Home")
    private val newpipe = InstalledApp("org.schabi.newpipe", "NewPipe", "org.schabi.newpipe.MainActivity")
    private val pipepipe = InstalledApp("InfinityLoop1309.NewPipeEnhanced", "PipePipe", "org.schabi.newpipe.MainActivity")
    private val libre = InstalledApp("com.github.libretube", "LibreTube", "com.github.libretube.MainActivity")
    private val pure = InstalledApp("free.tube.premium.advanced.tuber", "Pure Tuber", "free.tube.premium.advanced.tuber.Main")
    private val stock = InstalledApp("com.google.android.youtube", "YouTube", "com.google.android.youtube.HomeActivity")

    @Test fun pureTuberWinsOverEveryOtherApp() {
        val apps = listOf(stock, green, newpipe, pipepipe, libre, pure)
        assertEquals(pure, SmartShortcuts.resolvePreferredYoutubeApp(apps, null))
        assertEquals(pure, SmartShortcuts.resolvePreferredYoutubeApp(listOf(pure, stock), null))
        assertEquals(pure, SmartShortcuts.findAllVideoYoutubeApps(apps).first())
    }

    @Test fun genuinePackageWinsOverLookAlikeName() {
        val clone = InstalledApp("com.example.video", "Pure Tuber", "com.example.video.Home")
        assertTrue(SmartShortcuts.isPureTuber(clone))
        assertEquals(pure, SmartShortcuts.resolvePreferredYoutubeApp(listOf(clone, pure), null))
    }

    @Test fun savedPreferenceStillWinsOverPureTuber() {
        val apps = listOf(green, newpipe, pure)
        assertEquals(newpipe, SmartShortcuts.resolvePreferredYoutubeApp(apps, newpipe.componentKey))
        assertEquals(green, SmartShortcuts.resolvePreferredYoutubeApp(apps, green.componentKey))
    }

    @Test fun fallsBackToOtherAdFreeAppsButNeverToStockYoutube() {
        assertEquals(greenByLabel, SmartShortcuts.resolvePreferredYoutubeApp(listOf(newpipe, greenByLabel), null))
        assertEquals(pipepipe, SmartShortcuts.resolvePreferredYoutubeApp(listOf(pipepipe, stock), null))
        assertEquals(libre, SmartShortcuts.resolvePreferredYoutubeApp(listOf(libre, stock), null))
        assertNull(SmartShortcuts.resolvePreferredYoutubeApp(listOf(stock), null))
        assertNull(SmartShortcuts.resolvePreferredYoutubeApp(emptyList(), null))
    }

    @Test fun playStoreUrisUsePureTuberPackage() {
        assertEquals("market://details?id=free.tube.premium.advanced.tuber", SmartShortcuts.pureTuberPlayStoreMarketUri())
        assertEquals(
            "https://play.google.com/store/apps/details?id=free.tube.premium.advanced.tuber",
            SmartShortcuts.pureTuberPlayStoreWebUri()
        )
    }

    @Test fun whatsNewVersion150() {
        assertEquals(12, WhatsNew.CURRENT_RELEASE.versionCode)
        assertEquals("1.7.0", WhatsNew.CURRENT_RELEASE.versionName)
        assertTrue(WhatsNew.CURRENT_RELEASE.highlights.any { it.contains("Supercar Cockpit") })
        assertTrue(WhatsNew.shouldShowWhatsNew(6, 7))
        assertFalse(WhatsNew.shouldShowWhatsNew(7, 7))
    }
}
