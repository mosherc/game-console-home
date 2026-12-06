#!/bin/sh
# make_sounds.sh [REFS]: the PS5 theme's sounds, from the references fetch_refs.sh gets (REFS default
# ~/Desktop/xmb-refs/ps5), into res/raw. Menu sounds as WAV (played at once through a SoundPool); the boot as
# 3.9 s of silence (the PS logo shows silently) then the opening of "Select User", fading out once home is up;
# "Home Menu" whole, as the home screen's loop. Needs ffmpeg on PATH (or FFMPEG set).
R=${1:-$HOME/Desktop/xmb-refs/ps5}/audio; FFMPEG=${FFMPEG:-ffmpeg}
RAW=$(dirname "$0")/../../app/src/main/res/raw
sfx() { "$FFMPEG" -hide_banner -loglevel error -y -i "$R/sfx/$1" -ar 48000 -c:a pcm_s16le "$RAW/$2.wav"; }
sfx "17. Focus Move Psfx Focus Move.flac" ps5_move
sfx "11. Enter Psfx Enter.flac" ps5_enter
sfx "05. Cancel Psfx Cancel.flac" ps5_back
sfx "06. Change Panel Psfx Change Pane.flac" ps5_panel
sfx "08. Change Space Psfx Change Spac.flac" ps5_space
sfx "25. Open Control Center Psfx Open Contro.flac" ps5_cc_open
sfx "09. Close Control Center Psfx Close Contr.flac" ps5_cc_close
sfx "29. Open Option Menu Psfx Open Option.flac" ps5_option_open
sfx "10. Close Option Menu Psfx Close Optio.flac" ps5_option_close
sfx "28. Open Home Psfx Open Home.flac" ps5_home_open
sfx "18. Informative Toasts Something to Read Psfx Informative.flac" ps5_toast
sfx "26. Open Dialog Psfx Open Dialog.flac" ps5_dialog
sfx "36. Switch on Psfx Switch On.flac" ps5_switch_on
sfx "35. Switch Off Psfx Switch Off.flac" ps5_switch_off
# the boot: silence under the logo, then Select User from its start (as the health warning appears)
"$FFMPEG" -hide_banner -loglevel error -y -f lavfi -t 3.9 -i anullsrc=r=48000:cl=stereo -t 24 -i "$R/music/002. Select User.flac" \
  -filter_complex "[1:a]aresample=48000,afade=t=out:st=21:d=3[m];[0:a][m]concat=n=2:v=0:a=1" -c:a aac -b:a 160k "$RAW/ps5_boot.m4a"
"$FFMPEG" -hide_banner -loglevel error -y -i "$R/music/003. Home Menu.flac" -ar 48000 -c:a aac -b:a 112k "$RAW/ps5_home.m4a"
ls -la "$RAW"/ps5_*
