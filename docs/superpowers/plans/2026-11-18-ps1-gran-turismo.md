# PS1 / Gran Turismo Theme Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A PlayStation theme: the PS1 boot drawn live with its sound, then Gran Turismo 1's title screen, Quick Arcade and Gran Turismo mode city map, each screen doing something real on the TV.

**Architecture:** A `themes/ps1` package shaped like `themes/ps2`: `Ps1Theme` (catalog, intents, audio, lifecycle) and `Ps1View` (screen stack, input, transitions), with one small drawing unit per screen family and a shared GT1 drawing kit. All drawing happens in the reference videos' own 1280 x 720 coordinates (the uploads are already stretched to 16:9), so positions are read straight off the frames. The PS2 theme's `Crt` moves to `core` with a line-count parameter.

**Tech Stack:** Java, Android Canvas (minSdk 31, HWUI), MediaPlayer and the existing `Sfx` (SoundPool), Python 3 with OpenCV and Pillow for tracing and measuring (scratchpad scripts, not in the repo), ffmpeg at `~/Desktop/xmb-refs/tools/ffmpeg/ffmpeg`.

**Spec:** `docs/superpowers/specs/2026-11-18-ps1-gran-turismo-design.md`

## Global Constraints

- No em dashes (U+2014) anywhere: code, comments, commits, docs.
- No AI attribution in commits.
- Commit only PS1 paths and the shared files a task names. Another session has uncommitted GBC work in this checkout (`themes/gbc/*`, `MainActivity.java`, `CREDITS.md`, gbc assets): when a shared file also carries its changes, stage only this plan's hunk (`git diff file > p; edit p; git apply --cached p`).
- If the main folder doesn't compile because of the other session's files, build in a temporary `git worktree` with this plan's files copied in, as for the PS2 work.
- Build: `JAVA_HOME=~/.jdks/jdk-17.0.21+9/Contents/Home ./gradlew -q assembleDebug`; install on the `GameConsoleTV` emulator (`/Users/colin/Downloads/platform-tools/adb -s emulator-5554`). Never take over the TV.
- Sony and Polyphony assets are for private use only. CREDITS.md lists only copied code or assets, never services.
- Text in English (US release wording), the Japanese video's look.
- Boot: 100% match to the reference in picture, timing and sound. Menus: 95% look and feel.
- No fake data: every number GT1 shows becomes a real property of an app or the TV, or is left out.
- Music: AAC 160 kbps 48 kHz `.m4a` in `res/raw`, one loop of each track (as the other themes), encoded from the lossless downloads.

## Review Focus

