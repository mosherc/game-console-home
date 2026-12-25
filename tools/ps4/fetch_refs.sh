#!/bin/sh
# fetch_refs.sh [DIR]: the PS4 theme's reference material (private use only, not in the repo), into DIR
# (default ~/Desktop/xmb-refs/ps4): the walkthrough it was measured from, the system sounds and the home music.
# Needs yt-dlp and ffmpeg on PATH (or YTDLP / FFMPEG set).
D=${1:-$HOME/Desktop/xmb-refs/ps4}; YTDLP=${YTDLP:-yt-dlp}; FFMPEG=${FFMPEG:-ffmpeg}
mkdir -p "$D/video" "$D/audio/kodi" "$D/audio/music"
# kqbkfi2wK3g: a full pass through the PS4's interface (Nov 2020): boot, home, function area, Settings, Library,
# Quick Menu, Power
id=kqbkfi2wK3g
[ -f "$D/video/$id.mp4" ] || "$YTDLP" -q --ffmpeg-location "$(command -v "$FFMPEG")" -f "bv*[height<=1080]+ba/b" \
  --merge-output-format mp4 -o "$D/video/$id.%(ext)s" "https://www.youtube.com/watch?v=$id"
get() { [ -f "$1" ] || curl -sSfL -o "$1" "$2"; }
# The console's own menu sounds, as packed for Kodi (each checked against the video's sound track)
B=https://raw.githubusercontent.com/DAK404/Kodi-PS4-Soundtheme/HEAD/resource.uisounds.PlayStation/resources
for n in Move Select Back Dialog DialogClose Error Notification Login Startup Shutdown; do
  get "$D/audio/kodi/$n.wav" "$B/$n.wav"
done
get "$D/audio/music/home_ia.mp3" \
  "https://archive.org/download/play-station-4-system-music-official-home-menu-high-quality-1/PlayStation%204%20System%20Music%20-%20OFFICIAL%20Home%20Menu%20%28HIGH%20QUALITY%29%20%281%29.mp3"
echo "references in $D"
