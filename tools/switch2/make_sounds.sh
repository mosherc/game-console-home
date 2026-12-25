#!/bin/sh
# make_sounds.sh [REFS]: the Switch 2 theme's sounds, from the references fetch_refs.sh gets (REFS default
# ~/Desktop/xmb-refs/switch2), into res/raw. The album's tracks were each recorded at their own level, so each is
# brought to the one it has in the walkthrough, then all are raised together. The cursor, OK, back and Switch Online
# sounds aren't in the album and are cut from the walkthrough. Needs ffmpeg on PATH (or FFMPEG set).
R=${1:-$HOME/Desktop/xmb-refs/switch2}; FFMPEG=${FFMPEG:-ffmpeg}; WALK=$R/video/sftDuqNAkYE.mp4
RAW=$(dirname "$0")/../../app/src/main/res/raw
UP=3.2
ff() { "$FFMPEG" -nostdin -hide_banner -loglevel error -y "$@"; }
# album <track> <name> <level in the walkthrough>
album() { ff -i "$R/sounds/$1.mp3" -af "silenceremove=start_periods=1:start_threshold=-50dB,volume=$3*$UP" -ar 48000 -c:a pcm_s16le "$RAW/sw2_$2.wav"; }
# cut <from> <seconds> <name>
cut() { ff -ss "$1" -t "$2" -i "$WALK" -vn -af "silenceremove=start_periods=1:start_threshold=-60dB,volume=$UP,areverse,afade=d=0.03,areverse" -ar 48000 -c:a pcm_s16le "$RAW/sw2_$3.wav"; }
cut 3.00 0.25 move
cut 7.64 0.60 select
cut 64.02 0.30 back
cut 299.60 1.10 online
album "03._GameChat" chat 0.4
album "04._News" news 0.675
album "05._Eshop" eshop 0.517
album "06._Album" album 0.4
album "07._GameShare" share 0.686
album "08._Controller" controllers 0.3
album "09._Virtual_Game_Cards" cards 0.35
album "10._Settings" settings 0.4
album "11._Sleep_Mode" sleep 0.6
album "12._HOME_Menu" home 0.226
album "13._Scroll_End_01" limit 0.151
album "18._User" user 0.7
album "19._Error" error 0.7
album "20._Launch_Game" launch 0.4
# the startup's tune, so its click falls on the frame the Joy-Cons meet (1.4 s in)
ff -ss 0.815 -i "$R/sounds/02._First_Time_Setup.mp3" -ar 48000 -c:a aac -b:a 192k "$RAW/sw2_startup.m4a"
ls -la "$RAW"/sw2_*
