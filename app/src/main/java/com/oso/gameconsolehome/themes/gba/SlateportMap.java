package com.oso.gameconsolehome.themes.gba;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tile collision grids, warp doors, escalators, interactive signs, and patrolling NPCs for
 * Slateport City, Route 109 Seashore Beach, Pokemon Center 1F/2F, official PokeMart, and
 * Seashore House.
 */
final class SlateportMap {
    static final int DIR_DOWN = 0, DIR_UP = 1, DIR_LEFT = 2, DIR_RIGHT = 3;
    static final int[] DX = {0, 0, -1, 1};
    static final int[] DY = {1, -1, 0, 0};

    enum MapId {
        EXT("gba/emerald/slateport_ext.png", "SLATEPORT & RT 109", 40, 86, EXT_GRID),
        PC("gba/emerald/pokecenter.png", "POKEMON CENTER 1F", 14, 9, PC1_GRID),
        PC2("gba/emerald/pokecenter_2f.png", "POKEMON CENTER 2F", 14, 9, PC2_GRID),
        MART("gba/emerald/pokemart.png", "POKE MART", 11, 8, MART_GRID),
        SHOUSE("gba/emerald/seashore_house.png", "SEASHORE HOUSE", 15, 10, SH_GRID);

        final String assetPath;
        final String bannerTitle;
        final int cols, rows;
        final String[] grid;

        MapId(String assetPath, String bannerTitle, int cols, int rows, String[] grid) {
            this.assetPath = assetPath;
            this.bannerTitle = bannerTitle;
            this.cols = cols;
            this.rows = rows;
            this.grid = grid;
        }
    }

    enum Role {
        APPS, GAMES, MEDIA, INPUTS, THEMES, SETTINGS,
        CENTER_NURSE, MART_CLERK, MARKET_GREETER, UTILITIES, FLAVOR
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

        // Optional patrol bounds [minX..maxX, minY..maxY]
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
        "################.....###################",
        "################.....###################",
        "################.....###################",
        "################.....###################",
        "################.....###################",
        "################.....###################",
        "################.....###################",
        "################.....###################",
        "################.....###################",
        "####....#####....#..#....###############",
        "####...#######...........###############",
        "####...#######...........###############",
        "####...###D###..........S###D###########",
        "####...S............................####",
        "####................................####",
        "####................................####",
        "########..........####.#################",
        "########..........######################",
        "########..........######################",
        "#####D##S.........#D####################",
        "####..................##################",
        "####..................##################",
        "###.............S.....##################",
        "#######...............####..######..####",
        "#######.....####......####..######..####",
        "#######.....####......####.########.####",
        "#######.S...#D##......####S########.####",
        "####D##.....................##DD##..####",
        "###.................................####",
        "###...................####..........####",
        "###...................##################",
        "###...................###............###",
        "#########...###.......#.########...#####",
        "##............#.......#.########...#####",
        "##............#.......##################",
        "##...##.......#.........########...#####",
        "##.#####...##.#......###########...#####",
        "##.####....##.#......###########...#####",
        "##..##.....##.#.........################",
        "##..##......#.#........S##D#####...#####",
        "##............#.................########",
        "#######...#####.....##########..########",
        "#######...#####.....##########.....#####",
        "#####.#...#####.....##########..########",
        "##.#........#.#.....##########..########",
        "#######...#####.....#D########..########",
        "#######...#####.................########",
        "###...#...#..##.....####################",
        "##............#......###################",
        "#######...#####......###################",
        "#######...#####......#......############",
        "#####.#...#.##S......########........###",
        "##.#............................##...###",
        "##.##...........................##...###",
        "##......###.........#########...#S...###",
        "##.......###.#......#.......#........###",
        "########............#.......####..######",
        "#################...#..........#..######",
        "########........#...#..........#..#.####",
        "########............................####",
        "########..#####.....................####",
        "########..#####.....................####",
        "########..#####.....................####",
        "########..##D##S....................####",
        "#########.........#.....#..........#####",
        "#########.........................######",
        "##########.....#.#...#.#...#......######",
        "#########.........................######",
        "#########...#.#..............S...#######",
        "#########........................#######",
        "#########.......................########",
        "##########......................########",
        "##########......#.#.....#.......########",
        "##########.....................#########",
        "###########..#.##...#......#...#########",
        "############..................##########",
        "############.................###########",
        "#############...............############",
        "##############.............#############",
        "##############.............#############",
        "################...........#############",
        "################...........#############",
        "#################.........##############",
        "###################.....################",
        "########################################",
        "########################################",
    };

