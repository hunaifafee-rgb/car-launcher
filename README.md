# Car Launcher

**ไทย:** Car Launcher คือหน้าหลัก (Launcher) แบบ Minimal สำหรับจอ Android ในรถยนต์ ออกแบบให้เบาสำหรับเครื่อง RAM 2GB จอ 1280×800 / 1024×600 และ Android 8.0 ขึ้นไป (minSdk 26) มี 2 รุ่นที่ใช้ package `com.nuwa.carlauncher` เดียวกัน:

- **safe** — ไม่มีบริการอ่านการแจ้งเตือน เหมาะกับเครื่องที่เปิด Google Play Protect Enhanced Fraud Protection
- **full** — แสดงชื่อเพลง ศิลปิน และปกอัลบั้มผ่าน MediaSession (ต้องเปิดสิทธิ์การเข้าถึงการแจ้งเตือน)

เวอร์ชันล่าสุด **v1.3.0 (versionCode 4)** เพิ่มป๊อปอัปมีอะไรใหม่, ปรับ UI หน้าหลักและหน้าแอปทั้งหมดให้พื้นหลังทึบอ่านง่ายตามจอรถจริง, ปุ่มลัด YouTube ไม่มีโฆษณาและปรับเสียง/EQ, ซ่อนแอปซ้ำได้, ไอคอน Sunset Glass โฉมใหม่ และยังมีปุ่ม **ตรวจอัปเดต** จาก GitHub Releases พร้อมตรวจ SHA-256 ก่อนติดตั้ง

**English:** A lightweight minimal launcher for Android car head units (2GB RAM friendly, no background polling, no real-time blur). Two flavors share the same package id and signing key: `safe` (no notification listener) and `full` (MediaSession metadata). v1.3.0 adds a What's New popup, real head-unit UI polish (opaque App Drawer, balanced Home layout, uniform icon framing), smart Ad-free YouTube & Audio/EQ shortcuts, reversible Hide Apps, refreshed Sunset Glass app icons, and Android 14 stability fixes on top of the v1.2.0 GitHub Releases in-app updater.

รายละเอียดภาษาไทยทั้งหมดอยู่ใน [README-TH.md](README-TH.md)

## ติดตั้ง / Install

1. ดาวน์โหลด `CarLauncher-safe-vX.Y.Z.apk` (แนะนำ) หรือ `CarLauncher-full-vX.Y.Z.apk` จากหน้า [Releases](https://github.com/hunaifafee-rgb/car-launcher/releases)
2. เปิดไฟล์บนเครื่อง แล้วอนุญาตการติดตั้งจากแหล่งที่ไม่รู้จักเมื่อระบบถาม
3. หรือใช้ ADB: `adb install -r CarLauncher-safe-vX.Y.Z.apk`

อัปเดตทับเวอร์ชันเดิมได้โดยไม่ต้องถอน เพราะใช้ package และลายเซ็นเดิม

## Build

```bash
ANDROID_HOME=/opt/android-sdk gradle :app:testSafeReleaseUnitTest :app:testFullReleaseUnitTest :app:assembleSafeRelease :app:assembleFullRelease
```

ต้องมี `keystore/keystore.properties` และไฟล์ keystore สำหรับ build แบบ release (ไฟล์เหล่านี้ไม่ถูกเก็บใน git)

## เผยแพร่ Release / Publishing a release

1. เพิ่ม `versionCode` และ `versionName` ใน `app/build.gradle.kts`
2. Build ทั้งสองรุ่น แล้วตั้งชื่อเป็น `CarLauncher-safe-vX.Y.Z.apk` และ `CarLauncher-full-vX.Y.Z.apk`
3. สร้าง `version.json` ที่มี `versionCode`, `versionName`, `releaseNotes`, `publishedAt` และข้อมูล `apks.safe` / `apks.full` (`fileName`, `url`, `sha256`, `sizeBytes`)
4. สร้าง GitHub Release tag `vX.Y.Z` แล้วแนบ APK ทั้งสองไฟล์พร้อม `version.json`

แอปจะอ่าน `https://github.com/hunaifafee-rgb/car-launcher/releases/latest/download/version.json` และใช้ GitHub API `releases/latest` เป็นทางสำรอง

ห้าม commit keystore หรือรหัสผ่าน / Never commit the keystore or its passwords.
