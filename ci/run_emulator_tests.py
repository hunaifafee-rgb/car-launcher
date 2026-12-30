#!/usr/bin/env python3
import hashlib
import http.server
import json
import os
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
    """Find first UI node matching any substring in text, content-desc, or resource-id."""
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
                    print(f"[UI] tapping {desc} matched '{pat}' (text='{text}', desc='{cdesc}', id='{rid}') at ({cx},{cy})", flush=True)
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
    res = sh(f"cat /data/data/{PKG}/shared_prefs/car_launcher_prefs.xml 2>/dev/null || true")
    return res.stdout.strip()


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
    screenshot(f"{tag}_settings_dialog")
    tapped = []
    if ok_open:
        if find_and_tap([theme_label], desc=f"{tag}_theme", save_xml=f"{tag}_settings_ui"):
            tapped.append(theme_label)
            time.sleep(0.8)
        if find_and_tap([speed_label], desc=f"{tag}_speed"):
            tapped.append(speed_label)
            time.sleep(0.8)
        # Close settings dialog
        sh("input keyevent KEYCODE_BACK")
        time.sleep(1.2)
    return ok_open, tapped


def get_pid():
    out = sh(f"pidof {PKG}").stdout.strip()
    if out:
        return out.split()[0]
    return None


def read_proc_stat(pid):
    """Returns (utime+stime ticks, wall_time_s)."""
    out = sh(f"cat /proc/{pid}/stat 2>/dev/null || true").stdout.strip()
    if not out:
        return None
    # Comm field can contain spaces inside (...)
    rparen = out.rfind(")")
    if rparen == -1:
        return None
    fields = out[rparen + 2 :].split()
    # fields[11] is utime (field 14 overall), fields[12] is stime (field 15 overall)
    utime = int(fields[11])
    stime = int(fields[12])
    return (utime + stime, time.monotonic())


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
    body = f"GPRMC,{t}.00,A,{lat_d:02d}{lat_m:07.4f},N,{lon_d:03d}{lon_m:07.4f},E,{speed_knots:.1f},{course:.1f},301226,,,A"
    csum = 0
    for ch in body:
        csum ^= ord(ch)
    return f"${body}*{csum:02X}"