    static final String[] PC1_GRID = {
        "##############",
        "##############",
        "#######.##S..#",
        "###.######....",
        "..............",
        "##............",
        "#D.........##.",
        "##.........##.",
        "######DD######",
    };

    static final String[] PC2_GRID = {
        "##############",
        "##############",
        "##S.#..#..#..#",
        "...###########",
        "...#..#..#..#.",
        "##............",
        "#D............",
        "...##########.",
        "..............",
    };

    static final String[] MART_GRID = {
        "###########",
        "###########",
        "..#...SSSS#",
        "..#.......#",
        "###...##..#",
        "......SS..S",
        "......SS..S",
        "#..DD.....#",
    };

    static final String[] SH_GRID = {
        "###############",
        "###############",
        "#SS...##....SS#",
        "...............",
        "##.###..###..##",
        "...............",
        "##.###..###..##",
        "...............",
        "##...........##",
        "######DD#######",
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
        putWarp(MapId.EXT, 12, 63, new Warp(MapId.SHOUSE, 7, 8, DIR_UP));
        putWarp(MapId.SHOUSE, 6, 9, new Warp(MapId.EXT, 12, 64, DIR_DOWN));
        putWarp(MapId.SHOUSE, 7, 9, new Warp(MapId.EXT, 12, 64, DIR_DOWN));
    }

    private void initSigns() {
        putSign(MapId.EXT, 7, 13, "SLATEPORT BATTLE TENT - Locked for TV setup today.", null);
        putSign(MapId.EXT, 24, 12, "SLATEPORT HARBOR - Ferry docked for the Battle Frontier.", null);
        putSign(MapId.EXT, 8, 19, "NAME RATER'S HOUSE - Your Android TV is named perfection.", null);
        putSign(MapId.EXT, 8, 26, "POKEMON FAN CLUB - Press Menu or Back anytime for the Start Menu!", null);
        putSign(MapId.EXT, 16, 22, "SLATEPORT CITY - The port where apps, games, and trainers meet.", null);
        putSign(MapId.EXT, 26, 26, "OCEANIC MUSEUM - Exhibit closed for renovations.", null);
        putSign(MapId.EXT, 14, 51, "SLATEPORT MARKET - Browse Apps, Games, Media, Inputs, Themes & Settings!", null);
        putSign(MapId.EXT, 23, 39, "STERN'S SHIPYARD - Ferry hull dry-docked.", null);
        putSign(MapId.EXT, 33, 54, "SLATEPORT LIGHTHOUSE - Guiding ships across Route 109.", null);
        putSign(MapId.EXT, 15, 63, "SEASHORE HOUSE - Warm drinks, cool games, and ocean breezes!", null);
        putSign(MapId.EXT, 29, 68, "ROUTE 109 BEACH - Walk north to Slateport City or visit Seashore House!", null);

        // Locked exterior doors
        putSign(MapId.EXT, 10, 12, "The Battle Tent door is locked. Check the Market South for Games!", null);
        putSign(MapId.EXT, 28, 12, "The Harbor terminal is locked.", null);
        putSign(MapId.EXT, 5, 19, "No one's home at the Name Rater's house.", null);
        putSign(MapId.EXT, 4, 27, "The Pokemon Fan Club is out on the beach.", null);
        putSign(MapId.EXT, 30, 27, "The Oceanic Museum doors are locked.", null);
        putSign(MapId.EXT, 31, 27, "The Oceanic Museum doors are locked.", null);
        putSign(MapId.EXT, 26, 39, "Stern's Shipyard is locked.", null);
        putSign(MapId.EXT, 21, 45, "The Dock House door is locked.", null);

        // Interiors
        putSign(MapId.PC, 10, 2, "MAY booted up SOMEONE'S PC! Opening TV Settings...", Role.SETTINGS);
        putSign(MapId.PC2, 2, 2, "MAY checked the UNION ROOM PC! Opening Installed Apps...", Role.APPS);
        for (int rx : new int[]{6, 7, 8, 9}) {
            putSign(MapId.MART, rx, 2, "Freshly stocked shelves full of TV Apps & Games!", Role.APPS);
        }
        for (int rx : new int[]{6, 7, 10}) {
            putSign(MapId.MART, rx, 5, "Streaming Media, Retro Emulators, and Live TV tools!", Role.MEDIA);
            putSign(MapId.MART, rx, 6, "PokeMart bargain aisle! Inspect Settings anytime.", Role.SETTINGS);
        }
        for (int sx : new int[]{1, 2, 12, 13}) {
            putSign(MapId.SHOUSE, sx, 2, "Souvenir floaties and Soda Pop! Need Media & Live TV?", Role.MEDIA);
        }
    }

