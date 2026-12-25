#!/bin/sh
# make_sounds.sh [REFS]: the PS4 theme's sounds, from the references fetch_refs.sh gets (REFS default
# ~/Desktop/xmb-refs/ps4), into res/raw. All keep the levels they have against each other on the console, which
# the video's sound track shows to be the sources' own, but for the welcome screen's music (0.55 of its file).
# Menu sounds are WAV (played at once through a SoundPool). Needs ffmpeg on PATH (or FFMPEG set).
R=${1:-$HOME/Desktop/xmb-refs/ps4}/audio; FFMPEG=${FFMPEG:-ffmpeg}
RAW=$(dirname "$0")/../../app/src/main/res/raw
ff() { "$FFMPEG" -hide_banner -loglevel error -y "$@"; }
sfx() { ff -i "$R/kodi/$1.wav" -ar 48000 -c:a pcm_s16le "$RAW/$2.wav"; }
sfx Move ps4_move
sfx Select ps4_enter
sfx Back ps4_back
sfx Dialog ps4_options_open
sfx DialogClose ps4_options_close
sfx Error ps4_error
sfx Notification ps4_notification
sfx Shutdown ps4_shutdown
# the chord as the home comes in, without the 6.8 s of silence it's stored with
ff -ss 6.8 -i "$R/kodi/Startup.wav" -ar 48000 -c:a pcm_s16le "$RAW/ps4_startup.wav"
ff -i "$R/kodi/Login.wav" -af volume=0.55 -ar 48000 -c:a aac -b:a 160k "$RAW/ps4_login.m4a"
# cut at the console's own loop, 184.05 s in
ff -t 184.05 -i "$R/music/home_ia.mp3" -ar 48000 -c:a aac -b:a 192k "$RAW/ps4_home.m4a"
ls -la "$RAW"/ps4_*
