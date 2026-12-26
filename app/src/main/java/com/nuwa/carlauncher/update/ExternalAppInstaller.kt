package com.nuwa.carlauncher.update

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

enum class ExternalApp(
    val displayName: String,
    val repo: String,
    val packageName: String
) {
    NEWPIPE("NewPipe", "TeamNewPipe/NewPipe", "org.schabi.newpipe"),
    PIPEPIPE("PipePipe", "InfinityLoop1308/PipePipe", "InfinityLoop1309.NewPipeEnhanced"),
    LIBRETUBE("LibreTube", "libre-tube/LibreTube", "com.github.libretube");

    companion object {
        fun fromName(name: String): ExternalApp? = entries.firstOrNull { it.displayName == name }
    }
}

data class ExternalApkAsset(
    val name: String,
    val url: String,
    val sizeBytes: Long = 0L,
    val sha256: String? = null
)

class ExternalInstallException(val thaiMessage: String) : Exception(thaiMessage)

object ExternalApkSelector {
    val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    fun isAllowedUrl(url: String?): Boolean = UpdateChecker.isAllowedUrl(url, ALLOWED_HOSTS)

    private fun usable(assets: List<ExternalApkAsset>): List<ExternalApkAsset> = assets.filter {
        val n = it.name.lowercase()
        n.endsWith(".apk") && !n.contains("debug") && !n.contains("unsigned")
    }

    /** Detects the ABI named by an APK, keeping x86 distinct from x86_64. */
    fun abiOf(name: String): String? {
        val n = name.lowercase()
        return when {
            n.contains("x86_64") || n.contains("x86-64") || n.contains("amd64") -> "x86_64"
            n.contains("arm64") || n.contains("aarch64") -> "arm64-v8a"
            n.contains("armeabi") || n.contains("armv7") -> "armeabi-v7a"
            n.contains("x86") || n.contains("i686") -> "x86"
            n.contains("riscv") || n.contains("mips") -> "unsupported"
            else -> null
        }
    }

    fun selectBestAbiApkAsset(assets: List<ExternalApkAsset>, supportedAbis: List<String>): ExternalApkAsset? {
        val candidates = usable(assets)
        for (raw in supportedAbis) {
            val abi = when (raw.lowercase()) {
                "armeabi" -> "armeabi-v7a"
                else -> raw.lowercase()
            }
            candidates.firstOrNull { abiOf(it.name) == abi }?.let { return it }
        }
        return candidates.firstOrNull { abiOf(it.name) == null && it.name.lowercase().contains("universal") }
            ?: candidates.firstOrNull { abiOf(it.name) == null }
    }

    fun selectForApp(app: ExternalApp, assets: List<ExternalApkAsset>, supportedAbis: List<String>): ExternalApkAsset? {
        val candidates = usable(assets)
        return when (app) {
            ExternalApp.NEWPIPE -> {
                val standard = candidates.filter { !it.name.lowercase().contains("apksigner31") }
                standard.firstOrNull {
                    it.name.startsWith("NewPipe_v", ignoreCase = true) && abiOf(it.name) == null
                } ?: selectBestAbiApkAsset(standard, supportedAbis)
                    ?: selectBestAbiApkAsset(candidates, supportedAbis)
            }
            ExternalApp.PIPEPIPE -> selectBestAbiApkAsset(candidates, supportedAbis)
            ExternalApp.LIBRETUBE ->
                candidates.firstOrNull { it.name.equals("app-release.apk", ignoreCase = true) }
                    ?: candidates.firstOrNull {
                        it.name.lowercase().contains("universal") && abiOf(it.name) == null
                    }
                    ?: selectBestAbiApkAsset(candidates, supportedAbis)
        }
    }
}

/** Downloads third-party apps only on user request; no third-party APK is bundled. */
class ExternalAppInstaller(context: Context) {
    private val context = context.applicationContext

    companion object {
        const val FILE_PREFIX = "external-"
        private const val MAX_APK_BYTES = 200L * 1024 * 1024
        private const val MAX_JSON_BYTES = 2 * 1024 * 1024
    }

