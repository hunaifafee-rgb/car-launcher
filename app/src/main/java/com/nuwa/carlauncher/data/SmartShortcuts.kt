package com.nuwa.carlauncher.data

import androidx.compose.runtime.Immutable
import com.nuwa.carlauncher.media.MediaUiState

@Immutable
data class YoutubeRecommendation(
    val name: String,
    val descriptionThai: String,
    val releaseUrl: String
)

@Immutable
data class MusicDisplayTexts(
    val badge: String?,
    val title: String,
    val subtitle: String
)

object SmartShortcuts {
    const val EQUALIZER314_URL = "https://github.com/bearinmindcat/Equalizer314"

    val YOUTUBE_RECOMMENDATIONS: List<YoutubeRecommendation> = listOf(
        YoutubeRecommendation(
            name = "NewPipe",
            descriptionThai = "เบาที่สุด เหมาะกับจอ Android 9 RAM 2GB ไม่มีโฆษณา",
            releaseUrl = "https://github.com/TeamNewPipe/NewPipe/releases/latest"
        ),
        YoutubeRecommendation(
            name = "PipePipe",
            descriptionThai = "ต่อยอดจาก NewPipe มี SponsorBlock ข้ามช่วงขายของในคลิป",
            releaseUrl = "https://github.com/InfinityLoop1308/PipePipe/releases/latest"
        ),
        YoutubeRecommendation(
            name = "LibreTube",
            descriptionThai = "หน้าตาทันสมัย มี SponsorBlock (ใช้ทรัพยากรมากกว่า NewPipe เล็กน้อย)",
            releaseUrl = "https://github.com/libre-tube/LibreTube/releases/latest"
        )
    )

    private val youtubePriorityTiers: List<Pair<List<String>, List<String>>> = listOf(
        // 1. NewPipe
        listOf("org.schabi.newpipe", "org.schabi.newpipe.nightly") to listOf("newpipe"),
        // 2. PipePipe
        listOf("InfinityLoop1308.NewPipeEnhanced") to listOf("pipepipe"),
        // 3. LibreTube
        listOf("com.github.libretube") to listOf("libretube"),
        // 4. Pure Tuber
        listOf("free.tube.premium.advanced.tuber", "com.puretuber") to listOf("pure tuber", "puretuber"),
        // 5. ReVanced / YouTube
        listOf(
            "app.revanced.android.youtube",
            "app.rvx.android.youtube",
            "com.google.android.youtube"
        ) to listOf("revanced", "youtube")
    )

    private val equalizerExactPackages: Set<String> = setOf(
        "com.android.musicfx",
        "com.bearinmind.equalizer314",
        "com.google.android.musicfx",
        "com.sec.android.app.soundalive",
        "com.dolby.daxappui"
    )

    private val equalizerKeywords: List<String> = listOf(
        "อีควอไลเซอร์",
        "equalizer",
        "echo eq",
        "dsp",
        "musicfx",
        "soundfx",
        "audiofx",
        "bass boost"
    )

    /**
     * Resolves the highest-priority installed ad-free YouTube (or YouTube) app:
     * NewPipe > PipePipe > LibreTube > Pure Tuber > ReVanced / YouTube.
     */
    fun resolveAdFreeYoutubeApp(apps: List<InstalledApp>): InstalledApp? {
        return findAllVideoYoutubeApps(apps).firstOrNull()
    }

    /**
     * Returns all installed YouTube / ad-free YouTube apps ordered by priority.
     */
    fun findAllVideoYoutubeApps(apps: List<InstalledApp>): List<InstalledApp> {
        if (apps.isEmpty()) return emptyList()
        val result = ArrayList<InstalledApp>()
        val used = HashSet<String>()

        for ((exactPkgs, labelKeywords) in youtubePriorityTiers) {
            for (pkg in exactPkgs) {
                val exact = apps.firstOrNull {
                    it.packageName.equals(pkg, ignoreCase = true) && !used.contains(it.packageName)
                }
                if (exact != null) {
                    used.add(exact.packageName)
                    result.add(exact)
                }
            }
            for (app in apps) {
                if (used.contains(app.packageName)) continue
                val labelLower = app.label.lowercase()
                val pkgLower = app.packageName.lowercase()
                if (pkgLower.contains("youtube.music") || labelLower == "yt music" || labelLower == "youtube music") {
                    continue
                }
                val matches = labelKeywords.any { kw ->
                    labelLower.contains(kw) || pkgLower.contains(kw.replace(" ", ""))
                }
                if (matches) {
                    used.add(app.packageName)
                    result.add(app)
                }
            }
        }
        return result
    }

