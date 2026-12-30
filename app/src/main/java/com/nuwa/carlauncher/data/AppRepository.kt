package com.nuwa.carlauncher.data

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class InstalledApp(
    val packageName: String,
    val label: String,
    val activityName: String = ""
) {
    val componentKey: String
        get() = if (activityName.isBlank()) packageName else "$packageName/$activityName"
}

/** Pure helpers shared by favorites, hidden apps and navigation preferences. */
object AppCatalog {
    fun deduplicate(apps: List<InstalledApp>): List<InstalledApp> {
        val components = HashSet<String>()
        val labels = HashSet<String>()
        val result = ArrayList<InstalledApp>()
        for (app in apps) {
            if (!components.add(app.componentKey)) continue
            // Collapse duplicate aliases, but retain distinct factory functions in one APK.
            if (!labels.add(app.packageName + "\u0000" + app.label.trim().lowercase())) continue
            result.add(app)
        }
        return result
    }

    fun resolve(apps: List<InstalledApp>, key: String?): InstalledApp? {
        if (key.isNullOrBlank()) return null
        if (key.contains("/")) {
            val pkg = key.substringBefore("/")
            var activity = key.substringAfter("/")
            if (activity.startsWith(".")) activity = pkg + activity
            apps.firstOrNull { it.packageName == pkg && it.activityName == activity }?.let { return it }
            return null
        }
        return apps.firstOrNull { it.packageName == key }
    }

    fun index(apps: List<InstalledApp>): Map<String, InstalledApp> {
        val map = LinkedHashMap<String, InstalledApp>()
        for (app in apps) {
            if (app.packageName !in map) map[app.packageName] = app
            map[app.componentKey] = app
        }
        return map
    }

    fun matches(apps: List<InstalledApp>, key: String?, app: InstalledApp): Boolean =
        key != null && (key == app.componentKey || resolve(apps, key) == app)

    fun isPinned(apps: List<InstalledApp>, slots: List<String?>, app: InstalledApp): Boolean =
        slots.any { matches(apps, it, app) }

    /** Legacy package-only hidden entries referred to the first (previously only visible) activity. */
    fun isHidden(apps: List<InstalledApp>, hidden: Set<String>, app: InstalledApp): Boolean {
        if (hidden.isEmpty()) return false
        if (app.componentKey in hidden) return true
        if (app.packageName in hidden) {
            return apps.firstOrNull { it.packageName == app.packageName } == app
        }
        return false
    }

    fun toggleHidden(apps: List<InstalledApp>, hidden: Set<String>, key: String): Set<String> {
        val app = resolve(apps, key)
        if (app == null) {
            return if (key in hidden) hidden - key else hidden + key
        }
        val result = hidden.toMutableSet()
        if (isHidden(apps, hidden, app)) {
            result.remove(app.componentKey)
            if (app.packageName in result && apps.firstOrNull { it.packageName == app.packageName } == app) {
                result.remove(app.packageName)
            }
        } else {
            result.add(app.componentKey)
        }
        return result
    }
}