def send_gps_nmea(lat_deg, lon_deg, speed_knots):
    sentence = make_gprmc(lat_deg, lon_deg, speed_knots)
    adb("emu", "geo", "nmea", sentence)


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
        "publishedAt": "2026-12-30",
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
    print(f"\n========== IN-APP UPDATER TEST {label}: vCode {start_vc} -> {target_vc} ({target_vname}) ==========", flush=True)
    http_start_idx = len(HTTP_LOG)
    digest, size = stage_http_update(target_apk, target_vc, target_vname)

    adb("uninstall", PKG)
    adb("install", "-r", str(start_apk), check=True)
    grant_permissions()
    vc0, vn0 = get_pkg_version()
    print(f"[{label}] Installed start APK: versionCode={vc0}, versionName={vn0}", flush=True)

    # Launch and dismiss WhatsNew
    launch_and_settle(dismiss_whatsnew=True, wait_s=4)

    # Change settings via UI so we can verify preservation after in-app update
    ok_open, tapped = change_settings_via_ui(label, theme_label="กลางคืน", speed_label="100")
    prefs_before_xml = get_prefs_xml()
    (OUT / f"{label}_prefs_before.xml").write_text(prefs_before_xml, encoding="utf-8")
    prefs_before = parse_prefs_map(prefs_before_xml)

    # Send a stationary GPS fix so parked state is active
    adb("emu", "geo", "fix", "100.5018", "13.7563")

    # Wait up to 20s for auto-check + download to happen
    downloaded_ok = False
    for _ in range(20):
        recent = HTTP_LOG[http_start_idx:]
        if any(target_apk.name in line and "200" in line for line in recent):
            downloaded_ok = True
            break
        time.sleep(1)
    time.sleep(3)

    # Check if cache/updates has verified APK
    cached_ls = sh(f"ls -la /data/data/{PKG}/cache/updates 2>/dev/null || true").stdout.strip()
    print(f"[{label}] cache/updates:\n{cached_ls}", flush=True)

    # Check foreground activity: did AutoInstall auto-prompt PackageInstaller?
    fg = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout
    prompt_trigger = "auto_prompt"
    if "packageinstaller" not in fg.lower():
        # AutoInstall.mayPrompt only auto-fires within 120s of boot or 180s parked.
        # If emulator has been up > 120s, tap the update banner or Settings -> Check Updates!
        print(f"[{label}] PackageInstaller not yet auto-shown (fg={fg.strip()}); trying update banner / Settings button", flush=True)
        screenshot(f"{label}_before_tap_update")
        if find_and_tap(["อัปเดต", "ติดตั้ง", "Update"], desc=f"{label}_update_banner", save_xml=f"{label}_banner_ui"):
            prompt_trigger = "update_banner_tap"
            time.sleep(3)
        else:
            # Open Settings -> Check Updates
            if find_and_tap(["ตั้งค่า"], desc=f"{label}_settings_for_update"):
                time.sleep(2)
                # Scroll settings down to reach Check Updates button
                sh("input swipe 640 600 640 200 300")
                time.sleep(1)
                if find_and_tap(["ตรวจอัปเดต", "อัปเดต"], desc=f"{label}_settings_check_update", save_xml=f"{label}_settings_update_ui"):
                    prompt_trigger = "settings_update_dialog"
                    time.sleep(5)
                    # Inside UpdateDialog, tap install/download button
                    find_and_tap(["ติดตั้ง", "ดาวน์โหลด", "อัปเดต"], desc=f"{label}_dialog_install", save_xml=f"{label}_dialog_ui")
                    time.sleep(4)

    fg2 = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout
    installer_shown = "packageinstaller" in fg2.lower()
    screenshot(f"{label}_installer_prompt")
    dump_ui(f"{label}_installer_ui")
    print(f"[{label}] Installer shown={installer_shown} (trigger={prompt_trigger}) fg={fg2.strip()}", flush=True)

    install_tapped = False
    if installer_shown:
        install_tapped = find_and_tap(
            ["ok_button", "INSTALL", "Install", "ติดตั้ง", "UPDATE", "Update"],
            desc=f"{label}_tap_install",
        )
        # Wait up to 30s for versionCode to advance
        for _ in range(30):
            vc_now, vn_now = get_pkg_version()
            if vc_now == target_vc:
                break
            time.sleep(1)

    vc_after, vn_after = get_pkg_version()
    print(f"[{label}] After install: versionCode={vc_after}, versionName={vn_after}", flush=True)

    # Launch upgraded app & check prefs survived
    launch_and_settle(dismiss_whatsnew=True, wait_s=4)
    screenshot(f"{label}_after_inapp_upgrade")
    prefs_after_xml = get_prefs_xml()
    (OUT / f"{label}_prefs_after.xml").write_text(prefs_after_xml, encoding="utf-8")
    prefs_after = parse_prefs_map(prefs_after_xml)

    preserved_keys = {}
    for k in ["theme_mode", "speed_alert_limit_kmh", "night_dimmer_percent", "favorite_slots"]:
        if k in prefs_before:
            preserved_keys[k] = {
                "before": prefs_before.get(k),
                "after": prefs_after.get(k),
                "preserved": prefs_before.get(k) == prefs_after.get(k),
            }

    return {
        "label": label,
        "start_versionCode": vc0,
        "start_versionName": vn0,
        "target_versionCode": target_vc,
        "target_versionName": target_vname,
        "target_sha256": digest,
        "http_requests": HTTP_LOG[http_start_idx:],
        "version_json_fetched": any("version.json" in l and "200" in l for l in HTTP_LOG[http_start_idx:]),
        "apk_downloaded": downloaded_ok,
        "cached_updates_ls": cached_ls,
        "installer_prompt_shown": installer_shown,
        "prompt_trigger": prompt_trigger,
        "install_button_tapped": install_tapped,
        "final_versionCode": vc_after,
        "final_versionName": vn_after,
        "upgrade_succeeded": vc_after == target_vc,
        "settings_tapped_before": tapped,
        "preserved_keys": preserved_keys,
        "all_settings_preserved": all(v["preserved"] for v in preserved_keys.values()) and len(preserved_keys) > 0,
    }


