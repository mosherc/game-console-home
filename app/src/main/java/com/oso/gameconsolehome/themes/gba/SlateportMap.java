package com.oso.gameconsolehome.themes.gba;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Canonical ROM-accurate tile collision grids (derived from pret/pokeemerald map.bin layouts),
 * warp doors, escalators, interactive signs, and patrolling NPCs for Slateport City, Route 109
 * Seashore Beach, Pokemon Center 1F/2F, PokeMart, Seashore House, Oceanic Museum 1F, and
 * Slateport Harbor.
 *
 * <p>Grid legend: '.' walkable ground, 's' walkable beach sand (footprints), 'f' walkable swaying
 * flowers, '~' animated ocean water, 'D' door/warp, 'S' interactive sign/shelf, '#' solid.
 */
final class SlateportMap {
    static final int DIR_DOWN = 0, DIR_UP = 1, DIR_LEFT = 2, DIR_RIGHT = 3;
    static final int[] DX = {0, 0, -1, 1};
    static final int[] DY = {1, -1, 0, 0};

    enum MapId {
        EXT("gba/emerald/slateport_ext.png", "gba/emerald/slateport_ext_over.png", "SLATEPORT CITY", 40, 88, EXT_GRID),
        PC("gba/emerald/pokecenter.png", "gba/emerald/pokecenter_over.png", "POKEMON CENTER 1F", 14, 9, PC1_GRID),
        PC2("gba/emerald/pokecenter_2f.png", "gba/emerald/pokecenter_2f_over.png", "POKEMON CENTER 2F", 14, 10, PC2_GRID),
        MART("gba/emerald/pokemart.png", "gba/emerald/pokemart_over.png", "POKE MART", 11, 8, MART_GRID),
        SHOUSE("gba/emerald/seashore_house.png", "gba/emerald/seashore_house_over.png", "SEASHORE HOUSE", 15, 10, SH_GRID),
        MUSEUM("gba/emerald/oceanic_museum.png", "gba/emerald/oceanic_museum_over.png", "OCEANIC MUSEUM 1F", 20, 9, MUSEUM_GRID),
        HARBOR("gba/emerald/slateport_harbor.png", "gba/emerald/slateport_harbor_over.png", "SLATEPORT HARBOR", 24, 15, HARBOR_GRID);

        final String assetPath;
        final String overAssetPath;
        final String bannerTitle;
        final int cols, rows;
        final String[] grid;

        MapId(String assetPath, String overAssetPath, String bannerTitle, int cols, int rows, String[] grid) {
            this.assetPath = assetPath;
            this.overAssetPath = overAssetPath;
            this.bannerTitle = bannerTitle;
            this.cols = cols;
            this.rows = rows;
            this.grid = grid;
        }
    }

    enum Role {
        APPS, GAMES, MEDIA, INPUTS, THEMES, SETTINGS,
        CENTER_NURSE, MART_CLERK, MARKET_GREETER, UTILITIES, FLAVOR,
        BIKE, TOGGLE_TRAINER, TOGGLE_SHELL, CYCLE_TIME
    }

    static final class Npc {
        final MapId map;
        int x, y;
        final int spriteRow;
        int dir;
        final Role role;
        final String tag;
        final String name;
        final String greeting;

        final boolean patrols;
        final int minX, minY, maxX, maxY;
        int moveFromX, moveFromY;
        long moveStartMs;
        boolean moving;
        int stepCount;
        long nextMoveMs;

        Npc(MapId map, int x, int y, int spriteRow, int dir, Role role, String tag, String name, String greeting) {
            this(map, x, y, spriteRow, dir, role, tag, name, greeting, false, x, y, x, y);
        }

        Npc(MapId map, int x, int y, int spriteRow, int dir, Role role, String tag, String name,
            String greeting, int minX, int minY, int maxX, int maxY) {
            this(map, x, y, spriteRow, dir, role, tag, name, greeting, true, minX, minY, maxX, maxY);
        }

