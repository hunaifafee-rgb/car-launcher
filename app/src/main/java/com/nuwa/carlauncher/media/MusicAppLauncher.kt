package com.nuwa.carlauncher.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.nuwa.carlauncher.data.AppCatalog
import com.nuwa.carlauncher.data.InstalledApp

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

        fun start(intent: Intent?): Boolean {
            if (intent == null) return false
            return runCatching {
                appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }

        fun explicit(pkg: String, activity: String?): Intent? {
            if (activity.isNullOrBlank()) return null
            return Intent(Intent.ACTION_MAIN)
                .setComponent(ComponentName(pkg, activity))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }

        for (pkg in preferredPackages) {
            if (start(runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull())) return true
        }

        val musicIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_MUSIC)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val matches = runCatching { pm.queryIntentActivities(musicIntent, 0) }.getOrDefault(emptyList())
        for (info in matches) {
            val activity = info.activityInfo ?: continue
            val pkg = activity.packageName ?: continue
            if (pkg == appContext.packageName) continue
            if (start(explicit(pkg, activity.name))) return true
            if (start(runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull())) return true
        }

        // Factory head units often expose "ดนตรี" only as a regular launcher activity.
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = runCatching { pm.queryIntentActivities(launcherIntent, 0) }.getOrDefault(emptyList())
            .mapNotNull { info ->
                val activity = info.activityInfo ?: return@mapNotNull null
                if (activity.packageName == appContext.packageName) return@mapNotNull null
                InstalledApp(
                    activity.packageName,
                    runCatching { info.loadLabel(pm).toString().trim() }.getOrDefault(""),
                    activity.name.orEmpty()
                )
            }
        val music = findLocalMusicApp(AppCatalog.deduplicate(apps))
        if (music != null && start(explicit(music.packageName, music.activityName))) return true

        Toast.makeText(appContext, "ไม่พบแอปเพลงในเครื่อง", Toast.LENGTH_SHORT).show()
        return false
    }

    fun findLocalMusicApp(apps: List<InstalledApp>): InstalledApp? {
        return apps.firstOrNull { it.label.trim() in setOf("ดนตรี", "เพลง", "เพลงในเครื่อง") }
            ?: apps.firstOrNull {
                val label = it.label.lowercase()
                label == "music" || label == "local music" || label == "pureit player" ||
                    label.contains("music player") || label == "เพลงบลูทูธ"
            }
    }
}
