# Handoff: PlayStation (PS1) theme with Gran Turismo menus

Where the work stood on 2026-11-19, what was left, the decisions made along the way, and everything needed to carry
on from another machine. It's kept for its measurements and decisions: the theme has moved on since, so its status
table and what's left aren't current. For what the theme does now, see
[its README](../../../app/src/main/java/com/oso/gameconsolehome/themes/ps1/README.md).

- Design: `docs/superpowers/specs/2026-11-18-ps1-gran-turismo-design.md`
- Plan (12 tasks): `docs/superpowers/plans/2026-11-18-ps1-gran-turismo.md`
- Code: `app/src/main/java/com/oso/gameconsolehome/themes/ps1/`, assets in `app/src/main/assets/ps1/`, audio in
  `app/src/main/res/raw/` (`ps1_boot`, `gt_*`), tools in `tools/ps1/`.

## Status

| Task | State | Notes |
|---|---|---|
| 1 Reference tools, boot timing | done | `tools/ps1/data/boot_timing.txt` |
| 2 Shared CRT (`core/Crt`, rows parameter) | done | PS2 unchanged (frozen-frame diff max 6, flicker only) |
| 3 Audio | done | 15 tracks looped, 9 menu sounds, boot sound |
| 4 Boot | done | 14 sampled moments within 0.3 to 2.9 levels of the US BIOS recording |
| 5 Makers, launch history | done | `MakersTest` 4/4 |
| 6 GT drawing kit (`Gt`), fonts | done | verified through later screens |
| 7 Title, page stack, music | done | title within 1.6 levels of the game |
| 8 Quick Arcade | done | menu, Machine Selection, Course Selection |
| 9 City map | done | 6.7 levels from the game with one maker |
| 10 Dealer screens | built, three fixes open | see below |
| 11 Home, Go Race, License, Machine Test, Car Wash, Option | built, not yet compared to the game | see below |
| 12 Whole-theme pass, final review | not started | see below |

Last commits: `9ff598a` (PS1 Tasks 10 and 11), then this handoff.

## What's left

### Task 10 fixes

1. **Enter on Home showed the map.** In `tools/ps1/snaps.sh`'s `p_home` shot (title, Gran Turismo, Enter on Home)
   the snapshot still showed the map. Go Race, License and Machine Test opened fine the same way, so check first
   whether it's the snapshot's timing (each key is 1 s apart; the map appears about 0.75 s after Enter on the
   title) before suspecting `MapPage.key` or `Ps1Theme.cityMap.place(MapPage.HOME)`. Logcat showed no exception.
2. **Dealer hero picture too bright.** `DealerPage` darkens and tints the maker's largest banner, but a white
   banner (Play Store's) still reads as a flat lavender block. GT1's dealer photos (`frames/dealer_nissan.png`,
   290 s) are dark navy-purple with bright highlights. Lower the colour matrix further (about 0.32 / 0.25 / 0.42)
   or map luminance onto a dark-to-light purple ramp, and keep the left and bottom fades.
3. **Date crowds the Cr coin** in the bottom bar (`Gt.bottomBar`: day text at x 192, coin from x 275). Smaller
   text (about 22) or a narrower style.

Then rerun `tools/ps1/snaps.sh` and compare `d_main`, `d_info`, `d_spec`, `d_used` with the game frames below.

### Task 11 checks

Every place screen is built and drawn on the emulator, but none has been
compared numerically against its frame yet. Compare each with `refcmp.py` at the times in the reference table,
and tune positions and sizes. Known gaps against the game:

- Go Race: the entries are lettering on a drawn chequered flag, not the game's logos; MEMORY CARD BATTLE is left
  out.
- License: cards are drawn (B blue, A red, International A dark with a red edge); the license-test list uses
  `ListPage`.
- Option: a simplified Configuration panel (Theme, Music, Scanlines) on a dark gradient, not the game's backdrop.
- My Home: the three icons' drawings are approximations of GT1's.

### Task 12

1. Walk every path on the emulator: boot, title, each Quick Arcade route, the map to every place and back,
   launching an app and coming back (the same page and its music should return).
2. The plan's Review Focus cases: a TV with few apps (fewer than ten makers; empty Garage), apps without banners
   or with long names, no HDMI inputs and no Live TV, uninstalling from Tune Up while a list is open, Back from an
   app.
3. Frame time on the emulator during the boot and on the map:
   `adb shell dumpsys gfxinfo com.oso.gameconsolehome framestats` (under 16 ms at the 90th percentile).
4. The final review of the whole branch (`superpowers:requesting-code-review`), then fix Critical and Important
   findings.
5. On the TV: the boot sound against the picture (the emulator has no audio here), and the overall feel.

## Decisions made (rulings)

- **Boot timing and sound** come from the US BIOS recording (NA9xtNMhUG8), with the text's 0.28 s fade from a
  real console (OIx-e07PmyM). The remaster the user linked (DIxUScfOQwg) holds the white screen 2.6 s too long and
  misplaces the sound, so it isn't used for timing.
- **The S animation** was fitted as one linear motion over all frames: opacity 0 to 1 from t 1.778 to 2.032 s,
  then the triangles shrink linearly from 2.040 to 2.730 s; end positions from a sub-pixel fit of the static frame.
- **The PlayStation logo screen** is three crops of the recording faded in code (the logo is a shaded 3D model).
- **Music loops**: 7 tracks loop as whole songs, cut exactly where the rip's song restarts; 8 loop mid-song, which
  MediaPlayer can't do, so they play to just before the rip's fade and blend 1.5 s of continuation into their
  opening.
- **Music placement** was measured by matching the video's audio against the tracks. The map plays the album's
  "Car Wash" file and the car wash its "City" file (the labels are swapped). Machine Test and Go Race play Race;
  Quick Arcade and Option play Arcade. The title screen is silent, as in the game.
- **Transitions** keep GT1's cuts through black but cap the black at 0.35 s (the game waits 0.37 to 3.2 s for
  its disc).
