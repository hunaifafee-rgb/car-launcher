# Car Launcher v1.4.0 (Nuwa Automotive Minimal Launcher)

Custom Android Launcher แบบ Minimal Automotive Dashboard พัฒนาด้วย **Kotlin + Jetpack Compose** สำหรับจอ Android ในรถยนต์ (ออกแบบและปรับจูนเฉพาะสำหรับสเปก RAM 2GB / ชิปตระกูล 8256 / MT8163, Android 9+, จอ 1280×800 และ 1024×600)

เวอร์ชัน **1.4.0 (versionCode 5)** แยกเป็น 2 ไฟล์ และเพิ่มระบบ **ตรวจอัปเดตในแอป** จาก GitHub Releases (hunaifafee-rgb/car-launcher) และยังใช้ไอคอนแอปภาพ Sunset Glass ใหม่ (เข็มทิศ/มาตรวัดสีขาวบนพื้นไล่สีส้ม-ม่วง) ครบทุกความละเอียด รวมถึงไอคอนแบบ Adaptive บน Android 8 ขึ้นไป


## มีอะไรใหม่ใน v1.4.0 (Cockpit v2.0 — iOS Liquid Glass)

- **ดีไซน์ใหม่แนว iOS Liquid Glass**: ขอบโค้งมน เงาแก้วด้านบนบางๆ (0.75dp) ใช้ gradient แบบ static ทั้งหมด (ไม่ใช้ real-time blur / RenderEffect / shadow) ลื่นบนจอรถ RAM 2GB พื้นหลังกลางคืนเป็นโทนทไวไลท์นุ่มตาไม่ดำทึบ และปุ่มนำทางสี Sunset-Amber ไม่แยงตาตอนขับกลางคืน
- **แถบปุ่มคุมเสียงบนหน้าหลัก (สำหรับจอรถที่ไม่มีปุ่มกดด้านข้าง)**: ปุ่ม **ลดเสียง (−)**, **ปิด/เปิดเสียงพร้อมแสดง % สด**, และ **เพิ่มเสียง (+)** ปรับเสียงสื่อ (`STREAM_MUSIC`) โดยตรงพร้อมปุ่ม **หรี่แสงด่วน** และ **เสียง / EQ** ในแถบเดียว
  - *หมายเหตุเรื่องปุ่มย้อนกลับ / หน้าหลัก / แอปล่าสุด*: แอปจงใจ **ไม่ใช้ `AccessibilityService`** เพื่อจำลองปุ่มระบบ เพราะ Google Play Protect ในประเทศไทยบล็อกแอปที่ใช้สิทธิ์นี้ แนะนำให้ใช้แถบระบบมาตรฐานของ Android บนหน้าจอเพื่อความปลอดภัยและอัปเดตได้ปกติ
- **มาตรวัดความเร็ว GPS แบบวงโค้ง + เตือนความเร็วเกิน**: แสดงความเร็วสดฝั่งซ้าย ตั้งเพดานเตือนได้ (ปิด / 80 / 90 / 100 / 120 กม./ชม.) เปลี่ยนสีเตือนเมื่อเกินกำหนด
- **ปุ่มลัดแอปจริงในรถใต้แอปโปรด**: YouTube ไม่มีโฆษณา (NewPipe / PipePipe / LibreTube / Pure Tuber), ปรับเสียง/EQ (อีควอไลเซอร์ / Echo EQ), **ZLINK5**, **วิทยุ**, และ **Av In**
- **หน้าแอปทั้งหมดพื้นหลังทึบ 100% สไตล์ iOS App Library**: แก้ปัญหาข้อความจากหน้าหลักทะลุขาดสนิท ไม่มีเส้นกรอบรกตา ขยายเป็น 6–7 คอลัมน์ใหญ่กดง่ายเต็มจอ
- **เช็คอัปเดตอัตโนมัติ + โหลดล่วงหน้าผ่าน Wi-Fi**: เช็คเวอร์ชันใหม่เองทุก 6 ชม. เมื่อกลับมาที่หน้าหลัก (ไม่มี background service) และโหลดไฟล์ APK พร้อมตรวจ SHA-256 ล่วงหน้าเมื่ออยู่บน Wi-Fi ไม่จำกัดปริมาณ (ขั้นตอนสุดท้าย Android บังคับให้แตะยืนยันติดตั้ง 1 ครั้งโดยไม่ต้องรูทเครื่อง)
- **ตั้งค่าหน้าจอรวมในปุ่มเฟือง + สำรอง/กู้คืนไฟล์ JSON**: ปรับธีม, หรี่แสงกลางคืนในแอป (Night Dimmer 0–60% เห็นภาพจริงด้านหลังทันที), เตือนความเร็ว, เพลงอัตโนมัติ, ส่งออก/นำเข้าการตั้งค่าเป็นไฟล์ JSON ผ่าน Storage Access Framework (ไม่ขอสิทธิ์พื้นที่เก็บข้อมูล)
- **ผู้ช่วย "จัดระเบียบแอปซ้ำ"**: แนะนำซ่อนแอปตั้งค่าซ้ำและตัวอัปเกรดโรงงาน (กู้คืนได้ทุกเมื่อ ไม่ได้ลบแอปจริง)