    /**
     * Finds all installed head-unit EQ / DSP apps (e.g. both อีควอไลเซอร์ and Echo EQ).
     */
    fun findEqualizerApps(apps: List<InstalledApp>): List<InstalledApp> {
        if (apps.isEmpty()) return emptyList()
        return apps.filter { app ->
            val pkgLower = app.packageName.lowercase()
            val labelLower = app.label.lowercase()
            if (equalizerExactPackages.any { it.equals(pkgLower, ignoreCase = true) }) {
                true
            } else {
                equalizerKeywords.any { kw ->
                    labelLower.contains(kw) || pkgLower.contains(kw.replace(" ", ""))
                }
            }
        }
    }

    /**
     * Counts only hidden packages that are still installed on the device (ignores stale uninstalled entries).
     */
    fun countInstalledHidden(apps: List<InstalledApp>, hiddenPackages: Set<String>): Int {
        if (apps.isEmpty() || hiddenPackages.isEmpty()) return 0
        return apps.count { hiddenPackages.contains(it.packageName) }
    }

    /**
     * Filters App Drawer items by hidden state cleanly without modifying real installed packages.
     */
    fun filterDrawerApps(
        apps: List<InstalledApp>,
        hiddenPackages: Set<String>,
        showHiddenOnly: Boolean,
        query: String = ""
    ): List<InstalledApp> {
        val baseList = if (showHiddenOnly) {
            apps.filter { hiddenPackages.contains(it.packageName) }
        } else {
            apps.filter { !hiddenPackages.contains(it.packageName) }
        }
        val q = query.trim()
        if (q.isEmpty()) return baseList
        return baseList.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    fun toggleHiddenPackage(hiddenPackages: Set<String>, packageName: String): Set<String> {
        if (packageName.isBlank()) return hiddenPackages
        return if (hiddenPackages.contains(packageName)) {
            hiddenPackages - packageName
        } else {
            hiddenPackages + packageName
        }
    }

    /**
     * Prevents duplicate source badge & track title (e.g. "บลูทูธ" shown twice on head units).
     */
    fun resolveMusicDisplayTexts(media: MediaUiState): MusicDisplayTexts {
        if (!media.hasActiveSession) {
            return MusicDisplayTexts(
                badge = null,
                title = if (media.isPlaying) "กำลังเล่นเพลง" else "ยังไม่มีเพลงกำลังเล่น",
                subtitle = "เปิดแอปเพลงแล้วกดเล่นได้เลย"
            )
        }
        val badge = media.sourceAppName.trim().takeIf { it.isNotEmpty() }
        val rawTitle = media.title.trim()
        val isDuplicate = badge != null && rawTitle.equals(badge, ignoreCase = true)
        val title = when {
            rawTitle.isEmpty() || isDuplicate -> if (media.isPlaying) "กำลังเล่นเพลง" else "พร้อมเล่นเพลง"
            else -> rawTitle
        }
        val rawArtist = media.artist.trim()
        val subtitle = when {
            rawArtist.isNotEmpty() && !rawArtist.equals(badge, ignoreCase = true) && !rawArtist.equals(title, ignoreCase = true) -> rawArtist
            media.isPlaying -> "แตะเพื่อเปิดแอปเพลง"
            else -> "แตะปุ่มเล่นหรือเปิดแอปเพลง"
        }
        return MusicDisplayTexts(
            badge = badge,
            title = title,
            subtitle = subtitle
        )
    }
}
