# Car Launcher

**ไทย:** Car Launcher คือหน้าหลัก (Launcher) แบบ Minimal Automotive Cockpit สำหรับจอ Android ในรถยนต์ ออกแบบให้เบาสำหรับเครื่อง RAM 2GB จอ 1280×800 / 1024×600 และ Android 8.0 ขึ้นไป (minSdk 26) มี 2 รุ่นที่ใช้ package `com.nuwa.carlauncher` เดียวกัน:

- **safe** — ไม่มีบริการอ่านการแจ้งเตือน เหมาะกับเครื่องที่เปิด Google Play Protect Enhanced Fraud Protection
- **full** — แสดงชื่อเพลง ศิลปิน และปกอัลบั้มผ่าน MediaSession (ต้องเปิดสิทธิ์การเข้าถึงการแจ้งเตือน)

เวอร์ชันล่าสุด **v1.4.1 (versionCode 6)** แก้การเปิดแอปติดจอรถ เพิ่มปุ่มเด่น **YouTube ไม่มีโฆษณา** และ **ปรับโทนเสียง / EQ** บนหน้าแรก ดาวน์โหลดและติดตั้ง NewPipe, PipePipe และ LibreTube จาก GitHub ได้ในแอป และรวมปุ่มควบคุมรถไว้ในแถบด้านล่างแบบเต็มความกว้าง ยังคงดีไซน์ iOS Liquid Glass และฟีเจอร์ทั้งหมดจาก v1.4.1 (รายละเอียดครบถ้วนอ่านที่ [README-TH.md](README-TH.md))

**English:** A lightweight minimal launcher for Android car head units (2GB RAM friendly, zero background services, zero real-time blur). Two flavors share the same package id and signing key: **safe** (no notification listener) and **full** (MediaSession metadata). **v1.4.1** improves launching of factory head-unit apps, adds prominent YouTube and equalizer buttons, and supports on-demand installation of NewPipe, PipePipe, and LibreTube from GitHub.

## Downloads

- [GitHub Releases (Latest)](https://github.com/hunaifafee-rgb/car-launcher/releases/latest)
- `CarLauncher-safe-v1.4.1.apk` — Play Protect friendly edition (no notification listener)
- `CarLauncher-full-v1.4.1.apk` — Full edition with MediaSession track metadata
- `version.json` — In-app updater manifest with SHA-256 checksums
