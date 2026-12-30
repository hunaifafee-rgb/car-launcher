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
        versionCode = 11,
        versionName = "1.6.3-rollback",
        titleThai = "Car Launcher v1.6.3-rollback — ย้อนกลับเป็นแบบ v1.6.1",
        highlights = listOf(
            "รุ่นนี้ย้อนกลับไปใช้การทำงานแบบ v1.6.1 ทุกอย่าง หน้าตาและฟีเจอร์เหมือน v1.6.1",
            "การตั้งค่าเดิมยังอยู่ครบ เช่น ธีม การเตือนความเร็ว แอปโปรด และที่จอดรถ",
            "ระบบอัปเดตอัตโนมัติยังทำงานเหมือนเดิม และรับรุ่นถัดไปได้ตามปกติ",
            "อัปเดตให้เอง: โหลดรุ่นใหม่ไว้ให้ Android 12 ขึ้นไปติดตั้งเองได้ รุ่นเก่ากว่านั้นแตะยืนยัน 1 ครั้งตอนจอด",
            "ปุ่ม YouTube ไม่มีโฆษณา เปิด Pure Tuber จาก Play Store เป็นแอปหลัก",
            "หน้าแรกใหม่แนว iOS: ปุ่ม YouTube ไม่มีโฆษณาและแผงเสียงอยู่เด่นด้านบน แตะเปลี่ยนโทนเสียงได้ทันที",
            "โหมดขับ: รถวิ่งแล้วหน้าจอเปลี่ยนเป็นปุ่มใหญ่ เหลือความเร็ว แผนที่ เพลง และเสียง จอดแล้วกลับหน้าเดิม ปิดได้ในตั้งค่า",
            "จำที่จอดรถ: แตะ ที่จอดรถ แล้วใช้มือถือสแกน QR เพื่อเปิดแผนที่กลับมาที่รถ",
            "EQ 13 แบนด์ ลากนิ้วปรับได้ มีเพิ่มเบส กดค้างฟังเทียบเสียงเดิม และบันทึก Custom ได้ 2 แบบ",
            "เพิ่มเสียงตามความเร็ว เลือกได้ น้อย กลาง มาก (ค่าเริ่มต้นปิดไว้)",
            "ปุ่มเสียงรองรับจอรถที่คุมเสียงด้วยชิปของจอ เปิดได้ในตั้งค่าเมื่อแอปรู้จักรุ่นจอ",
            "ปุ่มดับจอ แตะที่ใดก็ได้เพื่อเปิดกลับ",
            "มาตรวัดความเร็วเป็นวงกลม จอดแล้วลงเป็น 0 และตัวหนังสือกับหน้าต่างอ่านง่ายขึ้น"
        )
    )

    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        return currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
    }
}