def run_perf_suite(label, apk_path):
    print(f"\n========== PERFORMANCE SUITE: {label} ({apk_path.name}) ==========", flush=True)
    adb("uninstall", PKG)
    adb("install", "-r", str(apk_path), check=True)
    grant_permissions()
    vc, vn = get_pkg_version()

    # Clear logcat
    adb("logcat", "-c")

    # Warmup launch + dismiss WhatsNew so steady-state matches
    launch_and_settle(dismiss_whatsnew=True, wait_s=4)

    # 1. Cold start (7 runs)
    cold_total, cold_wait = [], []
    for i in range(7):
        sh(f"am force-stop {PKG}")
        time.sleep(2.0)
        out = sh(f"am start -W -n {ACT}").stdout
        mt = re.search(r"TotalTime:\s*(\d+)", out)
        mw = re.search(r"WaitTime:\s*(\d+)", out)
        if mt:
            cold_total.append(int(mt.group(1)))
        if mw:
            cold_wait.append(int(mw.group(1)))
        time.sleep(1.0)
    print(f"[{label}] Cold start TotalTime ms: {cold_total} (median={statistics.median(cold_total) if cold_total else None})", flush=True)

    # 2. Warm start (7 runs)
    warm_total, warm_wait = [], []
    for i in range(7):
        sh("input keyevent KEYCODE_HOME")
        time.sleep(1.5)
        out = sh(f"am start -W -n {ACT}").stdout
        mt = re.search(r"TotalTime:\s*(\d+)", out)
        mw = re.search(r"WaitTime:\s*(\d+)", out)
        if mt:
            warm_total.append(int(mt.group(1)))
        if mw:
            warm_wait.append(int(mw.group(1)))
        time.sleep(1.0)
    print(f"[{label}] Warm start TotalTime ms: {warm_total} (median={statistics.median(warm_total) if warm_total else None})", flush=True)

    # 3. Memory after 15s settling
    time.sleep(15)
    mem_raw = sh(f"dumpsys meminfo {PKG}").stdout
    (OUT / f"perf_{label}_meminfo.txt").write_text(mem_raw, encoding="utf-8")
    mem = parse_meminfo(mem_raw)
    print(f"[{label}] Meminfo: {mem}", flush=True)

    # 4. Scripted interaction + gfxinfo
    sh(f"dumpsys gfxinfo {PKG} reset")
    for rnd in range(3):
        if find_and_tap(["ตั้งค่า"], desc=f"perf_{label}_settings_{rnd}"):
            time.sleep(0.8)
            sh("input swipe 640 600 640 200 350")
            time.sleep(0.5)
            sh("input swipe 640 200 640 600 350")
            time.sleep(0.5)
            sh("input keyevent KEYCODE_BACK")
            time.sleep(0.6)
        if find_and_tap(["แอปทั้งหมด", "แอป"], desc=f"perf_{label}_drawer_{rnd}"):
            time.sleep(0.8)
            sh("input swipe 640 620 640 180 350")
            time.sleep(0.5)
            sh("input swipe 640 180 640 620 350")
            time.sleep(0.5)
            sh("input keyevent KEYCODE_BACK")
            time.sleep(0.6)
    for i in range(15):
        send_gps_nmea(13.7563 + i * 0.00005, 100.5018 + i * 0.00018, 25.0 + (i % 10) * 2.0)
        time.sleep(1.0)
    gfx_raw = sh(f"dumpsys gfxinfo {PKG}").stdout
    (OUT / f"perf_{label}_gfxinfo_interaction.txt").write_text(gfx_raw, encoding="utf-8")
    gfx = parse_gfxinfo(gfx_raw)
    print(f"[{label}] Interaction gfxinfo: {gfx}", flush=True)

    # 5. CPU% Parked (60s stationary GPS fixes every 1s)
    pid = get_pid()
    sh(f"dumpsys gfxinfo {PKG} reset")
    s0 = read_proc_stat(pid)
    top_parked = []
    for i in range(60):
        send_gps_nmea(13.7563, 100.5018, 0.0)
        if i in (10, 20, 30, 40, 50, 59):
            t_out = sh(f"top -b -n 1 -p {pid} 2>/dev/null || true").stdout
            for line in t_out.splitlines():
                if pid in line and PKG[:12] in line:
                    parts = line.split()
                    # Usually CPU% is col 8 (0-indexed) on toybox top
                    for tok in parts:
                        if re.match(r"^\d+\.\d+$", tok):
                            top_parked.append(float(tok))
                            break
        time.sleep(1.0)
    s1 = read_proc_stat(pid)
    gfx_parked_raw = sh(f"dumpsys gfxinfo {PKG}").stdout
    (OUT / f"perf_{label}_gfxinfo_parked.txt").write_text(gfx_parked_raw, encoding="utf-8")
    gfx_parked = parse_gfxinfo(gfx_parked_raw)
    cpu_parked_proc = None
    if s0 and s1 and (s1[1] - s0[1]) > 0:
        # Android USER_HZ = 100
        cpu_parked_proc = round(((s1[0] - s0[0]) / 100.0) / (s1[1] - s0[1]) * 100.0, 2)
    print(f"[{label}] Parked 60s: proc_cpu%={cpu_parked_proc}, top_samples={top_parked}, gfx_frames={gfx_parked.get('total_frames')}", flush=True)

    # 6. CPU% Moving (60s moving GPS fixes every 1s, ~72 km/h)
    sh(f"dumpsys gfxinfo {PKG} reset")
    m0 = read_proc_stat(pid)
    top_moving = []
    for i in range(60):
        knots = 28.0 + (i % 15) * 1.5  # ~52 to 91 km/h varying every second
        send_gps_nmea(13.7563 + (i + 1) * 0.00005, 100.5018 + (i + 1) * 0.00018, knots)
        if i == 15:
            screenshot(f"perf_{label}_moving_live")
        if i in (10, 20, 30, 40, 50, 59):
            t_out = sh(f"top -b -n 1 -p {pid} 2>/dev/null || true").stdout
            for line in t_out.splitlines():
                if pid in line and PKG[:12] in line:
                    parts = line.split()
                    for tok in parts:
                        if re.match(r"^\d+\.\d+$", tok):
                            top_moving.append(float(tok))
                            break
        time.sleep(1.0)
    m1 = read_proc_stat(pid)
    gfx_moving_raw = sh(f"dumpsys gfxinfo {PKG}").stdout
    (OUT / f"perf_{label}_gfxinfo_moving.txt").write_text(gfx_moving_raw, encoding="utf-8")
    gfx_moving = parse_gfxinfo(gfx_moving_raw)
    cpu_moving_proc = None
    if m0 and m1 and (m1[1] - m0[1]) > 0:
        cpu_moving_proc = round(((m1[0] - m0[0]) / 100.0) / (m1[1] - m0[1]) * 100.0, 2)
    print(f"[{label}] Moving 60s: proc_cpu%={cpu_moving_proc}, top_samples={top_moving}, gfx_frames={gfx_moving.get('total_frames')}", flush=True)

    # 7. Logcat crash / ANR check
    logcat = adb("logcat", "-d").stdout
    (OUT / f"perf_{label}_logcat.txt").write_text(logcat[-200000:], encoding="utf-8")
    crashes = len(re.findall(r"FATAL EXCEPTION", logcat))
    anrs = len(re.findall(r"ANR in " + re.escape(PKG), logcat))
    pkg_crashes = 0
    for block in logcat.split("FATAL EXCEPTION")[1:]:
        if PKG in block[:600]:
            pkg_crashes += 1

    return {
        "label": label,
        "versionCode": vc,
        "versionName": vn,
        "cold_start_ms_runs": cold_total,
        "cold_start_median_ms": statistics.median(cold_total) if cold_total else None,
        "warm_start_ms_runs": warm_total,
        "warm_start_median_ms": statistics.median(warm_total) if warm_total else None,
        "meminfo": mem,
        "gfxinfo_interaction": gfx,
        "parked_60s": {
            "proc_cpu_pct": cpu_parked_proc,
            "top_cpu_samples": top_parked,
            "top_cpu_mean": round(statistics.mean(top_parked), 2) if top_parked else None,
            "gfxinfo": gfx_parked,
        },
        "moving_60s": {
            "proc_cpu_pct": cpu_moving_proc,
            "top_cpu_samples": top_moving,
            "top_cpu_mean": round(statistics.mean(top_moving), 2) if top_moving else None,
            "gfxinfo": gfx_moving,
        },
        "crashes_total_logcat": crashes,
        "crashes_app": pkg_crashes,
        "anrs_app": anrs,
    }


