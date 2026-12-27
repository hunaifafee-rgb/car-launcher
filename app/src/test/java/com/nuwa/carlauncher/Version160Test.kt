package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.DashboardFormatters
import com.nuwa.carlauncher.media.ToneEqualizerController
import com.nuwa.carlauncher.media.TonePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Version160Test {
    @Test fun parkedGpsDriftIsShownAsZero() {
        assertEquals(0, DashboardFormatters.speedMpsToKmh(1.1f / 3.6f))
        assertEquals("0 กม./ชม.", DashboardFormatters.formatSpeedKmh(1.1f / 3.6f))
        assertEquals(2, DashboardFormatters.speedMpsToKmh(1.6f / 3.6f))
        assertEquals(60, DashboardFormatters.speedMpsToKmh(60f / 3.6f))
        assertNull(DashboardFormatters.speedMpsToKmh(null))
    }

    @Test fun tonePresetKeysRoundTripAndIgnoreUnknownValues() {
        TonePreset.entries.forEach { assertEquals(it, TonePreset.fromKey(it.name)) }
        assertNull(TonePreset.fromKey(null))
        assertNull(TonePreset.fromKey("REMOVED_PRESET"))
    }

    @Test fun savedFlatIsRestoredAndSurvivesRelease() {
        var saved: String? = TonePreset.FLAT.name
        val controller = ToneEqualizerController({ saved }, { saved = it })
        controller.restoreSaved()
        assertEquals(TonePreset.FLAT, controller.selectedPreset)
        controller.release()
        assertEquals(TonePreset.FLAT.name, saved)
    }

    @Test fun handingOffToCarEqForgetsTheSavedPreset() {
        var saved: String? = TonePreset.BASS.name
        val controller = ToneEqualizerController({ saved }, { saved = it })
        controller.handOffToExternalEq()
        assertNull(saved)
        controller.restoreSaved()
        assertNull(controller.selectedPreset)
    }
}
