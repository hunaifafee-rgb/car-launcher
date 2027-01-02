#!/usr/bin/env python3
import hashlib
import http.server
import json
import re
import shutil
import statistics
import subprocess
import sys
import threading
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "com.nuwa.carlauncher"
ACT = f"{PKG}/.MainActivity"
OUT = Path("test-artifacts")
OUT.mkdir(parents=True, exist_ok=True)
APKS = Path("apks")

HTTP_PORT = 18080
HTTP_ROOT = Path("http-root")
HTTP_ROOT.mkdir(parents=True, exist_ok=True)
HTTP_LOG = []


class TrackingHandler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(HTTP_ROOT), **kwargs)

    def log_message(self, fmt, *args):
        msg = f"{time.strftime('%H:%M:%S')} {self.address_string()} {fmt % args}"
        HTTP_LOG.append(msg)
        print(f"[HTTP] {msg}", flush=True)


def start_http_server():
    server = http.server.ThreadingHTTPServer(("0.0.0.0", HTTP_PORT), TrackingHandler)
    t = threading.Thread(target=server.serve_forever, daemon=True)
    t.start()
    return server


def run(cmd, timeout=120, check=False):
    p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
    if check and p.returncode != 0:
        raise RuntimeError(f"Command failed ({p.returncode}): {cmd}\nSTDOUT: {p.stdout}\nSTDERR: {p.stderr}")
    return p


def adb(*args, timeout=120, check=False):
    return run(["adb", *args], timeout=timeout, check=check)


def sh(cmd_str, timeout=120):
    return adb("shell", cmd_str, timeout=timeout)


def screenshot(name):
    p = OUT / f"{name}.png"
    res = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=30)
    if res.returncode == 0 and res.stdout:
        p.write_bytes(res.stdout)
        print(f"[SCREENSHOT] saved {p} ({len(res.stdout)} bytes)", flush=True)


def dump_ui(save_name=None):
    sh("rm -f /sdcard/ui.xml && uiautomator dump /sdcard/ui.xml")
    xml_text = sh("cat /sdcard/ui.xml").stdout
    if save_name:
        (OUT / f"{save_name}.xml").write_text(xml_text, encoding="utf-8")
    return xml_text


def find_and_tap(patterns, desc="target", save_xml=None):
    xml_text = dump_ui(save_xml)
    if not xml_text.strip().startswith("<"):
        print(f"[UI] empty/invalid UI dump for {desc}", flush=True)
        return False
    try:
        root = ET.fromstring(xml_text)
    except Exception as e:
        print(f"[UI] XML parse error for {desc}: {e}", flush=True)
        return False
    for pat in patterns:
        pat_low = pat.lower()
        for node in root.iter("node"):
            text = (node.attrib.get("text") or "")
            cdesc = (node.attrib.get("content-desc") or "")
            rid = (node.attrib.get("resource-id") or "")
            if pat_low in text.lower() or pat_low in cdesc.lower() or pat_low in rid.lower():
                bounds = node.attrib.get("bounds", "")
                m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds)
                if m:
                    x1, y1, x2, y2 = map(int, m.groups())
                    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
                    print(f"[UI] tapping {desc} matched '{pat}' at ({cx},{cy})", flush=True)
                    sh(f"input tap {cx} {cy}")
                    return True
    print(f"[UI] NOT FOUND: {desc} (patterns={patterns})", flush=True)
    return False


def get_pkg_version():
    out = sh(f"dumpsys package {PKG}").stdout
    vc = re.search(r"versionCode=(\d+)", out)
    vn = re.search(r"versionName=([^\s]+)", out)
    return (int(vc.group(1)) if vc else None, vn.group(1) if vn else None)


def get_prefs_xml():
    return sh(f"cat /data/data/{PKG}/shared_prefs/car_launcher_prefs.xml 2>/dev/null || true").stdout.strip()


def parse_prefs_map(xml_str):
    out = {}
    if not xml_str or not xml_str.startswith("<"):
        return out
    try:
        root = ET.fromstring(xml_str)
        for child in root:
            name = child.attrib.get("name")
            if not name:
                continue
            if child.tag == "string":
                out[name] = child.text or ""
            elif "value" in child.attrib:
                out[name] = child.attrib["value"]
    except Exception:
        pass
    return out


