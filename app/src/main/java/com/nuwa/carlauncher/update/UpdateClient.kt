package com.nuwa.carlauncher.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

data class DownloadProgress(val downloadedBytes: Long, val totalBytes: Long) {
    val percent: Int
        get() = if (totalBytes > 0) ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100) else -1
}

/**
 * Lightweight network layer: HttpURLConnection only, manual redirect handling with
 * HTTPS + host allow-list on every hop, streaming to disk (8 KB buffer).
 * No background work: everything runs only while the user is in the update dialog.
 */
class UpdateClient(private val context: Context) {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_REDIRECTS = 6
        private const val MAX_JSON_BYTES = 512 * 1024
        private const val MAX_APK_BYTES = 150L * 1024 * 1024
        private const val USER_AGENT = "CarLauncher-Updater"
        const val UPDATES_DIR = "updates"
    }

    val updatesDir: File get() = File(context.cacheDir, UPDATES_DIR)

    private class Response(val code: Int, val body: String)

    /** Checks for updates: version.json first, GitHub API fallback on 404 / invalid content. */
    suspend fun checkForUpdate(flavor: String): RemoteRelease = withContext(Dispatchers.IO) {
        val primary: RemoteRelease? = try {
            val resp = getText(UpdateChecker.VERSION_JSON_URL)
            when {
                resp.code in 200..299 -> try {
                    UpdateChecker.parseVersionJson(resp.body, flavor)
                } catch (e: UpdateException) {
                    if (e.error == UpdateError.NO_APK_FOR_FLAVOR || e.error == UpdateError.UNSAFE_URL) throw e
                    null // invalid -> fallback
                }
                resp.code == 404 -> null
                resp.code == 403 || resp.code == 429 -> throw UpdateException(UpdateError.RATE_LIMITED)
                else -> null
            }
        } catch (e: UpdateException) {
            if (e.error == UpdateError.OFFLINE || e.error == UpdateError.TIMEOUT ||
                e.error == UpdateError.NO_APK_FOR_FLAVOR || e.error == UpdateError.UNSAFE_URL
            ) throw e
            null
        }
        if (primary != null) return@withContext primary

        val resp = getText(UpdateChecker.GITHUB_API_LATEST_URL, accept = "application/vnd.github+json")
        when (resp.code) {
            in 200..299 -> UpdateChecker.parseGithubApiRelease(resp.body, flavor)
            404 -> throw UpdateException(UpdateError.NOT_FOUND)
            403, 429 -> throw UpdateException(UpdateError.RATE_LIMITED)
            else -> throw UpdateException(UpdateError.SERVER)
        }
    }

    /**
     * Deletes stale files in cacheDir/updates. Keeps only [keepFileName] (a previously
     * downloaded & verified APK) when provided.
     */
    fun clearStaleFiles(keepFileName: String? = null) {
        val dir = updatesDir
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { f ->
            if (!f.name.startsWith(ExternalAppInstaller.FILE_PREFIX) &&
                (keepFileName == null || f.name != keepFileName)) f.delete()
        }
    }

    fun cachedApk(fileName: String): File = File(updatesDir, fileName)

    /**
     * Streams the APK to cacheDir/updates/<fileName> while computing SHA-256 on the fly.
     * Returns the verified file. On checksum mismatch / error the partial file is deleted.
     */
    suspend fun downloadApk(
        asset: ApkAsset,
        onProgress: (DownloadProgress) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (!UpdateChecker.isSafeFileName(asset.fileName)) throw UpdateException(UpdateError.INVALID)
        if (!UpdateChecker.isAllowedUrl(asset.url)) throw UpdateException(UpdateError.UNSAFE_URL)

        val dir = updatesDir
        if (!dir.isDirectory && !dir.mkdirs()) throw UpdateException(UpdateError.STORAGE)
        val part = File(dir, asset.fileName + ".part")
        val target = File(dir, asset.fileName)
        part.delete()

        var conn: HttpURLConnection? = null
        try {
            conn = openFollowingRedirects(asset.url, UpdateChecker.ALLOWED_DOWNLOAD_HOSTS, "application/octet-stream")
            val code = conn.responseCode
            if (code !in 200..299) {
                throw UpdateException(if (code == 404) UpdateError.NOT_FOUND else UpdateError.SERVER)
            }
            val headerLen = conn.contentLengthLong
            val total = if (headerLen > 0) headerLen else asset.sizeBytes
            if (total > MAX_APK_BYTES) throw UpdateException(UpdateError.INVALID)

            val md = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastEmit = 0L
            conn.inputStream.use { input ->
                FileOutputStream(part).use { out ->
                    val buf = ByteArray(8 * 1024)
                    onProgress(DownloadProgress(0, total))
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        downloaded += n
                        if (downloaded > MAX_APK_BYTES) throw UpdateException(UpdateError.INVALID)
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 150) {
                            lastEmit = now
                            onProgress(DownloadProgress(downloaded, total))
                        }
                    }
                    out.flush()
                    try {
                        out.fd.sync()
                    } catch (_: Exception) {
                    }
                }
            }
            onProgress(DownloadProgress(downloaded, if (total > 0) total else downloaded))

            if (headerLen > 0 && downloaded != headerLen) throw UpdateException(UpdateError.CHECKSUM_MISMATCH)
            if (asset.sizeBytes > 0 && downloaded != asset.sizeBytes && !asset.sha256.isNullOrBlank()) {
                throw UpdateException(UpdateError.CHECKSUM_MISMATCH)
            }

            val actual = md.digest().joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
            if (!asset.sha256.isNullOrBlank() && !UpdateChecker.sha256Matches(actual, asset.sha256)) {
                throw UpdateException(UpdateError.CHECKSUM_MISMATCH)
            }
            target.delete()
            if (!part.renameTo(target)) throw UpdateException(UpdateError.STORAGE)
            target
        } catch (e: kotlinx.coroutines.CancellationException) {
            part.delete()
            throw e
        } catch (e: UpdateException) {
            part.delete()
            target.delete()
            throw e
        } catch (e: Exception) {
            part.delete()
            throw mapIo(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun getText(url: String, accept: String = "application/json"): Response {
        var conn: HttpURLConnection? = null
        try {
            conn = openFollowingRedirects(url, UpdateChecker.ALLOWED_CHECK_HOSTS, accept)
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_JSON_BYTES) throw UpdateException(UpdateError.INVALID)
                    out.write(buf, 0, n)
                }
                out.toString("UTF-8")
            } ?: ""
            return Response(code, body)
        } catch (e: UpdateException) {
            throw e
        } catch (e: Exception) {
            throw mapIo(e)
        } finally {
            conn?.disconnect()
        }
    }

    /** Opens [startUrl], following up to MAX_REDIRECTS redirects manually; every hop must be HTTPS + allowed host. */
    private fun openFollowingRedirects(startUrl: String, allowedHosts: Set<String>, accept: String): HttpURLConnection {
        var current = startUrl
        var hops = 0
        while (true) {
            if (!UpdateChecker.isAllowedUrl(current, allowedHosts)) throw UpdateException(UpdateError.UNSAFE_URL)
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", USER_AGENT)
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
                if (location.isNullOrBlank() || ++hops > MAX_REDIRECTS) throw UpdateException(UpdateError.SERVER)
                current = try {
                    URI(current).resolve(location.trim()).toString()
                } catch (_: Exception) {
                    throw UpdateException(UpdateError.UNSAFE_URL)
                }
                continue
            }
            return conn
        }
    }

    private fun mapIo(e: Exception): UpdateException = when (e) {
        is SocketTimeoutException -> UpdateException(UpdateError.TIMEOUT, e)
        is UnknownHostException -> UpdateException(UpdateError.OFFLINE, e)
        is java.net.ConnectException -> UpdateException(UpdateError.OFFLINE, e)
        is java.net.NoRouteToHostException -> UpdateException(UpdateError.OFFLINE, e)
        is javax.net.ssl.SSLException -> UpdateException(UpdateError.OFFLINE, e)
        is IOException -> UpdateException(UpdateError.OFFLINE, e)
        else -> UpdateException(UpdateError.SERVER, e)
    }
}
