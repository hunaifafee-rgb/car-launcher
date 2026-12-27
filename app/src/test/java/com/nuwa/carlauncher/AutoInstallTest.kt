package com.nuwa.carlauncher

import com.nuwa.carlauncher.update.AutoInstall
import com.nuwa.carlauncher.update.AutoInstallStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoInstallTest {
    private fun step(
        enabled: Boolean = true, canInstall: Boolean = true, silent: Boolean = true,
        current: Int = 9, ready: Int = 10, dismissed: Int = 0, silentTried: Int = 0, promptTried: Int = 0
    ) = AutoInstall.nextStep(enabled, canInstall, silent, current, ready, dismissed, silentTried, promptTried)

    @Test fun newAndroidInstallsSilentlyThenAsksOnceThenStops() {
        assertEquals(AutoInstallStep.SILENT, step())
        assertEquals(AutoInstallStep.PROMPT, step(silentTried = 10))
        assertEquals(AutoInstallStep.NONE, step(silentTried = 10, promptTried = 10))
        assertEquals(AutoInstallStep.SILENT, step(ready = 11, silentTried = 10, promptTried = 10))
    }

    @Test fun olderAndroidAsksOnce() {
        assertEquals(AutoInstallStep.PROMPT, step(silent = false))
        assertEquals(AutoInstallStep.NONE, step(silent = false, promptTried = 10))
    }

    @Test fun nothingHappensWithoutConsentOrNewerVersion() {
        assertEquals(AutoInstallStep.NONE, step(enabled = false))
        assertEquals(AutoInstallStep.NONE, step(canInstall = false))
        assertEquals(AutoInstallStep.NONE, step(ready = 9))
        assertEquals(AutoInstallStep.NONE, step(ready = 0))
        assertEquals(AutoInstallStep.NONE, step(dismissed = 10))
    }

    @Test fun promptWaitsForARealStop() {
        val hour = 3_600_000L
        assertTrue(AutoInstall.mayPrompt(60_000L, null))
        assertFalse(AutoInstall.mayPrompt(hour, null))
        assertFalse("red light", AutoInstall.mayPrompt(hour, 90_000L))
        assertTrue(AutoInstall.mayPrompt(hour, 180_000L))
    }
}
