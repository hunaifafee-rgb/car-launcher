# Car Launcher

**ไทย:** Car Launcher คือหน้าหลัก (Launcher) แบบ Minimal Automotive Cockpit สำหรับจอ Android ในรถยนต์ ออกแบบให้เบาสำหรับเครื่อง RAM 2GB จอ 1280×800 / 1024×600 และ Android 8.0 ขึ้นไป (minSdk 26) มี 2 รุ่นที่ใช้ package `com.nuwa.carlauncher` เดียวกัน:

- **safe** — ไม่มีบริการอ่านการแจ้งเตือน เหมาะกับเครื่องที่เปิด Google Play Protect Enhanced Fraud Protection
- **full** — แสดงชื่อเพลง ศิลปิน และปกอัลบั้มผ่าน MediaSession (ต้องเปิดสิทธิ์การเข้าถึงการแจ้งเตือน)

เวอร์ชันล่าสุด **v1.4.0 (versionCode 5)** ยกเครื่องเป็น **Cockpit v2.0 สไตล์ iOS Liquid Glass** เพิ่มแถบปุ่มปรับเสียงบนหน้าหลัก (`−` / ปิดเสียงพร้อม % / `+`) และปุ่มหรี่แสงด่วนสำหรับจอรถที่ไม่มีปุ่มข้างเครื่อง, มาตรวัดความเร็ว GPS แบบวงโค้งพร้อมเตือนความเร็วเกิน, ปุ่มลัด YouTube ไม่มีโฆษณา / EQ / ZLINK5 / วิทยุ / Av In, หน้าแอปทั้งหมดพื้นหลังทึบ 100% ไร้กรอบ 6–7 คอลัมน์, เช็คและโหลดอัปเดตล่วงหน้าผ่าน Wi-Fi พร้อมตรวจ SHA-256, สำรอง/กู้คืนการตั้งค่าเป็น JSON (SAF) และผู้ช่วยจัดระเบียบแอปซ้ำ (รายละเอียดครบถ้วนอ่านที่ [README-TH.md](README-TH.md))

**English:** A lightweight minimal launcher for Android car head units (2GB RAM friendly, zero background services, zero real-time blur). Two flavors share the same package id and signing key: `safe` (no notification listener) and `full` (MediaSession metadata). **v1.4.0 (Cockpit v2.0)** introduces an iOS Liquid Glass-inspired redesign, an on-screen Volume (`−` / Mute% / `+`) & Quick Dimmer control bar for buttonless head units, a live GPS Speedometer arc with speed limit alerts, ZLINK5 / Radio / Av In / Ad-free YouTube / EQ dock shortcuts, a 100% opaque borderless 6–7 column App Drawer, automatic 6-hour update checks with unmetered Wi-Fi APK pre-download (SHA-256 verified), JSON backup/restore via Storage Access Framework, and a duplicate/factory app cleanup helper.

## Downloads

- [GitHub Releases (Latest)](https://github.com/hunaifafee-rgb/car-launcher/releases/latest)
- `CarLauncher-safe-v1.4.0.apk` — Play Protect friendly edition (no notification listener)
- `CarLauncher-full-v1.4.0.apk` — Full edition with MediaSession track metadata
- `version.json` — In-app updater manifest with SHA-256 checksums
