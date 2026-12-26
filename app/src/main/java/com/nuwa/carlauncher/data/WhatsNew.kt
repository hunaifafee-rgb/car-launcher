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
        versionCode = 6,
        versionName = "1.4.1",
        titleThai = "มีอะไรใหม่ใน Car Launcher v1.4.1",
        highlights = listOf(
            "เปิดแอปติดจอรถได้ตรงหน้าจอมากขึ้น และแสดงแอปที่อยู่ในแพ็กเกจเดียวกันแยกกัน เช่น วิทยุ บลูทูธ Av In และอีควอไลเซอร์",
            "ปุ่มใหญ่ YouTube ไม่มีโฆษณา และ ปรับโทนเสียง / EQ บนหน้าแรก กดค้างปุ่ม YouTube เพื่อเปลี่ยนแอปได้",
            "ดาวน์โหลดและติดตั้ง NewPipe, PipePipe และ LibreTube จาก GitHub ได้ในแอป พร้อมจำแอปที่ตั้งเป็นปุ่มหลัก",
            "หน้าปรับโทนเสียงใหม่ มีโทนสำเร็จรูป ปรับระดับเสียง และปุ่มเปิดแอป EQ ทุกตัวในเครื่อง",
            "แถบด้านล่างรวมปุ่มเพิ่ม-ลดเสียง ปิดเสียง หรี่แสง ZLINK5 วิทยุ และ Av In ให้เห็นครบโดยไม่ต้องเลื่อน"
        )
    )

    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        return currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
    }
}
