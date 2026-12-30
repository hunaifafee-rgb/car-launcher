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




# ===================== ROLLBACK TEST SUITE (v1.6.2 -> v1.6.3-rollback) =====================

def sha256_device_cached(name):
    """Pull the APK the in-app updater cached and hash it on the runner."""
    local = OUT / f"pulled_{name}"
    adb("pull", f"/data/data/{PKG}/cache/updates/{name}", str(local))
    if local.exists():
        return sha256_file(local)
    # run-as fallback
    res = subprocess.run(["adb", "exec-out", "run-as", PKG, "cat", f"cache/updates/{name}"], capture_output=True, timeout=60)
    if res.returncode == 0 and res.stdout:
        return hashlib.sha256(res.stdout).hexdigest()
    return None


def save_logcat(label):
    log = adb("logcat", "-d").stdout
    (OUT / f"{label}_logcat.txt").write_text(log, encoding="utf-8")
    fatal = len(re.findall(r"FATAL EXCEPTION", log))
    app_fatal = 0
    for block in log.split("FATAL EXCEPTION")[1:]:
        if PKG in block[:600]:
            app_fatal += 1
    anr = len(re.findall(r"ANR in " + re.escape(PKG), log))
    crash_lines = [l for l in log.splitlines() if "FATAL EXCEPTION" in l or ("ANR in" in l)]
    return {"fatal_exceptions_total": fatal, "fatal_exceptions_app": app_fatal, "anr_app": anr, "lines": crash_lines[:10]}


def alive_check(label):
    pid = get_pid()
    fg = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout.strip()
    xml = dump_ui(f"{label}_ui_alive")
    return {"pid": pid, "process_alive": bool(pid), "foreground": fg, "ui_nodes": xml.count("<node")}


def compare_prefs(before, after):
    keys = sorted(set(before) | set(after))
    out = {}
    for k in keys:
        out[k] = {"before": before.get(k), "after": after.get(k), "same": before.get(k) == after.get(k)}
    user_keys = ["theme_mode", "speed_alert_limit_kmh", "night_dimmer_percent", "fav_slots", "fav_init_v1"]
    user_ok = all(k in before and before.get(k) == after.get(k) for k in ["theme_mode", "speed_alert_limit_kmh"])
    return out, user_ok


def setup_start(apk, expect_vc):
    adb("uninstall", PKG)
    res = adb("install", "-r", str(apk))
    grant_permissions()
    vc, vn = get_pkg_version()
    launch_and_settle(dismiss_whatsnew=True, wait_s=5)
    return res, vc, vn


def set_settings_checked(tag, theme_label="กลางคืน", speed_label="90"):
    """Open settings, choose Night theme + speed alert, retrying when a UI dump comes back empty; verify via prefs."""
    tapped_all = []
    opened_any = False
    prefs = {}
    for attempt in range(4):
        ok_open, tapped = change_settings_via_ui(f"{tag}_try{attempt}", theme_label=theme_label, speed_label=speed_label)
        opened_any = opened_any or ok_open
        tapped_all.append(tapped)
        time.sleep(1)
        prefs = parse_prefs_map(get_prefs_xml())
        print(f"[{tag}] settings attempt {attempt}: opened={ok_open} tapped={tapped} theme={prefs.get('theme_mode')} speed={prefs.get('speed_alert_limit_kmh')}", flush=True)
        if prefs.get("theme_mode") == "night" and prefs.get("speed_alert_limit_kmh") == speed_label:
            break
        # make sure any dialog is closed before retrying
        sh("input keyevent KEYCODE_BACK")
        time.sleep(1)
    return opened_any, tapped_all, prefs


