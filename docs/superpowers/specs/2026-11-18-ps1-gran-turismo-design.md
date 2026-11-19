# PlayStation (PS1) theme: boot and Gran Turismo menus

## Intent

A theme that feels like switching on a PlayStation with Gran Turismo (1997) in the tray: the console's
own boot, drawn live, then the TV's apps, inputs and settings presented through GT1's menus. Like the
other themes, it is a love letter to a specific console moment, so faithfulness is the point.

- Boot: 100% accurate in picture, timing and sound.
- Menus: 95% accurate in look and feel, with as many of GT1's screens as can carry a real TV function.
- CRT scanlines, as the PS2 theme has.

## Goals

- The PS1 boot (white Sony Computer Entertainment screen with the diamond forming, then the black
  PlayStation logo screen with the SCEA licence text) drawn on a Canvas, with its sound.
- After the boot, GT1's title screen, then GT1's menus: the Quick Arcade screens and the Gran Turismo
  mode city map with its places, each with its own music, cursor sounds and screen style.
- Every screen does something real on the TV. Screens without a sensible TV meaning are left out
  rather than faked.

## Non-goals

- Racing, the intro movie (FMV), the "Notice" and Polys Entertainment screens, replays.
- Car renders. Apps stand in for cars, using their banners and icons.

## Anti-goals

- Looking like a generic dark launcher with a GT font. The black-and-gold dealer screens, the city
  map's green and grey, the round gold buttons and the left icon column must read as GT1 at a glance.
- Fake data presented as real. Where GT1 shows a number (price, power, weight), it shows a real
  property of the app or the TV, or it is left out.

## Constraints

- Android TV, Java, Canvas drawing in a 1280 x 720 layout space, as the other themes. minSdk 31.
- Sony and Polyphony assets are for private use only (the repo is private). CREDITS.md lists only
  copied code or assets.
- Remote: D-pad, Enter, Back, and the colour/menu keys the other themes use.
- Another session is editing the GBC theme in the same checkout: touch only PS1 paths and shared
  files this theme needs.

## Sources (in ~/Desktop/xmb-refs/ps1)

- `video/DIxUScfOQwg.mp4`: PS1 boot (a "Remastered HD" upload). Its timing gets checked against an
  original capture before it is treated as exact.
- `video/GqmWeQg4jXY.mp4`: GT1 NTSC-J, intro, every menu and a race (14:44).
- `audio/bgm`: GT1 (JP) location music: City, Home, Car Wash, Race, Arcade, ten dealers.
- `audio/sfx`: GT1 (US/EU) menu sounds: map cursors, list cursor, Confirm, Back, Buy Car, Sell Car,
  Start Your Engines (two).
- The music downloads are 64 kbps; the lossless versions are fetched for the tracks used and encoded to
  AAC at 160 kbps.

## Approaches considered

1. **Title screen plus city map (chosen).** GT1's title menu leads to Quick Arcade (fast launching) and
   the Gran Turismo city map (everything else), with Replay Theater and Option. Most faithful, uses the
   most screens and the location music.
2. City map only. Faster to build, fewer steps to the map, but loses Quick Arcade, which is the fastest
   way to open an app, and the title screen.
3. Play the boot as a video. Rejected: the user asked for a live recreation, and the PS2 theme set that
   standard.

## Screens and what they do

Text is in English, from the US release (the boot is the SCEA one), with this video's look.

### Boot

Black, then the white SCE screen: the diamond assembles, SONY and COMPUTER ENTERTAINMENT appear, held,
then a cut to black and the PlayStation logo with "Licensed by Sony Computer Entertainment America" and
SCEA. Logos drawn as vector paths traced from the frames; the gradient diamond as gradients. Sound from
the boot recording. Measured frame by frame like the PS2 startup, with the same debug hook to freeze a
moment for comparison.

### Title

GT logo over the night city, the four entries with their coloured icons: Quick Arcade, Gran Turismo,
Replay Theater, Option. "© 1997 Sony Computer Entertainment Inc." line. Arcade music.

### Quick Arcade (fast launching)

- **Quick Arcade menu**, the blue-tinted list: Games, Video, Music, Apps, Consoles (in place of Single
  Race, Time Attack, 2 Player Battle, Goodies, Load Game, Save Game, with their coloured squares).
