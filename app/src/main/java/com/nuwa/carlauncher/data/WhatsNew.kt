package com.nuwa.carlauncher.data

data class WhatsNewRelease(
    val versionCode: Int,
    val versionName: String,
    val titleThai: String,
    val highlights: List<String>
)

/**
 * Release highlights shown once automatically after updating to a new version,
 * and reachable anytime from the App Drawer version badge.
 */
object WhatsNew {
    val CURRENT_RELEASE = WhatsNewRelease(
        versionCode = 12,
        versionName = "1.7.0",
        titleThai = "มีอะไรใหม่ใน Car Launcher v1.7.0",
        highlights = listOf(
            "ดีไซน์ใหม่ Supercar Cockpit Titanium (แถบเวลาบน, มาตรวัดความเร็ว 3D, การ์ดเพลง, การ์ดนำทาง, แถบเสียง/EQ และ Dock ด้านล่าง) เน้นลื่นบนจอ RAM 2GB",
            "แยกสถานะเวลา สภาพอากาศ เครือข่าย เพลง เสียง และความเร็ว GPS ออกจากกัน เพื่อวาดใหม่เฉพาะส่วนที่เปลี่ยนจริง",
            "ตัดแอนิเมชันวนลูปและเบลอแบบเรียลไทม์ทั้งหมด ใช้ gradient แบบแคชเพื่อประหยัด GPU และแรม",
            "แก้บั๊ก onTrimMemory ให้ไม่ล้างแคชไอคอนทั้งหมดตอนสลับแอป และกรอง broadcast แอปเปลี่ยนที่ไมเกี่ยวข้อง",
            "ปรับขนาดปกอัลบั้มบนเบื้องหลังพร้อมแคช และครอบกันพลาดการสั่งงาน MediaSession และ QR ที่จอดรถ",
            "ลดขนาดไฟล์ไอคอนแอปด้วย WebP และตัดไฟล์ไอคอนรุ่นเก่าที่ไม่ได้ใช้บน Android 8+"
        )
    )

    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        return currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
    }
}
