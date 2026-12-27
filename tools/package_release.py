"""Checks the signed APKs and writes releases/ with version.json for the in-app updater.

Usage: package_release.py <versionName> <versionCode>
Stops if an APK is not signed with the key of the published versions, because Android would
refuse to install it over them.
"""
import datetime
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

CERT_SHA256 = "a10b4b8e0b7cccfe09b7804e14089a5867b637b7dc81285fe393de736d6ffac9"
REPO = "hunaifafee-rgb/car-launcher"


def tool(name: str, *args: str) -> str:
    versions = [p for p in (Path(os.environ["ANDROID_HOME"]) / "build-tools").iterdir() if (p / name).exists()]
    newest = max(versions, key=lambda p: [int(n) for n in re.findall(r"\d+", p.name)])
    return subprocess.run([str(newest / name), *args], check=True, stdout=subprocess.PIPE, text=True).stdout


name, code = sys.argv[1], int(sys.argv[2])
out = Path("releases")
shutil.rmtree(out, ignore_errors=True)
out.mkdir()
apks = {}
for flavor in ("safe", "full"):
    source = Path(f"app/build/outputs/apk/{flavor}/release/app-{flavor}-release.apk")
    certs = set(re.findall(r"certificate SHA-256 digest: ([0-9a-f]{64})", tool("apksigner", "verify", "--print-certs", str(source))))
    if certs != {CERT_SHA256}:
        raise SystemExit(f"{flavor}: not signed with the original key")
    package = f"package: name='com.nuwa.carlauncher' versionCode='{code}' versionName='{name}"
    if not tool("aapt2", "dump", "badging", str(source)).startswith(package):
        raise SystemExit(f"{flavor}: package or version differs from {name} ({code})")
    file = out / f"CarLauncher-{flavor}-v{name}.apk"
    shutil.copy(source, file)
    data = file.read_bytes()
    apks[flavor] = {
        "fileName": file.name,
        "url": f"https://github.com/{REPO}/releases/download/v{name}/{file.name}",
        "sha256": hashlib.sha256(data).hexdigest(),
        "sizeBytes": len(data),
    }
info = {
    "versionCode": code,
    "versionName": name,
    "releaseNotes": Path(f".github/release-notes/v{name}.md").read_text(encoding="utf-8").strip(),
    "publishedAt": datetime.date.today().isoformat(),
    "apks": apks,
}
(out / "version.json").write_text(json.dumps(info, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(json.dumps({k: v["sha256"] for k, v in apks.items()}, indent=2))
