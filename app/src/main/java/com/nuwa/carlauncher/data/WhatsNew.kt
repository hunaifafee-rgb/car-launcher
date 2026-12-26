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
        versionCode = 7,
        versionName = "1.5.0",
        titleThai = "มีอะไรใหม่ใน Car Launcher v1.5.0",
        highlights = listOf(
            "หน้าจอใหม่สไตล์ iOS Liquid Glass พื้นหลังออโรร่า และกรอบกระจกใสเงา ออกแบบให้ลื่นบนจอ RAM 2GB",
            "ปุ่ม YouTube ไม่มีโฆษณา เปิด GreenTuber จาก Google Play Store เป็นแอปหลักก่อนแอปอื่น",
            "ถ้ายังไม่มี GreenTuber กดเปิดใน Play Store ได้จากหน้าต่าง YouTube ไม่มีโฆษณา และยังติดตั้ง NewPipe, PipePipe, LibreTube จาก GitHub ได้",
            "หน้าต่าง YouTube ไม่มีโฆษณา และ ปรับโทนเสียง / EQ เป็นกระจกใสแบบเดียวกับหน้าแรก",
            "ยังเปิดแอปติดจอรถผ่านหน้าจอจริงของแต่ละแอป อัปเดตในแอป สำรองและกู้คืนการตั้งค่า และหรี่แสงกลางคืนได้เหมือนเดิม"
        )
    )

    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        return currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
    }
}
