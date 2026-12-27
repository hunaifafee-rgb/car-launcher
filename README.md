# Car Launcher

**ไทย:** Car Launcher คือหน้าหลัก (Launcher) แบบ Minimal Automotive Cockpit สำหรับจอ Android ในรถยนต์ ออกแบบให้เบาสำหรับเครื่อง RAM 2GB จอ 1280×800 / 1024×600 และ Android 8.0 ขึ้นไป (minSdk 26) มี 2 รุ่นที่ใช้ package `com.nuwa.carlauncher` เดียวกัน:

- **safe** — ไม่มีบริการอ่านการแจ้งเตือน เหมาะกับเครื่องที่เปิด Google Play Protect Enhanced Fraud Protection
- **full** — แสดงชื่อเพลง ศิลปิน และปกอัลบั้มผ่าน MediaSession (ต้องเปิดสิทธิ์การเข้าถึงการแจ้งเตือน)

เวอร์ชันล่าสุด **v1.6.1 (versionCode 9)** อัปเดตตัวเองได้ เพิ่มโหมดขับ จำที่จอดรถด้วย QR, EQ 13 แบนด์ ปุ่มเสียงผ่านชิปของจอ และเสียงตามความเร็ว ต่อจาก v1.5.0 ที่ปรับหน้าจอเป็น iOS Liquid Glass พื้นหลังออโรร่าและกรอบกระจกใส โดยไม่เบลอขณะใช้งาน ปุ่ม **YouTube ไม่มีโฆษณา** เปิด **Pure Tuber** จาก Google Play Store เป็นแอปหลัก พร้อมปุ่มเปิดหน้า Pure Tuber ใน Play Store และยังติดตั้ง NewPipe, PipePipe และ LibreTube จาก GitHub ได้ (รายละเอียดครบถ้วนอ่านที่ [README-TH.md](README-TH.md))

**English:** A lightweight minimal launcher for Android car head units (2GB RAM friendly, zero background services, zero real-time blur). Two flavors share the same package id and signing key: **safe** (no notification listener) and **full** (MediaSession metadata). **v1.6.1** installs its own updates. **v1.6.0** made Pure Tuber the primary ad-free YouTube app and added a drive mode, a parking-spot QR code, a 13-band EQ, MCU volume keys and speed-compensated volume. **v1.5.0** refreshed the home screen and dialogs with an iOS Liquid Glass look over an aurora wallpaper, drawn without runtime blur, with a Play Store button and GitHub installers for NewPipe, PipePipe, and LibreTube.

## Downloads

- [GitHub Releases (Latest)](https://github.com/hunaifafee-rgb/car-launcher/releases/latest)
- `CarLauncher-safe-v1.6.1.apk` — Play Protect friendly edition (no notification listener)
- `CarLauncher-full-v1.6.1.apk` — Full edition with MediaSession track metadata
- `version.json` — In-app updater manifest with SHA-256 checksums
