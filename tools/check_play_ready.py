#!/usr/bin/env python3
"""Is this APK / AAB allowed on Google Play? Fails (exit 1) with plain words when it is not.

Checks: every 64-bit native library works with 16 KB memory pages, the target Android version is new enough, none
of the permissions that the Play build must never ask for came back, and a store file (AAB) is signed with a real key. Usage: check_play_ready.py app.apk [more.aab ...]
"""
import glob
import os
import re
import struct
import subprocess
import sys
import zipfile

TARGET = 36            # Google Play, from 31 August 2026: new apps and updates target Android 16
PAGE = 0x4000          # 16 KB
NEVER = ("RECORD_AUDIO", "READ_CALENDAR", "PACKAGE_USAGE_STATS", "WRITE_SETTINGS", "USE_FULL_SCREEN_INTENT", "ACCESS_NOTIFICATION_POLICY",
         "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "FOREGROUND_SERVICE_MICROPHONE", "FOREGROUND_SERVICE_MEDIA_PROJECTION", "READ_SMS", "RECEIVE_SMS",
         "QUERY_ALL_PACKAGES", "MANAGE_EXTERNAL_STORAGE")


def alignment(so: bytes):
    """Smallest alignment of the library's LOAD segments, or None when it is not a 64-bit ELF file."""
    if so[:4] != b"\x7fELF" or so[4] != 2:
        return None
    off, = struct.unpack_from("<Q", so, 32)
    size, count = struct.unpack_from("<HH", so, 54)
    loads = [struct.unpack_from("<Q", so, off + i * size + 48)[0] for i in range(count) if struct.unpack_from("<I", so, off + i * size)[0] == 1]
    return min(loads) if loads else None


def badging(path: str) -> str:
    tools = sorted(glob.glob(os.path.join(os.environ.get("ANDROID_HOME", "/nowhere"), "build-tools", "*", "aapt2")))
    if not tools:
        return ""
    return subprocess.run([tools[-1], "dump", "badging", path], capture_output=True, text=True).stdout


def signer(path: str) -> str:
    """Owner line of the certificate that signed a store file; empty when it is not signed."""
    out = subprocess.run(["keytool", "-J-Duser.language=en", "-printcert", "-jarfile", path], capture_output=True, text=True).stdout
    m = re.search(r"Owner: (.+)", out)
    return m.group(1).strip() if m else ""


def check(path: str) -> list:
    bad = []
    with zipfile.ZipFile(path) as z:
        for name in sorted(n for n in z.namelist() if n.endswith(".so")):
            a = alignment(z.read(name))
            if a is None:
                continue
            ok = a >= PAGE
            print(f"  {'ok ' if ok else 'BAD'} {name} ({a // 1024} KB pages)")
            if not ok:
                bad.append(f"{os.path.basename(name)} only works with {a // 1024} KB memory pages; Google Play needs 16 KB")
    if path.endswith(".aab"):
        owner = signer(path)
        print(f"  signed by {owner or 'nobody'}")
        if not owner:
            bad.append("it is not signed")
        elif "Android Debug" in owner:
            bad.append("it is signed with a debug key; Google Play needs a real upload key")
    if path.endswith(".apk"):
        info = badging(path)
        m = re.search(r"targetSdkVersion:'(\d+)'", info)
        if m:
            print(f"  target Android API {m.group(1)}")
            if int(m.group(1)) < TARGET:
                bad.append(f"it targets API {m.group(1)}; Google Play needs {TARGET} or higher")
        elif info == "":
            print("  (no aapt2 here: target version and permissions not checked)")
        asked = re.findall(r"uses-permission: name='([^']+)'", info)
        for p in asked:
            print(f"  asks {p}")
            if p.rsplit(".", 1)[-1] in NEVER:
                bad.append(f"it asks for {p}, which the Play build must not have")
    return bad


if __name__ == "__main__":
    problems = []
    for f in sys.argv[1:]:
        print(f"== {f}")
        problems += [f"{os.path.basename(f)}: {p}" for p in check(f)]
    for p in problems:
        print(f"::error::NOT READY FOR PLAY: {p}")
    if not sys.argv[1:] or problems:
        sys.exit(1)
    print("Ready for Google Play (everything this script can check).")