def grant_permissions():
    for perm in [
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
    ]:
        sh(f"pm grant {PKG} {perm} 2>/dev/null || true")
    sh(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow 2>/dev/null || true")


def launch_and_settle(dismiss_whatsnew=True, wait_s=4):
    sh(f"am start -W -n {ACT}")
    time.sleep(wait_s)
    if dismiss_whatsnew:
        sh("input keyevent KEYCODE_BACK")
        time.sleep(1.5)


def change_settings_via_ui(tag, theme_label="กลางคืน", speed_label="90"):
    ok_open = find_and_tap(["ตั้งค่า"], desc=f"{tag}_open_settings", save_xml=f"{tag}_home_ui")
    time.sleep(2)
    tapped = []
    if ok_open:
        if find_and_tap([theme_label], desc=f"{tag}_theme", save_xml=f"{tag}_settings_ui"):
            tapped.append(theme_label)
            time.sleep(0.8)
        if speed_label and find_and_tap([speed_label], desc=f"{tag}_speed"):
            tapped.append(speed_label)
            time.sleep(0.8)
        sh("input keyevent KEYCODE_BACK")
        time.sleep(1.2)
    return ok_open, tapped


def get_pid():
    out = sh(f"pidof {PKG}").stdout.strip()
    return out.split()[0] if out else None


def read_proc_stat(pid):
    out = sh(f"cat /proc/{pid}/stat 2>/dev/null || true").stdout.strip()
    if not out:
        return None
    rparen = out.rfind(")")
    if rparen == -1:
        return None
    fields = out[rparen + 2 :].split()
    return (int(fields[11]) + int(fields[12]), time.monotonic())


def parse_gfxinfo(text):
    res = {}
    for key, pat in [
        ("total_frames", r"Total frames rendered:\s*(\d+)"),
        ("janky_frames", r"Janky frames:\s*(\d+)\s*\(([0-9.]+)%\)"),
        ("p50_ms", r"50th percentile:\s*(\d+)ms"),
        ("p90_ms", r"90th percentile:\s*(\d+)ms"),
        ("p95_ms", r"95th percentile:\s*(\d+)ms"),
        ("p99_ms", r"99th percentile:\s*(\d+)ms"),
    ]:
        m = re.search(pat, text)
        if m:
            if key == "janky_frames":
                res["janky_frames"] = int(m.group(1))
                res["janky_pct"] = float(m.group(2))
            else:
                res[key] = int(m.group(1))
    return res


def parse_meminfo(text):
    res = {}
    m = re.search(r"TOTAL\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)", text)
    if m:
        res["total_pss_kb"] = int(m.group(1))
        res["total_pss_mb"] = round(int(m.group(1)) / 1024.0, 2)
        res["private_dirty_kb"] = int(m.group(2))
        res["private_dirty_mb"] = round(int(m.group(2)) / 1024.0, 2)
    m2 = re.search(r"TOTAL PSS:\s*(\d+)\s+TOTAL RSS:\s*(\d+)", text)
    if m2:
        res["total_pss_kb"] = int(m2.group(1))
        res["total_pss_mb"] = round(int(m2.group(1)) / 1024.0, 2)
        res["total_rss_kb"] = int(m2.group(2))
        res["total_rss_mb"] = round(int(m2.group(2)) / 1024.0, 2)
    return res


def make_gprmc(lat_deg, lon_deg, speed_knots, course=90.0):
    lat_d = int(lat_deg)
    lat_m = (lat_deg - lat_d) * 60.0
    lon_d = int(lon_deg)
    lon_m = (lon_deg - lon_d) * 60.0
    t = time.strftime("%H%M%S", time.gmtime())
    body = f"GPRMC,{t}.00,A,{lat_d:02d}{lat_m:07.4f},N,{lon_d:03d}{lon_m:07.4f},E,{speed_knots:.1f},{course:.1f},020127,,,A"
    csum = 0
    for ch in body:
        csum ^= ord(ch)
    return f"${body}*{csum:02X}"


def send_gps_nmea(lat_deg, lon_deg, speed_knots):
    adb("emu", "geo", "nmea", make_gprmc(lat_deg, lon_deg, speed_knots))


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def stage_http_update(apk_path, vcode, vname):
    for f in HTTP_ROOT.iterdir():
        f.unlink()
    dest = HTTP_ROOT / apk_path.name
    shutil.copy2(apk_path, dest)
    digest = sha256_file(dest)
    size = dest.stat().st_size
    vjson = {
        "versionCode": vcode,
        "versionName": vname,
        "releaseNotes": f"CI emulator test release {vname}",
        "publishedAt": "2027-01-02",
        "apks": {
            "safe": {
                "fileName": dest.name,
                "url": f"http://10.0.2.2:{HTTP_PORT}/{dest.name}",
                "sha256": digest,
                "sizeBytes": size,
            }
        },
    }
    (HTTP_ROOT / "version.json").write_text(json.dumps(vjson, indent=2), encoding="utf-8")
    return digest, size


def run_inapp_updater_test(label, start_apk, target_apk, start_vc, target_vc, target_vname):
    print(f"\n========== IN-APP UPDATER TEST {label}: vCode {start_vc} -> {target_vc} ==========", flush=True)
    http_start_idx = len(HTTP_LOG)
    digest, _ = stage_http_update(target_apk, target_vc, target_vname)

    adb("uninstall", PKG)
    adb("install", "-r", str(start_apk), check=True)
    grant_permissions()
    vc0, vn0 = get_pkg_version()
    launch_and_settle(dismiss_whatsnew=True, wait_s=4)

    _, tapped = change_settings_via_ui(label, theme_label="กลางคืน", speed_label="100")
    prefs_before = parse_prefs_map(get_prefs_xml())
    adb("emu", "geo", "fix", "100.5018", "13.7563")

    downloaded_ok = False
    for _ in range(25):
        recent = HTTP_LOG[http_start_idx:]
        if any(target_apk.name in line and "200" in line for line in recent):
            downloaded_ok = True
            break
        time.sleep(1)
    time.sleep(3)

    fg = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout
    prompt_trigger = "auto_prompt"
    if "packageinstaller" not in fg.lower():
        if find_and_tap(["อัปเดต", "ติดตั้ง", "Update"], desc=f"{label}_update_banner"):
            prompt_trigger = "update_banner_tap"
            time.sleep(3)
        else:
            if find_and_tap(["ตั้งค่า"], desc=f"{label}_settings_for_update"):
                time.sleep(2)
                sh("input swipe 640 600 640 200 300")
                time.sleep(1)
                if find_and_tap(["ตรวจอัปเดต", "อัปเดต"], desc=f"{label}_settings_check_update"):
                    prompt_trigger = "settings_update_dialog"
                    time.sleep(5)
                    find_and_tap(["ติดตั้ง", "ดาวน์โหลด", "อัปเดต"], desc=f"{label}_dialog_install")
                    time.sleep(4)

    fg2 = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout
    installer_shown = "packageinstaller" in fg2.lower()
    install_tapped = False
    if installer_shown:
        install_tapped = find_and_tap(["ok_button", "INSTALL", "Install", "ติดตั้ง", "UPDATE", "Update"], desc=f"{label}_tap_install")
        for _ in range(30):
            vc_now, _ = get_pkg_version()
            if vc_now == target_vc:
                break
            time.sleep(1)

    vc_after, vn_after = get_pkg_version()
    launch_and_settle(dismiss_whatsnew=True, wait_s=4)
    prefs_after = parse_prefs_map(get_prefs_xml())

    preserved_keys = {}
    for k in ["theme_mode", "speed_alert_limit_kmh", "favorite_slots"]:
        if k in prefs_before:
            preserved_keys[k] = {
                "before": prefs_before.get(k),
                "after": prefs_after.get(k),
                "preserved": prefs_before.get(k) == prefs_after.get(k),
            }

    return {
        "start_versionCode": vc0,
        "target_versionCode": target_vc,
        "version_json_fetched": any("version.json" in l and "200" in l for l in HTTP_LOG[http_start_idx:]),
        "apk_downloaded": downloaded_ok,
        "installer_prompt_shown": installer_shown,
        "prompt_trigger": prompt_trigger,
        "install_button_tapped": install_tapped,
        "final_versionCode": vc_after,
        "final_versionName": vn_after,
        "upgrade_succeeded": vc_after == target_vc,
        "preserved_keys": preserved_keys,
        "all_settings_preserved": all(v["preserved"] for v in preserved_keys.values()) and len(preserved_keys) > 0,
    }


def run_perf_suite(label, apk_path, capture_day_night=False):
    print(f"\n========== PERFORMANCE SUITE: {label} ({apk_path.name}) ==========", flush=True)
    adb("uninstall", PKG)
    adb("install", "-r", str(apk_path), check=True)
    grant_permissions()
    vc, vn = get_pkg_version()
    adb("logcat", "-c")

    launch_and_settle(dismiss_whatsnew=True, wait_s=4)

    if capture_day_night:
        # Day screenshot with live speed (~62 km/h)
        change_settings_via_ui(f"{label}_day", theme_label="กลางวัน", speed_label="90")
        for i in range(4):
            send_gps_nmea(13.7563 + i * 0.00004, 100.5018 + i * 0.00015, 33.5)  # ~62 km/h
            time.sleep(0.9)
        screenshot("v170_home_day")
        # Night screenshot with live speed (~48 km/h)
        change_settings_via_ui(f"{label}_night", theme_label="กลางคืน", speed_label="90")
        for i in range(4):
            send_gps_nmea(13.7568 + i * 0.00004, 100.5024 + i * 0.00015, 26.0)  # ~48 km/h
            time.sleep(0.9)
        screenshot("v170_home_night")
        # Restore auto/day before perf runs
        change_settings_via_ui(f"{label}_auto", theme_label="อัตโนมัติ", speed_label=None)

    # 1. Cold start (7 runs)
    cold_total = []
    for _ in range(7):
        sh(f"am force-stop {PKG}")
        time.sleep(2.0)
        out = sh(f"am start -W -n {ACT}").stdout
        mt = re.search(r"TotalTime:\s*(\d+)", out)
        if mt:
            cold_total.append(int(mt.group(1)))
        time.sleep(1.0)

    # 2. Warm start (7 runs)
    warm_total = []
    for _ in range(7):
        sh("input keyevent KEYCODE_HOME")
        time.sleep(1.5)
        out = sh(f"am start -W -n {ACT}").stdout
        mt = re.search(r"TotalTime:\s*(\d+)", out)
        if mt:
            warm_total.append(int(mt.group(1)))
        time.sleep(1.0)

    # 3. Memory after 15s settling
    time.sleep(15)
    mem_raw = sh(f"dumpsys meminfo {PKG}").stdout
    (OUT / f"perf_{label}_meminfo.txt").write_text(mem_raw, encoding="utf-8")
    mem = parse_meminfo(mem_raw)

    # 4. Interaction + gfxinfo
    sh(f"dumpsys gfxinfo {PKG} reset")
    for rnd in range(3):
        if find_and_tap(["ตั้งค่า"], desc=f"perf_{label}_settings_{rnd}"):
            time.sleep(0.8)
            sh("input swipe 640 600 640 200 350")
            time.sleep(0.5)
            sh("input keyevent KEYCODE_BACK")
            time.sleep(0.6)
        if find_and_tap(["แอปทั้งหมด", "แอป"], desc=f"perf_{label}_drawer_{rnd}"):
            time.sleep(0.8)
            sh("input swipe 640 620 640 180 350")
            time.sleep(0.5)
            sh("input keyevent KEYCODE_BACK")
            time.sleep(0.6)
    for i in range(15):
        send_gps_nmea(13.7563 + i * 0.00005, 100.5018 + i * 0.00018, 25.0 + (i % 10) * 2.0)
        time.sleep(1.0)
    gfx_int = parse_gfxinfo(sh(f"dumpsys gfxinfo {PKG}").stdout)

    # 5. Parked 60s
    pid = get_pid()
    sh(f"dumpsys gfxinfo {PKG} reset")
    s0 = read_proc_stat(pid)
    for _ in range(60):
        send_gps_nmea(13.7563, 100.5018, 0.0)
        time.sleep(1.0)
    s1 = read_proc_stat(pid)
    gfx_parked = parse_gfxinfo(sh(f"dumpsys gfxinfo {PKG}").stdout)
    cpu_parked = round(((s1[0] - s0[0]) / 100.0) / (s1[1] - s0[1]) * 100.0, 2) if (s0 and s1 and s1[1] > s0[1]) else None

    # 6. Moving 60s
    sh(f"dumpsys gfxinfo {PKG} reset")
    m0 = read_proc_stat(pid)
    for i in range(60):
        send_gps_nmea(13.7563 + (i + 1) * 0.00005, 100.5018 + (i + 1) * 0.00018, 28.0 + (i % 15) * 1.5)
        time.sleep(1.0)
    m1 = read_proc_stat(pid)
    gfx_moving = parse_gfxinfo(sh(f"dumpsys gfxinfo {PKG}").stdout)
    cpu_moving = round(((m1[0] - m0[0]) / 100.0) / (m1[1] - m0[1]) * 100.0, 2) if (m0 and m1 and m1[1] > m0[1]) else None

    # 7. Crash / ANR check
    logcat = adb("logcat", "-d").stdout
    (OUT / f"perf_{label}_logcat.txt").write_text(logcat[-150000:], encoding="utf-8")
    pkg_crashes = sum(1 for blk in logcat.split("FATAL EXCEPTION")[1:] if PKG in blk[:600])
    anrs = len(re.findall(r"ANR in " + re.escape(PKG), logcat))

    return {
        "label": label,
        "versionCode": vc,
        "versionName": vn,
        "cold_start_ms_runs": cold_total,
        "cold_start_median_ms": statistics.median(cold_total) if cold_total else None,
        "warm_start_ms_runs": warm_total,
        "warm_start_median_ms": statistics.median(warm_total) if warm_total else None,
        "meminfo": mem,
        "gfxinfo_interaction": gfx_int,
        "parked_60s": {"proc_cpu_pct": cpu_parked, "gfxinfo": gfx_parked},
        "moving_60s": {"proc_cpu_pct": cpu_moving, "gfxinfo": gfx_moving},
        "crashes_app": pkg_crashes,
        "anrs_app": anrs,
    }


def main():
    adb("wait-for-device", check=True)
    adb("root")
    time.sleep(2)
    adb("wait-for-device", check=True)

    sh("settings put secure location_mode 3")
    sh("settings put secure location_providers_allowed +gps,+network")
    sh("wm size 1280x800")
    sh("wm density 160")
    sh("settings put system accelerometer_rotation 0")
    sh("settings put system user_rotation 0")
    sh("settings put system screen_off_timeout 1800000")
    sh("svc power stayon true")
    sh("input keyevent 82")

    env_info = {
        "sdk": sh("getprop ro.build.version.sdk").stdout.strip(),
        "release": sh("getprop ro.build.version.release").stdout.strip(),
        "abi": sh("getprop ro.product.cpu.abi").stdout.strip(),
        "memtotal": sh("grep MemTotal /proc/meminfo").stdout.strip(),
        "wm_size": sh("wm size").stdout.strip(),
        "wm_density": sh("wm density").stdout.strip(),
    }
    print("Emulator info:", json.dumps(env_info), flush=True)

    results = {"environment": env_info}
    server = start_http_server()

    try:
        if "--updater-and-shots" in sys.argv:
            # Capture real Supercar Cockpit Home Screen Day + Night (dismissing auto Drive Mode if triggered)
            adb("uninstall", PKG)
            adb("install", "-r", str(APKS / "CarLauncher-safe-v1.7.0.apk"), check=True)
            grant_permissions()
            launch_and_settle(dismiss_whatsnew=True, wait_s=4)

            # Day theme + live speed on Home screen (send 10 knots ~ 18 km/h first, or dismiss Drive Mode)
            change_settings_via_ui("shot_day", theme_label="กลางวัน", speed_label="90")
            for i in range(3):
                send_gps_nmea(13.7563 + i * 0.00004, 100.5018 + i * 0.00015, 33.5)
                time.sleep(0.8)
            find_and_tap(["กลับหน้าปกติ"], desc="dismiss_drive_mode_day")
            time.sleep(0.8)
            send_gps_nmea(13.7565, 100.5023, 33.5)
            time.sleep(1.0)
            screenshot("v170_home_day")

            # Night theme + live speed on Home screen
            change_settings_via_ui("shot_night", theme_label="กลางคืน", speed_label="90")
            find_and_tap(["กลับหน้าปกติ"], desc="dismiss_drive_mode_night")
            time.sleep(0.6)
            send_gps_nmea(13.7568, 100.5028, 26.0)
            time.sleep(1.0)
            screenshot("v170_home_night")

            # Real in-app updater test: v1.7.0-test-updater (vc 12) -> v1.7.1-test (vc 13)
            results["inapp_updater_170_to_171"] = run_inapp_updater_test(
                "inapp_170_171",
                APKS / "CarLauncher-safe-v1.7.0-test-updater.apk",
                APKS / "CarLauncher-safe-v1.7.1-test.apk",
                12,
                13,
                "1.7.1-test",
            )
            return

        # 1. Update v1.6.2 -> v1.7.0 via adb install -r keeping settings
        print("\n========== TEST 1: v1.6.2 -> v1.7.0 via adb install -r ==========", flush=True)
        adb("uninstall", PKG)
        adb("install", "-r", str(APKS / "CarLauncher-safe-v1.6.2.apk"), check=True)
        grant_permissions()
        launch_and_settle(dismiss_whatsnew=True, wait_s=4)
        _, tapped = change_settings_via_ui("u162", theme_label="กลางคืน", speed_label="90")
        prefs_before = parse_prefs_map(get_prefs_xml())

        adb("install", "-r", str(APKS / "CarLauncher-safe-v1.7.0.apk"), check=True)
        vc_u, vn_u = get_pkg_version()
        adb("logcat", "-c")
        launch_and_settle(dismiss_whatsnew=True, wait_s=4)
        prefs_after = parse_prefs_map(get_prefs_xml())
        log_u = adb("logcat", "-d").stdout
        crashes_u = sum(1 for blk in log_u.split("FATAL EXCEPTION")[1:] if PKG in blk[:600])
        anrs_u = len(re.findall(r"ANR in " + re.escape(PKG), log_u))
        preserved = {
            k: {"before": prefs_before.get(k), "after": prefs_after.get(k), "preserved": prefs_before.get(k) == prefs_after.get(k)}
            for k in ["theme_mode", "speed_alert_limit_kmh", "favorite_slots"]
            if k in prefs_before
        }
        results["adb_upgrade_162_to_170"] = {
            "final_versionCode": vc_u,
            "final_versionName": vn_u,
            "tapped_before": tapped,
            "preserved_keys": preserved,
            "all_settings_preserved": all(v["preserved"] for v in preserved.values()) and len(preserved) > 0,
            "crashes_app": crashes_u,
            "anrs_app": anrs_u,
        }

        # 2. In-app updater: v1.7.0-test-updater (vc 12) -> v1.7.1-test (vc 13)
        results["inapp_updater_170_to_171"] = run_inapp_updater_test(
            "inapp_170_171",
            APKS / "CarLauncher-safe-v1.7.0-test-updater.apk",
            APKS / "CarLauncher-safe-v1.7.1-test.apk",
            12,
            13,
            "1.7.1-test",
        )

        # 3. Perf compare: v1.6.2 vs v1.7.0 on the exact same runner (+ Day/Night screenshots of v1.7.0)
        results["perf_v162"] = run_perf_suite("v162", APKS / "CarLauncher-safe-v1.6.2.apk", capture_day_night=False)
        results["perf_v170"] = run_perf_suite("v170", APKS / "CarLauncher-safe-v1.7.0.apk", capture_day_night=True)

    finally:
        server.shutdown()
        (OUT / "summary.json").write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
        print("\n========== SUMMARY JSON ==========\n" + json.dumps(results, indent=2, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    main()
