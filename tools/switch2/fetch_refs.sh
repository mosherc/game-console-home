#!/bin/sh
# fetch_refs.sh [DIR]: the Switch 2 theme's reference material (private use only, not in the repo), into DIR
# (default ~/Desktop/xmb-refs/switch2): the two videos it was measured from, the system sounds and the typeface.
# Needs yt-dlp and ffmpeg on PATH (or YTDLP / FFMPEG set).
D=${1:-$HOME/Desktop/xmb-refs/switch2}; YTDLP=${YTDLP:-yt-dlp}; FFMPEG=${FFMPEG:-ffmpeg}
mkdir -p "$D/video" "$D/sounds" "$D/fonts"
# 3yUNwN9-geM: the startup and the home coming in (Basic Black); sftDuqNAkYE: every menu (Basic White, then Black)
for id in 3yUNwN9-geM sftDuqNAkYE; do
  [ -f "$D/video/$id.mp4" ] || "$YTDLP" -q --ffmpeg-location "$(command -v "$FFMPEG")" \
    -f "bv*[height<=1080][vcodec^=avc1]+ba[ext=m4a]/b" --http-chunk-size 5M --merge-output-format mp4 \
    -o "$D/video/%(id)s.%(ext)s" "https://www.youtube.com/watch?v=$id"
done
get() { [ -f "$1" ] || curl -sSfL -o "$1" "$2"; }
# Murecho (SIL Open Font License), within 2% of the console's own typeface in width and height
G=https://raw.githubusercontent.com/google/fonts/main/ofl/murecho
get "$D/fonts/Murecho.ttf" "$G/Murecho%5Bwght%5D.ttf"
get "$D/fonts/OFL.txt" "$G/OFL.txt"
# The console's sounds, by hand: every track of the album, saved under its own name ("04._News.mp3")
[ -f "$D/sounds/12._HOME_Menu.mp3" ] || echo "put the album's MP3s in $D/sounds:
https://downloads.khinsider.com/game-soundtracks/album/nintendo-switch-2-system-sounds-switch-2-gamerip-2025"
echo "references in $D"
