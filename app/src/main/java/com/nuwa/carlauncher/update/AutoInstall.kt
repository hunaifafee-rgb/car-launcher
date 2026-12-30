package com.nuwa.carlauncher.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.annotation.RequiresApi
import com.nuwa.carlauncher.data.ApkValidationCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class AutoInstallStep { NONE, SILENT, PROMPT }

/** Installs an already downloaded and checked update with as few taps as Android allows. */
object AutoInstall {
    /** Each way is tried once per version, so a refusal never turns into a loop. */
    fun nextStep(
        enabled: Boolean,
        canInstall: Boolean,
        silentSupported: Boolean,
        currentCode: Int,
        readyCode: Int,
        dismissedCode: Int,
        silentTriedCode: Int,
        promptTriedCode: Int
    ): AutoInstallStep = when {
        !enabled || !canInstall || readyCode <= currentCode || readyCode == dismissedCode -> AutoInstallStep.NONE
        silentSupported && silentTriedCode != readyCode -> AutoInstallStep.SILENT
        promptTriedCode != readyCode -> AutoInstallStep.PROMPT
        else -> AutoInstallStep.NONE
    }

    /** The confirmation may open by itself only just after switching on, or after a real stop (not a red light). */
    fun mayPrompt(msSinceBoot: Long, stoppedMs: Long?): Boolean =
        msSinceBoot <= JUST_BOOTED_MS || (stoppedMs ?: 0L) >= PARKED_MS

    /** Android 12+ lets an app update itself without a confirmation screen. */
    val silentSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    private val validationCache = ApkValidationCache()

    fun isUpdateFile(context: Context, apk: File, versionCode: Int): Boolean {
        if (!apk.isFile) return false
        val len = apk.length()
        val mtime = apk.lastModified()
        if (len <= 0L) return false
        return validationCache.getOrPut(apk.path, len, mtime, versionCode) {
            val info = runCatching { context.packageManager.getPackageArchiveInfo(apk.path, 0) }.getOrNull()
                ?: return@getOrPut false
            @Suppress("DEPRECATION")
            info.packageName == context.packageName && info.versionCode == versionCode
        }
    }

    /** Background-thread wrapper so Main Thread never parses APK archives. */
    suspend fun isUpdateFileAsync(context: Context, apk: File, versionCode: Int): Boolean =
        withContext(Dispatchers.IO) { isUpdateFile(context, apk, versionCode) }

    /** Android checks the signature and, when it succeeds, restarts the app on the new version. */
    @RequiresApi(Build.VERSION_CODES.S)
    fun installSilently(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        // Sessions left waiting for a confirmation that was never shown.
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("update.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                // No receiver: if Android wants a confirmation after all, the normal prompt comes next.
                val status = PendingIntent.getBroadcast(
                    context, id, Intent("${context.packageName}.UPDATE_STATUS").setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(status.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    private const val JUST_BOOTED_MS = 120_000L
    private const val PARKED_MS = 180_000L
}
