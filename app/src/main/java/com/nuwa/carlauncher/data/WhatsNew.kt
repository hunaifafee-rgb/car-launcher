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
        versionCode = 5,
        versionName = "1.4.0",
        titleThai = "โฉมใหม่ Cockpit v2.0 สไตล์ iOS Liquid Glass + ปุ่มปรับเสียงบนจอ & อัปเดตออโต้",
        highlights = listOf(
            "ดีไซน์ใหม่แนว iOS Liquid Glass ขอบโค้งมน เงาแก้วด้านบนบางๆ นุ่มตา พื้นหลังกลางคืนโทนทไวไลท์ไม่ดำทึบ และปุ่มนำทางสี Sunset-Amber ไม่แยงตา",
            "เพิ่มแถบปุ่มคุมเสียงบนหน้าหลัก (ลดเสียง − / ปิดเสียงพร้อมแสดง % / เพิ่มเสียง +) และปุ่มหรี่แสงด่วน เหมาะกับจอรถที่ไม่มีปุ่มกดด้านข้าง",
            "เติมมาตรวัดความเร็ว GPS แบบวงโค้งฝั่งซ้าย พร้อมเตือนความเร็วเกินกำหนด (80/90/100/120 กม./ชม.) และแถบปุ่มลัด YouTube ไม่มีโฆษณา / EQ / ZLINK5 / วิทยุ / Av In",
            "แก้หน้าแอปทั้งหมดทึบ 100% ไม่ทะลุหน้าหลักแล้ว สไตล์ iOS App Library ไม่มีเส้นกรอบรกตา ขยายเป็น 6–7 คอลัมน์ใหญ่กดง่ายเต็มจอ",
            "เช็คเวอร์ชันใหม่อัตโนมัติ + โหลดไฟล์ APK ล่วงหน้าผ่าน Wi-Fi ไม่จำกัดปริมาณ (Android บังคับแตะยืนยันติดตั้ง 1 ครั้ง)",
            "รวมตั้งค่าหน้าจอในปุ่มเฟือง: หรี่แสงกลางคืน (Night Dimmer 0–60%), สำรอง/กู้คืนไฟล์ JSON และผู้ช่วย 'จัดระเบียบแอปซ้ำ'"
        )
    )

    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        return currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
    }
}
