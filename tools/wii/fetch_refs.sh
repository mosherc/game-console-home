#!/bin/sh
# fetch_refs.sh [DIR]: the Wii theme's reference material (private use only, not in the repo), into DIR
# (default ~/Desktop/xmb-refs/wii): the videos it was measured from, the menu's sounds and the typefaces.
# Needs yt-dlp and ffmpeg on PATH (or YTDLP / FFMPEG set).
D=${1:-$HOME/Desktop/xmb-refs/wii}; YTDLP=${YTDLP:-yt-dlp}; FFMPEG=${FFMPEG:-ffmpeg}
mkdir -p "$D/video" "$D/sounds/godot" "$D/sounds/wiidesk" "$D/sounds/album" "$D/fonts/zen" "$D/fonts/mincho" "$D/art"
get() { [ -f "$1" ] || curl -sSfL -o "$1" "$2"; }
# vwHQDVvelKA: the whole menu, sharp (2025), which everything is measured from; KzORmt_gWDA: a console's own setup and
# menu (2025), for the sounds' levels; ZoRf5cmZh40 and 8YEpkdqbP_Q: more channels, and the first menu (both 2026)
for id in vwHQDVvelKA KzORmt_gWDA ZoRf5cmZh40 8YEpkdqbP_Q; do
  [ -f "$D/video/$id.mp4" ] || "$YTDLP" -q --ffmpeg-location "$(command -v "$FFMPEG")" \
    -f "bv*[height<=1080][vcodec^=avc1]+ba[ext=m4a]/b" --http-chunk-size 5M --merge-output-format mp4 \
    -o "$D/video/%(id)s.%(ext)s" "https://www.youtube.com/watch?v=$id" &
done
# The HOME Menu, which none of the videos open
get "$D/art/home_menu.png" "https://static.wikia.nocookie.net/wii/images/7/7c/HOME_Menu_%28Wii_Menu_%26_Op_Guide_%26_Reset%29.png/revision/latest"
# The menu's own effects, as two recreations of it keep them
for f in ButtonCancel ButtonDecide ButtonHover Click PopupBox ScrollChannels; do
  get "$D/sounds/godot/$f.ogg" "https://raw.githubusercontent.com/1nhp/godot-wii-system-menu-recreation/HEAD/Assets/SFX/$f.ogg"
done
for f in alert channel-back channel-open home-in home-return-to-app letter-in startup; do
  get "$D/sounds/wiidesk/$f.mp3" "https://raw.githubusercontent.com/WiiDesk/WiiDesk-Demo/HEAD/audio/$f.mp3"
done
# Zen Kaku Gothic New has the menu's capitals and widths to within a pixel; Shippori Mincho stands in for its letters
G=https://raw.githubusercontent.com/google/fonts/main/ofl
for w in Medium Bold; do get "$D/fonts/zen/ZenKakuGothicNew-$w.ttf" "$G/zenkakugothicnew/ZenKakuGothicNew-$w.ttf"; done
get "$D/fonts/zen/OFL.txt" "$G/zenkakugothicnew/OFL.txt"
get "$D/fonts/mincho/ShipporiMincho-Regular.ttf" "$G/shipporimincho/ShipporiMincho-Regular.ttf"
get "$D/fonts/mincho/OFL.txt" "$G/shipporimincho/OFL.txt"
wait
# The music, by hand, saved under its own name
[ -f "$D/sounds/album/02._Menu.mp3" ] || echo "put the album's second track in $D/sounds/album as 02._Menu.mp3:
https://downloads.khinsider.com/game-soundtracks/album/wii-system-menu"
echo "references in $D"
