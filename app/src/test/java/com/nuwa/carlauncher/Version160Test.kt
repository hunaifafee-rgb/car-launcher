package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.*
import com.nuwa.carlauncher.media.*
import org.junit.Assert.*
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

    private class MapStore(vararg pairs: Pair<String, String>) : ToneStore {
        val map = mutableMapOf(*pairs)
        override fun get(key: String) = map[key]
        override fun put(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
    }

    @Test fun savedFlatIsRestoredAndSurvivesRelease() {
        val store = MapStore("tone_preset" to "FLAT")
        val tone = ToneEqualizerController(store)
        tone.restoreSaved()
        assertEquals(TonePreset.FLAT, tone.selectedPreset)
        tone.release()
        assertEquals("FLAT", store.map["tone_preset"])
    }

    @Test fun handingOffToCarEqForgetsTheSavedTone() {
        val store = MapStore("tone_preset" to "BASS", "tone_curve" to ToneCurve.of(TonePreset.BASS).encode())
        val tone = ToneEqualizerController(store)
        tone.handOffToExternalEq()
        assertTrue(store.map.isEmpty())
        tone.restoreSaved()
        assertNull(tone.selectedPreset)
    }

    @Test fun toneCurveRoundTripsAndRejectsDamagedData() {
        val curve = ToneCurve.of(TonePreset.DYNAMIC).copy(bassPercent = 40)
        assertEquals(curve, ToneCurve.decode(curve.encode()))
        listOf(null, "", "40", "x;1,2", "10;1,2,3", "0;" + List(13) { "NaN" }.joinToString(",")).forEach {
            assertNull(ToneCurve.decode(it))
        }
        assertEquals(13, ToneCurve.FREQUENCIES_HZ.size)
    }

    @Test fun bassBoostStaysInRangeAndHeadroomFollows() {
        val loud = ToneCurve(List(13) { 12f }, 100)
        assertTrue(loud.effectiveDb().all { it <= 12f })
        assertEquals(-6f, loud.headroomDb(), 0.01f)
        assertEquals(0f, ToneCurve.FLAT.headroomDb(), 0f)
        val bass = ToneCurve.FLAT.copy(bassPercent = 100)
        assertEquals(6f, bass.gainAt(20f), 0.01f)
        assertEquals(0f, bass.gainAt(5000f), 0.01f)
    }

    @Test fun driveModeNeedsTwoFastFixesAndSurvivesRedLights() {
        val t = DriveModeTracker()
        t.update(60, 0); assertFalse(t.active)
        t.update(0, 1_000); t.update(60, 2_000); assertFalse(t.active)
        t.update(60, 3_000); assertTrue(t.active)
        t.update(0, 10_000); t.update(0, 50_000); assertTrue(t.active)
        t.update(0, 55_000); assertFalse(t.active)
    }

    @Test fun driveModeWaitsLongerInTunnelsAndStaysDismissedUntilNextTrip() {
        val t = DriveModeTracker()
        t.update(60, 0); t.update(60, 1_000)
        t.update(null, 10_000); t.update(null, 100_000); assertTrue(t.active)
        t.update(60, 101_000); t.dismiss(); assertFalse(t.active)
        t.update(60, 102_000); assertFalse(t.active)
        t.update(0, 110_000); t.update(0, 160_000)
        t.update(30, 170_000); t.update(30, 171_000); assertTrue(t.active)
        t.autoEnabled = false; assertFalse(t.active)
        t.open(); assertTrue(t.active)
    }

    private class FakeVolume(var volume: Int) {
        var saved: String? = null
        val controller get() = SpeedVolumeController({ volume }, { 30 }, { volume = it }, { saved }, { saved = it })
    }

    @Test fun speedVolumeRisesGraduallyAndGivesBackExactlyWhatItAdded() {
        val v = FakeVolume(10); val c = v.controller
        c.onSpeed(120, SpeedVolumeLevel.HIGH); assertEquals(11, v.volume)
        repeat(20) { c.onSpeed(120, SpeedVolumeLevel.HIGH) }
        assertEquals(16, v.volume)
        v.volume = 14 // the driver turns it down; the boost must not fight back
        c.onSpeed(120, SpeedVolumeLevel.HIGH); assertEquals(14, v.volume)
        repeat(20) { c.onSpeed(0, SpeedVolumeLevel.HIGH) }
        assertEquals(8, v.volume); assertNull(v.saved)
    }

    @Test fun speedVolumeRespectsCeilingMuteAndOff() {
        val loud = FakeVolume(23); val c = loud.controller
        repeat(20) { c.onSpeed(120, SpeedVolumeLevel.HIGH) }
        assertEquals(24, loud.volume); c.undo(); assertEquals(23, loud.volume)
        val max = FakeVolume(30); max.controller.onSpeed(120, SpeedVolumeLevel.HIGH); assertEquals(30, max.volume)
        val muted = FakeVolume(0); muted.controller.onSpeed(120, SpeedVolumeLevel.HIGH); assertEquals(0, muted.volume)
        val off = FakeVolume(10); off.controller.onSpeed(120, SpeedVolumeLevel.OFF); assertEquals(10, off.volume)
    }

    @Test fun speedVolumeIsUndoneAfterPowerCutOnlyWhenUntouched() {
        val v = FakeVolume(10); val c = v.controller
        repeat(20) { c.onSpeed(120, SpeedVolumeLevel.HIGH) }
        v.controller.recover(); assertEquals(10, v.volume); assertNull(v.saved)
        v.saved = "6:16"; v.volume = 12
        v.controller.recover(); assertEquals(12, v.volume)
    }

    @Test fun speedVolumeDoesNotPumpAroundAThreshold() {
        val up = SpeedVolume.targetSteps(80, SpeedVolumeLevel.HIGH, 30, 0)
        assertEquals(3, up)
        assertEquals(up, SpeedVolume.targetSteps(74, SpeedVolumeLevel.HIGH, 30, up))
        assertTrue(SpeedVolume.targetSteps(50, SpeedVolumeLevel.HIGH, 30, up) < up)
    }

    @Test fun carSpotRoundTripsAndMakesAMapsLink() {
        val spot = CarSpot(13.7563, 100.5018, 1_000L, 8f)
        assertEquals(spot, CarSpot.decode(spot.encode()))
        assertEquals("https://www.google.com/maps/search/?api=1&query=13.756300%2C100.501800", spot.mapsUrl)
        listOf(null, "", "1|2|3", "99|0|0|1", "a|b|c|d").forEach { assertNull(CarSpot.decode(it)) }
    }

    @Test fun coarseFixInCarParkKeepsTheEntranceUnlessTheCarReallyMoved() {
        val entrance = CarSpot(13.7563, 100.5018, 1_000L, 8f)
        assertFalse(entrance.shouldBeReplacedBy(CarSpot(13.7568, 100.5018, 2_000L, 400f), true))
        assertTrue(entrance.shouldBeReplacedBy(CarSpot(13.8563, 100.5018, 2_000L, 400f), true))
        assertTrue(entrance.shouldBeReplacedBy(CarSpot(13.7564, 100.5018, 2_000L, 10f), true))
        assertFalse(entrance.shouldBeReplacedBy(CarSpot(13.7564, 100.5018, 500L, 5f), false))
        assertTrue(entrance.shouldBeReplacedBy(CarSpot(13.7564, 100.5018, 500L, 5f), true))
    }

    @Test fun headUnitIsDetectedOnlyByKnownPackages() {
        assertEquals(HeadUnit.FYT, HeadUnit.detect { it == "com.syu.ms" })
        assertNull(HeadUnit.detect { false })
        assertArrayEquals(byteArrayOf(-16, 6, 1, 1, 0, 0, 0, 14, 22), CarVolume.nwdKeyFrame(true))
    }

    @Test fun newSettingsSurviveBackupAndOldBackupsKeepDefaults() {
        val data = LauncherBackupData(driveModeAuto = false, speedVolumeLevel = SpeedVolumeLevel.MEDIUM)
        val back = SettingsBackup.decode(SettingsBackup.encode(data))!!
        assertFalse(back.driveModeAuto); assertEquals(SpeedVolumeLevel.MEDIUM, back.speedVolumeLevel)
        val old = SettingsBackup.decode("""{"format":"nuwa-carlauncher-backup","schemaVersion":1}""")!!
        assertTrue(old.driveModeAuto); assertEquals(SpeedVolumeLevel.OFF, old.speedVolumeLevel)
    }
}