        private Npc(MapId map, int x, int y, int spriteRow, int dir, Role role, String tag, String name,
                    String greeting, boolean patrols, int minX, int minY, int maxX, int maxY) {
            this.map = map;
            this.x = x;
            this.y = y;
            this.moveFromX = x;
            this.moveFromY = y;
            this.spriteRow = spriteRow;
            this.dir = dir;
            this.role = role;
            this.tag = tag;
            this.name = name;
            this.greeting = greeting;
            this.patrols = patrols;
            this.minX = minX;
            this.minY = minY;
            this.maxX = maxX;
            this.maxY = maxY;
        }
    }

    static final class Warp {
        final MapId dstMap;
        final int dstX, dstY, dstDir;

        Warp(MapId dstMap, int dstX, int dstY, int dstDir) {
            this.dstMap = dstMap;
            this.dstX = dstX;
            this.dstY = dstY;
            this.dstDir = dstDir;
        }
    }

    static final class Sign {
        final String text;
        final Role actionRole;

        Sign(String text, Role actionRole) {
            this.text = text;
            this.actionRole = actionRole;
        }
    }

    static final String[] EXT_GRID = {
        "###############.....#################~~~", //  0
        "################....#################~~~", //  1
        "################.....################~~~", //  2
        "################.....################~~~", //  3
        "################.....################~~~", //  4
        "################.....################~##", //  5
        "##############.#.....#.#################", //  6
        "#############..#.....#..##############~~", //  7
        "################.....################~~~", //  8
        "####....#####...#...#....############~~~", //  9
        "####...#######...........#######~~~~~~~~", // 10
        "~###...#######...........#######~~~~~~~~", // 11
        "~###...###S###..........S###D###.#~~~~~~", // 12
        "~###...S..............................#~", // 13
        "~~##..................................#~", // 14
        "~~##..................................##", // 15
        "~~##............................########", // 16
        "~~######..........####..........#######~", // 17
        "~#.#####..........#####..############~~~", // 18
        "~#.##S##S.........#D######~~~~~~~##~~~~~", // 19
        "~#.#..................##~~~~~~~~~~##~~~~", // 20
        "####..................##~~~~~~~~~~##~~~~", // 21
        "##..............S.....##~############~~~", // 22
        "#######...............####..######..##~~", // 23
        "#######.....####......####..######..##~~", // 24
        "#######.....####......####.########.##~~", // 25
        "####S##.S...#D##......###.S###DD###.##~~", // 26
        "##..................................##~~", // 27
        "##..................................##~~", // 28
        "##....................###...........##~~", // 29
        "##....................################~~", // 30
        "##f.f.f.......f.......##~#############~~", // 31
        "#########...###f......##########~~~~~~~~", // 32
        "##..#........##.......#.########.......#", // 33
        "##..###.....#.#f......##########.#...#.#", // 34
        "##.####....##.#......###################", // 35
        "##.#####..###.#f.....###########~###~~~~", // 36
        "##.####.....#.#.........##.#####~######~", // 37
        "##..##....###.#f.......S##S############~", // 38
        "##..##...##.#.#..................#######", // 39
        "##............#f......................##", // 40
        "##.....##.....#.......................##", // 41
        "##.....#......#f....##########...#######", // 42
        "#####.##..#####.....##########..########", // 43
        "##.#........###f....#S########..#####~~#", // 44
        "##.....#......#.................#####~~~", // 45
        "##.....##.....#f................#####~~~", // 46
        "####..###.#..##.....##############~~~~~~", // 47
        "###..........##f....##############~###~~", // 48
        "##............#.....##~~~~~~~~~~~~~###~~", // 49
        "##......#.....#f....##~~~~~############~", // 50
        "#####.#.#.#.##S.....########.........##~", // 51
        "##.#.................................##~", // 52
        "##.##...........................##...##~", // 53
        "##....#######.......#########...#S...###", // 54
        "##....####..........#sssssss#........#s#", // 55
        "##########..........#sssssss####..####s#", // 56
        "~~####ss#########...#ssssssssss#..#s####", // 57
        "~#######ssssssss#...#ssssssssss#..#s###~", // 58
        "~##~~~~#ssssssssssssssssssssssssssss#~##", // 59
        "##~~~~~#ssssssssssssssssssssssssssss#~##", // 60
        "##~~~~~#ssssssssssssssssssssssssssss#~##", // 61
        "~##~~~~##s.....ssssssssssssssssssss##~##", // 62
        "~##~~~~~#s#####ssssssssssssssssssss#~~##", // 63
        "~~##~~~~#s#####ssssssssssssssssssss#~~##", // 64
        "~~##~~~~#s##D##Ssssssssssssssssssss#~~##", // 65
        "~~##~~~~#sssssssssssssssssssssssss##~~##", // 66
        "~~##~~~~#sssssssssssssssssssssssss#~~##~", // 67
        "~##~~~~~#sssssssssssssssssssssssss#~~##~", // 68
        "~##~~~~~#.sssssss#sssss##sssssssss#~##~~", // 69
        "~~~##~~~#.ssss##s#sssss##ssssSs.s##~####", // 70
        "~~~##~~~#.ssss##sssssssssssssss.s#~~~~##", // 71
        "~~~~##~~##ss#ssssssssssssssssss.s#~~~##~", // 72
        "~~####~~~#ss#ssssssssssssssssssss#~~~##~", // 73
        "~~###~~~~##sssssssss####ssssssss##~~~~##", // 74
        "~~###~~~~~#sssssss#s####sssss.ss#~~~~~##", // 75
        "~~~~##~~~~#sssssss#ssssssssss.ss#~~~~##~", // 76
        "~~~~##~~~~###ssssssssssssssss.###~~~~##~", // 77
        "~~~##~~~~~~##sss##sssss#ssssss#~~~~~##~~", // 78
        "~~~##~~~~~~##sss##sssss#ss.ss##~~~~~##~~", // 79
        "~~~##~~~~~~~#sssssssssssss.ss#~~~~~~~##~", // 80
        "~~~####~~~~~####ssssssssss.###~~~~~~~##~", // 81
        "~~~~~##~~~~~~~~#sssssssssss#~~~~~~~~~###", // 82
        "~~~~~~##~~~~~~~#sssssssss###~~~~~~~~##.#", // 83
        "~~~~~~##~~~~~~~####ssss###~~~~~~~~~~#.##", // 84
        "~~~~~##~~~~~~~~~~~######~~~~~~~~~~~~#.#~", // 85
        "~~~~~##~~~~~~~~~~~~~~~~~~~~~~~~~~~#####~", // 86
        "~~~~###~~~~~~~~~~~~~~~~~~~~~~~~~~~##~~~~", // 87
    };

