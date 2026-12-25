package com.nuwa.carlauncher.update

import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.URI
import java.security.MessageDigest

/** One APK entry for a specific flavor (safe / full). */
data class ApkAsset(
    val fileName: String,
    val url: String,
    /** Lowercase 64-char hex, or null when the fallback source has no checksum. */
    val sha256: String?,
    val sizeBytes: Long
)

data class RemoteRelease(
    val versionCode: Int?,
    val versionName: String,
    val releaseNotes: String,
    val publishedAt: String,
    val apk: ApkAsset,
    val fromFallbackApi: Boolean
) {
    val hasChecksum: Boolean get() = !apk.sha256.isNullOrBlank()
}

sealed class UpdateCheckResult {
    data class UpToDate(val release: RemoteRelease) : UpdateCheckResult()
    data class UpdateAvailable(val release: RemoteRelease) : UpdateCheckResult()
}

/**
 * Pure (no Android framework state) logic for the manual updater:
 * parsing version.json, parsing the GitHub Releases API fallback,
 * version comparison, URL allow-listing and SHA-256 helpers.
 */
object UpdateChecker {
    const val GITHUB_REPO = "hunaifafee-rgb/car-launcher"
    const val VERSION_JSON_URL = "https://github.com/$GITHUB_REPO/releases/latest/download/version.json"
    const val GITHUB_API_LATEST_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"

    /** Hosts allowed for APK downloads and for every redirect hop. */
    val ALLOWED_DOWNLOAD_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    /** Hosts allowed for the version check itself (adds the GitHub API fallback host). */
    val ALLOWED_CHECK_HOSTS = ALLOWED_DOWNLOAD_HOSTS + "api.github.com"

    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
    private val FILE_NAME_REGEX = Regex("^[A-Za-z0-9._-]{1,120}\\.apk$")

    fun isValidSha256(value: String?): Boolean = value != null && SHA256_REGEX.matches(value.trim())

    fun isSafeFileName(name: String?): Boolean =
        name != null && FILE_NAME_REGEX.matches(name) && !name.contains("..")

