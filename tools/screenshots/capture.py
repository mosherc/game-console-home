#!/usr/bin/env python3
"""Take the theme READMEs' screenshots on an Android TV emulator running the debug build.

  tools/screenshots/demo_apps.py install                 # something for the themes to show
  tools/screenshots/capture.py [--device D] [theme ...]  # every theme, or only these (ps5, ps3, ...)

Build without an openxbl.key first, or the themes show the real Xbox profile. Most shots are drawn offscreen
by DebugSnapshot; themes with an OpenGL layer (the XMB's wave, the Xbox avatar) are captured from the running
app, as only the screen has that layer. Pictures go to screenshots/ beside each theme's README. Needs Pillow,
and adb on the PATH (or ADB).
"""
import argparse
import io
import os
import subprocess
import time
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
THEMES = ROOT / "app/src/main/java/com/oso/gameconsolehome/themes"
APP = "com.oso.gameconsolehome"
FILES = f"/sdcard/Android/data/{APP}/files"
SIZE = (1280, 720)

# The XMB opens on the column it was left on, so go to its last one, then back to Game.
XMB_GAME = ",".join(["RIGHT"] * 9 + ["LEFT"] * 3)

# theme id -> (folder, captured from the running app?, {name: (keys, seconds to settle, moment of the intro)})
# Keys go a second apart; UNKNOWN does nothing, to wait out a transition that takes longer.
SHOTS = {
    "ps1": ("ps1", False, {
        "title": ("", 3, None),
        "boot": ("", 3, 7.0),
        "quick-arcade": ("ENTER", 3, None),
        "map": ("DPAD_DOWN,ENTER", 3, None),
        "dealer": ("DPAD_DOWN,ENTER,UNKNOWN,UNKNOWN,DPAD_UP,ENTER", 3, None),
    }),
    "ps2": ("ps2", False, {
        "menu": ("", 3, None),
        "towers": ("", 3, 5.0),
        "browser": ("ENTER", 3, None),
        "memory-card": ("ENTER,UNKNOWN,UNKNOWN,UNKNOWN,ENTER", 5, None),
        "configuration": ("DPAD_DOWN,ENTER", 3, None),
    }),
    "ps3": ("xmb", True, {
        "home": (XMB_GAME, 3, None),
        "video": (XMB_GAME + ",LEFT,LEFT,DOWN", 3, None),
        "options": (XMB_GAME + ",LEFT,LEFT,DOWN,MENU", 3, None),
    }),
    "ps4": ("ps4", False, {
        "home": ("RIGHT", 4, None),
        "welcome": ("", 3, 9.8),
        "function-area": ("UP", 3, None),
        "library": ("BUTTON_R1,ENTER,RIGHT", 3, None),
        "quick-menu": ("GUIDE", 3, None),
    }),
    "ps5": ("ps5", False, {
        "home": ("RIGHT", 4, None),
        "boot": ("", 3, 3.0),
        "media": ("BUTTON_R1", 4, None),
        "control-center": ("GUIDE", 4, None),
    }),
    "x360blades": ("blades", False, {
        "games": ("", 3, None),
        "live": ("DPAD_LEFT", 3, None),
        "media": ("DPAD_RIGHT", 3, None),
        "guide": ("BUTTON_MODE", 3, None),
    }),
    "x360nxe": ("nxe", True, {
        "home": ("", 3, None),
        "marketplace": ("DPAD_UP", 3, None),
        "guide": ("BUTTON_MODE", 3, None),
    }),
    "x360metro": ("metro", True, {
        "home": ("", 3, None),
        "social": ("BUTTON_R1,BUTTON_R1", 3, None),
        "guide": ("BUTTON_MODE", 3, None),
    }),
    "n64": ("n64", True, {
        "castle": ("", 3, None),
        "pause": ("BUTTON_START", 2, None),
    }),
    "gbc": ("gbc", False, {
        "world": ("", 5, None),
        "start-menu": ("MENU", 3, None),
        "apps": ("MENU,DPAD_DOWN,DPAD_DOWN,ENTER", 3, None),
    }),
    "gba": ("gba", False, {
        "world": ("", 5, None),
        "start-menu": ("MENU", 3, None),
        "apps": ("MENU,DPAD_DOWN,DPAD_DOWN,ENTER", 3, None),
    }),
    "wii": ("wii", False, {
        "home": ("DPAD_RIGHT", 3, None),
        "channel": ("ENTER", 4, None),
        "message-board": ("DPAD_RIGHT,DPAD_RIGHT,DPAD_DOWN,DPAD_DOWN,DPAD_DOWN,ENTER", 3, None),
        "settings": ("SETTINGS,DPAD_DOWN", 3, None),
        "home-menu": ("GUIDE", 3, None),
    }),
    # Basic Black, the theme's own default; the last shot leaves it in Basic White
    "switch2": ("switch2", False, {
        "home": ("RIGHT", 3, None),
        "startup": ("", 1, 1.234),
        "settings": ("SETTINGS,RIGHT,DOWN", 3, None),
        "sleep-mode": ("DOWN" + ",RIGHT" * 9 + ",ENTER", 3, None),
        "news": ("SETTINGS,RIGHT,ENTER,BACK,BACK,DOWN,RIGHT,RIGHT,ENTER,RIGHT", 3, None),
    }),
}
# drawn on the GPU, for blurs and recorded layers software drawing leaves out
GPU = {"ps5", "ps4", "switch2", "wii", "ps2", "ps1", "gba", "gbc"}
# without the CRT glass, whose scanlines only make a small picture dark
BARE = {"ps2", "ps1"}