    static final String[] PC1_GRID = {
        "##############", //  0
        "##########S###", //  1
        "....###.##....", //  2
        "....######....", //  3
        "..............", //  4
        "..............", //  5
        "#D.........##.", //  6
        "...........##.", //  7
        "#.....DD.....#", //  8
    };

    static final String[] PC2_GRID = {
        "##############", //  0
        "##############", //  1
        "...#....#...#.", //  2
        "#############.", //  3
        "........#...#.", //  4
        "..............", //  5
        "#D............", //  6
        "..............", //  7
        "..............", //  8
        "#....##..##..#", //  9
    };

    static final String[] MART_GRID = {
        "###########", //  0
        "######SSSS#", //  1
        "..#........", //  2
        "..#.......#", //  3
        "###...##..#", //  4
        "......SS..S", //  5
        "......SS..S", //  6
        "...DD......", //  7
    };

    static final String[] SH_GRID = {
        "###############", //  0
        "###############", //  1
        ".SS....#....SS.", //  2
        "...............", //  3
        "##.###..###..##", //  4
        "...............", //  5
        "##.###..###..##", //  6
        "...............", //  7
        "##...........##", //  8
        "......DD.......", //  9
    };

    static final String[] MUSEUM_GRID = {
        "####################", //  0
        "######.#############", //  1
        "....................", //  2
        "....................", //  3
        "..S............S..S.", //  4
        "....................", //  5
        ".....####..####.....", //  6
        "..S..#..#..#..#...S.", //  7
        ".....#..#DD#..#.....", //  8
    };

    static final String[] HARBOR_GRID = {
        "########################", //  0
        "########################", //  1
        "########################", //  2
        "########################", //  3
        "...#####################", //  4
        "...#####################", //  5
        "...#####################", //  6
        "...#####################", //  7
        "...#####################", //  8
        "...#####################", //  9
        "...####..###############", // 10
        ".................#######", // 11
        ".................#######", // 12
        ".................#######", // 13
        "...........DD....#######", // 14
    };