    /** HTTPS only, no user-info, default port, host must be in [allowedHosts]. */
    fun isAllowedUrl(url: String?, allowedHosts: Set<String> = ALLOWED_DOWNLOAD_HOSTS): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return false
        }
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        if (uri.rawUserInfo != null) return false
        if (uri.port != -1 && uri.port != 443) return false
        val host = uri.host?.lowercase() ?: return false
        return host in allowedHosts
    }

    fun normalizeFlavor(flavor: String?): String =
        if (flavor?.trim()?.lowercase() == "full") "full" else "safe"

    fun flavorLabel(flavor: String?): String =
        if (normalizeFlavor(flavor) == "full") "Full" else "Safe"

    /** Parses version.json and picks the APK for [flavor]. Throws [UpdateException] if invalid. */
    fun parseVersionJson(json: String, flavor: String): RemoteRelease {
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            throw UpdateException(UpdateError.INVALID)
        }
        val versionCode = root.optInt("versionCode", -1)
        val versionName = root.optString("versionName", "").trim()
        if (versionCode <= 0 || versionName.isEmpty()) throw UpdateException(UpdateError.INVALID)

        val apks = root.optJSONObject("apks") ?: throw UpdateException(UpdateError.INVALID)
        val entry = apks.optJSONObject(normalizeFlavor(flavor)) ?: throw UpdateException(UpdateError.NO_APK_FOR_FLAVOR)
        val fileName = entry.optString("fileName", "").trim()
        val url = entry.optString("url", "").trim()
        val sha = entry.optString("sha256", "").trim()
        val size = entry.optLong("sizeBytes", -1L)

        if (!isSafeFileName(fileName)) throw UpdateException(UpdateError.INVALID)
        if (!isAllowedUrl(url)) throw UpdateException(UpdateError.UNSAFE_URL)
        // version.json must always carry a strict SHA-256
        if (!isValidSha256(sha)) throw UpdateException(UpdateError.INVALID)

        return RemoteRelease(
            versionCode = versionCode,
            versionName = versionName.removePrefix("v"),
            releaseNotes = root.optString("releaseNotes", "").trim(),
            publishedAt = root.optString("publishedAt", "").trim(),
            apk = ApkAsset(fileName, url, sha.lowercase(), size),
            fromFallbackApi = false
        )
    }

    /**
     * Parses GitHub API `releases/latest`: tag_name, body, and the asset named
     * `CarLauncher-<flavor>-*.apk`. Uses the asset `digest` ("sha256:...") when GitHub provides it.
     */
    fun parseGithubApiRelease(json: String, flavor: String): RemoteRelease {
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            throw UpdateException(UpdateError.INVALID)
        }
        if (root.optBoolean("draft", false)) throw UpdateException(UpdateError.NOT_FOUND)
        val tag = root.optString("tag_name", "").trim()
        if (tag.isEmpty()) throw UpdateException(UpdateError.INVALID)
        val versionName = tag.removePrefix("v").removePrefix("V")
        val body = root.optString("body", "").let { if (it == "null") "" else it }.trim()
        val publishedAt = root.optString("published_at", "").take(10)

        val f = normalizeFlavor(flavor)
        val prefix = "CarLauncher-$f-"
        val assets = root.optJSONArray("assets")
        var chosen: JSONObject? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name", "")
                if (name.startsWith(prefix, ignoreCase = true) && name.endsWith(".apk", ignoreCase = true)) {
                    chosen = a
                    break
                }
            }
        }
        val asset = chosen ?: throw UpdateException(UpdateError.NO_APK_FOR_FLAVOR)
        val fileName = asset.optString("name", "").trim()
        val url = asset.optString("browser_download_url", "").trim()
        if (!isSafeFileName(fileName)) throw UpdateException(UpdateError.INVALID)
        if (!isAllowedUrl(url)) throw UpdateException(UpdateError.UNSAFE_URL)

        val digest = asset.optString("digest", "").trim()
        val sha = if (digest.startsWith("sha256:", ignoreCase = true)) {
            digest.substring(7).trim().takeIf { isValidSha256(it) }?.lowercase()
        } else null

        return RemoteRelease(
            versionCode = extractVersionCodeFromNotes(body),
            versionName = versionName,
            releaseNotes = body,
            publishedAt = publishedAt,
            apk = ApkAsset(fileName, url, sha, asset.optLong("size", -1L)),
            fromFallbackApi = true
        )
    }

    /** Looks for "versionCode: 3" / "versionCode = 3" / "\"versionCode\": 3" inside release notes. */
    fun extractVersionCodeFromNotes(notes: String?): Int? {
        if (notes.isNullOrBlank()) return null
        val m = Regex("""versionCode"?\s*[:=]\s*(\d{1,9})""", RegexOption.IGNORE_CASE).find(notes) ?: return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }

    /** Compares dotted numeric versions, e.g. "1.10.0" > "1.9.2". Non-numeric suffixes are ignored. */
    fun compareVersionNames(a: String, b: String): Int {
        fun parts(s: String) = s.trim().removePrefix("v").removePrefix("V")
            .split('.', '-', '_', '+')
            .map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isNewer(remote: RemoteRelease, currentVersionCode: Int, currentVersionName: String): Boolean {
        val rc = remote.versionCode
        return if (rc != null) rc > currentVersionCode
        else compareVersionNames(remote.versionName, currentVersionName) > 0
    }

    fun evaluate(remote: RemoteRelease, currentVersionCode: Int, currentVersionName: String): UpdateCheckResult =
        if (isNewer(remote, currentVersionCode, currentVersionName)) UpdateCheckResult.UpdateAvailable(remote)
        else UpdateCheckResult.UpToDate(remote)

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return toHex(digest)
    }

    /** Streams the file in small buffers — never loads the whole APK into RAM. */
    fun sha256OfFile(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return toHex(md.digest())
    }

    fun sha256Matches(actual: String?, expected: String?): Boolean {
        if (actual == null || expected == null) return false
        val a = actual.trim().lowercase()
        val e = expected.trim().lowercase()
        if (!isValidSha256(e) || !isValidSha256(a)) return false
        return MessageDigest.isEqual(a.toByteArray(Charsets.US_ASCII), e.toByteArray(Charsets.US_ASCII))
    }

    /** Verifies [file] against [expectedSha256]. Returns true when no checksum is available (fallback without digest). */
    fun verifyFile(file: File, expectedSha256: String?): Boolean {
        if (expectedSha256.isNullOrBlank()) return true
        if (!file.isFile) return false
        return sha256Matches(sha256OfFile(file), expectedSha256)
    }

    fun formatMb(bytes: Long): String {
        if (bytes < 0) return "—"
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.2f MB", mb)
    }

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            if (v < 16) sb.append('0')
            sb.append(Integer.toHexString(v))
        }
        return sb.toString()
    }

    const val DEFAULT_AUTO_CHECK_INTERVAL_MS: Long = 6L * 3600_000L

    fun shouldAutoCheck(
        enabled: Boolean,
        lastCheckMs: Long,
        nowMs: Long,
        intervalMs: Long = DEFAULT_AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (!enabled) return false
        if (lastCheckMs <= 0L) return true
        if (nowMs < lastCheckMs) return true
        return (nowMs - lastCheckMs) >= intervalMs.coerceAtLeast(0L)
    }
}

