package com.nuwa.carlauncher.media

import android.content.Context
import android.content.Intent
import android.widget.Toast

object MusicAppLauncher {
    private val preferredPackages = listOf(
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.apple.android.music",
        "com.joox.music",
        "com.google.android.music"
    )

    fun openPreferredMusicApp(context: Context): Boolean {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        for (pkg in preferredPackages) {
            val launch = pm.getLaunchIntentForPackage(pkg) ?: continue
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                appContext.startActivity(launch)
                true
            } catch (_: Exception) {
                false
            }
        }

        val musicIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_MUSIC)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val matches = try {
            pm.queryIntentActivities(musicIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }
        val chosen = matches.firstOrNull { info ->
            val pkg = info.activityInfo?.packageName
            pkg != null && pkg != appContext.packageName
        }
        if (chosen != null) {
            val pkg = chosen.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg) ?: Intent(musicIntent).setPackage(pkg)
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                appContext.startActivity(launch)
                true
            } catch (_: Exception) {
                Toast.makeText(appContext, "ไม่พบแอปเพลงในเครื่อง", Toast.LENGTH_SHORT).show()
                false
            }
        }

        Toast.makeText(appContext, "ไม่พบแอปเพลงในเครื่อง", Toast.LENGTH_SHORT).show()
        return false
    }
}