class Device:
    def __init__(self, serial):
        if not serial.startswith("emulator-"):
            raise SystemExit("Only emulators: this opens themes and overwrites what's on screen.")
        self.adb = [os.environ.get("ADB", "adb"), "-s", serial]

    def run(self, *args):
        return subprocess.run(self.adb + list(args), capture_output=True, timeout=120).stdout

    def shell(self, command):
        return self.run("shell", command).decode(errors="replace")

    def offscreen(self, theme, keys, settle, at):
        self.shell(f"rm -f {FILES}/shot.png; logcat -c")
        extras = f"--es theme {theme} --es name shot --el settle {settle * 1000} --ez watch_next_demo true"
        if keys:
            extras += f" --es keys {named(keys)}"
        if at is not None:
            extras += f" --ez intro true --es at {at}"
        if theme in GPU:
            extras += " --ez gpu true"
        if theme in BARE:
            extras += " --ez bare true"
        self.shell(f"am broadcast -a {APP}.SNAPSHOT -p {APP} {extras}")
        for _ in range(90):
            if "saved" in self.shell("logcat -d -s DebugSnapshot:*"):
                return self.run("exec-out", "cat", f"{FILES}/shot.png")
            time.sleep(1)
        raise RuntimeError(f"no snapshot of {theme}: " + self.shell("logcat -d -s DebugSnapshot:* AndroidRuntime:E"))

    def onscreen(self, theme, keys, settle):
        # switching replays the intro; a key skips it, and Home's own entrance follows
        self.shell(f"am start -n {APP}/.MainActivity --es theme {theme} --ez watch_next_demo true")
        time.sleep(4)
        self.shell("input keyevent KEYCODE_DPAD_CENTER")
        time.sleep(10)
        for key in filter(None, named(keys).split(",")):
            self.shell(f"input keyevent KEYCODE_{key}")
            time.sleep(1)
        time.sleep(settle)
        shot = self.run("exec-out", "screencap", "-p")
        # a slow emulator can put its own dialog or launcher in front
        if f"{APP}/{APP}.MainActivity" not in self.shell("dumpsys window displays | grep mCurrentFocus"):
            raise RuntimeError(f"{theme} isn't in front")
        return shot


def named(keys):
    return ",".join("DPAD_" + k if k in ("LEFT", "RIGHT", "UP", "DOWN") else k for k in keys.split(","))


def take(device, live, theme, keys, settle, at, tries=3):
    for left in reversed(range(tries)):
        try:
            return device.onscreen(theme, keys, settle) if live else device.offscreen(theme, keys, settle, at)
        except RuntimeError as e:
            if not left:
                raise
            print("again:", e, flush=True)


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--device", default="emulator-5560")
    p.add_argument("--only", help="only this shot of each theme")
    p.add_argument("themes", nargs="*")
    args = p.parse_args()
    device = Device(args.device)
    if device.shell(f"run-as {APP} ls files/xbox 2>/dev/null").strip():
        raise SystemExit("This emulator holds a real Xbox profile (files/xbox): move it away first, so it isn't in the pictures.")
    for theme in args.themes or SHOTS:
        folder, live, shots = SHOTS[theme]
        out = THEMES / folder / "screenshots"
        out.mkdir(exist_ok=True)
        for name, (keys, settle, at) in shots.items():
            if args.only and name != args.only:
                continue
            png = take(device, live, theme, keys, settle, at)
            path = out / f"{name}.webp"
            Image.open(io.BytesIO(png)).convert("RGB").resize(SIZE, Image.Resampling.LANCZOS).save(path, quality=84, method=6)
            print(path.relative_to(ROOT), path.stat().st_size // 1024, "KB", flush=True)


if __name__ == "__main__":
    main()
