package com.nuwa.carlauncher.data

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
    val label: String
)

class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager

    // Bounded cache for 2GB RAM head units (~64 small 96x96 icons max ≈ 2.3MB)
    private val iconCache = object : LruCache<String, ImageBitmap>(64) {}

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val selfPkg = appContext.packageName
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val seen = LinkedHashMap<String, InstalledApp>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == selfPkg || seen.containsKey(pkg)) continue
            val label = info.loadLabel(pm)?.toString()?.trim().takeIf { !it.isNullOrEmpty() } ?: pkg
            seen[pkg] = InstalledApp(packageName = pkg, label = label)
        }
        seen.values.sortedBy { it.label.lowercase() }
    }

    suspend fun loadIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val drawable = pm.getApplicationIcon(packageName)
                val bitmap = drawableToBoundedBitmap(drawable, ICON_SIZE_PX)
                val img = bitmap.asImageBitmap()
                iconCache.put(packageName, img)
                img
            } catch (_: Exception) {
                null
            }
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
        val byPkg = apps.associateBy { it.packageName }
        val used = HashSet<String>()

        fun pickMatch(exactPkgs: List<String>, keywords: List<String>): String? {
            for (pkg in exactPkgs) {
                if (byPkg.containsKey(pkg) && used.add(pkg)) return pkg
            }
            val found = apps.firstOrNull { app ->
                !used.contains(app.packageName) && keywords.any { kw ->
                    app.packageName.contains(kw, ignoreCase = true) ||
                        app.label.contains(kw, ignoreCase = true)
                }
            }
            if (found != null) {
                used.add(found.packageName)
                return found.packageName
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
            listOf("music", "spotify", "joox", "audio", "player", "เพลง")
        )
        slots[2] = pickMatch(
            listOf("com.google.android.dialer", "com.android.dialer", "com.android.phone"),
            listOf("dialer", "phone", "btphone", "bluetooth", "โทรศัพท์", "โทร")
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
                val next = apps.firstOrNull { !used.contains(it.packageName) } ?: break
                used.add(next.packageName)
                slots[i] = next.packageName
            }
        }
        return slots
    }

    fun launchApp(packageName: String): Boolean {
        return try {
            val intent = pm.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
                true
            } else {
                Toast.makeText(appContext, "ไม่สามารถเปิดแอปนี้ได้", Toast.LENGTH_SHORT).show()
                false
            }
        } catch (_: Exception) {
            Toast.makeText(appContext, "ไม่สามารถเปิดแอปนี้ได้", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun launchNavigation(preferredPackage: String?): Boolean {
        if (!preferredPackage.isNullOrBlank()) {
            val preferredIntent = pm.getLaunchIntentForPackage(preferredPackage)
            if (preferredIntent != null) {
                return launchApp(preferredPackage)
            }
        }
        val defaultNavCandidates = listOf(
            "com.google.android.apps.maps",
            "com.waze",
            "com.here.app.maps"
        )
        for (pkg in defaultNavCandidates) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                return launchApp(pkg)
            }
        }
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
