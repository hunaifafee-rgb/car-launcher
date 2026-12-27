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

    /** Pure Tuber, the ad-free YouTube app opened by the home button. */
    const val PURETUBER_PLAY_PACKAGE = "free.tube.premium.advanced.tuber"
    private const val GREENTUBER_PACKAGE = "by.green.tuber"

    fun pureTuberPlayStoreMarketUri(): String = "market://details?id=$PURETUBER_PLAY_PACKAGE"
    fun pureTuberPlayStoreWebUri(): String = "https://play.google.com/store/apps/details?id=$PURETUBER_PLAY_PACKAGE"

    private val youtubePriorityTiers: List<Pair<List<String>, List<String>>> = listOf(
        // Pure Tuber (Google Play) is the primary ad-free YouTube app
        listOf(PURETUBER_PLAY_PACKAGE, "com.puretuber") to listOf("pure tuber", "puretuber"),
        listOf(GREENTUBER_PACKAGE) to listOf("greentuber", "green tuber"),
        // True open-source / ad-free clients next
        listOf("org.schabi.newpipe", "org.schabi.newpipe.nightly") to listOf("newpipe"),
        listOf("InfinityLoop1309.NewPipeEnhanced", "InfinityLoop1308.NewPipeEnhanced") to listOf("pipepipe"),
        listOf("com.github.libretube") to listOf("libretube"),
        listOf("app.revanced.android.youtube", "app.rvx.android.youtube") to listOf("revanced", "youtube rvx", "youtube vanced"),
        listOf("com.teamsmart.videomanager.tv", "com.liskovsoft.smarttubetv", "com.liskovsoft.smarttubetv.beta", "org.smarttube.stable", "org.smarttube.beta") to listOf("smarttube"),
        // Other installed video apps: available only as an explicit choice
        listOf("com.google.android.youtube") to listOf("youtube")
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

    /** Returns the first matching video app, including stock apps (legacy listing helper). */
    fun resolveAdFreeYoutubeApp(apps: List<InstalledApp>): InstalledApp? {
        return findAllVideoYoutubeApps(apps).firstOrNull()
    }

    private fun isYoutubeMusic(app: InstalledApp): Boolean {
        val pkg = app.packageName.lowercase()
        val label = app.label.lowercase().trim()
        return pkg.contains("youtube.music") || label.contains("yt music") || label.contains("youtube music")
    }

    private fun youtubeTier(app: InstalledApp): Int {
        if (isYoutubeMusic(app)) return -1
        val label = app.label.lowercase().trim()
        val pkg = app.packageName.lowercase()
        if (pkg == GREENTUBER_PACKAGE || label.contains("greentuber") || label.contains("green tuber") || pkg.contains("green.tuber")) return 1
        // PipePipe's package contains "NewPipeEnhanced"; check its identity first.
        if (pkg == "infinityloop1309.newpipeenhanced" || pkg == "infinityloop1308.newpipeenhanced" || label.contains("pipepipe") || pkg.contains("pipepipe")) return 3
        for ((index, tier) in youtubePriorityTiers.withIndex()) {
            if (tier.first.any { it.equals(pkg, ignoreCase = true) }) {
                // ReVanced can retain the stock YouTube package name but change its label.
                if (pkg == "com.google.android.youtube" &&
                    (label.contains("revanced") || label.contains("vanced") || label.contains("rvx"))) return 5
                return index
            }
            if (tier.second.any { kw -> label.contains(kw) || pkg.contains(kw.replace(" ", "")) }) return index
        }
        return -1
    }

    fun isPureTuber(app: InstalledApp): Boolean = youtubeTier(app) == 0

    fun isOtherAdFreeYoutube(app: InstalledApp): Boolean = youtubeTier(app) in 1..6

    /** Apps the Home YouTube button may open automatically (Pure Tuber or another ad-free client). */
    fun isAutoLaunchAdFreeYoutube(app: InstalledApp): Boolean = youtubeTier(app) in 0..6

    /**
     * Home button resolution. Null means show the selector/installer.
     * Stock YouTube opens directly only when the user explicitly chose it.
     */
    fun resolvePreferredYoutubeApp(apps: List<InstalledApp>, preferredYoutubePackage: String?): InstalledApp? {
        AppCatalog.resolve(apps, preferredYoutubePackage)?.let { return it }
        val videos = findAllVideoYoutubeApps(apps)
        // The genuine Pure Tuber package first, so a look-alike name never wins over it.
        return videos.firstOrNull { it.packageName == PURETUBER_PLAY_PACKAGE }
            ?: videos.firstOrNull { isPureTuber(it) }
            ?: videos.firstOrNull { isOtherAdFreeYoutube(it) }
    }

    /** Returns all installed YouTube / ad-free YouTube apps ordered by priority. */
    fun findAllVideoYoutubeApps(apps: List<InstalledApp>): List<InstalledApp> {
        return apps.map { it to youtubeTier(it) }
            .filter { it.second >= 0 }
            .sortedBy { it.second }
            .map { it.first }
            .distinctBy { it.componentKey }
    }

    /**
     * Finds all installed head-unit EQ / DSP apps (e.g. both อีควอไลเซอร์ and Echo EQ).
     */
    private fun normalized(value: String): String =
        value.lowercase().filter { it.isLetterOrDigit() || Character.getType(it) == Character.NON_SPACING_MARK.toInt() || Character.getType(it) == Character.COMBINING_SPACING_MARK.toInt() }

    fun findEqualizerApps(apps: List<InstalledApp>): List<InstalledApp> {
        if (apps.isEmpty()) return emptyList()
        val multi = apps.groupingBy { it.packageName }.eachCount()
        return apps.filter { app ->
            val pkg = app.packageName.lowercase()
            val label = app.label.lowercase().trim()
            val compactLabel = normalized(label)
            val activity = app.activityName.substringAfterLast('.').lowercase()
            val labelMatch = equalizerKeywords.any { kw ->
                label.contains(kw) || compactLabel.contains(normalized(kw))
            } || compactLabel in setOf("eq", "sound", "soundsettings", "audioeffects") ||
                label.contains("ปรับโทนเสียง") || label.contains("ปรับแต่งเสียง") ||
                label.contains("อีคิว") || label.contains("均衡器") || label.contains("音效")
            if (labelMatch) return@filter true

            val shared = (multi[app.packageName] ?: 0) > 1
            if (shared) {
                // Do not classify every sibling activity of a shared factory APK as EQ.
                equalizerKeywords.any { activity.contains(it.replace(" ", "")) } ||
                    activity == "eq" || activity == "eqactivity" || activity.startsWith("eqactivity")
            } else {
                equalizerExactPackages.any { it.equals(pkg, ignoreCase = true) } ||
                    equalizerKeywords.any { kw -> pkg.contains(kw.replace(" ", "")) } ||
                    pkg.endsWith(".eq") || pkg.contains(".eq.")
            }
        }
    }

    /**
     * Counts only hidden packages that are still installed on the device (ignores stale uninstalled entries).
     */
    fun countInstalledHidden(apps: List<InstalledApp>, hiddenPackages: Set<String>): Int {
        if (apps.isEmpty() || hiddenPackages.isEmpty()) return 0
        return apps.count { AppCatalog.isHidden(apps, hiddenPackages, it) }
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
            apps.filter { AppCatalog.isHidden(apps, hiddenPackages, it) }
        } else {
            apps.filter { !AppCatalog.isHidden(apps, hiddenPackages, it) }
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
        "youtube", "pure tuber", "puretuber", "greentuber", "green tuber", "newpipe", "pipepipe", "libretube", "revanced",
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

    private fun findCarApp(
        apps: List<InstalledApp>,
        exactLabels: Set<String>,
        keywords: List<String>
    ): InstalledApp? {
        if (apps.isEmpty()) return null
        apps.firstOrNull { normalized(it.label) in exactLabels }?.let { return it }
        apps.firstOrNull { app ->
            val label = app.label.lowercase()
            keywords.any { label.contains(it) || normalized(label).contains(normalized(it)) }
        }?.let { return it }
        apps.firstOrNull { app ->
            val activity = app.activityName.substringAfterLast('.').lowercase()
            activity.isNotEmpty() && keywords.any { activity.contains(it.replace(" ", "").replace(".", "")) }
        }?.let { return it }
        val counts = apps.groupingBy { it.packageName }.eachCount()
        return apps.firstOrNull { app ->
            (counts[app.packageName] ?: 0) == 1 &&
                keywords.any { app.packageName.lowercase().contains(it) }
        }
    }

    fun findZlinkApp(apps: List<InstalledApp>): InstalledApp? {
        apps.firstOrNull { normalized(it.label).contains("zlink5") }?.let { return it }
        return findCarApp(apps, setOf("zlink5", "zlink"), ZLINK_KEYWORDS)
    }

    fun findRadioApp(apps: List<InstalledApp>): InstalledApp? {
        if (apps.isEmpty()) return null
        apps.firstOrNull { normalized(it.label) in setOf("วิทยุ", "radio", "fm", "fmradio", "carradio", "วิทยุfm", "收音机") }?.let { return it }
        val counts = apps.groupingBy { it.packageName }.eachCount()
        val candidates = apps.filter { app ->
            val label = app.label.lowercase()
            val activity = app.activityName.substringAfterLast('.').lowercase()
            RADIO_KEYWORDS.any { label.contains(it) || activity.contains(it.replace(" ", "")) } ||
                ((counts[app.packageName] ?: 0) == 1 && RADIO_KEYWORDS.any { app.packageName.lowercase().contains(it) })
        }
        return candidates.sortedWith(
            compareBy<InstalledApp>(
                { !it.label.contains("วิทยุ") },
                { !it.packageName.lowercase().contains("fm") && !it.label.lowercase().contains("fm") },
                { it.label.length }
            )
        ).firstOrNull()
    }

    fun findAvInApp(apps: List<InstalledApp>): InstalledApp? =
        findCarApp(apps, setOf("avin", "av", "aux", "auxin", "avinput", "cvbs", "กล้องมองหลัง"), AV_IN_KEYWORDS)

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
                ((pkg == "com.android.settings" || pkg.endsWith(".carsettings")) &&
                    apps.count { it.packageName == app.packageName } == 1)
        }
        if (settingsApps.size >= 2) {
            val primary = settingsApps.firstOrNull { it.packageName == "com.android.settings" }
                ?: settingsApps.firstOrNull { it.label.trim() == "การตั้งค่า" }
                ?: settingsApps.first()
            for (app in settingsApps) {
                if (app.componentKey != primary.componentKey &&
                    !AppCatalog.isHidden(apps, alreadyHidden, app) &&
                    app.packageName != "com.android.settings" &&
                    added.add(app.componentKey)
                ) {
                    suggestions.add(HideSuggestion(app, "แอปตั้งค่าซ้ำ"))
                }
            }
        }

        for (app in apps) {
            if (AppCatalog.isHidden(apps, alreadyHidden, app) || app.componentKey in added) continue
            if (isProtectedApp(app)) continue
            val reason = matchFactoryClutterReason(app) ?: continue
            if (added.add(app.componentKey)) {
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