- **Drawing space**: GT screens are drawn directly in the video's 1280 x 720 frame with measured sizes and per-style
  text widths, because GT1's pixels aren't square.
- **Fonts**: TeX Gyre Adventor (an open Avant Garde clone) for GT mode, Source Sans Pro Black rendered at the
  game's 512 x 240 for Quick Arcade (`PixelText`), Android's condensed sans for list text.
- **Title, Quick Arcade backdrop and map** are the game's own pictures assembled from the recording (medians,
  frames with complementary overlays, inpainting), not redrawn, so they keep their texture.
- **Dealers are the TV's app makers** (grouped from package names), in map reading order, each with that spot's
  music; unused spots are left off.
- **Testing**: unit tests only for logic (`Makers`); drawing is verified against reference frames.
- **Emulator**: snapshots run on a separate AVD, `Ps1Test` (port 5560), so they never touch `GameConsoleTV`. A
  second instance of `GameConsoleTV` was briefly started while a windowed one ran; if that AVD misbehaves, wipe
  its data.

## Setting up another machine

1. **Build**: JDK 17 (`JAVA_HOME`), Android SDK with the Android 12 TV image
   (`system-images;android-31;android-tv;arm64-v8a`). `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`.
2. **Emulator**:
   `avdmanager create avd -n Ps1Test -k "system-images;android-31;android-tv;arm64-v8a" -d tv_1080p`, then
   `emulator -avd Ps1Test -port 5560 -no-window -gpu swiftshader_indirect -no-snapshot -no-audio`. Install the
   debug APK and start the app once (`adb shell am start -n com.oso.gameconsolehome/.MainActivity`), or the
   snapshot broadcast won't reach it.
3. **References**: `tools/ps1/fetch_refs.sh` downloads the four recordings, the lossless music and the menu
   sounds (needs yt-dlp and ffmpeg). The khinsider album pages sit behind a Cloudflare check, so open them in a
   browser; the direct file addresses in the script download fine with curl. Python tools need numpy, scipy,
   OpenCV, Pillow and scikit-image.
4. **Snapshots**: `tools/ps1/snap.sh name keys settle_ms [intro] [at]` draws the theme offscreen through
   `DebugSnapshot` (debug builds only). Set `ADB`, `DEV` (default `emulator-5560`), `GPU=1` to draw the last frame
   on the GPU (needed for blurs and recorded layers), `BARE=1` to leave out the CRT overlay when comparing with a
   recording, and `intro` with `at` to freeze the boot at a moment. `tools/ps1/snaps.sh` takes every dealer and
   place screen. Keys are remote key names (`DPAD_CENTER`...), 1 s apart.
