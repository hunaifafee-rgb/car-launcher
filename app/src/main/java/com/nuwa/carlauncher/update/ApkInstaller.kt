package com.nuwa.carlauncher.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/** Launches Android's official package installer for a downloaded & verified APK. */
object ApkInstaller {
    const val APK_MIME = "application/vnd.android.package-archive"

    fun fileProviderAuthority(context: Context): String = context.packageName + ".fileprovider"

    /** Android 8.0+ requires the per-app "install unknown apps" allowance. */
    fun canInstallPackages(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openUnknownSourcesSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun launchInstallIntent(context: Context, apk: File): Boolean = install(context, apk)

    fun install(context: Context, apk: File): Boolean {
        if (!apk.isFile) return false
        return try {
            val uri = FileProvider.getUriForFile(context, fileProviderAuthority(context), apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