def main():
    print("=== Configuring Android 9 (API 28) Emulator (1280x800 landscape, 2GB RAM) ===", flush=True)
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
    sh("input keyevent 82")  # unlock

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
        perf_only = "--perf-only" in sys.argv
        if "--perf-only" not in sys.argv:
                # ---- TEST A & B: Published v1.6.1 -> Production signed v1.6.2 via adb install -r ----
            print("\n========== TEST A & B: v1.6.1 -> v1.6.2 via adb install -r ==========", flush=True)
            adb("uninstall", PKG)
            adb("install", "-r", str(APKS / "CarLauncher-safe-v1.6.1.apk"), check=True)
            grant_permissions()
            vc1, vn1 = get_pkg_version()
            launch_and_settle(dismiss_whatsnew=True, wait_s=5)
            screenshot("01_v161_home")

            ok_open, tapped = change_settings_via_ui("ab_v161", theme_label="กลางคืน", speed_label="90")
            prefs_before_xml = get_prefs_xml()
            (OUT / "ab_prefs_before.xml").write_text(prefs_before_xml, encoding="utf-8")
            prefs_before = parse_prefs_map(prefs_before_xml)

            # Upgrade via adb install -r with production signed v1.6.2
            up_res = adb("install", "-r", str(APKS / "CarLauncher-safe-v1.6.2.apk"))
            vc2, vn2 = get_pkg_version()
            launch_and_settle(dismiss_whatsnew=True, wait_s=5)
            screenshot("02_v162_after_adb_upgrade")
            prefs_after_xml = get_prefs_xml()
            (OUT / "ab_prefs_after.xml").write_text(prefs_after_xml, encoding="utf-8")
            prefs_after = parse_prefs_map(prefs_after_xml)

            preserved_ab = {}
            for k in ["theme_mode", "speed_alert_limit_kmh", "night_dimmer_percent", "favorite_slots"]:
                if k in prefs_before:
                    preserved_ab[k] = {
                        "before": prefs_before.get(k),
                        "after": prefs_after.get(k),
                        "preserved": prefs_before.get(k) == prefs_after.get(k),
                    }

            results["test_ab_adb_upgrade"] = {
                "start_versionCode": vc1,
                "start_versionName": vn1,
                "adb_install_exit": up_res.returncode,
                "adb_install_stdout": up_res.stdout.strip(),
                "final_versionCode": vc2,
                "final_versionName": vn2,
                "upgrade_succeeded": up_res.returncode == 0 and vc2 == 10,
                "settings_tapped": tapped,
                "preserved_keys": preserved_ab,
                "all_settings_preserved": all(v["preserved"] for v in preserved_ab.values()) and len(preserved_ab) > 0,
            }

            # ---- TEST C1: In-app updater (test override 10.0.2.2:18080) 1.6.1-test-updater -> production v1.6.2 ----
            results["test_c1_inapp_161_to_162"] = run_inapp_updater_test(
                label="c1_161_to_162",
                start_apk=APKS / "CarLauncher-safe-v1.6.1-test-updater.apk",
                target_apk=APKS / "CarLauncher-safe-v1.6.2.apk",
                start_vc=9,
                target_vc=10,
                target_vname="1.6.2",
            )

            # ---- TEST C2: In-app updater (test override 10.0.2.2:18080) 1.6.2-test-updater -> 1.6.3-test ----
            results["test_c2_inapp_162_to_163"] = run_inapp_updater_test(
                label="c2_162_to_163",
                start_apk=APKS / "CarLauncher-safe-v1.6.2-test-updater.apk",
                target_apk=APKS / "CarLauncher-safe-v1.6.3-test.apk",
                start_vc=10,
                target_vc=11,
                target_vname="1.6.3-test",
            )

        # ---- TEST D: Performance comparison (identical conditions) v1.6.1 vs v1.6.2 ----
        results["perf_v161"] = run_perf_suite("v161", APKS / "CarLauncher-safe-v1.6.1.apk")
        results["perf_v162"] = run_perf_suite("v162", APKS / "CarLauncher-safe-v1.6.2.apk")

    finally:
        server.shutdown()
        (OUT / "results.json").write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
        print("\n========== FINAL RESULTS JSON ==========", flush=True)
        print(json.dumps(results, indent=2, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    main()
