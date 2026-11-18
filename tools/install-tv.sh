#!/bin/sh
# Install the debug build on the TV. Reinstalling restarts the launcher, and Android then shows the
# previous app (the TV input) instead of Home; when Home was on screen, bring it back.
ADB=${ADB:-/Users/colin/Downloads/platform-tools/adb}
TV=${TV:-192.168.68.107:5555}
APK=$(dirname "$0")/../app/build/outputs/apk/debug/app-debug.apk
home=$("$ADB" -s "$TV" shell dumpsys window | grep -c "mCurrentFocus=.*com.oso.gameconsolehome")
"$ADB" -s "$TV" install -r "$APK" | tail -1
if [ "$home" -gt 0 ]; then
  "$ADB" -s "$TV" shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
fi
