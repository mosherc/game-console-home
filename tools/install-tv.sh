#!/bin/sh
# Install the debug build on a TV or emulator that already uses this launcher, without changing its Home app.
# Reinstalling restarts the launcher, and Android then shows the previous app (the TV input) instead of Home;
# when Home was on screen, bring it back.
# Usage: TV=192.168.1.50:5555 tools/install-tv.sh     (or TV=emulator-5554; ADB=<path> if adb isn't on the PATH)
set -e
: "${TV:?Set TV to the device, e.g. TV=192.168.1.50:5555 or TV=emulator-5554}"
ADB=${ADB:-adb}
APK=$(dirname "$0")/../app/build/outputs/apk/debug/app-debug.apk
home=$("$ADB" -s "$TV" shell dumpsys window | grep -c "mCurrentFocus=.*com.oso.gameconsolehome" || true)
"$ADB" -s "$TV" install -r "$APK" | tail -1
if [ "$home" -gt 0 ]; then
  "$ADB" -s "$TV" shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
fi