def rollback_inapp(label, start_apk, target_apk, start_vc, target_vc, target_vname, served_vjson=None):
    print(f"\n========== IN-APP UPDATER {label}: {start_vc} -> {target_vc} ({target_vname}) ==========", flush=True)
    adb("logcat", "-c")
    http_start_idx = len(HTTP_LOG)
    if served_vjson is None:
        digest, size = stage_http_update(target_apk, target_vc, target_vname)
    else:
        for f in HTTP_ROOT.iterdir():
            f.unlink()
        shutil.copy2(target_apk, HTTP_ROOT / target_apk.name)
        digest, size = sha256_file(target_apk), target_apk.stat().st_size
        vj = json.loads(Path(served_vjson).read_text(encoding="utf-8"))
        # Rewrite only the download URL host to the runner server; keep sha256/size/version fields as released.
        for fl in vj.get("apks", {}).values():
            fl["url"] = f"http://10.0.2.2:{HTTP_PORT}/{target_apk.name}"
        (HTTP_ROOT / "version.json").write_text(json.dumps(vj, ensure_ascii=False, indent=2), encoding="utf-8")
        served_sha = vj["apks"]["safe"]["sha256"]
        print(f"[{label}] serving release version.json: versionCode={vj['versionCode']} versionName={vj['versionName']} safe.sha256={served_sha} local sha={digest}", flush=True)
    served_copy = (HTTP_ROOT / "version.json").read_text(encoding="utf-8")
    (OUT / f"{label}_served_version.json").write_text(served_copy, encoding="utf-8")

    res, vc0, vn0 = setup_start(start_apk, start_vc)
    screenshot(f"{label}_start_home")
    ok_open, tapped, _ = set_settings_checked(label, theme_label="กลางคืน", speed_label="90")
    prefs_before_xml = get_prefs_xml()
    (OUT / f"{label}_prefs_before.xml").write_text(prefs_before_xml, encoding="utf-8")
    prefs_before = parse_prefs_map(prefs_before_xml)
    print(f"[{label}] start vc={vc0} vn={vn0}; settings tapped={tapped}; prefs={prefs_before}", flush=True)

    # Force an update check: restart the app (auto-check on launch) and keep it parked.
    sh(f"am force-stop {PKG}")
    time.sleep(1.5)
    adb("emu", "geo", "fix", "100.5018", "13.7563")
    sh(f"am start -W -n {ACT}")
    time.sleep(4)
    sh("input keyevent KEYCODE_BACK")  # dismiss What's New if shown
    time.sleep(1)

    downloaded_ok = False
    for _ in range(40):
        recent = HTTP_LOG[http_start_idx:]
        if any(target_apk.name in line and " 200" in line for line in recent):
            downloaded_ok = True
            break
        time.sleep(1)
    time.sleep(4)
    cached_ls = sh(f"ls -la /data/data/{PKG}/cache/updates 2>/dev/null || run-as {PKG} ls -la cache/updates 2>/dev/null || true").stdout.strip()
    print(f"[{label}] cache/updates:\n{cached_ls}", flush=True)
    cached_sha = sha256_device_cached(target_apk.name)
    print(f"[{label}] cached APK sha256={cached_sha} expected={digest}", flush=True)

    fg = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout
    prompt_trigger = "auto_prompt"
    if "packageinstaller" not in fg.lower():
        print(f"[{label}] installer not auto-shown (fg={fg.strip()}); trying banner/settings", flush=True)
        screenshot(f"{label}_before_tap_update")
        if find_and_tap(["อัปเดต", "ติดตั้ง", "Update"], desc=f"{label}_update_banner", save_xml=f"{label}_banner_ui"):
            prompt_trigger = "update_banner_tap"
            time.sleep(3)
        fg = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout
        if "packageinstaller" not in fg.lower():
            if find_and_tap(["ตั้งค่า"], desc=f"{label}_settings_for_update"):
                time.sleep(2)
                sh("input swipe 640 600 640 200 300")
                time.sleep(1)
                if find_and_tap(["ตรวจอัปเดต", "อัปเดต"], desc=f"{label}_settings_check_update", save_xml=f"{label}_settings_update_ui"):
                    prompt_trigger = "settings_update_dialog"
                    time.sleep(5)
                    find_and_tap(["ติดตั้ง", "ดาวน์โหลด", "อัปเดต"], desc=f"{label}_dialog_install", save_xml=f"{label}_dialog_ui")
                    time.sleep(4)
    fg2 = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'").stdout
    installer_shown = "packageinstaller" in fg2.lower()
    screenshot(f"{label}_installer_prompt")
    ui_inst = dump_ui(f"{label}_installer_ui")
    print(f"[{label}] Installer shown={installer_shown} trigger={prompt_trigger} fg={fg2.strip()}", flush=True)

    install_tapped = False
    if installer_shown:
        install_tapped = find_and_tap(["ok_button", "INSTALL", "Install", "ติดตั้ง", "UPDATE", "Update"], desc=f"{label}_tap_install")
        for _ in range(40):
            vc_now, _ = get_pkg_version()
            if vc_now == target_vc:
                break
            time.sleep(1)
    time.sleep(3)
    vc_after, vn_after = get_pkg_version()
    print(f"[{label}] after install: vc={vc_after} vn={vn_after}", flush=True)
    adb("logcat", "-d")  # keep
    launch_and_settle(dismiss_whatsnew=False, wait_s=5)
    screenshot(f"{label}_after_launch_whatsnew")
    whatsnew_ui = dump_ui(f"{label}_after_launch_ui")
    sh("input keyevent KEYCODE_BACK")
    time.sleep(1.5)
    screenshot(f"{label}_after_home")
    alive = alive_check(f"{label}_after")
    prefs_after_xml = get_prefs_xml()
    (OUT / f"{label}_prefs_after.xml").write_text(prefs_after_xml, encoding="utf-8")
    prefs_after = parse_prefs_map(prefs_after_xml)
    cmp, user_ok = compare_prefs(prefs_before, prefs_after)
    logs = save_logcat(label)
    recent = HTTP_LOG[http_start_idx:]
    return {
        "label": label,
        "start_apk": start_apk.name,
        "start_versionCode": vc0,
        "start_versionName": vn0,
        "target_apk": target_apk.name,
        "target_versionCode": target_vc,
        "target_versionName": target_vname,
        "target_sha256": digest,
        "http_requests": recent,
        "version_json_fetched": any("version.json" in l and " 200" in l for l in recent),
        "apk_downloaded": downloaded_ok,
        "cached_updates_ls": cached_ls,
        "cached_apk_sha256": cached_sha,
        "cached_apk_sha256_matches": cached_sha == digest,
        "installer_prompt_shown": installer_shown,
        "prompt_trigger": prompt_trigger,
        "install_button_tapped": install_tapped,
        "final_versionCode": vc_after,
        "final_versionName": vn_after,
        "upgrade_succeeded": vc_after == target_vc and vn_after == target_vname,
        "settings_tapped_before": tapped,
        "prefs_compare": cmp,
        "user_settings_preserved": user_ok,
        "alive_after_launch": alive,
        "whatsnew_text_seen": [t for t in ["ย้อนกลับ", "1.6.3-rollback", "มีอะไรใหม่"] if t in whatsnew_ui],
        "logcat": logs,
    }


