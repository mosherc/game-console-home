#!/bin/sh
# make_sounds.sh [REFS]: the Wii theme's sounds, from the references fetch_refs.sh gets (REFS default
# ~/Desktop/xmb-refs/wii), into res/raw. Each effect was matched against the videos' own sound, which says what plays it
# and how loud, and is brought to that level. Needs ffmpeg on PATH (or FFMPEG set).
R=${1:-$HOME/Desktop/xmb-refs/wii}; FFMPEG=${FFMPEG:-ffmpeg}
RAW=$(dirname "$0")/../../app/src/main/res/raw
ff() { "$FFMPEG" -nostdin -hide_banner -loglevel error -y "$@"; }
# effect <file> <name> <level>
effect() { ff -i "$R/sounds/$1" -af "silenceremove=start_periods=1:start_threshold=-55dB,volume=$3" -ar 48000 -c:a pcm_s16le "$RAW/wii_$2.wav"; }
effect godot/ButtonHover.ogg hover 0.36
effect godot/PopupBox.ogg label 0.36
effect godot/ButtonDecide.ogg select 0.78
effect godot/ButtonCancel.ogg back 0.36
effect godot/Click.ogg click 0.96
effect godot/ScrollChannels.ogg page 0.96
effect wiidesk/channel-open.mp3 open 0.96
effect wiidesk/channel-back.mp3 close 0.96
effect wiidesk/letter-in.mp3 board 1
effect wiidesk/alert.mp3 alert 0.55
effect wiidesk/home-in.mp3 home 0.6
effect wiidesk/home-return-to-app.mp3 home_close 0.6
effect wiidesk/startup.mp3 startup 1
# fifteen of the music's sixteen-beat phrases (16.8453 s each), so it comes round on the beat
ff -i "$R/sounds/album/02._Menu.mp3" -t 252.68 -ar 44100 -c:a aac -b:a 128k "$RAW/wii_menu.m4a"
ls -la "$RAW"/wii_*