- A TV with few apps (3 on the emulator): fewer than ten makers, an empty Garage, a maker with one app. Unused map spots must vanish and the pointer must skip them; "Nothing!" panels where GT1 has them.
- An app with no banner or icon, or a very long name: Line Up tiles and Machine Selection must still lay out (fallback to the icon, then to the name alone; names ellipsized to the tile).
- No HDMI inputs or no Live TV: Course Selection, Event and Replay Theater must say so (GT1's "Nothing!" panel) rather than open nothing.
- Catalog changes while a screen is open (an app uninstalled from Tune Up): the screen rebuilds without crashing and the cursor stays in range.
- Back from an app: the theme returns to the screen it left, with that place's music, not to the title.

---

## Task 1: Reference tools and the boot's timing

**Files:**
- Create (scratchpad, not repo): `ps1/refcmp.py`, `ps1/sheet.py` (already exists as `sheet.py`)
- Create: `~/Desktop/xmb-refs/ps1/video/boot_original.*` (an original-hardware capture)

**Interfaces:**
- Produces: `refcmp.py <ref.mp4> <t_seconds> <ours.png> <out.png> [x0 y0 x1 y1]`: the reference frame at t beside our snapshot (both at 1280 x 720), optionally cropped, plus printed mean and p99 luminance of each.

- [ ] **Step 1:** Find an original-console capture of the PS1 (SCEA) boot (search YouTube for an unedited capture-card recording, 4:3, with the full SCE screen) and download it with the saved yt-dlp.
- [ ] **Step 2:** Measure both videos frame by frame at full frame rate: first non-black frame, white reached, diamond halves start and settle, SONY and text fade in and full, cut to black, PS logo fade in start and full, end. Write the table into `~/Desktop/xmb-refs/ps1/boot_timing.txt`.
- [ ] **Step 3:** Where the two disagree, the original capture wins; note the remaster's offsets. Extract the boot audio from whichever capture has the cleanest sound (`ffmpeg -ss <start> -t <len>`), aligned so its onset matches the picture's.
- [ ] **Step 4:** Write `refcmp.py` (OpenCV seek by milliseconds, Pillow side by side).

## Task 2: Shared CRT

**Files:**
- Create: `app/src/main/java/com/oso/gameconsolehome/core/Crt.java` (moved from `themes/ps2/Crt.java`)
- Delete: `app/src/main/java/com/oso/gameconsolehome/themes/ps2/Crt.java`
- Modify: `themes/ps2/Ps2Theme.java` (`createView` returns `new Crt(c, view, 448)`)

**Interfaces:**
- Produces: `public final class Crt extends FrameLayout { public Crt(Context c, View screen, int rows); public void setRows(int rows); }`. `setRows` rebuilds the scanline column when the line count changes (the PS1 boot is 480 lines, GT1's menus 240).

- [ ] **Step 1:** Move the class, make it public, add the rows parameter and `setRows`, keep PS2's look identical (LINE_ALPHA 0.62, LINE 0.4, stripe, vignette, flicker).
- [ ] **Step 2:** Build, snapshot PS2's main menu before and after (`snap.sh` with `GPU=1`), and diff the PNGs: expected identical.
- [ ] **Step 3:** Commit `core/Crt.java`, the deleted ps2 file and `Ps2Theme.java`.

## Task 3: Audio assets

**Files:**
- Create in `app/src/main/res/raw/`: `ps1_boot.m4a`; `gt_title.m4a` (Arcade), `gt_city.m4a`, `gt_home.m4a`, `gt_carwash.m4a`, `gt_race.m4a`, `gt_dealer_1.m4a` to `gt_dealer_10.m4a` (Aston, Chevy, Chrysler, Honda, Mazda, Mitsu, Nissan, Subaru, Toyota, TVR, in the map's spot order defined in Task 9); `gt_cursor.wav`, `gt_map_cursor.wav`, `gt_map_cursor2.wav`, `gt_confirm.wav`, `gt_back.wav`, `gt_buy.wav`, `gt_sell.wav`, `gt_start.wav`, `gt_start_test.wav`

- [ ] **Step 1:** Download the FLACs for the 15 menu tracks from the album the user gave (khinsider, via Chrome for the page and curl for the files, as before) into `~/Desktop/xmb-refs/ps1/audio/bgm_flac`.
- [ ] **Step 2:** For each track find one loop (autocorrelation of the onset envelope after the intro; the rip plays it twice then fades) and encode that span to AAC 160 kbps 48 kHz. Sound effects: FLAC to 16-bit WAV, trimmed of leading silence.
- [ ] **Step 3:** Listen-check by measuring: each loop's end-to-start seam has no level jump (RMS of the last and first 50 ms within 3 dB).
- [ ] **Step 4:** Commit the raw files.

## Task 4: Theme shell and the boot

**Files:**
- Create: `themes/ps1/Ps1Theme.java`, `themes/ps1/Ps1View.java`, `themes/ps1/Boot.java`, `themes/ps1/BootShapes.java` (generated path data)
- Modify: `MainActivity.java` (registry entry after PS2: `new Entry(Ps1Theme.ID, Ps1Theme.TITLE, Ps1Theme::new)`), README.md (button notes)

**Interfaces:**
- Consumes: `core.Crt(Context, View, int)`, `Sfx`, `Theme`, `DebugSnapshot.INTRO_AT` (`"gch.introAt"`, read with `System.getProperty`).
- Produces:
  - `Ps1Theme implements Theme`, `ID = "ps1"`, `TITLE = "PlayStation"`.
  - `Ps1View extends View` with `interface Listener { void sound(int which); void launch(Intent i, String fallbackPkg); void actions(Ps1Model.App a); void setting(Intent i); void switchTheme(String id); void introDone(); void music(int res); }` and `enum Screen { BOOT, TITLE, ARCADE, MAKER, MACHINE, COURSE, MAP, DEALER, LINEUP, SPECIAL, USED, INFO, SPEC, TUNE, HOME, GARAGE, THEMES, TRADE, RACE, LICENSE, TESTS, MACHINE_TEST, CAR_WASH, OPTION }`.
  - `Boot`: `void draw(Canvas c, float t)` (t in seconds from power on, in 1280 x 720 space) and `static final float LENGTH` (seconds until the title).

- [ ] **Step 1:** Trace the logos from the HD frames into `BootShapes.java` with a scratchpad script: the diamond's halves, SONY, COMPUTER ENTERTAINMENT, the PlayStation P and S pieces, "PlayStation", the licence lines. OpenCV contours at full resolution, simplified (Douglas-Peucker, 0.3 px), emitted as `float[]` path arrays; colours and gradient stops sampled from the frames.
- [ ] **Step 2:** `Boot.draw` follows `boot_timing.txt` exactly; text fades and the logo fades as measured. The view switches the CRT to 480 rows during the boot.
- [ ] **Step 3:** Hook `gch.introAt` to freeze t, as the PS2 boot does.
- [ ] **Step 4:** Snapshot at each timing row and at 0.25 s steps through every transition; `refcmp.py` each against the reference. Pass: shapes overlay within 1 px at 1280 x 720, colours within 3 per channel, mean luminance within 1% at every sampled time.
- [ ] **Step 5:** Sound starts on the measured frame; on the emulator, record the screen with sound (`adb shell screenrecord`) and check the onset offset is under one frame.
- [ ] **Step 6:** Commit the ps1 files, the MainActivity hunk only, README.

## Task 5: Model, makers and launch history

**Files:**
- Create: `themes/ps1/Ps1Model.java`, `themes/ps1/Makers.java`, `themes/ps1/LaunchHistory.java`
- Create: `app/src/test/java/com/oso/gameconsolehome/themes/ps1/MakersTest.java`
- Modify: `app/build.gradle` (`testImplementation 'junit:junit:4.13.2'`)

**Interfaces:**
- Produces:
  - `Ps1Model.App { String pkg, label, kind; Bitmap banner, icon; Intent intent; boolean removable; long sizeKb, installed, updated; String version; int targetSdk; }`
  - `Ps1Model.Maker { String name; List<App> apps; }`
  - `static String Makers.publisher(String pkg)`: the publisher's display name from a package.
  - `static List<Maker> Makers.group(List<App> apps, int spots)`: makers by app count, largest first, at most `spots`; the rest go to no maker (they live in Garage).
  - `LaunchHistory(Context c)`: `void opened(String pkg)`, `long lastOpened(String pkg)` (0 if never), `char recencyClass(String pkg, long now)` ('A' within 7 days, 'B' within 30, 'C' otherwise). Stored in SharedPreferences `ps1_history`.

- [ ] **Step 1: Write the failing tests** in `MakersTest`:
  - `publisher("com.netflix.ninja")` is `"Netflix"`; `publisher("com.google.android.youtube.tv")` is `"Google"`; `publisher("com.amazon.amazonvideo.livingroom")` is `"Amazon"`; `publisher("tv.twitch.android.app")` is `"Twitch"`; `publisher("com.sony.dtv.tvx")` is `"Sony"`; `publisher("x")` is `"X"`.
  - `group` of 12 publishers with counts 12..1 and `spots = 10` returns 10 makers, the first with 12 apps, the last with 3.
  - `group` with 3 publishers returns 3 makers (no empty ones).
  - Ties keep alphabetical order by name.
- [ ] **Step 2:** Run `./gradlew -q testDebugUnitTest --tests '*MakersTest'`: FAIL (class missing).
- [ ] **Step 3:** Implement. Publisher rule: skip a leading `com`, `org`, `net`, `tv`, `io`, `air` segment, take the next one, apply the override table (`google`/`android` to Google, `amazon` to Amazon, `sony` to Sony, `plexapp` to Plex, `disney` to Disney, `hbo` to HBO, `spotify` to Spotify, `apple` to Apple), else capitalise the segment (the second segment when the first is a TLD-like prefix, for `tv.twitch` the second is `twitch`).
- [ ] **Step 4:** Run the tests: PASS.
- [ ] **Step 5:** Commit.

## Task 6: GT1 drawing kit and fonts

**Files:**
- Create: `themes/ps1/Gt.java` (colours, fonts, chrome), `app/src/main/assets/ps1/fonts/*` (open-licence fonts chosen in Step 1)

**Interfaces:**
- Produces, all in 1280 x 720 space:
  - `Gt(Context c)` loads fonts; fields `Typeface heading, list, map`.
  - `void header(Canvas c, String left, String right)`: the top bar with the white-rule underline (dealer name left, section right).
  - `void specialHeader(Canvas c, String left, String right)`: the white bar with the red rule.
  - `void sideColumn(Canvas c, int focused)`: EXIT and the four square icons down the left (map, flag, home, back), focus ring on `focused` (-1 for none).
  - `void bottomBar(Canvas c, String day, String credits, String myCar)`.
  - `void roundButton(Canvas c, float cx, float cy, String label, boolean focused)`: the gold ring with two-line label.
  - `void tile(Canvas c, RectF r, Bitmap thumb, String name, String sub, boolean focused)`: the gold Line Up tile.
  - `void pointer(Canvas c, float x, float y)`: the yellow arrow cursor with its dark outline.
  - `void nothing(Canvas c, RectF r)`: the outlined "Nothing!" panel.
  - Colour constants sampled from frames: `GOLD`, `GOLD_DARK`, `TEAL` (Quick Arcade bars), `MAP_BG`, `MAP_ROAD`, `MAP_GREEN`, `RED_RULE`.

- [ ] **Step 1:** Choose fonts by rendering candidates over crops of "LINE UP", "NEW CAR", the map labels, "Machine Selection" and the spec table, scoring each by edge overlap with `refcmp.py`; pick the best open-licence family per role (candidates: Eurostile-like extended bold for headings, a condensed grotesque for lists and map labels, a rounded bold for Quick Arcade). If none reaches 95%, trace the needed glyphs from frames into a bitmap font instead.
- [ ] **Step 2:** Implement the kit; sample every colour from at least two frames.
- [ ] **Step 3:** A debug-only test screen draws every kit element over the frame it came from at 50% alpha; snapshot and check alignment within 2 px.
- [ ] **Step 4:** Commit.

## Task 7: Screen stack, transitions, music, title screen

**Files:**
- Create: `themes/ps1/Music.java`, `themes/ps1/TitleScreen.java`, `app/src/main/assets/ps1/title_*.png` (composited from the video)
- Modify: `Ps1View.java`, `Ps1Theme.java`

**Interfaces:**
- Produces:
  - `Music(Context c)`: `void play(int res)` (crossfades 400 ms from whatever is playing; same res continues), `void pause()`, `void resume()`, `void release()`.
  - `Ps1View` keeps a back stack of `Screen` with each screen's cursor; `go(Screen s)` and `back()` play GT1's screen change (measure it from the video: GT1 cuts through black with a short fade; copy the frame count).
  - `TitleScreen.draw(Canvas c, int choice, float t)`.

- [ ] **Step 1:** Build the title background from the video: the frames around 194 to 202 s, per-pixel minimum over frames where each entry is dim gives the all-dim plate; crop each entry's bright state from the frame where it's chosen. Saved as PNGs at 1280 x 720 (plate) and entry crops.
- [ ] **Step 2:** Title shows the plate, the chosen entry's bright crop, music `gt_title`. Enter: Quick Arcade goes to ARCADE, Gran Turismo to MAP, Replay Theater launches Live TV (or the Nothing! panel), Option to OPTION.
- [ ] **Step 3:** The CRT switches to 240 rows when the boot ends (`Crt.setRows(240)`), back to 480 when it replays. Theme lifecycle as PS2's: boot then title, `onShown(fromApp)` returns to the stacked screen and its music, idle dim, launch through the black curtain.
- [ ] **Step 4:** Snapshot the title for each entry; `refcmp.py` against 194, 198, 202 s. Pass: mean absolute difference under 2%.
- [ ] **Step 5:** Commit.

## Task 8: Quick Arcade

**Files:**
- Create: `themes/ps1/Arcade.java` (menu, Maker Selection, Machine Selection, Course Selection)
- Modify: `Ps1View.java`, `Ps1Theme.java`

**Interfaces:**
- Consumes: `Gt`, `Ps1Model.App`, `LaunchHistory.recencyClass`, `Catalog.Input`.
- Produces: `Arcade.drawMenu(Canvas, int choice)`, `drawMachine(Canvas, App app, char cls, float slide)`, `drawCourse(Canvas, Catalog.Input in, int index, int count)`.

- [ ] **Step 1:** Menu: the six-row list over the blurred race backdrop (a still from the video at 615 s, blurred plate), rows Games, Video, Music, Apps, Consoles, with GT1's coloured squares; Games, Video, Music, Apps go to Machine Selection filtered by kind; Consoles to Course Selection.
- [ ] **Step 2:** Machine Selection: teal header "Machine Selection", the maker line (the app's publisher), the app's name in the large logo style, its banner (icon scaled when no banner) where the car sits, ◀ ▶ arrows, bottom strip: `Class <A|B|C>`, the kind where the drivetrain sits, the version where the horsepower sits. Left and right slide between apps as GT1 does (measure the slide from 625 to 660 s). Enter plays `gt_start` and launches; `LaunchHistory.opened`.
- [ ] **Step 3:** Course Selection: each input as a course card: number and name, a drawn track-like outline, console name, "No Record" lines replaced by the port label. Enter launches the input.
- [ ] **Step 4:** Snapshot each and compare to 615, 625, 640, 675 s. Pass: layout within 4 px, colours within 5 per channel.
- [ ] **Step 5:** Commit.

## Task 9: City map

**Files:**
- Create: `themes/ps1/CityMap.java`, `themes/ps1/CityMapData.java` (generated)
- Modify: `Ps1View.java`, `Ps1Theme.java`

**Interfaces:**
- Produces:
  - `CityMapData`: `float[][] GREEN` (polygons), `float[][] ROADS` (polylines with widths), `float[][] BLOCKS` (grey building blocks), and `Spot[] SPOTS` with `{x, y, kind, music}` for the ten dealers (in the order of Task 3's dealer files), Home, Go Race, License, Machine Test, Car Wash, plus EXIT.
  - `CityMap.draw(Canvas c, List<String> dealerNames, int focused, float pointerX, float pointerY)`.
  - `int CityMap.next(int from, int dx, int dy, boolean[] present)`: the nearest present spot in that direction (cone of 60 degrees, nearest by distance), `from` if none.

- [ ] **Step 1:** Generate `CityMapData` from a clean map plate: median of the map frames at 218, 242, 338, 382, 402, 466, 510, 522, 555, 590 s (the pointer moves, so the median removes it); threshold the teal, the roads and the blocks; contours to polygons simplified at 0.5 px; spot centres from the dealer icons.
- [ ] **Step 2:** Draw the map from the data, then the spot icons (the round steering-wheel badge for dealers, the house, the chequered flag, the L, the gauge, the car-wash icon) and labels in the map font; dealer labels show `Makers.group` names; unused dealer spots are not drawn and `next` skips them.
- [ ] **Step 3:** The pointer glides to the chosen spot in GT1's style (ease over 150 ms) with `gt_map_cursor`; Enter on a spot opens its screen with `gt_confirm`; the place's music plays on arrival at its screen; the map plays `gt_city`.
- [ ] **Step 4:** Bottom bar: today's date (`d MMM`), free storage as credits (`NumberFormat`, in MB, "Cr"), My Car as the last opened app's name.
- [ ] **Step 5:** Snapshot against 218 s and 555 s. Pass: green, roads and blocks overlay within 2 px; spot icons within 2 px.
- [ ] **Step 6:** Commit.

## Task 10: Dealer screens

**Files:**
- Create: `themes/ps1/Dealer.java` (main, Line Up, Used, Information, Spec)
- Modify: `Ps1View.java`, `Ps1Theme.java`

**Interfaces:**
- Consumes: `Ps1Model.Maker`, `Gt`, `LaunchHistory`, `AppActions.choices(boolean)` / `AppActions.run(...)`.
- Produces: `Dealer.drawMain(Canvas, Maker m, int button)`, `drawLineUp(Canvas, Maker m, int page, int focus)`, `drawUsed(Canvas, Maker m, int focus)`, `drawInfo(Canvas, App a, int button)`, `drawSpec(Canvas, App a)`.

- [ ] **Step 1:** Main: the maker's largest banner as the hero (dimmed as GT1's photos are), the maker's name in the dealer logo style, gold round buttons NEW CAR, USED CAR, SPECIAL MODEL (only when the maker has games), TUNE UP; header `<MAKER>` / `MAIN`; side column; bottom bar.
- [ ] **Step 2:** Line Up: "LINE UP" with page markers ① ②, two columns of four gold tiles (icon, name, size in place of price), "Back" chip; header `NEW CAR`.
- [ ] **Step 3:** Used Car: GT1's text table (name left, last opened right, "Never" when never), header `USED LINE UP`.
- [ ] **Step 4:** Information: the app's banner big, its name in the logo style, `TYPE <kind>`, `<version>`, `<size> MB` in GT1's three lines; SPEC and OPEN buttons (BUY's place, plays `gt_buy` then launches).
- [ ] **Step 5:** Special Model: the maker's games in the Line Up grid under the white header with the red rule (`Gt.specialHeader`); Information opened from it keeps that header.
- [ ] **Step 6:** Spec: GT1's ruled table: Package, Version, Size, Installed, Updated, Target Android, Kind.
- [ ] **Step 7:** Tune Up: GT1's list style holding `AppActions.choices(removable)`; runs `AppActions.run`, rebuilds on change.
- [ ] **Step 8:** Snapshot each against 290, 294, 298, 330, 374, 254 s. Pass: layout within 4 px.
- [ ] **Step 9:** Commit.

## Task 11: Home, Go Race, License, Machine Test, Car Wash, Option

**Files:**
- Create: `themes/ps1/Places.java`
- Modify: `Ps1View.java`, `Ps1Theme.java`

**Interfaces:**
- Consumes: `Gt`, `Dealer.drawLineUp` (Garage reuses the Line Up grid), `Arcade.drawCourse` (Event), `Catalog.setting(action, preferred)`, `host.themes()`, `host.hiddenApps()`.
- Produces: `Places.drawHome`, `drawGarage`, `drawRace`, `drawLicense`, `drawTests`, `drawMachineTest`, `drawCarWash`, `drawOption`.

- [ ] **Step 1:** My Home (526 s): "My Home" title, three icon buttons Garage, Load & Save, Trade. Garage: every visible app in the Line Up grid (as `new Maker("Garage", apps)`), "Nothing!" panel when empty (530 s). Load & Save: the themes as a GT1 list, Enter switches. Trade: hidden apps, Enter shows one again.
- [ ] **Step 2:** Go Race (560 s): the GTF panel with GT League (games: Machine Selection filtered to games), Event (consoles: Course Selection), Time Trial (Live TV), Spot Race (the ten most recently opened apps as a Line Up). Race music.
- [ ] **Step 3:** License (550 s): B, A, International A cards; each opens the license-test list (540, 545 s) whose rows are settings: B is Picture, Display, Screen saver; A is Sound, Wi-Fi, Bluetooth, Accessibility; International A is Storage, Apps, About, All settings, using `Catalog.setting` with the same actions the PS2 theme uses.
- [ ] **Step 4:** Machine Test (210 s): the three gauges labelled Model, Android, Storage with their values under them; Enter on a gauge plays `gt_start_test`.
- [ ] **Step 5:** Car Wash (222 s): the rainbow arc and "CAR WASH!!", "ONE WASH" line replaced by "Screen saver", WASH! starts the TV's screensaver (`Intent(Intent.ACTION_MAIN).setClassName("com.android.systemui", "com.android.systemui.Somnambulator")`, falling back to the screensaver settings). Car Wash music.
- [ ] **Step 6:** Option (600, 605 s): Configuration panels with ◀ ▶ values: Theme, Music On/Off, Effects volume Low/Normal/High, Scanlines On/Off (saved in SharedPreferences `ps1_options`).
- [ ] **Step 7:** Snapshot each against its time. Pass: layout within 4 px.
- [ ] **Step 8:** Commit, update CREDITS.md (GT1 rips from the khinsider albums, the two videos) with only this plan's hunk.

## Task 12: Whole-theme pass

- [ ] **Step 1:** Walk every path on the emulator with keys: boot, title, each Quick Arcade route, map to every spot and back, launch an app and come back (screen and music restored).
- [ ] **Step 2:** Run the Review Focus cases: hide all apps but one; no inputs (emulator has none); uninstall from Tune Up while in a Line Up.
- [ ] **Step 3:** Check frame time on the emulator during the boot and the map (`adb shell dumpsys gfxinfo com.oso.gameconsolehome framestats`): under 16 ms at the 90th percentile.
- [ ] **Step 4:** Push.
