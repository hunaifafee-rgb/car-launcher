package com.nuwa.carlauncher.data

import androidx.compose.runtime.Immutable

@Immutable
data class WhatsNewRelease(
    val versionCode: Int,
    val versionName: String,
    val titleThai: String,
    val highlights: List<String>
)

object WhatsNew {
    val CURRENT_RELEASE = WhatsNewRelease(
        versionCode = 4,
        versionName = "1.3.0",
        titleThai = "Car Launcher v1.3.0 — มีอะไรใหม่",
        highlights = listOf(
            "อัปเดตไอคอนแอปโฉมใหม่สไตล์ Sunset Glass คมชัดทุกขนาดทั้งแบบกลมและแบบกรอบมน",
            "ป๊อปอัปสรุปอัปเดตอัตโนมัติ 1 ครั้งหลังอัปเวอร์ชัน และกดดูย้อนหลังได้จากหน้าแอปทั้งหมด",
            "หน้าแอปทั้งหมดพื้นหลังทึบขึ้น (95%) ไม่ทะลุหน้าหลัก ป้ายชื่อแอปไม่ชนขอบกรอบแล้ว",
            "ปรับหน้าหลักให้สมดุลขึ้น: ตัดคำ 'บลูทูธ' ซ้ำในการ์ดเพลง, ขยายปุ่มคุมเพลงกดง่ายตอนขับ, ปุ่มนำทางมีไอคอนและสีเข้าชุด, ไอคอนแอปโปรดกรอบสม่ำเสมออ่านชัดขึ้น",
            "เพิ่มปุ่มลัด YouTube ไม่มีโฆษณา (ตรวจจับ NewPipe / PipePipe / LibreTube / Pure Tuber อัตโนมัติ พร้อมลิงก์ GitHub)",
            "เพิ่มปุ่มปรับเสียง / EQ ในตัว (แถบเพิ่ม-ลดเสียง + ปิดเสียง + เปิดอีควอไลเซอร์ / Echo EQ ในแตะเดียว)",
            "กดค้างแอปในหน้าแอปทั้งหมดเพื่อซ่อนแอปซ้ำหรือแอปโรงงาน และกู้คืนได้ทุกเมื่อ (ไม่ได้ลบแอปจริง)"
        )
    )

    fun shouldShowWhatsNew(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        return currentVersionCode > 0 && lastSeenVersionCode < currentVersionCode
    }
}