5. **Comparing**: `tools/ps1/refcmp.py <video> <seconds> <ours.png> <out.png> [x0 y0 x1 y1]` puts the recording's
   frame beside ours and prints mean luminance and mean absolute difference. `tools/ps1/sheet.py` makes contact
   sheets of a video.
6. **Shell**: in zsh, `$var` holding several words doesn't split; use functions or arrays in loops.

## References

### Recordings

| ID | What | Used for |
|---|---|---|
| [NA9xtNMhUG8](https://www.youtube.com/watch?v=NA9xtNMhUG8) | US BIOS boot (emulator, 30 fps, restored audio) | boot layout, timing, sound, logo crops |
| [OIx-e07PmyM](https://www.youtube.com/watch?v=OIx-e07PmyM) | real SCPH-9002 (PAL) boot | real-console text fade, timing cross-check |
| [DIxUScfOQwg](https://www.youtube.com/watch?v=DIxUScfOQwg) | "Remastered" boot (the user's first link) | not used for timing |
| [GqmWeQg4jXY](https://www.youtube.com/watch?v=GqmWeQg4jXY) | Gran Turismo (NTSC-J) intro, menus, a race | every GT screen |

Boot timeline (theme time = NA9 time - 1.3 s) is in `tools/ps1/data/boot_timing.txt`.

### Gran Turismo screens in GqmWeQg4jXY (seconds)

| Screen | Time | Screen | Time |
|---|---|---|---|
| title (cursor blinking) | 190.75-194.05 | title (after Enter) | 194.2-205 |
| Machine Test | 210 | city map | 207-209, 218-221 |
| Car Wash | 222 | dealer main (Aston, Nissan) | 226, 290 |
| Line Up (Aston, Nissan) | 230, 294 | Information | 234, 298 |
| Spec | 254 | info text | 258 |
| Special Model | 278, 330 | Used Line Up | 374 |
| Honda dealer | 438 | My Home | 526 |
| Garage | 530 | license test list | 540, 545 |
| License | 550 | Go Race (GTF) | 560 |
| Time Trial, Spot Race, Special Event | 565, 570, 575 | Option (Configuration 1, 2) | 600, 605 |
| Quick Arcade menu | 611-618 | difficulty | 620 |
| Machine Selection | 625-660 | Maker Selection | 665 |
| Course Selection | 675 | | |

### Audio

- Location music: [Gran Turismo (PS1) (gamerip) (1997)](https://downloads.khinsider.com/game-soundtracks/album/gran-turismo-1997-ps1-gamerip)
- Menu sounds: [Gran Turismo [NTSC/PAL] (PS1) (gamerip) (1998)](https://downloads.khinsider.com/game-soundtracks/album/gran-turismo-western-editions)
- Each track's loop is in `tools/ps1/data/restart.txt` (anchor, restart point, match, length); `encode.py`
  turns the FLACs into `res/raw/gt_*.m4a` (AAC 160 kbps).

### Fonts

TeX Gyre Adventor (GUST Font License) and Source Sans Pro Black (SIL OFL 1.1), bundled in
`assets/ps1/fonts/` with a README.

## Tools (`tools/ps1/`)

| Script | Makes |
|---|---|
| `fetch_refs.sh` | the reference recordings, music and sounds |
| `timeline.py`, `sheet.py` | per-frame measurements and contact sheets of a video |
| `fit_s.py`, `fit_global.py`, `fit_final.py` | the S triangles' animation (per frame, one linear motion, the static end) -> `data/s_global.npy`, `data/s_final.npy` |
| `gen_boot.py` | `themes/ps1/BootShapes.java` and `assets/ps1/boot_ps_*.png` from NA9 and the fits |
| `restart.py`, `encode.py` | the music loops and AAC files |
| `make_title.py` | `title_plate.webp`, `title_*.png` |
| `make_qa.py` | `qa_menu_bg.webp`, `qa_head_*.png` |
| `make_map.py` | `map_plate.webp`, `map_badge.png` |
| `fontfit.py` | fitting Adventor's size and width to text in a frame |
| `snap.sh`, `snaps.sh`, `refcmp.py` | snapshots and comparisons |

## Working alongside the Game Boy themes

Another session works on the Game Boy themes (`themes/gba`, `themes/gbc`, their assets) in the same checkout.
Commit PS1 paths only, and stage only the PS1 lines of shared files (`MainActivity`, `CREDITS.md`) unless told to
push everything. If its unfinished files break the build, build in a temporary `git worktree` with the PS1 files
copied in.
