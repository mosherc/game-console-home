#!/bin/sh
# fetch_refs.sh [DIR]: the PS5 theme's reference material (private use only, not in the repo), into DIR
# (default ~/Desktop/xmb-refs/ps5): the UI recordings, the system sounds and the system music (lossless).
# Needs yt-dlp and ffmpeg on PATH (or YTDLP / FFMPEG set).
D=${1:-$HOME/Desktop/xmb-refs/ps5}; YTDLP=${YTDLP:-yt-dlp}; FFMPEG=${FFMPEG:-ffmpeg}
mkdir -p "$D/video" "$D/audio/sfx" "$D/audio/music"
# YjIvXM763hc: Sony's "PS5 user interface 4K demo" (Nov 2020): boot, Games home, Settings, Control Center, rest
# mode. TNeff9qO1xM: "BIG PS5 UI Home Screen Upgrade" (Mar 2024): the current home, Explore's widgets, backgrounds.
for id in YjIvXM763hc TNeff9qO1xM; do
  [ -f "$D/video/$id.mp4" ] || "$YTDLP" -q --ffmpeg-location "$(command -v "$FFMPEG")" -f "bv*[height<=1080]+ba/b" \
    --merge-output-format mp4 -o "$D/video/$id.%(ext)s" "https://www.youtube.com/watch?v=$id"
done
get() { n=$(basename "$2" | sed 's/%20/ /g'); [ -f "$1/$n.flac" ] || curl -sSfL -A "Mozilla/5.0" -o "$1/$n.flac" "$3/$2.flac"; }
# PlayStation 5 System Software Sounds Effects (gamerip):
# https://downloads.khinsider.com/game-soundtracks/album/playstation-5-system-software-sounds-effects-ps5-gamerip-2020
B=https://jetta.vgmtreasurechest.com/soundtracks/playstation-5-system-software-sounds-effects-ps5-gamerip-2020
for p in \
  "rdthebrg/01.%20Agent%20No%20Results%20Psfx%20Agent%20No%20Re" \
  "goyagdbw/02.%20Agent%20Utterance%20Received%20Psfx%20Agent%20Utter" \
  "czmohuau/03.%20Agent%20Wake%20up%20Psfx%20Agent%20Wake" \
  "vvsbchgh/04.%20Backspace%20Psfx%20Backspace" \
  "qlieziqg/05.%20Cancel%20Psfx%20Cancel" \
  "kfwsxkik/06.%20Change%20Panel%20Psfx%20Change%20Pane" \
  "bbfuihns/07.%20Change%20Panel2%20Psfx%20Change%20Pane" \
  "aaytwcxh/08.%20Change%20Space%20Psfx%20Change%20Spac" \
  "rovieydv/09.%20Close%20Control%20Center%20Psfx%20Close%20Contr" \
  "ujptauzm/10.%20Close%20Option%20Menu%20Psfx%20Close%20Optio" \
  "krdprovj/11.%20Enter%20Psfx%20Enter" \
  "ipaipxvl/12.%20Error%20in%20Text%20Box%20Psfx%20Error%20in%20Te" \
  "rzzwnwul/13.%20Error%20Psfx%20Error" \
  "vtjnnaot/14.%20Error%20Toasts%20Something%20Is%20Broken%20Psfx%20Error%20Toast" \
  "bbepkjot/15.%20Face%20Recognition%20Psfx%20Face%20Recogn" \
  "cgvnbskw/16.%20Focus%20Move%20in%20Keyboard%20Psfx%20Focus%20Move" \
  "cvyffmry/17.%20Focus%20Move%20Psfx%20Focus%20Move" \
  "rnoehzyt/18.%20Informative%20Toasts%20Something%20to%20Read%20Psfx%20Informative" \
  "ynujjvap/19.%20Interactive%20Toasts%20Something%20to%20Do%20Psfx%20Interactive" \
  "afzfflnf/20.%20Join%20Party%20Psfx%20Join%20Party" \
  "ofhvicng/21.%20Leave%20Party%20Psfx%20Leave%20Party" \
  "tyowtbbb/22.%20Log%20Out%20Psfx%20Log%20Out" \
  "dmcbxlkr/23.%20Neutral%20in%20Dialog%20Psfx%20Neutral%20In" \
  "fcvvrxoy/24.%20No%20in%20Dialog%20Psfx%20No%20in%20Dialo" \
  "duomsbfy/25.%20Open%20Control%20Center%20Psfx%20Open%20Contro" \
  "afamhcqx/26.%20Open%20Dialog%20Psfx%20Open%20Dialog" \
  "odxefkmd/27.%20Open%20Error%20Dialog%20Psfx%20Open%20Error" \
  "gwnapwmx/28.%20Open%20Home%20Psfx%20Open%20Home" \
  "zfehufpk/29.%20Open%20Option%20Menu%20Psfx%20Open%20Option" \
  "gybkwcwd/30.%20Open%20Osk%20Psfx%20Open%20Osk" \
  "arjvzkeq/31.%20Pass%20Code%20Psfx%20Pass%20Code" \
  "rkzsqahg/32.%20Platinum%20Trophy%20Toast%20Psfx%20Platinum%20Tr" \
  "mqsqafct/33.%20Purchase%20Universal%20Checkout%20Psfx%20Purchase%20Un" \
  "lzpzeyea/34.%20Slider%20Level%20Meter%20Psfx%20Slider%20Leve" \
  "qaeunfkl/35.%20Switch%20Off%20Psfx%20Switch%20Off" \
  "bzrjwfnx/36.%20Switch%20on%20Psfx%20Switch%20On" \
  "ycqvhyxs/37.%20Take%20Screenshot%20Psfx%20Take%20Screen" \
  "vzjzveid/38.%20Text%20Input%20Psfx%20Text%20Input" \
  "seqtxeeh/39.%20Trophy%20Toast%20Psfx%20Trophy%20Toas" \
  "ywmxzfcw/40.%20Tts%20Cannot%20Move%20Focus%20Psfx%20Tts%20Cannot" \
  "anmygjdq/41.%20Undefined%20Se%20Undefined" \
  "rotcgxtb/42.%20Voice%20Recognition%20for%20Osk%20Ends%20Psfx%20Voice%20Recog" \
  "bdlxdyit/43.%20Voice%20Recognition%20for%20Osk%20Error%20Psfx%20Voice%20Recog" \
  "wcxfhvhz/44.%20Voice%20Recognition%20for%20Osk%20Starts%20Psfx%20Voice%20Recog" \
  "aethffkl/45.%20Yes%20in%20Dialog%20Psfx%20Yes%20in%20Dial" \
  ; do get "$D/audio/sfx" "$p" "$B"; done
# PlayStation 5 System Music (gamerip): https://downloads.khinsider.com/game-soundtracks/album/playstation-5-sounds-ps5-gamerip-2020
B=https://lambda.vgmtreasurechest.com/soundtracks/playstation-5-sounds-ps5-gamerip-2020
for p in \
  "nvtscirimf/001.%20First%20Time%20Startup" \
  "mahawnzxqh/002.%20Select%20User" \
  "oundvizhci/003.%20Home%20Menu" \
  ; do get "$D/audio/music" "$p" "$B"; done
echo "references in $D"
