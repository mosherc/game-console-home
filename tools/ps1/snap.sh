#!/bin/sh
# snap.sh name keys settle_ms [intro] [at]: a theme drawn offscreen by DebugSnapshot after remote keys, pulled to
# $OUT (default tools/ps1/shots). Env: ADB (adb path), DEV (device), THEME (default ps1), GPU=1 (draw the last
# frame on the GPU), BARE=1 (the screen without the CRT overlay).
ADB=${ADB:-adb}; D=${DEV:-emulator-5560}; OUT=${OUT:-$(dirname "$0")/shots}; mkdir -p "$OUT"
EXTRA=""; [ "$4" = intro ] && EXTRA="--ez intro true"
[ -n "$5" ] && EXTRA="$EXTRA --es at $5"
[ -n "$2" ] && EXTRA="$EXTRA --es keys $2"
[ -n "$GPU" ] && EXTRA="$EXTRA --ez gpu true"
[ -n "$BARE" ] && EXTRA="$EXTRA --ez bare true"
$ADB -s $D shell am broadcast -a com.oso.gameconsolehome.SNAPSHOT -p com.oso.gameconsolehome --es theme ${THEME:-ps1} --es name "$1" --el settle "$3" $EXTRA >/dev/null
f=/sdcard/Android/data/com.oso.gameconsolehome/files/$1.png
for i in $(seq 1 60); do sleep 1; $ADB -s $D shell "test -f $f" && break; done
sleep 1
$ADB -s $D exec-out cat $f > "$OUT/$1.png" && $ADB -s $D shell rm $f
echo "$OUT/$1.png"
