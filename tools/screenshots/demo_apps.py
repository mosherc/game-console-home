#!/usr/bin/env python3
"""Fill an empty Android TV emulator with stand-ins for real TV apps, so every theme has something to show.

Each stand-in is an APK with no code: a real app's package name, label, icon and banner (from the PS5 theme's
art pack), and a launcher entry. Never point this at a TV: it only accepts emulators.

  tools/screenshots/demo_apps.py install [emulator-5560]
  tools/screenshots/demo_apps.py remove  [emulator-5560]

Needs Pillow, ANDROID_HOME (or sdk.dir in local.properties) and the debug keystore Android builds create.
"""
import os
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ART = ROOT / "app/src/main/assets/ps5/art"
KEYSTORE = Path.home() / ".android/debug.keystore"
BANNER = (320, 180)

APPS = {
    "com.disney.disneyplus": "Disney+",
    "com.wbd.stream": "HBO Max",
    "com.apple.atve.sony.appletv": "Apple TV",
    "com.hulu.livingroomplus": "Hulu",
    "com.amazon.amazonvideo.livingroom": "Prime Video",
    "com.peacocktv.peacockandroid": "Peacock",
    "com.cbs.ott": "Paramount+",
    "com.espn.score_center": "ESPN",
    "com.nbcsports.apps.tv": "NBC Sports",
    "org.videolan.vlc": "VLC",
    "com.collegehumor.chdropout": "Dropout",
    "com.playstation.remoteplay.tv": "PS Remote Play",
}
# G1R Deluxe has no launcher entry of its own here: Home lists its games instead
GAME_HOST = {"com.theboisclub.pokemonred": "G1R Deluxe"}

MANIFEST = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}"
    android:versionCode="1" android:versionName="demo">
    <uses-sdk android:minSdkVersion="28" android:targetSdkVersion="34" />
    <application android:label="{label}" android:hasCode="false" {art}>
        <activity android:name="android.app.Activity" android:exported="true">{launcher}</activity>
    </application>
</manifest>
"""
LAUNCHER = """<intent-filter><action android:name="android.intent.action.MAIN" />
<category android:name="android.intent.category.LEANBACK_LAUNCHER" /></intent-filter>"""


def sdk():
    if os.environ.get("ANDROID_HOME"):
        return Path(os.environ["ANDROID_HOME"])
    for line in (ROOT / "local.properties").read_text().splitlines():
        if line.startswith("sdk.dir="):
            return Path(line.split("=", 1)[1])
    sys.exit("Set ANDROID_HOME, or sdk.dir in local.properties")


def newest(folder):
    return max(folder.iterdir(), key=lambda p: [int(n) for n in p.name.split("-")[-1].split(".")])


def banner(pkg):
    """The app's wordmark (or its icon) centred on its own backdrop."""
    art = ART / pkg
    out = Image.open(art / "bg.jpg").convert("RGB").resize(BANNER, Image.Resampling.LANCZOS)
    mark = art / "logo.png"
    logo = Image.open(mark if mark.exists() else art / "tile.png").convert("RGBA")
    logo.thumbnail((BANNER[0] * 0.62, BANNER[1] * 0.5), Image.Resampling.LANCZOS)
    out.paste(logo, ((BANNER[0] - logo.width) // 2, (BANNER[1] - logo.height) // 2), logo)
    return out


def run(*cmd):
    subprocess.run([str(c) for c in cmd], check=True, capture_output=True, text=True)


def build(pkg, label, tmp, tools, platform):
    d = tmp / pkg
    drawable = d / "res/drawable-nodpi"
    drawable.mkdir(parents=True)
    listed = pkg in APPS
    if listed:
        Image.open(ART / pkg / "tile.png").save(drawable / "icon.png")
        banner(pkg).save(drawable / "banner.png")
    (d / "AndroidManifest.xml").write_text(MANIFEST.format(
        pkg=pkg, label=label, launcher=LAUNCHER if listed else "",
        art='android:icon="@drawable/icon" android:banner="@drawable/banner"' if listed else ""))
    run(tools / "aapt2", "compile", "--dir", d / "res", "-o", d / "res.zip")
    apk = d / "app.apk"
    run(tools / "aapt2", "link", "-I", platform / "android.jar", "--manifest", d / "AndroidManifest.xml",
        "-o", apk, d / "res.zip")
    run(tools / "apksigner", "sign", "--ks", KEYSTORE, "--ks-pass", "pass:android", apk)
    return apk


def main():
    action = sys.argv[1] if len(sys.argv) > 1 else ""
    device = sys.argv[2] if len(sys.argv) > 2 else "emulator-5560"
    if action not in ("install", "remove") or not device.startswith("emulator-"):
        sys.exit(__doc__)
    home = sdk()
    adb = [home / "platform-tools/adb", "-s", device]
    apps = {**APPS, **GAME_HOST}
    if action == "remove":
        for pkg in apps:
            subprocess.run([*map(str, adb), "uninstall", pkg], capture_output=True)
        return
    tools, platform = newest(home / "build-tools"), newest(home / "platforms")
    with tempfile.TemporaryDirectory() as t, ThreadPoolExecutor(4) as pool:
        for apk in pool.map(lambda a: build(a[0], a[1], Path(t), tools, platform), apps.items()):
            run(*adb, "install", "-r", apk)
            print("installed", apk.parent.name)


if __name__ == "__main__":
    main()