enum class UpdateError {
    OFFLINE,
    TIMEOUT,
    NOT_FOUND,
    INVALID,
    UNSAFE_URL,
    NO_APK_FOR_FLAVOR,
    RATE_LIMITED,
    SERVER,
    STORAGE,
    CHECKSUM_MISMATCH,
    CANCELLED
}

class UpdateException(val error: UpdateError, cause: Throwable? = null) : Exception(error.name, cause)

object UpdateMessages {
    fun thai(error: UpdateError): String = when (error) {
        UpdateError.OFFLINE -> "เชื่อมต่ออินเทอร์เน็ตไม่ได้ กรุณาตรวจสอบ Wi-Fi หรือสัญญาณเครือข่ายแล้วลองใหม่"
        UpdateError.TIMEOUT -> "หมดเวลาเชื่อมต่อ GitHub กรุณาลองใหม่อีกครั้ง"
        UpdateError.NOT_FOUND -> "ยังไม่พบไฟล์อัปเดตบน GitHub"
        UpdateError.INVALID -> "ข้อมูลอัปเดตบน GitHub ไม่ถูกต้อง กรุณาลองใหม่ภายหลัง"
        UpdateError.UNSAFE_URL -> "ลิงก์ดาวน์โหลดไม่ปลอดภัย (ต้องเป็น HTTPS จาก GitHub เท่านั้น) จึงยกเลิกการอัปเดต"
        UpdateError.NO_APK_FOR_FLAVOR -> "ไม่พบไฟล์ APK สำหรับรุ่นนี้ใน Release ล่าสุดบน GitHub"
        UpdateError.RATE_LIMITED -> "GitHub จำกัดจำนวนการเรียกชั่วคราว กรุณาลองใหม่ภายหลัง"
        UpdateError.SERVER -> "GitHub ตอบกลับผิดพลาด กรุณาลองใหม่ภายหลัง"
        UpdateError.STORAGE -> "บันทึกไฟล์ไม่สำเร็จ พื้นที่เก็บข้อมูลอาจไม่พอ"
        UpdateError.CHECKSUM_MISMATCH -> "ไฟล์ไม่สมบูรณ์หรือ SHA-256 ไม่ตรง กรุณาลองใหม่"
        UpdateError.CANCELLED -> "ยกเลิกการดาวน์โหลดแล้ว"
    }
}
