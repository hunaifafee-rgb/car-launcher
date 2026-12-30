package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.AdaptiveGpsPolicy
import com.nuwa.carlauncher.data.ApkValidationCache
import com.nuwa.carlauncher.data.BackoffPolicy
import com.nuwa.carlauncher.data.CarSpot
import com.nuwa.carlauncher.data.CarSpotPolicy
import com.nuwa.carlauncher.data.MemoryBudget
import com.nuwa.carlauncher.data.SpeedVolumeLevel
import com.nuwa.carlauncher.data.WeatherCachePolicy
import com.nuwa.carlauncher.media.SpeedVolumeController
import com.nuwa.carlauncher.update.AutoInstall
import com.nuwa.carlauncher.update.AutoInstallStep
import com.nuwa.carlauncher.update.UpdateCheckResult
import com.nuwa.carlauncher.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class Version162PerformanceTest {

    @Test
    fun adaptiveGpsSlowsDownWhenParkedAndSnapsBackWhenMoving() {
        val policy = AdaptiveGpsPolicy()
        assertEquals(AdaptiveGpsPolicy.MOVING_INTERVAL_MS, policy.onSpeedFix(45, 1_000L))
        // Car stops
        assertEquals(AdaptiveGpsPolicy.MOVING_INTERVAL_MS, policy.onSpeedFix(0, 5_000L))
        assertEquals(AdaptiveGpsPolicy.MOVING_INTERVAL_MS, policy.onSpeedFix(0, 20_000L))
        // Parked >= 20s -> switches to 5s interval
        assertEquals(AdaptiveGpsPolicy.PARKED_INTERVAL_MS, policy.onSpeedFix(0, 25_000L))
        // Car sets off -> immediate snap back to 1.5s
        assertEquals(AdaptiveGpsPolicy.MOVING_INTERVAL_MS, policy.onSpeedFix(8, 30_000L))
    }

    @Test
    fun adaptiveGpsFiltersCoarseSpeedSpikesAndDuplicates() {
        assertTrue(AdaptiveGpsPolicy.isAcceptableSpeedFix(12f, 60))
        assertTrue(AdaptiveGpsPolicy.isAcceptableSpeedFix(null, 60))
        assertTrue(AdaptiveGpsPolicy.isAcceptableSpeedFix(120f, 0))
        assertFalse(AdaptiveGpsPolicy.isAcceptableSpeedFix(85f, 35))

        assertFalse(AdaptiveGpsPolicy.shouldEmitSpeed(0, 0))
        assertFalse(AdaptiveGpsPolicy.shouldEmitSpeed(60, 60))
        assertTrue(AdaptiveGpsPolicy.shouldEmitSpeed(0, 1))
        assertTrue(AdaptiveGpsPolicy.shouldEmitSpeed(60, null))
    }

    @Test
    fun carSpotPolicySavesOnStopTransitionAndIgnoresParkedDrift() {
        val origin = CarSpot(13.7563, 100.5018, 1_000L, 10f)
        // First fix always saves
        assertTrue(CarSpotPolicy.shouldSave(origin, null, isStopped = true, transitionedToStopped = false, nowMs = 1_000L, lastSavedAtMs = 0L))

        // 100 parked GPS drift fixes (~4m drift, accuracy 12m) -> 0 writes!
        var writes = 0
        for (i in 1..100) {
            val drift = CarSpot(13.7563 + 0.00003 * (i % 2), 100.5018, 1_000L + i * 1500L, 12f)
            if (CarSpotPolicy.shouldSave(drift, origin, isStopped = true, transitionedToStopped = false, nowMs = 1_000L + i * 1500L, lastSavedAtMs = 1_000L)) {
                writes++
            }
        }
        assertEquals(0, writes)

        // Transition MOVING -> PARKED after moving 20m saves immediately
        val parkedSpot = CarSpot(13.7565, 100.5018, 50_000L, 8f)
        assertTrue(CarSpotPolicy.shouldSave(parkedSpot, origin, isStopped = true, transitionedToStopped = true, nowMs = 50_000L, lastSavedAtMs = 45_000L))

        // While moving, throttled to >= 30s
        assertFalse(CarSpotPolicy.shouldSave(parkedSpot, origin, isStopped = false, transitionedToStopped = false, nowMs = 20_000L, lastSavedAtMs = 1_000L))
        assertTrue(CarSpotPolicy.shouldSave(parkedSpot, origin, isStopped = false, transitionedToStopped = false, nowMs = 35_000L, lastSavedAtMs = 1_000L))
    }

    @Test
    fun weatherCachePolicyRespectsTtlAndSignificantDistance() {
        val t0 = 1_000_000L
        // Fresh cache, same spot -> no fetch
        assertFalse(WeatherCachePolicy.shouldFetch(t0, 13.7563, 100.5018, 13.7570, 100.5020, t0 + 60_000L))
        // Expired TTL (> 25 min) -> fetch
        assertTrue(WeatherCachePolicy.shouldFetch(t0, 13.7563, 100.5018, 13.7563, 100.5018, t0 + 26 * 60_000L))
        // Moved > 10 km within TTL -> fetch
        assertTrue(WeatherCachePolicy.shouldFetch(t0, 13.7563, 100.5018, 13.8600, 100.5018, t0 + 5 * 60_000L))
    }

    @Test
    fun backoffPolicyDoublesUpToCapAndResets() {
        val b = BackoffPolicy(baseDelayMs = 30_000L, maxDelayMs = 600_000L)
        assertTrue(b.canAttempt(0L))
        assertEquals(30_000L, b.recordFailure(1_000L))
        assertFalse(b.canAttempt(20_000L))
        assertTrue(b.canAttempt(31_000L))
        assertEquals(60_000L, b.recordFailure(31_000L))
        assertEquals(120_000L, b.recordFailure(100_000L))
        assertEquals(240_000L, b.recordFailure(300_000L))
        assertEquals(480_000L, b.recordFailure(600_000L))
        assertEquals(600_000L, b.recordFailure(1_200_000L))
        b.recordSuccess()
        assertEquals(0, b.failureCount)
        assertTrue(b.canAttempt(1_200_001L))
    }

    @Test
    fun apkValidationCacheAvoidsRedundantParsingAndInvalidatesOnChange() {
        val cache = ApkValidationCache(maxEntries = 2)
        var parses = 0
        assertTrue(cache.getOrPut("/tmp/a.apk", 1000L, 10L, 10) { parses++; true })
        assertTrue(cache.getOrPut("/tmp/a.apk", 1000L, 10L, 10) { parses++; true })
        assertEquals(1, parses)

        // Modified file size triggers re-parse
        assertFalse(cache.getOrPut("/tmp/a.apk", 999L, 10L, 10) { parses++; false })
        assertEquals(2, parses)

        // Eviction respects maxEntries
        cache.getOrPut("/tmp/b.apk", 2000L, 20L, 11) { parses++; true }
        cache.getOrPut("/tmp/c.apk", 3000L, 30L, 12) { parses++; true }
        assertEquals(4, parses)
    }

    @Test
    fun memoryBudgetReducesIconCacheOnLowRamDevices() {
        assertEquals(MemoryBudget.LOW_RAM_ICON_CACHE_SIZE, MemoryBudget.iconCacheSize(isLowRamDevice = true, memoryClassMb = 256))
        assertEquals(MemoryBudget.LOW_RAM_ICON_CACHE_SIZE, MemoryBudget.iconCacheSize(isLowRamDevice = false, memoryClassMb = 128))
        assertEquals(MemoryBudget.NORMAL_ICON_CACHE_SIZE, MemoryBudget.iconCacheSize(isLowRamDevice = false, memoryClassMb = 512))
    }

    @Test
    fun speedVolumeDoesZeroAudioIpcWhenOff() {
        var reads = 0
        var writes = 0
        val ctrl = SpeedVolumeController(
            getVolume = { reads++; 10 },
            getMax = { 15 },
            setVolume = { writes++ },
            loadState = { null },
            saveState = {}
        )
        repeat(50) { ctrl.onSpeed(80, SpeedVolumeLevel.OFF) }
        assertEquals(0, reads)
        assertEquals(0, writes)
    }

    @Test
    fun autoUpdateFlowWorksFor161To162And162To163Test() {
        val fakeApk162 = File.createTempFile("carlauncher-162-", ".apk")
        val fakeApk163 = File.createTempFile("carlauncher-163-", ".apk")
        try {
            fakeApk162.writeBytes("SIGNED-APK-V162-CONTENT".toByteArray())
            fakeApk163.writeBytes("SIGNED-APK-V163-TEST-CONTENT".toByteArray())
            val sha162 = sha256Hex(fakeApk162)
            val sha163 = sha256Hex(fakeApk163)

            // 1. v1.6.1 (code 9) -> v1.6.2 (code 10)
            val json162 = """
                {
                  "versionCode": 10,
                  "versionName": "1.6.2",
                  "releaseNotes": "Perf release",
                  "publishedAt": "2026-12-30",
                  "apks": {
                    "safe": {
                      "fileName": "CarLauncher-safe-v1.6.2.apk",
                      "url": "https://github.com/hunaifafee-rgb/car-launcher/releases/download/v1.6.2/CarLauncher-safe-v1.6.2.apk",
                      "sha256": "$sha162",
                      "sizeBytes": ${fakeApk162.length()}
                    }
                  }
                }
            """.trimIndent()
            val parsed162 = UpdateChecker.parseVersionJson(json162, "safe")!!
            assertTrue(UpdateChecker.evaluate(parsed162, 9, "1.6.1") is UpdateCheckResult.UpdateAvailable)
            assertTrue(UpdateChecker.verifyFile(fakeApk162, parsed162.apk.sha256))
            assertFalse("corrupt/wrong file rejected", UpdateChecker.verifyFile(fakeApk163, parsed162.apk.sha256))
            // Android 9 (API 28): silentSupported = false -> PROMPT once when parked
            assertEquals(AutoInstallStep.PROMPT, AutoInstall.nextStep(true, true, false, 9, 10, 0, 0, 0))
            assertEquals(AutoInstallStep.NONE, AutoInstall.nextStep(true, true, false, 9, 10, 0, 0, 10))
            // Android 12+: silentSupported = true -> SILENT then PROMPT fallback
            assertEquals(AutoInstallStep.SILENT, AutoInstall.nextStep(true, true, true, 9, 10, 0, 0, 0))

            // 2. v1.6.2 (code 10) -> v1.6.3-test (code 11)
            val json163 = """
                {
                  "versionCode": 11,
                  "versionName": "1.6.3",
                  "releaseNotes": "Next test release",
                  "publishedAt": "2026-12-31",
                  "apks": {
                    "safe": {
                      "fileName": "CarLauncher-safe-v1.6.3.apk",
                      "url": "https://github.com/hunaifafee-rgb/car-launcher/releases/download/v1.6.3/CarLauncher-safe-v1.6.3.apk",
                      "sha256": "$sha163",
                      "sizeBytes": ${fakeApk163.length()}
                    }
                  }
                }
            """.trimIndent()
            val parsed163 = UpdateChecker.parseVersionJson(json163, "safe")!!
            assertTrue(UpdateChecker.evaluate(parsed163, 10, "1.6.2") is UpdateCheckResult.UpdateAvailable)
            assertTrue(UpdateChecker.verifyFile(fakeApk163, parsed163.apk.sha256))
            assertEquals(AutoInstallStep.PROMPT, AutoInstall.nextStep(true, true, false, 10, 11, 0, 0, 10))
            assertEquals(AutoInstallStep.SILENT, AutoInstall.nextStep(true, true, true, 10, 11, 0, 10, 10))
        } finally {
            fakeApk162.delete()
            fakeApk163.delete()
        }
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(file.readBytes())
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
