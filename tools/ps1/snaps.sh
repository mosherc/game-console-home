#!/bin/sh
# snaps.sh: the PS1 theme's screens, each from the title by remote keys
S=$(dirname "$0")
ADB=${ADB:-adb}
$ADB -s ${DEV:-emulator-5560} install -r $(dirname "$0")/../../app/build/outputs/apk/debug/app-debug.apk | tail -1
G=DPAD_DOWN,DPAD_CENTER          # title -> Gran Turismo -> map (pointer on Home)
D=$G,DPAD_UP,DPAD_CENTER         # map -> the first dealer
shot() { THEME=ps1 GPU=1 BARE=1 timeout 200 $S/snap.sh "$1" "$2" 2500 >/dev/null 2>&1; echo "$1 $(wc -c < $S/shots/$1.png)"; }
shot d_main $D
shot d_info $D,DPAD_CENTER,DPAD_CENTER
shot d_spec $D,DPAD_CENTER,DPAD_CENTER,DPAD_LEFT,DPAD_LEFT,DPAD_CENTER
shot d_used $D,DPAD_RIGHT,DPAD_CENTER
shot p_home $G,DPAD_CENTER
shot p_race $G,DPAD_DOWN,DPAD_CENTER
shot p_license $G,DPAD_DOWN,DPAD_RIGHT,DPAD_CENTER
shot p_test $G,DPAD_LEFT,DPAD_UP,DPAD_CENTER
shot p_wash $G,DPAD_LEFT,DPAD_DOWN,DPAD_CENTER
shot p_option DPAD_RIGHT,DPAD_DOWN,DPAD_CENTER