    suspend fun download(
        app: ExternalApp,
        onProgress: (DownloadProgress) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val json = fetchRelease(app)
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            throw ExternalInstallException("GitHub ส่งข้อมูลที่อ่านไม่ได้ กรุณาลองใหม่หรือกด เปิดหน้าเว็บ")
        }
        val array = root.optJSONArray("assets")
        val assets = ArrayList<ExternalApkAsset>()
        if (array != null) {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val digest = item.optString("digest", "")
                val sha = if (digest.startsWith("sha256:", ignoreCase = true)) {
                    digest.substringAfter(":").lowercase()
                } else null
                assets.add(
                    ExternalApkAsset(
                        name = item.optString("name", ""),
                        url = item.optString("browser_download_url", ""),
                        sizeBytes = item.optLong("size", 0L),
                        sha256 = sha
                    )
                )
            }
        }
        val asset = ExternalApkSelector.selectForApp(app, assets, Build.SUPPORTED_ABIS.toList())
            ?: throw ExternalInstallException("ไม่พบไฟล์ APK ของ ${app.displayName} ที่ตรงกับเครื่องนี้ กรุณากด เปิดหน้าเว็บ")
        if (!ExternalApkSelector.isAllowedUrl(asset.url)) {
            throw ExternalInstallException("ลิงก์ดาวน์โหลดไม่ใช่แหล่ง GitHub ที่อนุญาต จึงยกเลิกการดาวน์โหลด")
        }
        if (asset.sha256 != null && !UpdateChecker.isValidSha256(asset.sha256)) {
            throw ExternalInstallException("ข้อมูลตรวจสอบไฟล์จาก GitHub ไม่ถูกต้อง")
        }

        val dir = File(context.cacheDir, UpdateClient.UPDATES_DIR)
        if (!dir.isDirectory && !dir.mkdirs()) {
            throw ExternalInstallException("ไม่สามารถสร้างพื้นที่เก็บไฟล์ดาวน์โหลดได้")
        }
        // Keep only one external download to save storage on the head unit.
        dir.listFiles()?.filter { it.name.startsWith(FILE_PREFIX) }?.forEach { it.delete() }
        val target = File(dir, FILE_PREFIX + app.name.lowercase() + ".apk")
        val part = File(dir, FILE_PREFIX + app.name.lowercase() + ".apk.part")
        var conn: HttpURLConnection? = null
        try {
            conn = open(asset.url, "application/octet-stream")
            checkStatus(conn.responseCode)
            val headerLen = conn.contentLengthLong
            val total = if (asset.sizeBytes > 0) asset.sizeBytes else headerLen
            if (total > MAX_APK_BYTES) throw ExternalInstallException("ไฟล์ APK มีขนาดใหญ่เกินกำหนด")
            val md = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastEmit = 0L
            withContext(Dispatchers.Main) { onProgress(DownloadProgress(0, total)) }
            conn.inputStream.use { input ->
                FileOutputStream(part).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        md.update(buffer, 0, n)
                        downloaded += n
                        if (downloaded > MAX_APK_BYTES) throw ExternalInstallException("ไฟล์ APK มีขนาดใหญ่เกินกำหนด")
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 150) {
                            lastEmit = now
                            val progress = DownloadProgress(downloaded, total)
                            withContext(Dispatchers.Main) { onProgress(progress) }
                        }
                    }
                    out.flush()
                }
            }
            coroutineContext.ensureActive()
            if (downloaded == 0L ||
                (headerLen > 0 && downloaded != headerLen) ||
                (asset.sizeBytes > 0 && downloaded != asset.sizeBytes)
            ) {
                throw ExternalInstallException("ดาวน์โหลดไฟล์ไม่ครบ กรุณาลองใหม่อีกครั้ง")
            }
            val actual = md.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            if (asset.sha256 != null && !UpdateChecker.sha256Matches(actual, asset.sha256)) {
                throw ExternalInstallException("ตรวจสอบ SHA-256 ไม่ผ่าน ไฟล์อาจเสียหาย กรุณาดาวน์โหลดใหม่")
            }

            target.delete()
            if (!part.renameTo(target)) throw ExternalInstallException("ไม่สามารถบันทึกไฟล์ APK ได้")
            @Suppress("DEPRECATION")
            val archive = context.packageManager.getPackageArchiveInfo(target.absolutePath, 0)
                ?: throw ExternalInstallException("ไฟล์ที่ดาวน์โหลดไม่ใช่ APK ที่ Android อ่านได้")
            if (archive.packageName != app.packageName) {
                throw ExternalInstallException("ไฟล์ที่ดาวน์โหลดไม่ตรงกับแอป ${app.displayName} จึงยกเลิกการติดตั้ง")
            }
            val minSdk = archive.applicationInfo?.minSdkVersion ?: 0
            if (minSdk > Build.VERSION.SDK_INT) {
                throw ExternalInstallException("${app.displayName} เวอร์ชันนี้ต้องใช้ Android รุ่นใหม่กว่าเครื่องนี้ ลองเลือกแอปอื่นได้")
            }
            withContext(Dispatchers.Main) {
                onProgress(DownloadProgress(downloaded, if (total > 0) total else downloaded))
            }
            target
        } catch (e: Exception) {
            part.delete()
            target.delete()
            throw e
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun fetchRelease(app: ExternalApp): String {
        val conn = open("https://api.github.com/repos/${app.repo}/releases/latest", "application/vnd.github+json")
        try {
            checkStatus(conn.responseCode)
            return conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    coroutineContext.ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (out.size() + n > MAX_JSON_BYTES) throw ExternalInstallException("ข้อมูลจาก GitHub มีขนาดใหญ่ผิดปกติ")
                    out.write(buffer, 0, n)
                }
                out.toString("UTF-8")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun checkStatus(code: Int) {
        if (code in 200..299) return
        throw ExternalInstallException(
            when (code) {
                403, 429 -> "GitHub จำกัดจำนวนครั้งในการดาวน์โหลดชั่วคราว กรุณารอสักครู่หรือกด เปิดหน้าเว็บ"
                404 -> "ไม่พบไฟล์รุ่นล่าสุดบน GitHub กรุณากด เปิดหน้าเว็บ"
                else -> "GitHub ตอบกลับผิดพลาด ($code) กรุณาลองใหม่หรือกด เปิดหน้าเว็บ"
            }
        )
    }

    private suspend fun open(startUrl: String, accept: String): HttpURLConnection {
        var current = startUrl
        var hops = 0
        while (true) {
            coroutineContext.ensureActive()
            if (!ExternalApkSelector.isAllowedUrl(current)) {
                throw ExternalInstallException("ระบบหยุดการเชื่อมต่อ เพราะลิงก์ไม่ใช่ HTTPS ของ GitHub ที่อนุญาต")
            }
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 20_000
                useCaches = false
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "CarLauncher-Updater")
                setRequestProperty("Accept-Encoding", "identity")
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                conn.disconnect()
                throw e
            }
            if (code in intArrayOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || ++hops > 6) {
                    throw ExternalInstallException("GitHub เปลี่ยนเส้นทางดาวน์โหลดผิดปกติ กรุณากด เปิดหน้าเว็บ")
                }
                current = try {
                    URI(current).resolve(location.trim()).toString()
                } catch (_: Exception) {
                    throw ExternalInstallException("ลิงก์ดาวน์โหลดจาก GitHub ไม่ถูกต้อง")
                }
                continue
            }
            return conn
        }
    }

    fun errorMessage(e: Exception): String = when (e) {
        is CancellationException -> "ยกเลิกการดาวน์โหลดแล้ว"
        is ExternalInstallException -> e.thaiMessage
        is SocketTimeoutException -> "การเชื่อมต่อ GitHub ใช้เวลานานเกินไป กรุณาลองใหม่หรือกด เปิดหน้าเว็บ"
        is java.io.IOException -> "ดาวน์โหลดไม่สำเร็จ ตรวจสอบอินเทอร์เน็ตและพื้นที่ว่าง หรือกด เปิดหน้าเว็บ"
        else -> "ไม่สามารถดาวน์โหลดแอปได้ กรุณาลองใหม่หรือกด เปิดหน้าเว็บ"
    }
}