## เลือกไฟล์ให้ถูก: safe หรือ full

ทั้งสองไฟล์ใช้ package เดียวกัน `com.nuwa.carlauncher` และลงนามด้วย keystore เดิม จึงติดตั้งทับกันได้

| ไฟล์ | ใช้เมื่อ | การคุมเพลง |
| --- | --- | --- |
| `releases/v1.4.0/CarLauncher-safe-v1.4.0.apk` | **แนะนำสำหรับมือถือ/เครื่องที่เปิด Google Play Protect Enhanced Fraud Protection** | ไม่มีบริการอ่านการแจ้งเตือน ปุ่มย้อนกลับ/เล่น-หยุด/ถัดไปส่งคำสั่งสื่อของระบบจริง และแตะการ์ดเพลงเพื่อเปิดแอปเพลงที่ติดตั้งอยู่ สถานะแสดงจาก `AudioManager.isMusicActive` จริง (`กำลังเล่นเพลง` / `พร้อมคุมเพลง`) ไม่ใส่ชื่อเพลงปลอม |
| `releases/v1.4.0/CarLauncher-full-v1.4.0.apk` | จอรถหรือเครื่องที่ต้องการชื่อเพลง ศิลปิน และปกอัลบั้มจาก MediaSession | ใช้ `MediaNotificationListenerService` และต้องเปิดสิทธิ์การเข้าถึงการแจ้งเตือน |

### ทำไมต้องมีรุ่น safe
Google Play Protect **Enhanced Fraud Protection** สามารถบล็อกการติดตั้งแอปที่ sideload จากอินเทอร์เน็ตแบบห้ามติดตั้งต่อได้ เมื่อแอปประกาศสิทธิ์อ่อนไหวบางตัว โดยเฉพาะบริการที่ผูกกับ `BIND_NOTIFICATION_LISTENER_SERVICE` รุ่น 1.0.0 มีบริการนี้ จึงโดนบล็อกบนมือถือ

รุ่น **safe** ย้ายบริการนั้นออกทั้งหมด จึงไม่มี `NotificationListenerService` / `BIND_NOTIFICATION_LISTENER_SERVICE` ใน Manifest และใน DEX

ข้อควรรู้: Play Protect ยังอาจขึ้นหน้าสแกนแอปที่ไม่รู้จักตามปกติสำหรับไฟล์ที่ติดตั้งนอก Play Store ซึ่งผู้ใช้เลือกสแกนแล้วติดตั้งต่อได้ ต่างจากหน้าบล็อกแบบห้ามติดตั้งของ Enhanced Fraud Protection

## ใหม่ใน v1.4.0 (versionCode 5)

