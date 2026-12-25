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

data class HideSuggestion(
    val app: InstalledApp,
    val reasonThai: String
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

    private val ZLINK_KEYWORDS: List<String> = listOf(
        "zlink5", "zlink", "carlink", "tlink", "autokit", "carplay"
    )

    private val RADIO_KEYWORDS: List<String> = listOf(
        "วิทยุ", "fmradio", "fm radio", "car radio", "carradio", ".radio", "radio"
    )

    private val AV_IN_KEYWORDS: List<String> = listOf(
        "av in", "avin", "av-in", "aux in", "auxin", "cvbs", "กล้องมองหลัง"
    )

    private val PROTECTED_KEYWORDS: List<String> = listOf(
        "youtube", "pure tuber", "puretuber", "newpipe", "pipepipe", "libretube", "revanced",
        "อีควอไลเซอร์", "equalizer", "echo eq", "zlink", "carlink", "วิทยุ", "radio",
        "av in", "avin", "maps", "แผนที่", "carinfo", "swc", "พวงมาลัย",
        "บลูทูธ", "bluetooth", "ดนตรี", "music", "ตัวจัดการไฟล์", "file manager",
        "play store", "vending", "chrome", "spotify", "joox", "line", "grab"
    )

    private val PROTECTED_PACKAGES: Set<String> = setOf(
        "com.nuwa.carlauncher",
        "com.android.settings",
        "com.android.vending",
        "com.android.chrome",
        "com.google.android.apps.maps",
        "com.google.android.youtube"
    )

    fun findZlinkApp(apps: List<InstalledApp>): InstalledApp? {
        if (apps.isEmpty()) return null
        return apps.firstOrNull { app ->
            val pkg = app.packageName.lowercase()
            val label = app.label.lowercase()
            label.contains("zlink5") || pkg.contains("zlink5")
        } ?: apps.firstOrNull { app ->
            val pkg = app.packageName.lowercase()
            val label = app.label.lowercase()
            ZLINK_KEYWORDS.any { kw -> pkg.contains(kw) || label.contains(kw) }
        }
    }

    fun findRadioApp(apps: List<InstalledApp>): InstalledApp? {
        if (apps.isEmpty()) return null
        val candidates = apps.filter { app ->
            val pkg = app.packageName.lowercase()
            val label = app.label.lowercase()
            RADIO_KEYWORDS.any { kw -> pkg.contains(kw) || label.contains(kw) }
        }
        if (candidates.isEmpty()) return null
        return candidates.sortedWith(
            compareBy<InstalledApp>(
                { !it.label.contains("วิทยุ") },
                { !it.packageName.lowercase().contains("fm") && !it.label.lowercase().contains("fm") },
                { it.label.length }
            )
        ).firstOrNull()
    }

    fun findAvInApp(apps: List<InstalledApp>): InstalledApp? {
        if (apps.isEmpty()) return null
        return apps.firstOrNull { app ->
            val pkg = app.packageName.lowercase()
            val label = app.label.lowercase().trim()
            label == "av in" || label == "avin" || pkg.contains("avin") || pkg.contains("av_in")
        } ?: apps.firstOrNull { app ->
            val pkg = app.packageName.lowercase()
            val label = app.label.lowercase()
            AV_IN_KEYWORDS.any { kw -> pkg.contains(kw) || label.contains(kw) }
        }
    }

    fun suggestAppsToHide(
        apps: List<InstalledApp>,
        alreadyHidden: Set<String> = emptySet()
    ): List<HideSuggestion> {
        if (apps.isEmpty()) return emptyList()
        val suggestions = ArrayList<HideSuggestion>()
        val added = HashSet<String>()

        val settingsApps = apps.filter { app ->
            val label = app.label.lowercase().trim()
            val pkg = app.packageName.lowercase()
            label == "การตั้งค่า" ||
                label == "ตั้งค่า" ||
                label == "ตั้งค่ารถ" ||
                label == "settings" ||
                label == "car settings" ||
                pkg == "com.android.settings" ||
                pkg.endsWith(".carsettings")
        }
        if (settingsApps.size >= 2) {
            val primary = settingsApps.firstOrNull { it.packageName == "com.android.settings" }
                ?: settingsApps.firstOrNull { it.label.trim() == "การตั้งค่า" }
                ?: settingsApps.first()
            for (app in settingsApps) {
                if (app.packageName != primary.packageName &&
                    app.packageName !in alreadyHidden &&
                    app.packageName != "com.android.settings" &&
                    added.add(app.packageName)
                ) {
                    suggestions.add(HideSuggestion(app, "แอปตั้งค่าซ้ำ"))
                }
            }
        }

        for (app in apps) {
            if (app.packageName in alreadyHidden || app.packageName in added) continue
            if (isProtectedApp(app)) continue
            val reason = matchFactoryClutterReason(app) ?: continue
            if (added.add(app.packageName)) {
                suggestions.add(HideSuggestion(app, reason))
            }
        }

        return suggestions.sortedBy { it.app.label.lowercase() }
    }

    private fun isProtectedApp(app: InstalledApp): Boolean {
        val pkg = app.packageName.lowercase()
        val label = app.label.lowercase()
        if (pkg in PROTECTED_PACKAGES) return true
        return PROTECTED_KEYWORDS.any { kw -> pkg.contains(kw) || label.contains(kw) }
    }

    private fun matchFactoryClutterReason(app: InstalledApp): String? {
        val pkg = app.packageName.lowercase()
        val label = app.label.lowercase().trim()
        return when {
            label.contains("อัพเกรด") ||
                label.contains("อัปเกรด") ||
                (label.contains("mcu") && (label.contains("up") || label.contains("เกรด"))) ||
                (label.contains("can") && (label.contains("up") || label.contains("เกรด"))) ||
                label.contains("upgrade") ||
                pkg.contains("mcuupgrade") ||
                pkg.contains("canupgrade") ||
                pkg.contains("otaupdate") ||
                pkg.contains("systemupdate") -> "ตัวอัปเกรดโรงงาน"

            label == "อธิบาย" ||
                label.contains("คู่มือ") ||
                label == "manual" ||
                label.contains("user manual") ||
                label.contains("instruction") ||
                pkg.contains("usermanual") ||
                pkg.contains("carmanual") -> "คู่มือโรงงาน"

            label.contains("สแกนเอกสาร") ||
                label.contains("doc scan") ||
                pkg.contains("docscan") -> "เครื่องมือไม่ค่อยใช้ในรถ"

            label.contains("screensaver") ||
                label.contains("พักหน้าจอ") ||
                pkg.contains("screensaver") -> "เครื่องมือโรงงาน"

            else -> null
        }
    }
}