class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager

    @Volatile
    private var legacyApps: Map<String, InstalledApp> = emptyMap()

    @Volatile
    private var cachedApps: List<InstalledApp> = emptyList()

    @Volatile
    private var lastPackageSequence: Int = 0

    // Adaptive bounded cache for 2GB RAM head units (48 icons on low-RAM, 64 on normal)
    private val iconCache: LruCache<String, ImageBitmap> = run {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val size = MemoryBudget.iconCacheSize(
            isLowRamDevice = am?.isLowRamDevice ?: true,
            memoryClassMb = am?.memoryClass ?: 192
        )
        object : LruCache<String, ImageBitmap>(size) {}
    }

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val selfPkg = appContext.packageName
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val loaded = ArrayList<InstalledApp>()
        for (info in resolveInfos) {
            val activity = info.activityInfo ?: continue
            val pkg = activity.packageName ?: continue
            if (pkg == selfPkg) continue
            val label = runCatching { info.loadLabel(pm)?.toString()?.trim() }.getOrNull()
                .takeIf { !it.isNullOrEmpty() } ?: pkg
            loaded.add(InstalledApp(packageName = pkg, label = label, activityName = activity.name.orEmpty()))
        }
        val deduped = AppCatalog.deduplicate(loaded)
        val sorted = deduped.sortedBy { it.label.lowercase() }
        // Preserve the platform's first activity as the legacy package target.
        val firstByPackage = LinkedHashMap<String, InstalledApp>()
        for (app in deduped) {
            if (app.packageName !in firstByPackage) firstByPackage[app.packageName] = app
        }
        // Snapshot the current package sequence so onResume can detect changes in O(1).
        runCatching { pm.getChangedPackages(lastPackageSequence)?.let { lastPackageSequence = it.sequenceNumber } }
        legacyApps = firstByPackage
        cachedApps = sorted
        sorted
    }

    suspend fun loadIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val drawable = if (packageName.contains("/")) {
                    runCatching {
                        pm.getActivityIcon(ComponentName(packageName.substringBefore("/"), packageName.substringAfter("/")))
                    }.getOrElse { pm.getApplicationIcon(packageName.substringBefore("/")) }
                } else {
                    pm.getApplicationIcon(packageName)
                }
                val bitmap = drawableToBoundedBitmap(drawable, ICON_SIZE_PX)
                val img = bitmap.asImageBitmap()
                iconCache.put(packageName, img)
                img
            } catch (_: Exception) {
                null
            }
        }
    }

    /** Synchronous cache hit check to avoid 1-frame blank icon flicker and extra coroutines. */
    fun getCachedIcon(packageName: String): ImageBitmap? = iconCache.get(packageName)

    /** O(1) check on Android 8+ whether any package was installed/removed/updated while stopped. */
    fun hasPackagesChangedSinceLastCheck(): Boolean {
        val changed = runCatching { pm.getChangedPackages(lastPackageSequence) }.getOrNull() ?: return false
        lastPackageSequence = changed.sequenceNumber
        return changed.packageNames.isNotEmpty()
    }

    fun trimIconCache(maxSize: Int) {
        if (maxSize <= 0) {
            iconCache.evictAll()
        } else {
            iconCache.trimToSize(maxSize)
        }
    }

    fun clearIconCache() {
        iconCache.evictAll()
    }

    /**
     * Auto-populates up to 8 favorite slots on first run using ONLY real installed apps.
     */
    fun buildInitialFavoriteSlots(apps: List<InstalledApp>): List<String?> {
        if (apps.isEmpty()) return List(FavoriteSlotsCodec.SLOT_COUNT) { null }
        val byPkg = AppCatalog.index(apps)
        val used = HashSet<String>()

        fun pickMatch(exactPkgs: List<String>, keywords: List<String>): String? {
            for (pkg in exactPkgs) {
                val exact = byPkg[pkg]
                if (exact != null && used.add(exact.componentKey)) return exact.componentKey
            }
            val found = apps.firstOrNull { app ->
                !used.contains(app.componentKey) && keywords.any { kw ->
                    app.packageName.contains(kw, ignoreCase = true) ||
                        app.label.contains(kw, ignoreCase = true)
                }
            }
            if (found != null) {
                used.add(found.componentKey)
                return found.componentKey
            }
            return null
        }

        val slots = MutableList<String?>(FavoriteSlotsCodec.SLOT_COUNT) { null }
        slots[0] = pickMatch(
            listOf("com.google.android.apps.maps", "com.waze", "com.here.app.maps"),
            listOf("maps", "navi", "gps", "แผนที่", "นำทาง")
        )
        slots[1] = pickMatch(
            listOf(
                "com.spotify.music",
                "com.google.android.apps.youtube.music",
                "com.apple.android.music",
                "com.joox.music"
            ),
            listOf("music", "spotify", "joox", "audio", "player", "เพลง", "ดนตรี")
        )
        slots[2] = pickMatch(
            listOf("com.google.android.dialer", "com.android.dialer", "com.android.phone"),
            listOf("dialer", "phone", "btphone", "bluetooth", "โทรศัพท์", "โทร", "บลูทูธ")
        )
        slots[3] = pickMatch(
            listOf("com.google.android.apps.messaging", "com.android.mms", "jp.naver.line.android"),
            listOf("messaging", "mms", "sms", "line", "chat", "ข้อความ")
        )
        slots[4] = pickMatch(
            listOf("com.android.camera2", "com.android.camera", "com.google.android.GoogleCamera"),
            listOf("camera", "dvr", "cam", "กล้อง")
        )
        slots[5] = pickMatch(
            listOf("com.android.fmradio", "com.mediatek.fmradio"),
            listOf("radio", "fm", "วิทยุ")
        )
        slots[6] = pickMatch(
            listOf("com.android.settings"),
            listOf("settings", "carsetting", "ตั้งค่า")
        )
        slots[7] = pickMatch(
            listOf("com.google.android.apps.nbu.files", "com.android.documentsui"),
            listOf("files", "filemanager", "explorer", "documentsui", "ไฟล์")
        )

        for (i in slots.indices) {
            if (slots[i] == null) {
                val next = apps.firstOrNull { !used.contains(it.componentKey) } ?: break
                used.add(next.componentKey)
                slots[i] = next.componentKey
            }
        }
        return slots
    }

    /** Converts legacy package-only preferences to the activity previously shown by older versions. */
    fun canonicalKey(key: String): String {
        if (key.contains("/")) return key
        return legacyApps[key]?.componentKey ?: key
    }

    private fun explicitIntent(pkg: String, activity: String): Intent {
        val fullName = if (activity.startsWith(".")) pkg + activity else activity
        return Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(pkg, fullName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    }

    private fun tryLaunch(app: InstalledApp): Boolean {
        val pkg = app.packageName
        if (pkg.isBlank()) return false
        val attempted = HashSet<String>()

        fun start(intent: Intent?): Boolean {
            if (intent == null) return false
            val component = intent.component?.flattenToString()
            if (component != null && !attempted.add(component)) return false
            return try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        if (app.activityName.isNotBlank() && start(explicitIntent(pkg, app.activityName))) return true

        val defaultIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
        if (start(defaultIntent)) return true

        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        val candidates = runCatching { pm.queryIntentActivities(query, 0) }.getOrDefault(emptyList())
        for (info in candidates) {
            val activity = info.activityInfo ?: continue
            if (activity.packageName != pkg || activity.name.isNullOrBlank()) continue
            if (start(explicitIntent(pkg, activity.name))) return true
        }
        return false
    }

    private fun showLaunchError(label: String) {
        runCatching {
            Toast.makeText(appContext, "ไม่สามารถเปิด $label ได้", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchApp(app: InstalledApp): Boolean {
        if (tryLaunch(app)) return true
        showLaunchError(app.label.ifBlank { app.packageName })
        return false
    }

    private fun appForKey(key: String): InstalledApp {
        val clean = key.trim()
        if (!clean.contains("/")) {
            legacyApps[clean]?.let { return it }
        }
        AppCatalog.resolve(cachedApps, clean)?.let { return it }
        val pkg = clean.substringBefore("/")
        val activity = if (clean.contains("/")) clean.substringAfter("/") else ""
        val label = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg
        return InstalledApp(pkg, label, activity)
    }

    fun launchApp(packageName: String): Boolean = launchApp(appForKey(packageName))

    fun launchNavigation(preferredPackage: String?): Boolean {
        if (!preferredPackage.isNullOrBlank()) {
            if (tryLaunch(appForKey(preferredPackage))) return true
        }
        val defaultNavCandidates = listOf(
            "com.google.android.apps.maps",
            "com.waze",
            "com.here.app.maps"
        )
        for (pkg in defaultNavCandidates) {
            if (tryLaunch(appForKey(pkg))) return true
        }
        val labeledMaps = cachedApps.firstOrNull {
            it.label.trim().equals("Maps", ignoreCase = true) || it.label.contains("แผนที่")
        }
        if (labeledMaps != null && tryLaunch(labeledMaps)) return true

        return try {
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(geoIntent)
            true
        } catch (_: Exception) {
            Toast.makeText(
                appContext,
                "ไม่พบแอปแผนที่นำทาง กดค้างที่ปุ่มเพื่อเลือกแอปเองได้",
                Toast.LENGTH_LONG
            ).show()
            false
        }
    }

    private fun drawableToBoundedBitmap(drawable: Drawable, maxSizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= maxSizePx && src.height <= maxSizePx) {
                return src
            }
            return Bitmap.createScaledBitmap(src, maxSizePx, maxSizePx, true)
        }
        val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
        val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val ICON_SIZE_PX = 96
    }
}
