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
        versionCode = 10,
        versionName = "1.6.2",
        titleThai = "มีอะไรใหม่ใน Car Launcher v1.6.2",
        highlights = listOf(
            "ปรับแต่งความลื่นไหลเฉพาะเครื่อง RAM 2GB โดยคงหน้าตา สี ฟอนต์ และฟีเจอร์เดิมทั้งหมด",
            "แยกสถานะความเร็ว GPS ออกจากหน้าแรก: เมื่อความเร็วเปลี่ยนจะวาดใหม่เฉพาะมาตรวัดความเร็ว ไม่วาดหน้าแรกซ้ำทั้งหน้า",
            "Adaptive GPS: คงความไว 1.5 วินาทีขณะขับขี่ และลดความถี่เป็น 5 วินาทีเมื่อจอดนิ่ง พร้อมกรองค่าความเร็วแกว่ง",
            "กลับหน้า Home จาก Google Maps / YouTube เร็วขึ้น: ไม่โหลดรายชื่อแอปทั้งเครื่องใหม่ทุกครั้ง โหลดเฉพาะตอนมีติดตั้ง/ลบ/อัปเดตแอป",
            "ย้ายงานตรวจไฟล์ APK ของระบบอัปเดตอัตโนมัติไปทำเบื้องหลังพร้อมแคชผล (คงการทำงาน Auto Update เดิมครบทุกขั้นตอน)",
            "รองรับ onTrimMemory และปรับขนาดแคชไอคอนตาม RAM จริง พร้อมแสดงไอคอนจากแคชทันทีไม่กะพริบ",
            "ลดการเขียนข้อมูลที่จอดรถและลดการเรียก Weather API ซ้ำซ้อนด้วยแคชในหน่วยความจำและ Exponential Backoff"
        )
    )

    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        return currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
    }
}
