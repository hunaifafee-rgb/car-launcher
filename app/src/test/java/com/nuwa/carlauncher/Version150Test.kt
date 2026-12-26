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

    @Test fun greenTuberWinsOverOpenSourceAndStockApps() {
        val apps = listOf(stock, pure, newpipe, pipepipe, libre, green)
        val resolved = SmartShortcuts.resolvePreferredYoutubeApp(apps, null)
        assertEquals(green, resolved)
        assertTrue(SmartShortcuts.isGreenTuber(green))
        assertEquals("GreenTuber", SmartShortcuts.findAllVideoYoutubeApps(apps).first().label)
    }

    @Test fun greenTuberLabelMatchIsRecognized() {
        assertTrue(SmartShortcuts.isGreenTuber(greenByLabel))
        assertEquals(greenByLabel, SmartShortcuts.resolvePreferredYoutubeApp(listOf(newpipe, greenByLabel, pure), null))
    }

    @Test fun savedPreferenceStillWinsOverGreenTuber() {
        val apps = listOf(green, newpipe, pure)
        assertEquals(newpipe, SmartShortcuts.resolvePreferredYoutubeApp(apps, newpipe.componentKey))
        assertEquals(pure, SmartShortcuts.resolvePreferredYoutubeApp(apps, pure.componentKey))
    }

    @Test fun fallsBackToOpenSourceThenDialogWhenOnlyStockAppsExist() {
        assertEquals(pipepipe, SmartShortcuts.resolvePreferredYoutubeApp(listOf(pure, pipepipe, stock), null))
        assertEquals(libre, SmartShortcuts.resolvePreferredYoutubeApp(listOf(libre, stock), null))
        assertNull(SmartShortcuts.resolvePreferredYoutubeApp(listOf(pure, stock), null))
        assertNull(SmartShortcuts.resolvePreferredYoutubeApp(emptyList(), null))
    }

    @Test fun playStoreUrisUseVerifiedGreenTuberPackage() {
        assertEquals("by.green.tuber", SmartShortcuts.GREENTUBER_PLAY_PACKAGE)
        assertEquals("market://details?id=by.green.tuber", SmartShortcuts.greenTuberPlayStoreMarketUri())
        assertEquals(
            "https://play.google.com/store/apps/details?id=by.green.tuber",
            SmartShortcuts.greenTuberPlayStoreWebUri()
        )
    }

    @Test fun whatsNewVersion150() {
        assertEquals(7, WhatsNew.CURRENT_RELEASE.versionCode)
        assertEquals("1.5.0", WhatsNew.CURRENT_RELEASE.versionName)
        assertTrue(WhatsNew.CURRENT_RELEASE.highlights.any { it.contains("GreenTuber") })
        assertTrue(WhatsNew.shouldShowWhatsNew(6, 7))
        assertFalse(WhatsNew.shouldShowWhatsNew(7, 7))
    }
}
