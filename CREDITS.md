# Credits and licences

Game Console Home grew out of **XMB Home** by **amachador** (MIT, see [LICENSE](LICENSE)), an XMB-style launcher
for Android TV. The code here is MIT too. The consoles' own artwork, sounds, music, videos and typefaces, and
the app icons, belong to their owners, are used for private, non-commercial fan recreations only, and aren't
covered by that licence. Nothing here is affiliated with or endorsed by Sony, Microsoft or Nintendo.

## PlayStation 3 theme

PlayStation, PS3 and XMB are trademarks of Sony Interactive Entertainment. The icons, menu sounds, startup sound
and Rodin typeface (`assets/xmb`, `res/raw/xmb_*`, `res/drawable/ps_logo.xml`) are the console's.

- **MaXMB** by **MaxiBono** ([github.com/MaxiBono/MaXMB](https://github.com/MaxiBono/MaXMB), MIT): the XMB's
  positions and sizes, the cold boot's keyframes, the month backgrounds (`assets/xmb/monthbg.bin`) and the
  wave's settings, all measured from PS3 captures.
- **PlayStation-3-XMB** by **linkev** ([github.com/linkev/PlayStation-3-XMB](https://github.com/linkev/PlayStation-3-XMB),
  MIT, (c) 2025 Mart): the wave and sparkles, ported to Java and OpenGL ES (`SplinePipeline`, `WaveRenderer`).
- **Reference footage**: [zQDGzpmLujk](https://www.youtube.com/watch?v=zQDGzpmLujk), which the layout was checked
  against.

## Xbox 360 themes (Blades, NXE and Metro)

Private, non-commercial fan recreations. Xbox, Xbox 360, Xbox LIVE, Kinect and Bing are trademarks of
Microsoft; this project isn't affiliated with or endorsed by Microsoft. Microsoft's own artwork, sounds and
videos are used for private use only and aren't covered by this project's licence.

- **DashX360** by **zivvoz** ([youtube.com/@zivvoz](https://youtube.com/@zivvoz)): Blades artwork and
  layers, blade colours, notification timing, the Metro tile icons, sounds, boot videos and the console
  reference screenshots the Metro theme is measured against.
- **ReLive** by the **PluginUI Team**: the original dashboard skins (Blades, NXE, Metro) whose layouts,
  images, sounds and Guide were read with our own XZP extractor (`xmb-refs/blades/xzp.py`).
- **XUIHelper**: converted the dashboard's XUR scenes to XML.
- **Xbox 360 Design Style Guide** (Microsoft): colours, type and layout specs for the Blades theme.
- **Selawik** (Microsoft, SIL Open Font License 1.1, `app/src/main/assets/metro/fonts/OFL.txt`): stands in
  for the Metro dashboard's font, whose file in ReLive is encrypted.
- **NXE reference footage**: a capture card recording of dashboard 2.0.7371 on YouTube
  ([Ek_NM8Vht0E](https://www.youtube.com/watch?v=Ek_NM8Vht0E)), which the NXE theme's channel list, pane
  row, header and background (`tools/make_nxe_bg.py`) are measured from.
- **Rodrigo Copetti**, [Xbox 360 Architecture](https://www.copetti.org/writings/consoles/xbox-360/): the
  console capture of the 2011 Xbox Guide that the Metro Guide is measured against.

## Xbox 360 avatar (Metro and NXE)

The animated avatar on the Metro social pivot and the NXE dashboard is a real Xbox 360 avatar: a user's own figure, exported as
a standard glTF (rig, skin and the built-in animation clips) from **360sona** by **Ezra Kruger**
(https://360sona.com), a clean-room rebuild of the Xbox 360 avatar editor. The avatar items, animations
and artwork are Microsoft's; 360sona and this project are not affiliated with Microsoft. Used here for
private use only. Rendered in-app with a small GLES3 skinned-mesh renderer written for this project.

## Game Boy Advance theme

Private, non-commercial fan recreation. Nintendo and Game Boy Advance are trademarks of Nintendo; this
project isn't affiliated with or endorsed by Nintendo. Nintendo's startup sound is used for private use
only and isn't covered by this project's licence.

- [Game Boy Advance SP Intro HD (60fps)](https://www.youtube.com/watch?v=g8Z3zrNQjkY): the 60 fps
  reference capture and startup audio that the layout, colours, trajectories and shine sweep are measured
  against.
- **Game Boy 1989** by **NotSoArtisty** (`app/src/main/assets/gba/fonts/game_boy_1989.ttf`,
  [font.download/font/game-boy-1989](https://font.download/font/game-boy-1989)): the "GAME BOY" of
  both Game Boy startups.
- **The Spriters Resource** ([Pokemon Emerald](https://www.spriters-resource.com/game_boy_advance/pokemonemerald/)
  and [Pokemon Ruby / Sapphire](https://www.spriters-resource.com/game_boy_advance/pokemonrubysapphire/),
  private non-commercial fan use; Pokemon is a trademark of Nintendo, Creatures Inc., and GAME FREAK inc.):
  - **BadAssBill** (and Spriters Resource Interior Areas contributors): Slateport City, Route 109,
    Pokemon Center 1F/2F, PokeMart, and Seashore House tilesets (`slateport_ext.png`, `pokecenter.png`,
    `pokecenter_2f.png`, `pokemart.png`, `seashore_house.png`).
  - **Marnic**: May playable overworld walking and running sprites (`may.png`).
  - **Furs The Fox**: Hoenn NPC overworld sprites (`npcs.png`).
  - **Jackster**: Pokemon Emerald dialogue bitmap font and grey menu box frame (`emerald_font.png`, `ui.png`).
  - **Aquatics64**: Ruby/Sapphire speech dialogue frame and red advance cursor (`ui.png`).
  - **The Sounds Resource** ([Pokemon Emerald Sound Effects](https://www.sounds-resource.com/game_boy_advance/pokemonemerald/)):
    authentic GBA UI, door, wall bump, escalator, PC, and shop sound effects (`res/raw/gba_*.wav`).
  - **KHInsider** ([Pokemon Emerald Remastered Complete Original Soundtrack](https://downloads.khinsider.com/game-soundtracks/album/pokemon-emerald-remastered-complete-original-soundtrack)):
    Title Screen, Slateport City, Route 104 (for Route 109), Cycling, Pokemon Center, and Poke Mart
    background music (`res/raw/gba_bgm_*.m4a`).
- **pret/pokeemerald** ([github.com/pret/pokeemerald](https://github.com/pret/pokeemerald)): canonical
  Slateport City, Route 109, Oceanic Museum 1F, Slateport Harbor, Pokemon Center, PokeMart, and
  Seashore House map layouts & collision tables, Rayquaza title screen assets, Brendan & Mach Bike
  sprites, Wingull, Mr. Briney's Boat, S.S. Tidal, and Hoenn tile animations.

## Game Boy Color theme

Private, non-commercial fan recreation. Game Boy Color and Pokemon are trademarks of Nintendo,
Creatures Inc., and GAME FREAK inc.; this project isn't affiliated with or endorsed by them.

- **Pure CSS Game Boy** by **brundolf** ([codepen.io/brundolf/pen/beagbQ](https://codepen.io/brundolf/pen/beagbQ)):
  visual reference for the Grape Purple Game Boy Color device framing, bezel colors, POWER LED arcs,
  GAME BOY COLOR typography, controls, and skewed speaker grille.
- [Game Boy Color Startup](https://www.youtube.com/watch?v=ixuNEGDIuIo) and
  [Pokemon Crystal Intro](https://www.youtube.com/watch?v=mI6ayD5Pmc8): timing and sequence references
  for the two-stage boot and title intro.
- **The Spriters Resource** (Pokemon Crystal, private non-commercial fan use): Day & Night overworld and
  interior tilesets, Magnet Train Tracks sprite, Game Freak intro, Suicune intro backgrounds & English
  title screen, English 8x8 dialogue font, and overworld trainer/NPC/Pokemon character sprites.
- **pret/pokecrystal** ([github.com/pret/pokecrystal](https://github.com/pret/pokecrystal)): canonical
  Goldenrod City block layout, metatile mapping, tile collision definitions, and Pokemon Crystal
  opening movie / title screen tilemaps, palettes, and sprite frame timings.
- **SameBoy** ([github.com/LIJI32/SameBoy](https://github.com/LIJI32/SameBoy)): reference `cgb_boot.asm`
  Game Boy Color boot ROM palette sweep colors and frame timings.
- **The Sounds Resource** (Pokemon Red / Blue General Sound Effects): classic Game Boy UI, door, wall
  bump, PC, healing machine, shop, shooting star, and train pass sound effects (`res/raw/gbc_*.wav`).
- **KHInsider** ([Pokemon Gold, Silver & Crystal (gamerip)](https://downloads.khinsider.com/game-soundtracks/album/pokemon-gold-silver-crystal)):
  Crystal Opening Movie (Part 1 & Part 2), Crystal Title Screen, Goldenrod City, Bicycle,
  Magnet Train, Pokemon Center, and Pokemon Gym background music (`res/raw/gbc_bgm_*.m4a`).

## PlayStation 2 theme

Private, non-commercial fan recreation. PlayStation and PlayStation 2 are trademarks of Sony Interactive
Entertainment; this project isn't affiliated with or endorsed by Sony. Sony's startup sound is used for private
use only and isn't covered by this project's licence.

- **Saud** ([imsaud.me](https://www.imsaud.me)): the main menu's ring of lights (each light's position worked
  out from the time of day through the same rotations), the crystal clock's layout (twelve hexagonal rods,
  the hour's rod lit, the wheel tilting with the time, five tumbling cubes), the CRT overlay, and the menu
  sounds and ambience (`res/raw/ps2_move`, `ps2_enter`, `ps2_back`, `ps2_cube`, `ps2_ambience`).
- **PS2UI** by **t1mdurden** ([github.com/t1mdurden/ps2ui](https://github.com/t1mdurden/ps2ui), MIT): the
  research notes on the system menu's colours, grounds, button glyphs and screen-change timings.
- **Reference footage**: a console's startup through its menus on YouTube
  ([HUyRfqJew1A](https://www.youtube.com/watch?v=HUyRfqJew1A)), whose audio is the startup sound
  (`res/raw/ps2_boot.ogg`) and which the tower field, System Configuration and Version Information are
  measured from; and two more captures the main menu, Browser and System Configuration layouts are measured
  from ([Nc_sozaAmdI](https://www.youtube.com/watch?v=Nc_sozaAmdI),
  [SePr14RRVRQ](https://www.youtube.com/watch?v=SePr14RRVRQ)).

## PlayStation theme

Private, non-commercial fan recreation. PlayStation is a trademark of Sony Interactive Entertainment, and Gran
Turismo of Sony Interactive Entertainment and Polyphony Digital; this project isn't affiliated with or endorsed
by either. Their pictures, music and sounds are used for private use only and aren't covered by this project's
licence.

- **Reference footage, boot**: a recording of the US PlayStation BIOS
  ([NA9xtNMhUG8](https://www.youtube.com/watch?v=NA9xtNMhUG8)), whose logos are traced into
  `themes/ps1/BootShapes.java`, whose PlayStation screen is cropped into `assets/ps1/boot_ps_*.png`, and whose
  restored audio is the boot sound (`res/raw/ps1_boot.m4a`); timings cross-checked against a real console
  ([OIx-e07PmyM](https://www.youtube.com/watch?v=OIx-e07PmyM)) and the remaster the theme was asked to match
  ([DIxUScfOQwg](https://www.youtube.com/watch?v=DIxUScfOQwg)).
- **Reference footage, Gran Turismo**: the Japanese release's intro and menus
  ([GqmWeQg4jXY](https://www.youtube.com/watch?v=GqmWeQg4jXY)), from which the title screen, Quick Arcade's
  backdrop and headers, the city map and its badge are assembled (`assets/ps1/title_*`, `qa_*`, `map_*`), and
  every screen's layout, colours and timings are measured.
- **Gran Turismo (PS1) (gamerip) (1997)** ([khinsider](https://downloads.khinsider.com/game-soundtracks/album/gran-turismo-1997-ps1-gamerip)):
  the location music (`res/raw/gt_arcade`, `gt_city`, `gt_home`, `gt_carwash`, `gt_race`, `gt_dealer_*`).
- **Gran Turismo [NTSC/PAL] (PS1) (gamerip) (1998)** ([khinsider](https://downloads.khinsider.com/game-soundtracks/album/gran-turismo-western-editions)):
  the menu sounds (`res/raw/gt_cursor`, `gt_map_cursor`, `gt_confirm`, `gt_back`, `gt_buy`,
  `gt_start*`).
- **TeX Gyre Adventor** by the GUST e-foundry (GUST Font License), after URW Gothic L: Gran Turismo's lettering.
- **Source Sans Pro** by Adobe (SIL Open Font License 1.1): Quick Arcade's lettering.

## Nintendo Wii theme

Private, non-commercial fan recreation. Wii is a trademark of Nintendo; this project isn't affiliated with or endorsed
by Nintendo. Nintendo's music and sounds, and the app icons and logos below, are used for private use only and aren't
covered by this project's licence.

- **Reference footage**: the whole menu ([vwHQDVvelKA](https://www.youtube.com/watch?v=vwHQDVvelKA)), which the layout,
  colours and motion are measured from; and a console's setup and menu
  ([KzORmt_gWDA](https://www.youtube.com/watch?v=KzORmt_gWDA)), which the sounds were matched against. The HOME Menu is
  measured from [a capture on the Wii Wiki](https://wii.fandom.com/wiki/HOME_Menu). None of their picture or sound is
  used.
- **Wii System Menu soundtrack**
  ([khinsider](https://downloads.khinsider.com/game-soundtracks/album/wii-system-menu)): the menu's music
  (`res/raw/wii_menu.m4a`).
- **Menu sounds** (the other `res/raw/wii_*`): from
  [1nhp/godot-wii-system-menu-recreation](https://github.com/1nhp/godot-wii-system-menu-recreation) and
  [WiiDesk/WiiDesk-Demo](https://github.com/WiiDesk/WiiDesk-Demo).
- **Zen Kaku Gothic New** and **Shippori Mincho** ([Google Fonts](https://fonts.google.com), SIL Open Font License 1.1,
  in `assets/wii/fonts/OFL-*.txt`): the theme's lettering, cut to Latin.
- **Art pack**: shared with the PlayStation 3, 4 and 5 themes.

## Nintendo Switch 2 theme

Private, non-commercial fan recreation. Nintendo Switch is a trademark of Nintendo; this project isn't affiliated with
or endorsed by Nintendo. Nintendo's logo and sounds, and the app icons and logos below, are used for private use only
and aren't covered by this project's licence.

- **Reference footage**: the startup in Basic Black ([3yUNwN9-geM](https://www.youtube.com/watch?v=3yUNwN9-geM)), whose
  logo's motion is measured frame by frame and whose lettering is cut from it (`assets/switch2/*.png`); and a tour of
  the menus ([sftDuqNAkYE](https://www.youtube.com/watch?v=sftDuqNAkYE)), which the layout, colours and motion are
  measured from, and the cursor, OK, back and Switch Online sounds are cut from.
- **Nintendo Switch 2 System Sounds (gamerip)**
  ([khinsider](https://downloads.khinsider.com/game-soundtracks/album/nintendo-switch-2-system-sounds-switch-2-gamerip-2025)):
  the startup's tune and the other sounds (`res/raw/sw2_*`).
- **Murecho** ([Google Fonts](https://fonts.google.com/specimen/Murecho), SIL Open Font License 1.1, in
  `assets/switch2/fonts/OFL.txt`): the theme's lettering, cut to Latin.
- **Art pack**: shared with the PlayStation 3, 4 and 5 themes.

## PlayStation 4 theme

Private, non-commercial fan recreation. PlayStation is a trademark of Sony Interactive Entertainment; this
project isn't affiliated with or endorsed by Sony. Sony's typeface, music and sounds, and the app icons and
logos below, are used for private use only and aren't covered by this project's licence.

- **Reference footage**: a full pass through the console's interface
  ([kqbkfi2wK3g](https://www.youtube.com/watch?v=kqbkfi2wK3g)), which the layout, colours, timings and motion
  are measured from. None of its picture or sound is used.
- **Kodi PS4 Soundtheme** ([DAK404/Kodi-PS4-Soundtheme](https://github.com/DAK404/Kodi-PS4-Soundtheme),
  originally by Toyota12303): the console's menu sounds, its startup chord and the welcome screen's music
  (`res/raw/ps4_*.wav`, `res/raw/ps4_login.m4a`).
- **PlayStation 4 System Music, Home Menu**
  ([Internet Archive](https://archive.org/details/play-station-4-system-music-official-home-menu-high-quality-1)):
  the home screen's music (`res/raw/ps4_home.m4a`).
- **PlayStation mark**, **SST** and the **art pack**: shared with the PlayStation 3 and PlayStation 5 themes.

## PlayStation 5 theme

Private, non-commercial fan recreation. PlayStation is a trademark of Sony Interactive Entertainment; this
project isn't affiliated with or endorsed by Sony. Sony's pictures, typeface, music and sounds, and the app
icons and logos below, are used for private use only and aren't covered by this project's licence.

- **Reference footage**: Sony's "PS5 user interface 4K demo"
  ([YjIvXM763hc](https://www.youtube.com/watch?v=YjIvXM763hc)), which the boot's logo and light-shaft room
  are traced from (`assets/ps5/boot`) and the boot, timings and Settings are measured from; and a 2024
  capture of the updated home ([TNeff9qO1xM](https://www.youtube.com/watch?v=TNeff9qO1xM)), which the home
  screen's layout and type are measured from.
- **PlayStation 5 System Software Sounds Effects (gamerip) (2020)**
  ([khinsider](https://downloads.khinsider.com/game-soundtracks/album/playstation-5-system-software-sounds-effects-ps5-gamerip-2020)):
  the menu sounds (`res/raw/ps5_*.wav`).
- **PlayStation 5 System Music (gamerip)** (khinsider): Select User under the boot (`res/raw/ps5_boot.m4a`)
  and Home Menu (`res/raw/ps5_home.m4a`).
- **SST** (Sony's system typeface): the theme's lettering (`assets/ps5/fonts`).
- **Art pack** (`assets/ps5/art`, made by `tools/ps5/make_art.py`): each app's icon from its Google Play
  listing, and wordmarks from Wikimedia Commons (Fandango at Home, Prime Video, Apple TV, Paramount+,
  Disney+, ESPN, YouTube Music, Google TV, YouTube, Hulu, NBA, NBC Sports, Peacock, HBO Max), some
  recoloured white to read on a dark backdrop. All are trademarks of their owners.
