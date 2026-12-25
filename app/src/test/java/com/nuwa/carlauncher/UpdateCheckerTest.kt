package com.nuwa.carlauncher

import com.nuwa.carlauncher.update.UpdateCheckResult
import com.nuwa.carlauncher.update.UpdateChecker
import com.nuwa.carlauncher.update.UpdateError
import com.nuwa.carlauncher.update.UpdateException
import com.nuwa.carlauncher.update.UpdateMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UpdateCheckerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val safeSha = "a".repeat(64)
    private val fullSha = "B".repeat(64)
    private val base = "https://github.com/hunaifafee-rgb/car-launcher/releases/download/v1.3.0/"

    private fun versionJson(
        code: Int = 4,
        safeUrl: String = base + "CarLauncher-safe-v1.3.0.apk",
        safeShaValue: String = safeSha,
        safeFileName: String = "CarLauncher-safe-v1.3.0.apk"
    ): String {
        val root = org.json.JSONObject()
        root.put("versionCode", code)
        root.put("versionName", "1.3.0")
        root.put("releaseNotes", "แก้ไขข้อผิดพลาด")
        root.put("publishedAt", "2026-12-25")
        val apks = org.json.JSONObject()
        apks.put("safe", org.json.JSONObject()
            .put("fileName", safeFileName).put("url", safeUrl).put("sha256", safeShaValue).put("sizeBytes", 1373276))
        apks.put("full", org.json.JSONObject()
            .put("fileName", "CarLauncher-full-v1.3.0.apk").put("url", base + "CarLauncher-full-v1.3.0.apk")
            .put("sha256", fullSha).put("sizeBytes", 1373524))
        root.put("apks", apks)
        return root.toString()
    }

    private fun apiJson(digestSafe: String? = null, notes: String = "อัปเดตใหม่\nversionCode: 4"): String {
        val root = org.json.JSONObject()
        root.put("tag_name", "v1.3.0")
        root.put("draft", false)
        root.put("published_at", "2026-12-25T10:00:00Z")
        root.put("body", notes)
        val assets = org.json.JSONArray()
        assets.put(org.json.JSONObject().put("name", "version.json").put("browser_download_url", base + "version.json").put("size", 600))
        val safe = org.json.JSONObject().put("name", "CarLauncher-safe-v1.3.0.apk")
            .put("browser_download_url", base + "CarLauncher-safe-v1.3.0.apk").put("size", 111)
        if (digestSafe != null) safe.put("digest", digestSafe)
        assets.put(safe)
        assets.put(org.json.JSONObject().put("name", "CarLauncher-full-v1.3.0.apk")
            .put("browser_download_url", base + "CarLauncher-full-v1.3.0.apk").put("size", 222))
        root.put("assets", assets)
        return root.toString()
    }

    private fun expectError(expected: UpdateError, block: () -> Unit) {
        try {
            block()
            fail("expected $expected")
        } catch (e: UpdateException) {
            assertEquals(expected, e.error)
        }
    }

    @Test
    fun parsesVersionJsonAndPicksSafeFlavor() {
        val r = UpdateChecker.parseVersionJson(versionJson(), "safe")
        assertEquals(4, r.versionCode)
        assertEquals("1.3.0", r.versionName)
        assertEquals("แก้ไขข้อผิดพลาด", r.releaseNotes)
        assertEquals("2026-12-25", r.publishedAt)
        assertEquals("CarLauncher-safe-v1.3.0.apk", r.apk.fileName)
        assertEquals(safeSha, r.apk.sha256)
        assertEquals(1373276L, r.apk.sizeBytes)
        assertFalse(r.fromFallbackApi)
        assertTrue(r.hasChecksum)
    }

    @Test
    fun picksFullFlavorAndLowercasesSha() {
        val r = UpdateChecker.parseVersionJson(versionJson(), "full")
        assertEquals("CarLauncher-full-v1.3.0.apk", r.apk.fileName)
        assertEquals("b".repeat(64), r.apk.sha256)
        assertEquals("CarLauncher-safe-v1.3.0.apk", UpdateChecker.parseVersionJson(versionJson(), "other").apk.fileName)
    }

    @Test
    fun comparesVersionCodeAgainstCurrent() {
        val newer = UpdateChecker.parseVersionJson(versionJson(code = 4), "safe")
        val same = UpdateChecker.parseVersionJson(versionJson(code = 3), "safe")
        val older = UpdateChecker.parseVersionJson(versionJson(code = 2), "safe")
        assertTrue(UpdateChecker.evaluate(newer, 3, "1.2.0") is UpdateCheckResult.UpdateAvailable)
        assertTrue(UpdateChecker.evaluate(same, 3, "1.2.0") is UpdateCheckResult.UpToDate)
        assertTrue(UpdateChecker.evaluate(older, 3, "1.2.0") is UpdateCheckResult.UpToDate)
    }

    @Test
    fun rejectsNonHttpsAndUnexpectedDownloadUrls() {
        assertTrue(UpdateChecker.isAllowedUrl("https://github.com/a/b/releases/download/v1/x.apk"))
        assertTrue(UpdateChecker.isAllowedUrl("https://objects.githubusercontent.com/x"))
        assertTrue(UpdateChecker.isAllowedUrl("https://release-assets.githubusercontent.com/x?sig=1"))
        assertFalse(UpdateChecker.isAllowedUrl("http://github.com/a/b.apk"))
        assertFalse(UpdateChecker.isAllowedUrl("https://evil.example.com/x.apk"))
        assertFalse(UpdateChecker.isAllowedUrl("https://github.com.evil.com/x.apk"))
        assertFalse(UpdateChecker.isAllowedUrl("https://raw.githubusercontent.com/x.apk"))
        assertFalse(UpdateChecker.isAllowedUrl("https://user@github.com/x.apk"))
        assertFalse(UpdateChecker.isAllowedUrl("https://github.com:8443/x.apk"))
        assertFalse(UpdateChecker.isAllowedUrl("file:///sdcard/x.apk"))
        assertFalse(UpdateChecker.isAllowedUrl(null))
        assertTrue(UpdateChecker.isAllowedUrl(UpdateChecker.GITHUB_API_LATEST_URL, UpdateChecker.ALLOWED_CHECK_HOSTS))
        assertFalse(UpdateChecker.isAllowedUrl(UpdateChecker.GITHUB_API_LATEST_URL))

        expectError(UpdateError.UNSAFE_URL) {
            UpdateChecker.parseVersionJson(versionJson(safeUrl = "http://github.com/x/CarLauncher-safe-v1.3.0.apk"), "safe")
        }
        expectError(UpdateError.UNSAFE_URL) {
            UpdateChecker.parseVersionJson(versionJson(safeUrl = "https://example.com/CarLauncher-safe-v1.3.0.apk"), "safe")
        }
    }

    @Test
    fun rejectsInvalidVersionJson() {
        expectError(UpdateError.INVALID) { UpdateChecker.parseVersionJson("not json", "safe") }
        expectError(UpdateError.INVALID) { UpdateChecker.parseVersionJson(versionJson(safeShaValue = "abc"), "safe") }
        expectError(UpdateError.INVALID) { UpdateChecker.parseVersionJson(versionJson(code = 0), "safe") }
        expectError(UpdateError.INVALID) { UpdateChecker.parseVersionJson("""{"versionCode":4,"versionName":"1.3.0"}""", "safe") }
        expectError(UpdateError.INVALID) { UpdateChecker.parseVersionJson(versionJson(safeFileName = "../CarLauncher-safe-v1.3.0.apk"), "safe") }
        assertFalse(UpdateChecker.isSafeFileName("../x.apk"))
        assertFalse(UpdateChecker.isSafeFileName("a/b.apk"))
        assertTrue(UpdateChecker.isSafeFileName("CarLauncher-safe-v1.2.0.apk"))
    }

    @Test
    fun sha256HelperComputesKnownDigestAndDetectsMismatch() {
        val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(abc, UpdateChecker.sha256Hex("abc".toByteArray()))
        val f: File = tmp.newFile("CarLauncher-safe-v1.3.0.apk")
        f.writeText("abc")
        assertEquals(abc, UpdateChecker.sha256OfFile(f))
        assertTrue(UpdateChecker.verifyFile(f, abc.uppercase()))
        assertFalse(UpdateChecker.verifyFile(f, "0".repeat(64)))
        assertFalse(UpdateChecker.sha256Matches("abcd", "abcd"))
        assertTrue(UpdateChecker.verifyFile(f, null))
        assertFalse(UpdateChecker.verifyFile(File(tmp.root, "missing.apk"), "0".repeat(64)))
    }

    @Test
    fun parsesGithubApiFallbackAndPicksFlavorAsset() {
        val safe = UpdateChecker.parseGithubApiRelease(apiJson(), "safe")
        assertEquals("1.3.0", safe.versionName)
        assertEquals(4, safe.versionCode)
        assertEquals("CarLauncher-safe-v1.3.0.apk", safe.apk.fileName)
        assertEquals(111L, safe.apk.sizeBytes)
        assertEquals("2026-12-25", safe.publishedAt)
        assertTrue(safe.releaseNotes.startsWith("อัปเดตใหม่"))
        assertTrue(safe.fromFallbackApi)
        assertFalse(safe.hasChecksum)
        assertNull(safe.apk.sha256)

        val full = UpdateChecker.parseGithubApiRelease(apiJson(), "full")
        assertEquals("CarLauncher-full-v1.3.0.apk", full.apk.fileName)
        assertEquals(222L, full.apk.sizeBytes)

        val withDigest = UpdateChecker.parseGithubApiRelease(apiJson("sha256:" + "C".repeat(64)), "safe")
        assertEquals("c".repeat(64), withDigest.apk.sha256)
    }

    @Test
    fun fallbackWithoutVersionCodeComparesVersionNames() {
        val r = UpdateChecker.parseGithubApiRelease(apiJson(notes = "อัปเดตใหม่"), "safe")
        assertNull(r.versionCode)
        assertTrue(UpdateChecker.evaluate(r, 3, "1.2.0") is UpdateCheckResult.UpdateAvailable)
        assertTrue(UpdateChecker.evaluate(r, 3, "1.3.0") is UpdateCheckResult.UpToDate)
        assertTrue(UpdateChecker.evaluate(r, 3, "1.10.0") is UpdateCheckResult.UpToDate)
        assertTrue(UpdateChecker.compareVersionNames("1.10.0", "1.9.9") > 0)
        assertEquals(0, UpdateChecker.compareVersionNames("v1.2", "1.2.0"))
        assertEquals(7, UpdateChecker.extractVersionCodeFromNotes("\"versionCode\": 7"))
        assertEquals(5, UpdateChecker.extractVersionCodeFromNotes("versionCode = 5"))
    }

    @Test
    fun fallbackRejectsMissingFlavorAssetAndBadUrls() {
        expectError(UpdateError.NO_APK_FOR_FLAVOR) {
            UpdateChecker.parseGithubApiRelease(apiJson().replace("CarLauncher-full-", "Other-full-"), "full")
        }
        expectError(UpdateError.UNSAFE_URL) {
            UpdateChecker.parseGithubApiRelease(
                apiJson().replace(base + "CarLauncher-safe", "http://github.com/hunaifafee-rgb/car-launcher/releases/download/v1.3.0/CarLauncher-safe"),
                "safe"
            )
        }
        expectError(UpdateError.INVALID) { UpdateChecker.parseGithubApiRelease("{}", "safe") }
    }

    @Test
    fun thaiErrorMessagesArePresent() {
        assertEquals("ไฟล์ไม่สมบูรณ์หรือ SHA-256 ไม่ตรง กรุณาลองใหม่", UpdateMessages.thai(UpdateError.CHECKSUM_MISMATCH))
        assertEquals("ยังไม่พบไฟล์อัปเดตบน GitHub", UpdateMessages.thai(UpdateError.NOT_FOUND))
        assertEquals("Safe", UpdateChecker.flavorLabel("safe"))
        assertEquals("Full", UpdateChecker.flavorLabel("full"))
    }

    @Test
    fun autoUpdateThrottleRespectsIntervalAndClockSkew() {
        val sixHours = UpdateChecker.DEFAULT_AUTO_CHECK_INTERVAL_MS
        val t0 = 1_700_000_000_000L

        assertFalse(UpdateChecker.shouldAutoCheck(enabled = false, lastCheckMs = 0L, nowMs = t0))
        assertTrue(UpdateChecker.shouldAutoCheck(enabled = true, lastCheckMs = 0L, nowMs = t0))
        assertFalse(UpdateChecker.shouldAutoCheck(enabled = true, lastCheckMs = t0, nowMs = t0 + sixHours - 1_000L))
        assertTrue(UpdateChecker.shouldAutoCheck(enabled = true, lastCheckMs = t0, nowMs = t0 + sixHours))
        // Clock skew backward allows check safely
        assertTrue(UpdateChecker.shouldAutoCheck(enabled = true, lastCheckMs = t0, nowMs = t0 - 60_000L))
    }
}