def rollback_adb(label, start_apk, rollback_apk):
    print(f"\n========== ADB INSTALL -r {label} ==========", flush=True)
    adb("logcat", "-c")
    res0, vc0, vn0 = setup_start(start_apk, 10)
    screenshot(f"{label}_start_home")
    ok_open, tapped, _ = set_settings_checked(label, theme_label="กลางคืน", speed_label="90")
    prefs_before_xml = get_prefs_xml()
    (OUT / f"{label}_prefs_before.xml").write_text(prefs_before_xml, encoding="utf-8")
    prefs_before = parse_prefs_map(prefs_before_xml)
    print(f"[{label}] start vc={vc0} vn={vn0}; tapped={tapped}; prefs={prefs_before}", flush=True)
    sh(f"am force-stop {PKG}")
    up = adb("install", "-r", str(rollback_apk))
    print(f"[{label}] adb install -r rc={up.returncode} out={up.stdout.strip()} err={up.stderr.strip()}", flush=True)
    vc1, vn1 = get_pkg_version()
    launch_and_settle(dismiss_whatsnew=False, wait_s=5)
    screenshot(f"{label}_after_launch")
    ui = dump_ui(f"{label}_after_launch_ui")
    sh("input keyevent KEYCODE_BACK")
    time.sleep(1.5)
    screenshot(f"{label}_after_home")
    alive = alive_check(f"{label}_after")
    prefs_after_xml = get_prefs_xml()
    (OUT / f"{label}_prefs_after.xml").write_text(prefs_after_xml, encoding="utf-8")
    prefs_after = parse_prefs_map(prefs_after_xml)
    cmp, user_ok = compare_prefs(prefs_before, prefs_after)
    logs = save_logcat(label)
    return {
        "label": label,
        "start_versionCode": vc0,
        "start_versionName": vn0,
        "adb_install_exit": up.returncode,
        "adb_install_stdout": up.stdout.strip(),
        "adb_install_stderr": up.stderr.strip(),
        "final_versionCode": vc1,
        "final_versionName": vn1,
        "install_succeeded": up.returncode == 0 and vc1 == 11 and vn1 == "1.6.3-rollback",
        "settings_tapped": tapped,
        "prefs_compare": cmp,
        "user_settings_preserved": user_ok,
        "alive_after_launch": alive,
        "whatsnew_text_seen": [t for t in ["ย้อนกลับ", "1.6.3-rollback", "มีอะไรใหม่"] if t in ui],
        "logcat": logs,
    }