    private void initNpcs() {
        // Static Market Stall Vendors (100% clear open cobblestone!)
        npcs.add(new Npc(MapId.EXT, 7, 38, 2, DIR_RIGHT, Role.APPS, "APPS", "Market Merchant",
                "Welcome to the Apps Stall! Pick any installed app to launch."));
        npcs.add(new Npc(MapId.EXT, 10, 38, 3, DIR_LEFT, Role.GAMES, "GAMES", "Youngster",
                "Yo! Ready to play? Here are all your Games & Consoles!"));
        npcs.add(new Npc(MapId.EXT, 5, 43, 4, DIR_DOWN, Role.MEDIA, "MEDIA", "Media Vendor",
                "Looking for Live TV, streaming video, or music? Step right up!"));
        npcs.add(new Npc(MapId.EXT, 10, 44, 5, DIR_LEFT, Role.INPUTS, "INPUTS", "Sailor",
                "Ahoy! Need to switch HDMI or live hardware TV inputs?"));
        npcs.add(new Npc(MapId.EXT, 5, 47, 6, DIR_RIGHT, Role.THEMES, "THEMES", "Style Coach",
                "Give your home screen a fresh coat of paint! Choose a console theme."));
        npcs.add(new Npc(MapId.EXT, 11, 47, 7, DIR_LEFT, Role.SETTINGS, "SETTINGS", "TV Tech",
                "Need Display, Wi-Fi, Audio, or Storage? I run the Settings bench."));
        npcs.add(new Npc(MapId.EXT, 8, 33, 8, DIR_UP, Role.MARKET_GREETER, null, "Market Lass",
                "Welcome to Slateport Market! Talk to any vendor or stroll out the south-east gate!",
                7, 33, 11, 34));
        npcs.add(new Npc(MapId.EXT, 5, 51, 9, DIR_DOWN, Role.UTILITIES, "MORE", "Archive Keeper",
                "Looking for hidden apps or want to replay the GBA startup? Let's check!"));

        // Walking Citizens around Slateport City
        npcs.add(new Npc(MapId.EXT, 17, 22, 17, DIR_DOWN, Role.FLAVOR, null, "Aroma Lady",
                "Try walking north under the canopy or stepping inside the PokeCenter!",
                10, 21, 20, 23));
        npcs.add(new Npc(MapId.EXT, 21, 27, 21, DIR_LEFT, Role.FLAVOR, null, "Museum Fan",
                "The PokeCenter escalator upstairs leads to the Union Room shortcuts!",
                18, 25, 23, 29));
        npcs.add(new Npc(MapId.EXT, 29, 28, 15, DIR_DOWN, Role.FLAVOR, null, "Scientist",
                "I'm researching console emulation on Android TV. Check Games at the Market!",
                25, 28, 34, 29));
        npcs.add(new Npc(MapId.EXT, 9, 28, 22, DIR_RIGHT, Role.FLAVOR, null, "Rich Boy",
                "The official PokeMart right there has all your apps ready to browse!",
                4, 28, 13, 29));
        npcs.add(new Npc(MapId.EXT, 18, 36, 16, DIR_UP, Role.FLAVOR, null, "Gentleman",
                "Both the north archway and the south-east gate lead into Slateport Market.",
                16, 31, 19, 46));
        npcs.add(new Npc(MapId.EXT, 17, 49, 23, DIR_LEFT, Role.FLAVOR, null, "Little Girl",
                "Race me down the stairs to Route 109 Beach!",
                16, 48, 19, 55));
        npcs.add(new Npc(MapId.EXT, 26, 40, 20, DIR_DOWN, Role.FLAVOR, null, "Shipwright Sailor",
                "Checking the hull at Stern's Shipyard. Everything is shipshape!",
                23, 40, 31, 41));
        npcs.add(new Npc(MapId.EXT, 8, 46, 18, DIR_DOWN, Role.FLAVOR, null, "Market Shopper",
                "Every stall here launches apps and inputs straight from your TV.",
                8, 39, 9, 52));
        npcs.add(new Npc(MapId.EXT, 18, 13, 12, DIR_RIGHT, Role.FLAVOR, null, "Camper",
                "Route 110 Cycling Road is just north under that peach canopy!",
                14, 13, 23, 15));
        npcs.add(new Npc(MapId.EXT, 28, 52, 14, DIR_LEFT, Role.FLAVOR, null, "Pier Angler",
                "You can see the Route 109 beach umbrellas from the Lighthouse steps.",
                22, 51, 30, 53));

        // Walking Beachgoers on Route 109 & South Beach
        npcs.add(new Npc(MapId.EXT, 22, 58, 11, DIR_UP, Role.FLAVOR, null, "Tuber",
                "Yay! My yellow floatie is ready for Route 109!",
                17, 57, 28, 60));
        npcs.add(new Npc(MapId.EXT, 14, 66, 10, DIR_RIGHT, Role.FLAVOR, null, "Beach Tuber",
                "Have you visited the Seashore House right behind us?",
                11, 66, 19, 68));
        npcs.add(new Npc(MapId.EXT, 22, 68, 13, DIR_LEFT, Role.FLAVOR, null, "Picnicker",
                "Sitting under the Route 109 umbrellas is the best way to relax!",
                19, 66, 26, 71));
        npcs.add(new Npc(MapId.EXT, 29, 64, 19, DIR_DOWN, Role.FLAVOR, null, "Beach Hiker",
                "I hiked all the way down from Route 110 for the ocean breeze!",
                26, 60, 32, 66));
        npcs.add(new Npc(MapId.EXT, 18, 76, 14, DIR_UP, Role.FLAVOR, null, "Shore Fisherman",
                "Nothing bites better on TV than clean pixel art!",
                16, 74, 25, 78));

        // Interiors: Pokemon Center 1F & 2F
        npcs.add(new Npc(MapId.PC, 7, 2, 0, DIR_DOWN, Role.CENTER_NURSE, null, "Nurse Joy",
                "Welcome to the Pokemon Center! Want to switch themes, show hidden apps, or replay the intro?"));
        npcs.add(new Npc(MapId.PC, 4, 6, 18, DIR_RIGHT, Role.FLAVOR, null, "Center Visitor",
                "Try taking the escalator on the left to check out the Union Room upstairs!",
                3, 5, 8, 7));

        npcs.add(new Npc(MapId.PC2, 5, 2, 6, DIR_DOWN, Role.SETTINGS, null, "Union Tech",
                "Welcome to the 2F Wireless Counter! Need to configure TV Settings?"));
        npcs.add(new Npc(MapId.PC2, 8, 2, 6, DIR_DOWN, Role.THEMES, null, "Link Attendant",
                "Ready to trade looks? Pick any console home screen theme!"));
        npcs.add(new Npc(MapId.PC2, 11, 2, 6, DIR_DOWN, Role.UTILITIES, null, "Record Host",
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

    boolean isWalkable(MapId m, int x, int y) {
        char ch = tileAt(m, x, y);
        if (ch != '.' && ch != 'D') return false;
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

    /** Advances patrolling NPCs smoothly and picks occasional new stroll steps without overlapping May. */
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
                if (insidePatrol && !hitsPlayer && tileAt(curMap, nx, ny) == '.'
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
        if (tileAt(m, tx, ty) == '#' && (m == MapId.PC || m == MapId.PC2 || m == MapId.MART)) {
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