    final List<Npc> npcs = new ArrayList<>();
    private final Map<Long, Warp> warps = new HashMap<>();
    private final Map<Long, Sign> signs = new HashMap<>();
    private final Random rng = new Random(1989L);

    SlateportMap() {
        initWarps();
        initSigns();
        initNpcs();
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < npcs.size(); i++) {
            npcs.get(i).nextMoveMs = now + 700L + (i % 7) * 320L;
        }
    }

    private void initWarps() {
        // Pokemon Center 1F & 2F (including Escalator!)
        putWarp(MapId.EXT, 19, 19, new Warp(MapId.PC, 7, 7, DIR_UP));
        putWarp(MapId.PC, 6, 8, new Warp(MapId.EXT, 19, 20, DIR_DOWN));
        putWarp(MapId.PC, 7, 8, new Warp(MapId.EXT, 19, 20, DIR_DOWN));
        putWarp(MapId.PC, 1, 6, new Warp(MapId.PC2, 2, 6, DIR_RIGHT));
        putWarp(MapId.PC2, 1, 6, new Warp(MapId.PC, 2, 6, DIR_RIGHT));

        // Official PokeMart
        putWarp(MapId.EXT, 13, 26, new Warp(MapId.MART, 3, 6, DIR_UP));
        putWarp(MapId.MART, 3, 7, new Warp(MapId.EXT, 13, 27, DIR_DOWN));
        putWarp(MapId.MART, 4, 7, new Warp(MapId.EXT, 13, 27, DIR_DOWN));

        // Route 109 Seashore House
        putWarp(MapId.EXT, 12, 65, new Warp(MapId.SHOUSE, 7, 8, DIR_UP));
        putWarp(MapId.SHOUSE, 6, 9, new Warp(MapId.EXT, 12, 66, DIR_DOWN));
        putWarp(MapId.SHOUSE, 7, 9, new Warp(MapId.EXT, 12, 66, DIR_DOWN));

        // Oceanic Museum 1F (double front doors!)
        putWarp(MapId.EXT, 30, 26, new Warp(MapId.MUSEUM, 9, 7, DIR_UP));
        putWarp(MapId.EXT, 31, 26, new Warp(MapId.MUSEUM, 10, 7, DIR_UP));
        putWarp(MapId.MUSEUM, 9, 8, new Warp(MapId.EXT, 30, 27, DIR_DOWN));
        putWarp(MapId.MUSEUM, 10, 8, new Warp(MapId.EXT, 31, 27, DIR_DOWN));

        // Slateport Harbor (with docked S.S. Tidal!)
        putWarp(MapId.EXT, 28, 12, new Warp(MapId.HARBOR, 11, 13, DIR_UP));
        putWarp(MapId.HARBOR, 11, 14, new Warp(MapId.EXT, 28, 13, DIR_DOWN));
        putWarp(MapId.HARBOR, 12, 14, new Warp(MapId.EXT, 28, 13, DIR_DOWN));
    }

    private void initSigns() {
        putSign(MapId.EXT, 7, 13, "SLATEPORT BATTLE TENT - Head inside for Games & Consoles!", Role.GAMES);
        putSign(MapId.EXT, 24, 12, "SLATEPORT HARBOR - S.S. Tidal docked inside! Step through the terminal door.", null);
        putSign(MapId.EXT, 8, 19, "NAME RATER'S HOUSE - Step to the door to switch between May and Brendan!", Role.TOGGLE_TRAINER);
        putSign(MapId.EXT, 8, 26, "POKEMON FAN CLUB - Toggle GBA Hardware Shell / Widescreen at the door!", Role.TOGGLE_SHELL);
        putSign(MapId.EXT, 16, 22, "SLATEPORT CITY - The port where apps, games, and trainers meet.", null);
        putSign(MapId.EXT, 26, 26, "OCEANIC MUSEUM - Now open! Step inside to view marine exhibits and Themes.", null);
        putSign(MapId.EXT, 14, 51, "SLATEPORT MARKET - Browse Apps, Games, Media, Inputs, Themes & Settings!", null);
        putSign(MapId.EXT, 23, 38, "STERN'S SHIPYARD - Step to the door to cycle Hoenn Sky Lighting!", Role.CYCLE_TIME);
        putSign(MapId.EXT, 33, 54, "SLATEPORT LIGHTHOUSE - Watch for Mr. Briney's boat across Route 109!", null);
        putSign(MapId.EXT, 15, 65, "SEASHORE HOUSE - Warm drinks, cool games, and ocean breezes!", null);
        putSign(MapId.EXT, 29, 70, "ROUTE 109 BEACH - Leave footprints in the sand or ride your Mach Bike!", Role.BIKE);

        // Specialty interactive exterior doors
        putSign(MapId.EXT, 10, 12, "SLATEPORT BATTLE TENT! Opening your Games & Consoles catalog...", Role.GAMES);
        putSign(MapId.EXT, 5, 19, "NAME RATER'S HOUSE! Switching active Hoenn trainer (May / Brendan)...", Role.TOGGLE_TRAINER);
        putSign(MapId.EXT, 4, 26, "POKEMON FAN CLUB! Toggling Game Boy Advance Shell / Widescreen...", Role.TOGGLE_SHELL);
        putSign(MapId.EXT, 26, 38, "STERN'S SHIPYARD! Cycling Hoenn sky lighting (Day / Auto / Sunset / Night)...", Role.CYCLE_TIME);
        putSign(MapId.EXT, 21, 44, "RYDEL'S SATELLITE BIKE STAND! Hopping on or folding away your Mach Bike...", Role.BIKE);

        // Interiors
        putSign(MapId.PC, 10, 1, "Booted up SOMEONE'S PC! Opening TV Settings...", Role.SETTINGS);
        for (int rx : new int[]{6, 7, 8, 9}) {
            putSign(MapId.MART, rx, 1, "Freshly stocked shelves full of TV Apps & Games!", Role.APPS);
        }
        for (int rx : new int[]{6, 7, 10}) {
            putSign(MapId.MART, rx, 5, "Streaming Media, Retro Emulators, and Live TV tools!", Role.MEDIA);
            putSign(MapId.MART, rx, 6, "PokeMart bargain aisle! Inspect Settings anytime.", Role.SETTINGS);
        }
        for (int sx : new int[]{1, 2, 12, 13}) {
            putSign(MapId.SHOUSE, sx, 2, "Souvenir floaties and Soda Pop! Need Media & Live TV?", Role.MEDIA);
        }
        // Oceanic Museum exhibits
        putSign(MapId.MUSEUM, 2, 4, "WATER COLUMN EXHIBIT - Seawater samples from Hoenn's deepest trenches!", null);
        putSign(MapId.MUSEUM, 2, 7, "ANCIENT FOSSIL DISPLAY - Preserved relics from the Hoenn seafloor.", null);
        putSign(MapId.MUSEUM, 15, 4, "S.S. TIDAL SCALE MODEL - Engineered right here at Stern's Shipyard!", Role.THEMES);
        putSign(MapId.MUSEUM, 18, 4, "SUBMARINE EXPLORER 1 - Built to explore Seafloor Cavern!", Role.MEDIA);
        putSign(MapId.MUSEUM, 18, 7, "OCEANIC MUSEUM GIFT DESK - Browse all your TV Apps!", Role.APPS);
    }

    private void initNpcs() {
        // Static Market Stall Vendors (100% verified ROM cobblestone!)
        npcs.add(new Npc(MapId.EXT, 6, 38, 2, DIR_RIGHT, Role.APPS, "APPS", "Market Merchant",
                "Welcome to the Apps Stall! Pick any installed app to launch."));
        npcs.add(new Npc(MapId.EXT, 11, 37, 3, DIR_LEFT, Role.GAMES, "GAMES", "Youngster",
                "Yo! Ready to play? Here are all your Games & Consoles!"));
        npcs.add(new Npc(MapId.EXT, 5, 43, 4, DIR_DOWN, Role.MEDIA, "MEDIA", "Media Vendor",
                "Looking for Live TV, streaming video, or music? Step right up!"));
        npcs.add(new Npc(MapId.EXT, 11, 44, 5, DIR_DOWN, Role.INPUTS, "INPUTS", "Sailor",
                "Ahoy! Need to switch HDMI or live hardware TV inputs?"));
        npcs.add(new Npc(MapId.EXT, 5, 47, 6, DIR_DOWN, Role.THEMES, "THEMES", "Style Coach",
                "Give your home screen a fresh coat of paint! Choose a console theme."));
        npcs.add(new Npc(MapId.EXT, 11, 47, 7, DIR_DOWN, Role.SETTINGS, "SETTINGS", "TV Tech",
                "Need Display, Wi-Fi, Audio, or Storage? I run the Settings bench."));
        npcs.add(new Npc(MapId.EXT, 8, 33, 8, DIR_UP, Role.MARKET_GREETER, null, "Market Lass",
                "Welcome to Slateport Market! Talk to any vendor or stroll out the south-east gate!",
                7, 33, 11, 34));
        npcs.add(new Npc(MapId.EXT, 5, 51, 9, DIR_DOWN, Role.UTILITIES, "MORE", "Archive Keeper",
                "Looking for hidden apps or want to replay the GBA startup? Let's check!"));

        // Walking Citizens around Slateport City
        npcs.add(new Npc(MapId.EXT, 17, 22, 17, DIR_DOWN, Role.FLAVOR, null, "Aroma Lady",
                "Step inside Oceanic Museum to the east or Slateport Harbor to the north!",
                10, 21, 20, 23));
        npcs.add(new Npc(MapId.EXT, 21, 27, 21, DIR_LEFT, Role.FLAVOR, null, "Museum Fan",
                "The Oceanic Museum is open! Go check out Capt. Stern's marine exhibits!",
                18, 25, 23, 29));
        npcs.add(new Npc(MapId.EXT, 29, 28, 15, DIR_DOWN, Role.FLAVOR, null, "Scientist",
                "Press Menu/Start to hop on the Mach Bike, switch Brendan/May, or toggle the GBA Shell!",
                25, 28, 34, 29));
        npcs.add(new Npc(MapId.EXT, 9, 28, 22, DIR_RIGHT, Role.FLAVOR, null, "Rich Boy",
                "The official PokeMart right there has all your apps ready to browse!",
                4, 28, 13, 29));
        npcs.add(new Npc(MapId.EXT, 18, 36, 16, DIR_UP, Role.FLAVOR, null, "Gentleman",
                "Both the north archway and the south-east gate lead into Slateport Market.",
                16, 31, 19, 46));
        npcs.add(new Npc(MapId.EXT, 17, 49, 23, DIR_LEFT, Role.FLAVOR, null, "Little Girl",
                "Race me down to Route 109 Beach! Watch the Wingulls and Mr. Briney's boat!",
                16, 48, 19, 55));
        npcs.add(new Npc(MapId.EXT, 26, 40, 20, DIR_DOWN, Role.FLAVOR, null, "Shipwright Sailor",
                "We just finished refitting the S.S. Tidal! Go see her docked inside Slateport Harbor!",
                23, 40, 31, 41));
        npcs.add(new Npc(MapId.EXT, 9, 46, 18, DIR_DOWN, Role.FLAVOR, null, "Market Shopper",
                "Every stall here launches apps and inputs straight from your TV.",
                7, 40, 9, 49));
        npcs.add(new Npc(MapId.EXT, 18, 13, 12, DIR_RIGHT, Role.FLAVOR, null, "Camper",
                "Route 110 Cycling Road is just north under that peach canopy!",
                14, 13, 23, 15));
        npcs.add(new Npc(MapId.EXT, 28, 52, 14, DIR_LEFT, Role.FLAVOR, null, "Pier Angler",
                "You can watch Mr. Briney's boat sailing past the Route 109 beach!",
                22, 51, 30, 53));

        // Walking Beachgoers on Route 109 & South Beach
        npcs.add(new Npc(MapId.EXT, 22, 60, 11, DIR_UP, Role.FLAVOR, null, "Tuber",
                "Yay! Look at the footprints in the sand when you run along Route 109!",
                17, 59, 28, 62));
        npcs.add(new Npc(MapId.EXT, 14, 68, 10, DIR_RIGHT, Role.FLAVOR, null, "Beach Tuber",
                "Have you visited the Seashore House right behind us?",
                11, 67, 19, 69));
        npcs.add(new Npc(MapId.EXT, 22, 70, 13, DIR_LEFT, Role.FLAVOR, null, "Picnicker",
                "Try Sunset mode from the Start Menu while standing here on Route 109 beach!",
                19, 68, 26, 72));
        npcs.add(new Npc(MapId.EXT, 29, 66, 19, DIR_DOWN, Role.FLAVOR, null, "Beach Hiker",
                "I hiked all the way down from Route 110 for the ocean breeze!",
                26, 62, 32, 68));
        npcs.add(new Npc(MapId.EXT, 18, 78, 14, DIR_UP, Role.FLAVOR, null, "Shore Fisherman",
                "Nothing beats listening to the waves crash along Hoenn's southern shore!",
                16, 76, 25, 80));

        // Interiors: Pokemon Center 1F & 2F
        npcs.add(new Npc(MapId.PC, 7, 2, 0, DIR_DOWN, Role.CENTER_NURSE, null, "Nurse Joy",
                "Welcome to the Pokemon Center! Restoring your team... Want to switch themes or replay the intro?"));
        npcs.add(new Npc(MapId.PC, 4, 6, 18, DIR_RIGHT, Role.FLAVOR, null, "Center Visitor",
                "Try taking the escalator on the left to check out the Union Room upstairs!",
                3, 5, 8, 7));

        npcs.add(new Npc(MapId.PC2, 2, 2, 6, DIR_DOWN, Role.SETTINGS, null, "Union Tech",
                "Welcome to the 2F Wireless Counter! Need to configure TV Settings?"));
        npcs.add(new Npc(MapId.PC2, 6, 2, 6, DIR_DOWN, Role.THEMES, null, "Link Attendant",
                "Ready to trade looks? Pick any console home screen theme!"));
        npcs.add(new Npc(MapId.PC2, 10, 2, 6, DIR_DOWN, Role.UTILITIES, null, "Record Host",
                "Check hidden apps, refresh your catalog, or replay the GBA boot intro!"));

        // Interior: Official PokeMart
        npcs.add(new Npc(MapId.MART, 1, 3, 1, DIR_RIGHT, Role.MART_CLERK, null, "Mart Clerk",
                "Welcome to the Poke Mart! Browse all your TV Apps, Games, or Inputs?"));
        npcs.add(new Npc(MapId.MART, 8, 5, 17, DIR_LEFT, Role.FLAVOR, null, "Mart Shopper",
                "Oh cool, the shelves here actually link straight to Android TV categories!",
                8, 3, 9, 6));

        // Interior: Route 109 Seashore House
        npcs.add(new Npc(MapId.SHOUSE, 8, 2, 5, DIR_DOWN, Role.APPS, null, "Seashore Master",
                "Step right up to the Seashore House! Browse all TV Apps or Media!"));
        npcs.add(new Npc(MapId.SHOUSE, 6, 5, 11, DIR_RIGHT, Role.GAMES, null, "Beach Kid",
                "After beating Trainers on the beach, let's play some Games!",
                2, 5, 11, 5));

        // Interior: Oceanic Museum 1F (20x9)
        npcs.add(new Npc(MapId.MUSEUM, 10, 3, 15, DIR_DOWN, Role.THEMES, null, "Capt. Stern",
                "Welcome to the Oceanic Museum! Care to explore our exhibits or switch console themes?"));
        npcs.add(new Npc(MapId.MUSEUM, 7, 7, 1, DIR_RIGHT, Role.MEDIA, null, "Museum Guide",
                "Enjoy the marine gallery! Want to tune into Media & Live TV?"));
        npcs.add(new Npc(MapId.MUSEUM, 14, 5, 21, DIR_LEFT, Role.FLAVOR, null, "Visitor",
                "That scale model of the S.S. Tidal is incredible!",
                11, 3, 14, 5));

        // Interior: Slateport Harbor (24x15)
        npcs.add(new Npc(MapId.HARBOR, 8, 11, 5, DIR_DOWN, Role.INPUTS, null, "Harbor Captain",
                "Ahoy! The S.S. Tidal is docked and ready! Need to switch HDMI or TV Inputs?"));
        npcs.add(new Npc(MapId.HARBOR, 14, 12, 20, DIR_LEFT, Role.BIKE, null, "Dock Sailor",
                "Want a Mach Bike to zip through Slateport with Hoenn Cycling music? Step outside to ride!",
                12, 11, 15, 13));
    }

    private void putWarp(MapId m, int x, int y, Warp w) {
        warps.put(key(m, x, y), w);
    }

    private void putSign(MapId m, int x, int y, String text, Role role) {
        signs.put(key(m, x, y), new Sign(text, role));
    }

    private static long key(MapId m, int x, int y) {
        return (((long) m.ordinal()) << 24) | ((y & 0xFFFL) << 12) | (x & 0xFFFL);
    }

    char tileAt(MapId m, int x, int y) {
        if (x < 0 || y < 0 || x >= m.cols || y >= m.rows) return '#';
        return m.grid[y].charAt(x);
    }

    boolean isWater(MapId m, int x, int y) {
        return tileAt(m, x, y) == '~';
    }

    boolean isSand(MapId m, int x, int y) {
        return tileAt(m, x, y) == 's';
    }

    boolean isFlower(MapId m, int x, int y) {
        return tileAt(m, x, y) == 'f';
    }

    boolean isWalkable(MapId m, int x, int y) {
        char ch = tileAt(m, x, y);
        if (ch != '.' && ch != 's' && ch != 'f' && ch != 'D') return false;
        return occupiesTileNpc(m, x, y) == null;
    }

    Npc occupiesTileNpc(MapId m, int x, int y) {
        for (int i = 0; i < npcs.size(); i++) {
            Npc n = npcs.get(i);
            if (n.map != m) continue;
            if ((n.x == x && n.y == y) || (n.moving && n.moveFromX == x && n.moveFromY == y)) {
                return n;
            }
        }
        return null;
    }

    boolean stepNpcs(MapId curMap, int playerX, int playerY, int moveFromX, int moveFromY, boolean playerMoving,
                     long now, long stepMs, boolean paused) {
        boolean anyMoving = false;
        for (int i = 0; i < npcs.size(); i++) {
            Npc n = npcs.get(i);
            if (n.map != curMap || !n.patrols) continue;
            if (n.moving) {
                if (now - n.moveStartMs >= stepMs) {
                    n.moving = false;
                    n.moveFromX = n.x;
                    n.moveFromY = n.y;
                    n.nextMoveMs = now + 900L + rng.nextInt(1900);
                } else {
                    anyMoving = true;
                }
            } else if (!paused && now >= n.nextMoveMs) {
                int dir = rng.nextInt(4);
                int nx = n.x + DX[dir];
                int ny = n.y + DY[dir];
                boolean insidePatrol = nx >= n.minX && nx <= n.maxX && ny >= n.minY && ny <= n.maxY;
                boolean hitsPlayer = (nx == playerX && ny == playerY)
                        || (playerMoving && nx == moveFromX && ny == moveFromY);
                char ch = tileAt(curMap, nx, ny);
                if (insidePatrol && !hitsPlayer && (ch == '.' || ch == 's' || ch == 'f')
                        && occupiesTileNpc(curMap, nx, ny) == null) {
                    n.dir = dir;
                    n.moveFromX = n.x;
                    n.moveFromY = n.y;
                    n.x = nx;
                    n.y = ny;
                    n.moving = true;
                    n.stepCount++;
                    n.moveStartMs = now;
                    anyMoving = true;
                } else {
                    n.dir = dir;
                    n.nextMoveMs = now + 700L + rng.nextInt(1200);
                }
            }
        }
        return anyMoving;
    }

    Npc interactNpc(MapId m, int px, int py, int dir) {
        int tx = px + DX[dir], ty = py + DY[dir];
        Npc n = occupiesTileNpc(m, tx, ty);
        if (n != null) return n;
        if (tileAt(m, tx, ty) == '#' && (m == MapId.PC || m == MapId.PC2 || m == MapId.MART || m == MapId.MUSEUM)) {
            return occupiesTileNpc(m, tx + DX[dir], ty + DY[dir]);
        }
        return null;
    }

    Warp warpAt(MapId m, int x, int y) {
        return warps.get(key(m, x, y));
    }

    Sign signAt(MapId m, int x, int y) {
        return signs.get(key(m, x, y));
    }
}