def downgrade_refused_check():
    """Confirm Android refuses installing published v1.6.1 (vc 9) over the rollback (vc 11)."""
    res = adb("install", "-r", str(APKS / "CarLauncher-safe-v1.6.1.apk"))
    vc, vn = get_pkg_version()
    return {"exit": res.returncode, "stdout": res.stdout.strip(), "stderr": res.stderr.strip(), "versionCode_after": vc, "versionName_after": vn}


def rollback_main():
    env_info = {
        "sdk": sh("getprop ro.build.version.sdk").stdout.strip(),
        "release": sh("getprop ro.build.version.release").stdout.strip(),
        "abi": sh("getprop ro.product.cpu.abi").stdout.strip(),
        "memtotal": sh("cat /proc/meminfo | grep MemTotal").stdout.strip(),
        "wm_size": sh("wm size").stdout.strip(),
        "wm_density": sh("wm density").stdout.strip(),
    }
    print("Emulator info:", json.dumps(env_info), flush=True)
    adb("root")
    time.sleep(2)
    results = {"environment": env_info, "apk_sha256": {p.name: sha256_file(p) for p in sorted(APKS.glob("*.apk"))}}
    server = start_http_server()
    try:
        results["A_adb_published_162_to_rollback"] = rollback_adb(
            "A_adb_162_to_rollback", APKS / "CarLauncher-safe-v1.6.2.apk", APKS / "CarLauncher-safe-v1.6.3-rollback.apk")
        results["A_downgrade_to_161_refused"] = downgrade_refused_check()
        results["B_inapp_162test_to_rollback"] = rollback_inapp(
            "B_inapp_162_to_rollback", APKS / "CarLauncher-safe-v1.6.2-test-updater.apk",
            APKS / "CarLauncher-safe-v1.6.3-rollback.apk", 10, 11, "1.6.3-rollback",
            served_vjson=APKS / "version.json")
        results["C_inapp_rollbacktest_to_next_164test"] = rollback_inapp(
            "C_inapp_rollback_to_164", APKS / "CarLauncher-safe-v1.6.3-rollback-test-updater.apk",
            APKS / "CarLauncher-safe-v1.6.4-test.apk", 11, 12, "1.6.4-test")
    except Exception as e:
        import traceback
        results["exception"] = traceback.format_exc()
        print(results["exception"], flush=True)
    finally:
        server.shutdown()
        (OUT / "results.json").write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
        print("\n========== FINAL RESULTS JSON ==========", flush=True)
        print(json.dumps(results, indent=2, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    rollback_main()