- **ไอคอนแอปโฉมใหม่ Sunset Glass:** สร้างใหม่ครบทุกความละเอียด (legacy square/round + adaptive 432×432 จัดระยะ safe-zone กึ่งกลางคมชัดไม่โดนตัดขอบ)
- **ป๊อปอัป "มีอะไรใหม่" (What's New):** เด้งสรุปรายการที่อัปเดตอัตโนมัติ 1 ครั้งเมื่ออัปเป็นเวอร์ชันใหม่ และกดเปิดดูย้อนหลังได้จากปุ่ม `v1.4.0 • มีอะไรใหม่` ในหน้า `ดูทั้งหมด`
- **แก้หน้าตาตามจอรถจริง (1280×800 & 1024×600):**
  - หน้า `แอปทั้งหมด` พื้นหลังทึบขึ้น (~95%) ไม่มีหน้าหลักซ้อนทะลุ และเพิ่มระยะขอบล่างของกรอบป้ายชื่อแอปไม่ให้สระ/วรรณยุกต์ไทยชนขอบ
  - หน้าหลักจัดบาลานซ์ใหม่ ลดช่องว่างโล่ง, ตัดคำ `บลูทูธ` ซ้ำในการ์ดเพลง, ขยายปุ่มคุมเพลงใหญ่กดง่ายตอนขับ, เพิ่มไอคอนนำทางและปรับสีปุ่ม `เปิดแผนที่นำทาง` ให้เข้าชุด Sunset Glass, จัดกรอบไอคอนแอปโปรดให้สม่ำเสมอและตัวหนังสืออ่านชัดขึ้น
- **ปุ่มลัด YouTube ไม่มีโฆษณา:** ตรวจจับและเปิดแอปอัตโนมัติตามลำดับ (`NewPipe` → `PipePipe` → `LibreTube` → `Pure Tuber` → `YouTube`) กดค้างเพื่อเลือกแอปอื่นหรือเปิดลิงก์ GitHub Releases (ไม่ฝัง APK แอปอื่นลงใน Launcher)
- **ปุ่มปรับเสียง / EQ ในตัว:** แถบเพิ่ม–ลดเสียงสื่อ + ปิดเสียง (Mute) แบบไม่รันเบื้องหลัง พร้อมตรวจจับและเปิดแอปปรับเสียง/DSP ติดเครื่องทุกตัว (เช่น `อีควอไลเซอร์` และ `Echo EQ`)
- **ซ่อนแอปซ้ำ / แอปโรงงาน:** กดค้างที่แอปในหน้า `แอปทั้งหมด` เพื่อซ่อนหรือกู้คืนได้ทุกเมื่อผ่านปุ่ม `ที่ซ่อน (N)` (ซ่อนเฉพาะรายการใน Launcher ไม่ได้ลบแอปจริง)
- **ปรับปรุงเสถียรภาพ (Android 8/9 & Android 14):** ใช้ `ContextCompat.registerReceiver` ตามกฎ API 34, กันแครช `AudioManager`/DND, จัดการปุ่ม Back ปิดป๊อปอัป, และกรองแอปที่ถูกถอนออกแล้วออกจากตัวนับ `ที่ซ่อน`

## ตรวจอัปเดตในแอป (ตั้งแต่ v1.2.0)

- ปุ่ม **`ตรวจอัปเดต`** อยู่ในหน้า **`ดูทั้งหมด`** (แถบด้านบน) และในหน้า **`สิทธิ์`** หน้าจอหลักยังโล่งเหมือนเดิม
- แอปจะเช็กอัปเดต **เฉพาะเมื่อกดปุ่มเท่านั้น** ไม่มีการเช็กเบื้องหลัง ไม่มี WorkManager และไม่มี Foreground Service
- หน้าต่างจะแสดง `เวอร์ชันปัจจุบัน: v1.2.0 (Safe)` หรือ `(Full)` ตามไฟล์ที่ติดตั้ง

### ขั้นตอนอัปเดต
1. เข้า `ดูทั้งหมด` → แตะ `ตรวจอัปเดต` → แตะ `ตรวจอัปเดต` อีกครั้งในหน้าต่าง
2. ถ้าเป็นเวอร์ชันล่าสุด จะขึ้น `เป็นเวอร์ชันล่าสุดแล้ว`
3. ถ้ามีเวอร์ชันใหม่ จะขึ้น `พบเวอร์ชันใหม่ vX.Y.Z` พร้อมบันทึกการเปลี่ยนแปลงและขนาดไฟล์ → แตะ `ดาวน์โหลดและติดตั้ง`
4. ระหว่างดาวน์โหลดจะแสดงเปอร์เซ็นต์และขนาดที่โหลดแล้ว (MB) ไฟล์ถูกเขียนลงแคชทีละส่วน ไม่โหลดทั้งไฟล์เข้า RAM
5. แอปตรวจ **SHA-256** ของไฟล์กับ `version.json` ถ้าไม่ตรงจะลบไฟล์ทันทีและแจ้ง `ไฟล์ไม่สมบูรณ์หรือ SHA-256 ไม่ตรง กรุณาลองใหม่`
6. ครั้งแรก Android จะขออนุญาต **ติดตั้งแอปที่ไม่รู้จัก (Install unknown apps)** สำหรับ Car Launcher ให้เปิดอนุญาต แล้วกลับมากด `ติดตั้ง` (ไฟล์ที่ดาวน์โหลดและตรวจแล้วจะยังอยู่) จากนั้นยืนยันในหน้าติดตั้งของระบบ

### แหล่งข้อมูลอัปเดต
- หลัก: `https://github.com/hunaifafee-rgb/car-launcher/releases/latest/download/version.json`
- สำรอง: ถ้า `version.json` ไม่พบ (404) หรือข้อมูลไม่ถูกต้อง แอปจะอ่าน `https://api.github.com/repos/hunaifafee-rgb/car-launcher/releases/latest` แล้วเลือกไฟล์ `CarLauncher-safe-*.apk` หรือ `CarLauncher-full-*.apk` ให้ตรงกับรุ่นที่ติดตั้ง ถ้า GitHub ไม่ได้ให้ค่า SHA-256 มาด้วย หน้าต่างจะแจ้งไว้ชัดเจนว่าตรวจสอบ SHA-256 ไม่ได้
- ดาวน์โหลดได้เฉพาะลิงก์ **HTTPS** จาก `github.com`, `objects.githubusercontent.com` และ `release-assets.githubusercontent.com` เท่านั้น (ตรวจทุกครั้งที่ถูก redirect)
- ถ้ายังไม่มี Release บน GitHub จะขึ้น `ยังไม่พบไฟล์อัปเดตบน GitHub` ถ้าไม่มีเน็ตหรือหมดเวลาเชื่อมต่อ จะมีข้อความแจ้งเป็นภาษาไทย
- สิทธิ์ที่เพิ่ม: `REQUEST_INSTALL_PACKAGES` (ไม่อยู่ใน 4 สิทธิ์ที่ Google Play Protect Enhanced Fraud Protection บล็อก) และ `FileProvider` (`com.nuwa.carlauncher.fileprovider`) สำหรับส่งไฟล์ APK ให้หน้าติดตั้งของระบบ

> หมายเหตุ: เครื่องที่ติดตั้ง v1.0.0 หรือ v1.1.0 ต้องติดตั้ง v1.2.0 ด้วยมือหนึ่งครั้งก่อน (USB หรือ ADB) หลังจากนั้นจึงใช้ปุ่ม `ตรวจอัปเดต` สำหรับเวอร์ชันถัดไปได้

## วิธีเผยแพร่ Release ใหม่บน GitHub (`hunaifafee-rgb/car-launcher`)
1. เพิ่มเลขเวอร์ชันใน `app/build.gradle.kts` เช่น `versionCode = 4`, `versionName = "1.3.0"` (versionCode ต้องเพิ่มขึ้นทุกครั้ง แอปใช้ค่านี้ตัดสินว่ามีเวอร์ชันใหม่)
2. Build และทดสอบ:
```bash
cd /workspace/car-launcher
ANDROID_HOME=/opt/android-sdk /opt/gradle-8.7/bin/gradle :app:testSafeReleaseUnitTest :app:testFullReleaseUnitTest :app:assembleSafeRelease :app:assembleFullRelease
```
3. ตั้งชื่อไฟล์ตามรูปแบบ `CarLauncher-safe-vX.Y.Z.apk` และ `CarLauncher-full-vX.Y.Z.apk` แล้วคำนวณ SHA-256 และขนาดไฟล์:
```bash
sha256sum CarLauncher-safe-v1.4.0.apk CarLauncher-full-v1.4.0.apk
stat -c '%s %n' CarLauncher-safe-v1.4.0.apk CarLauncher-full-v1.4.0.apk
```
4. สร้าง `version.json` ตามรูปแบบนี้ (ใส่ค่า SHA-256 และขนาดจริงของไฟล์ที่ build):
```json
{
  "versionCode": 4,
  "versionName": "1.3.0",
  "releaseNotes": "สิ่งที่เปลี่ยนแปลง",
  "publishedAt": "2026-12-31",
  "apks": {
    "safe": {
      "fileName": "CarLauncher-safe-v1.4.0.apk",
      "url": "https://github.com/hunaifafee-rgb/car-launcher/releases/download/v1.4.0/CarLauncher-safe-v1.4.0.apk",
      "sha256": "<SHA-256 แบบ hex 64 ตัว>",
      "sizeBytes": 1234567
    },
    "full": {
      "fileName": "CarLauncher-full-v1.4.0.apk",
      "url": "https://github.com/hunaifafee-rgb/car-launcher/releases/download/v1.4.0/CarLauncher-full-v1.4.0.apk",
      "sha256": "<SHA-256 แบบ hex 64 ตัว>",
      "sizeBytes": 1234567
    }
  }
}
```
5. บน GitHub เปิด repo → **Releases** → **Draft a new release** → ตั้ง Tag เป็น `vX.Y.Z` (เช่น `v1.4.0`) → ใส่ชื่อและบันทึกการเปลี่ยนแปลง → แนบไฟล์ 3 ไฟล์: `CarLauncher-safe-vX.Y.Z.apk`, `CarLauncher-full-vX.Y.Z.apk`, `version.json` → กด **Publish release** (ต้องเป็น Release ล่าสุด และไม่ใช่ draft หรือ pre-release เพื่อให้ลิงก์ `releases/latest` ชี้มาที่ตัวนี้)
6. ถ้าใช้ทางสำรอง (GitHub API) และต้องการให้แอปเทียบ versionCode ได้ ให้ใส่บรรทัด `versionCode: 4` ไว้ในบันทึกการเปลี่ยนแปลงของ Release ด้วย ถ้าไม่มี แอปจะเทียบจากชื่อเวอร์ชันแทน
7. ตรวจว่าเปิดลิงก์ `https://github.com/hunaifafee-rgb/car-launcher/releases/latest/download/version.json` แล้วได้ไฟล์ที่ถูกต้อง

**ห้ามอัปโหลด keystore หรือ `keystore.properties` ขึ้น GitHub เด็ดขาด** และต้องใช้ keystore เดิมทุกครั้ง ไม่อย่างนั้นจะติดตั้งทับเวอร์ชันเดิมไม่ได้

## จุดเด่นและการปรับจูนสำหรับเครื่องช้า (RAM 2GB)
- **ไม่มี Real-time Blur / RenderEffect** และ **ไม่มีเงาหนัก (Modifier.shadow)** ที่ทำให้ GPU Mali บนจอรถยนต์หน่วง — ใช้เทคนิคกระจกฝ้าแบบ Gradient + ขอบเงาสะท้อน (Specular Border) แทน
- **แคช Gradient พื้นหลังด้วย `drawWithCache`** คำนวณครั้งเดียวต่อขนาดจอ ไม่วาดซ้ำทุกเฟรม และไม่มี Animation พื้นหลังวนลูป
- **ไม่มี Background Service ที่ไม่จำเป็น** — นาฬิกาอัปเดตเฉพาะตอนเปลี่ยนนาที (`ACTION_TIME_TICK`), GPS หยุดอัตโนมัติเมื่อออกจากหน้า Launcher (`onPause`)
- **แคชไอคอนแอปขนาดเล็ก (`<= 96px`, `LruCache` จำกัด 64 แอป)** โหลดแบบ Asynchronous บน `Dispatchers.IO` ไม่หน่วง Main Thread
- **R8 Minify + Shrink Resources** ลดขนาดไฟล์ APK และทำให้เปิดแอปไว
- **ข้อมูลจริง 100% ไม่มีข้อมูลปลอม**

## วิธีติดตั้ง APK บนจอรถยนต์
> ปลอดภัย ไม่ต้อง Root และไม่แตะหรือลบ Launcher เดิมของเครื่อง

### วิธีที่ 1: ติดตั้งผ่านแฟลชไดรฟ์ USB / ตัวจัดการไฟล์ (ง่ายที่สุด)
1. ก๊อปปี้ไฟล์ `CarLauncher-safe-v1.2.0.apk` ลงแฟลชไดรฟ์ USB แล้วเสียบเข้าจอรถยนต์ (หรือส่งเข้าเครื่องผ่าน Wi-Fi / Google Drive)
2. เปิดแอป **Files / ตัวจัดการไฟล์** บนจอรถ แล้วแตะที่ `CarLauncher-safe-v1.2.0.apk`
3. หากเครื่องถามเรื่องสิทธิ์ "ติดตั้งแอปจากแหล่งที่ไม่รู้จัก (Install unknown apps)" ให้กดอนุญาตสำหรับแอปตัวจัดการไฟล์
4. กด **ติดตั้ง (Install)** และเปิดใช้งานได้เลย

### วิธีที่ 2: ติดตั้งผ่าน ADB จากคอมพิวเตอร์ใน Wi-Fi วงเดียวกัน
```bash
adb install -r CarLauncher-safe-v1.2.0.apk
```

## การตั้งค่าสิทธิ์หลังติดตั้ง
1. **เปิดสิทธิ์คุมเพลง (Notification Access):**
   - แตะที่การ์ดเพลงบนหน้าจอหลัก (หรือเข้า `ดูทั้งหมด` → `สิทธิ์`)
   - เลือกเปิด **Car Launcher คุมเพลง** → กลับหน้าหลัก เพลงที่กำลังเล่น (Spotify, YouTube Music, JOOX ฯลฯ) จะแสดงชื่อเพลง ชื่อศิลปิน ปกอัลบั้ม แอปต้นทาง และปุ่มควบคุมจริงทันที
2. **เปิดสิทธิ์พิกัด GPS (ความเร็ว กม./ชม. และสภาพอากาศ):**
   - แตะที่บรรทัด `— กม./ชม. · แตะเปิดพิกัด` ใต้เวลา (หรือเข้า `ดูทั้งหมด` → `สิทธิ์`) แล้วกดอนุญาตตำแหน่งที่ตั้ง
   - หากไม่เปิดสิทธิ์ หรือไม่มีสัญญาณ GPS หน้าจอจะเว้นเป็น `— กม./ชม.` ไว้ (ไม่ปลอมตัวเลข)
3. **การปรับแต่งแอปโปรดและปุ่มนำทาง:**
   - **กดค้างที่แอปโปรด 1–8:** ย้ายมาหน้าสุด / เปลี่ยนแอป / นำออก
   - **กดค้างที่แอปในหน้า `ดูทั้งหมด`:** ปักหมุด / เลิกปักหมุดแอปโปรด
   - **กดค้างที่ปุ่ม `เปิดแผนที่นำทาง`:** เลือกแอปนำทางหลักได้เอง (ค่าเริ่มต้นจะเปิด Google Maps)
   - **สลับธีม:** เข้า `ดูทั้งหมด` → แตะปุ่ม `ธีม: อัตโนมัติ` (สลับระหว่าง อัตโนมัติ 18:00–06:00 มืดอัตโนมัติ / กลางวัน Sunset Glass / กลางคืน Dark Obsidian)

## วิธีตั้งเป็น Default Launcher และวิธีกลับไปใช้ของเดิม
- **ตั้งเป็นหน้าหลักเริ่มต้น:** แตะปุ่ม `หน้าหลักเริ่มต้น` บนหน้าจอหลัก → เลือก **Car Launcher** (หาก ROM จอรถบางรุ่นซ่อนเมนูนี้ ให้เข้า `Settings` → `Apps` → `Default apps` → `Home app`)
- **กลับไปใช้ Launcher เดิม:** แตะปุ่ม `หน้าหลักเริ่มต้น` อีกครั้ง แล้วเลือก Launcher เดิมของรถ หรือหากต้องการถอนการติดตั้งก็สามารถถอน Car Launcher ออกได้จาก `Settings` → `Apps` โดยระบบจะกลับไปใช้ Launcher เดิมทันทีอย่างปลอดภัย

## วิธีเช็กสเปก Android และชิปจริงบนจอรถ (แนะนำ)
หากต้องการยืนยันว่าจอรถเป็น Android 9 (API 28) และชิป MT8163 จริงหรือไม่ ให้ติดตั้งแอป **CPU-Z** หรือ **DevCheck** จาก Play Store แล้วดูหัวข้อ `System → API Level` และ `SoC`

## วิธี Build ใหม่จากซอร์สโค้ด
```bash
cd /workspace/car-launcher
ANDROID_HOME=/opt/android-sdk /opt/gradle-8.7/bin/gradle :app:testReleaseUnitTest :app:assembleRelease
```
ไฟล์ Release APK ที่ลงนามแล้วจะอยู่ที่ `app/build/outputs/apk/release/app-release.apk` (และก๊อปปี้ไว้ที่ `releases/v1.4.0/CarLauncher-safe-v1.4.0.apk`)


## Build รุ่น safe และ full
```bash
cd /workspace/car-launcher
ANDROID_HOME=/opt/android-sdk /opt/gradle-8.7/bin/gradle :app:assembleSafeRelease :app:assembleFullRelease
```
- `app/build/outputs/apk/safe/release/app-safe-release.apk`
- `app/build/outputs/apk/full/release/app-full-release.apk`

ไฟล์ที่คัดลอกไว้ส่งมอบ:
- `releases/v1.4.0/CarLauncher-safe-v1.4.0.apk`
- `releases/v1.4.0/CarLauncher-full-v1.4.0.apk`