- **Machine Selection**: one app at a time, big, with ◀ ▶ and the teal header. The app's banner stands
  in for the car, its name set large in the maker-logo style, and the bottom strip shows real facts:
  Class (A to C by how recently it was opened), its kind where GT1 shows the drivetrain, and its version
  where GT1 shows horsepower. Enter opens it with "Start Your Engines".
- **Course Selection** (from Consoles): each HDMI input as a course: the port number and name, the
  console's name, and a drawn outline in place of the track map (no live input preview).

### Gran Turismo mode: the city map

The aerial map with its roads, green blocks and labelled places, the yellow pointer and EXIT. The D-pad
moves the pointer between places (snapping, as a remote has no analogue stick), each move with the map
cursor sound. City music. The bottom bar keeps GT1's three fields: the day becomes today's date, credits
become free storage, and "My Car" becomes the last app opened.

Places:

- **Dealers (ten)**: the TV's app makers. Apps are grouped by publisher (from the package name), the
  largest groups taking the ten dealer spots, each with that spot's own music. Leftovers go to Garage.
  With fewer than ten publishers, the unused spots are left off the map. The publisher's name comes
  from the package name (com.netflix.ninja is Netflix), with a short table of overrides.
  - Dealer main screen: the gold round buttons. NEW CAR opens the Line Up, USED CAR lists the maker's
    apps by when they were last opened, SPECIAL MODEL shows its games (and is hidden when it has none),
    TUNE UP opens app actions (hide, uninstall where allowed, app info).
  - Line Up: the gold tile grid with pages, each tile an app (icon and name).
  - Information: the app shown large; SPEC shows a real spec table (package, version, size, installed,
    updated, target Android); BUY becomes OPEN with the Buy Car jingle.
- **Home**: My Home's three icons: Garage (every app, the "Nothing!" panel when empty), Load & Save
  (the theme picker), Trade (hidden apps).
- **Go Race**: the GTF screen: GT League (game apps), Event (HDMI consoles, as Course Selection), Time
  Trial (Live TV), Spot Race (recent apps).
- **License**: B License (picture and display settings), A License (sound and network), International
  A (all settings). Each opens the license-test list, where each row is a TV setting.
- **Machine Test**: the three gauges become Version Information: the TV model, Android version and
  build, storage.
- **Car Wash**: the rainbow arc screen; WASH! starts the screensaver.

### Replay Theater and Option

- Replay Theater opens Live TV.
- Option: GT1's Configuration panels: theme, music on or off, sound effects volume, scanlines on or off.

### Shared look

- GT1's left icon column and header bar (screen name left, section right) on every Gran Turismo mode
  screen; the white header with the red rule on Special Model screens.
- Fonts: GT1 uses a bold italic grotesque for headings and a condensed sans for lists. Matched with
  bundled open fonts or traced bitmap glyphs, whichever is closer.
- CRT: the PS2 theme's scanline overlay, moved to a shared place and given the line count as a
  parameter. GT1 draws at 240 lines, so the menus get 240; the boot uses 480 (it is interlaced).

## Architecture

- `themes/ps1`: `Ps1Theme` (Theme: catalog, intents, audio), `Ps1View` (screens and input), and small
  units per concern: the boot, the city map, the dealer screens, Quick Arcade, a model for makers and
  apps, and a music player that crossfades between location tracks.
- `Crt` moves from `themes/ps2` into a shared package with a rows parameter; PS2 keeps 448.
- Audio via the existing `Sfx` for cursor, confirm and back; music via MediaPlayer, as PS2's ambience.

## Calls I made (for review)

1. Dealers are app publishers, not categories, so the map's ten spots have real meaning and each keeps
   its own music. The labels show the publisher's name in GT1's map lettering.
2. The pointer snaps between places instead of gliding freely.
3. English (US) text with the Japanese video's look.
4. Quick Arcade's six rows become Games, Video, Music, Apps, Consoles.
5. Car Wash starts the screensaver; Trade is the hidden apps; Load & Save is the theme picker.
6. Machine Selection's stats show real facts (recency class, kind, version), with no made-up bars.

## Left to the builder

- Exact colours, sizes and positions, measured from the video frames.
- Which GT1 font match is closest.
- How app actions (hide, uninstall) are confirmed, following the other themes.
