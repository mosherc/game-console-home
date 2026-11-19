#!/bin/sh
# fetch_refs.sh [DIR]: the PS1 theme's reference material (private use only, not in the repo), into DIR
# (default ~/Desktop/xmb-refs/ps1): the boot and Gran Turismo recordings, GT1's music (lossless) and menu sounds.
# Needs yt-dlp and ffmpeg on PATH (or YTDLP / FFMPEG set).
D=${1:-$HOME/Desktop/xmb-refs/ps1}; YTDLP=${YTDLP:-yt-dlp}; FFMPEG=${FFMPEG:-ffmpeg}
mkdir -p "$D/video" "$D/audio/flac" "$D/audio/sfx"
# NA9xtNMhUG8: US BIOS (emulator) boot, the timing and sound source; OIx-e07PmyM: real SCPH-9002 (PAL) boot;
# DIxUScfOQwg: the "remastered" boot the user linked; GqmWeQg4jXY: Gran Turismo (NTSC-J) intro, menus, a race.
for id in NA9xtNMhUG8 OIx-e07PmyM DIxUScfOQwg GqmWeQg4jXY; do
  [ -f "$D/video/$id.mp4" ] || "$YTDLP" -q --ffmpeg-location "$(command -v "$FFMPEG")" -f "bv*[height<=720]+ba/b" \
    --merge-output-format mp4 -o "$D/video/$id.%(ext)s" "https://www.youtube.com/watch?v=$id"
done
# GT1 (JP) gamerip, location music:
# https://downloads.khinsider.com/game-soundtracks/album/gran-turismo-1997-ps1-gamerip
B=https://nu.vgmtreasurechest.com/soundtracks/gran-turismo-1997-ps1-gamerip
for p in egrrgfkk/Arcade sldfrrlc/Aston otdkpsuw/Car%20Wash ydxzhntd/Chevy ksgfgrpy/Chrysler wncwzkch/City crzzwlra/Home \
         dmcylijw/Honda deltktme/Mazda lsdpqisn/Mitsu nbsjskzq/Nissan fedhaevq/Race tvxajwda/Subaru kmdgvjky/Toyota uygjevnf/TVR; do
  n=$(basename "$p" | sed 's/%20/ /g'); [ -f "$D/audio/flac/$n.flac" ] || curl -sSfL -A "Mozilla/5.0" -o "$D/audio/flac/$n.flac" "$B/$p.flac"
done
# GT1 western editions gamerip, menu sounds:
# https://downloads.khinsider.com/game-soundtracks/album/gran-turismo-western-editions
B=https://nu.vgmtreasurechest.com/soundtracks/gran-turismo-western-editions
for p in "jmgxrpcp/17. Buy Car" "ubaypcup/18. Sell Car" "xkgdwxxt/20. Start Your Engines" "dkoocwal/21. Start Your Engines (Machine Test)" \
         "dbvbuumc/42. Simulation Mode Cursor" "cdlsfzip/43. Simulation Mode Cursor 2" "bnknkinq/44. Cursor" "pbophpfh/45. Back" "vfodccbc/46. Confirmation"; do
  n=$(basename "$p"); u=$(printf '%s' "$p" | sed 's/ /%20/g; s/(/%28/g; s/)/%29/g')
  [ -f "$D/audio/sfx/$n.flac" ] || curl -sSfL -A "Mozilla/5.0" -o "$D/audio/sfx/$n.flac" "$B/$u.flac"
done
echo "references in $D"
