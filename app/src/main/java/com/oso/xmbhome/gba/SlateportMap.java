package com.oso.xmbhome.gba;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tile collision grids, warp doors, interactive signs, and NPC placements for
 * Slateport City and its enterable Pokemon Center and PokeMart interiors.
 */
final class SlateportMap {
    static final int DIR_DOWN = 0, DIR_UP = 1, DIR_LEFT = 2, DIR_RIGHT = 3;
    static final int[] DX = {0, 0, -1, 1};
    static final int[] DY = {1, -1, 0, 0};

    enum MapId {
        EXT("gba/emerald/slateport_ext.png", "SLATEPORT CITY", 40, 60, EXT_GRID),
        PC("gba/emerald/pokecenter.png", "POKEMON CENTER", 14, 9, PC_GRID),
        MART("gba/emerald/pokemart.png", "POKE MART", 12, 8, MART_GRID);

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
        final int x, y;
        final int spriteRow;
        int dir;
        final Role role;
        final String tag;
        final String name;
        final String greeting;

        Npc(MapId map, int x, int y, int spriteRow, int dir, Role role, String tag, String name, String greeting) {
            this.map = map;
            this.x = x;
            this.y = y;
            this.spriteRow = spriteRow;
            this.dir = dir;
            this.role = role;
            this.tag = tag;
            this.name = name;
            this.greeting = greeting;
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
        final Role actionRole; // nullable; if set, launches list menu after closing message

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
        "################.#######################",
        "####.###########.#..############.....###",
        "####....#####....#..##...#######.....###",
        "####...#######.......#...###############",
        "####...#######...........###############",
        "####...###D###..........S###D###########",
        "####...S.........................#######",
        "####................................####",
        "####................................####",
        "########..........####.#################",
        "########..........####.#################",
        "########..........####.#################",
        "#####D##S.........#D##.#################",
        "####...................#################",
        "####...................#################",
        "###.............S......##............###",
        "#######.................#...######...###",
        "#######.....####........#...######...###",
        "#######.....####........#..########..###",
        "#######.S...#D##..........S########..###",
        "####D##.....................##DD##...###",
        "###..................................###",
        "###.#.#.......#.........#............###",
        "###.....#...#..#.....###################",
        "###.#.#.#...#..#.....###################",
        "#########...####......##########....####",
        "###...........##......##########...#####",
        "###...........##......##################",
        "###..##....##.##........########...#####",
        "########...##.##.....###########...#####",
        "#######....##.##.....###########...#####",
        "###.##.....##.##........################",
        "###.##......#.##.......S##D#####...#####",
        "###...........##................########",
        "#######....#####................########",
        "#######....#####....##########.....#####",
        "#####.......####....##########..########",
        "####..........##....##########..########",
        "#######....#####....#D########..########",
        "#######....#####................########",
        "#####........###....####################",
        "###...........##.....###################",
        "#######....#####.....###################",
        "#######....#####................###...##",
        "#####........#S#................###...##",
        "#####..........#................###...##",
        "#####....#.....#................#S#...##",
        "###.....###....#.....###################",
        "###......###.#.#.....############.######",
        "##################..#############.######",
        "########.........#..............#.######",
        "########.........#.................#####",
        "########...........................#####",
    };

    static final String[] PC_GRID = {
        "##############",
        "##############",
        "#######.##S..#",
        "###.######....",
        "..............",
        "##............",
        "##.........##.",
        "##.........##.",
        "######DD######",
    };

    static final String[] MART_GRID = {
        "############",
        "############",
        "...#..##.###",
        "####..SS.SS.",
        "......##.##.",
        "......SS.SS.",
        "............",
        "...DD.......",
    };

    final List<Npc> npcs = new ArrayList<>();
    private final Map<Long, Warp> warps = new HashMap<>();
    private final Map<Long, Sign> signs = new HashMap<>();

    SlateportMap() {
        initWarps();
        initSigns();
        initNpcs();
    }

    private void initWarps() {
        putWarp(MapId.EXT, 19, 19, new Warp(MapId.PC, 7, 7, DIR_UP));
        putWarp(MapId.PC, 6, 8, new Warp(MapId.EXT, 19, 20, DIR_DOWN));
        putWarp(MapId.PC, 7, 8, new Warp(MapId.EXT, 19, 20, DIR_DOWN));

        putWarp(MapId.EXT, 13, 26, new Warp(MapId.MART, 3, 6, DIR_UP));
        putWarp(MapId.MART, 3, 7, new Warp(MapId.EXT, 13, 27, DIR_DOWN));
        putWarp(MapId.MART, 4, 7, new Warp(MapId.EXT, 13, 27, DIR_DOWN));
    }

    private void initSigns() {
        // Exterior signs
        putSign(MapId.EXT, 7, 13, "SLATEPORT BATTLE TENT - Locked for TV setup today.", null);
        putSign(MapId.EXT, 24, 12, "SLATEPORT HARBOR - Ferry docked for Hoenn Battle Frontier.", null);
        putSign(MapId.EXT, 8, 19, "NAME RATER'S HOUSE - Your TV is already named perfection.", null);
        putSign(MapId.EXT, 8, 26, "POKEMON FAN CLUB - Open the Start Menu anytime with Menu or Back!", null);
        putSign(MapId.EXT, 16, 22, "SLATEPORT CITY - The port where apps, games, and trainers meet.", null);
        putSign(MapId.EXT, 26, 26, "OCEANIC MUSEUM - Exhibit closed for renovations.", null);
        putSign(MapId.EXT, 14, 51, "SLATEPORT MARKET - Browse Apps, Games, Media, Inputs, Themes & Settings!", null);
        putSign(MapId.EXT, 23, 39, "STERN'S SHIPYARD - Ferry hull dry-docked.", null);
        putSign(MapId.EXT, 33, 53, "SLATEPORT LIGHTHOUSE - Guiding ships across the Hoenn sea.", null);

        // Locked exterior doors
        putSign(MapId.EXT, 10, 12, "The Battle Tent door is locked. Visit the Market South for Games!", null);
        putSign(MapId.EXT, 28, 12, "The Harbor terminal is locked.", null);
        putSign(MapId.EXT, 5, 19, "No one's home at the Name Rater's house.", null);
        putSign(MapId.EXT, 4, 27, "The Pokemon Fan Club is on a field trip.", null);
        putSign(MapId.EXT, 30, 27, "The Oceanic Museum doors are locked.", null);
        putSign(MapId.EXT, 31, 27, "The Oceanic Museum doors are locked.", null);
        putSign(MapId.EXT, 26, 39, "Stern's Shipyard is locked.", null);
        putSign(MapId.EXT, 21, 45, "The Dock House door is locked.", null);

        // Interiors: Someone's PC + Mart shelves
        putSign(MapId.PC, 10, 2, "MAY booted up SOMEONE'S PC! Opening TV Settings...", Role.SETTINGS);
        for (int rx : new int[]{6, 7, 9, 10}) {
            putSign(MapId.MART, rx, 3, "Neatly stocked with streaming apps and classic cartridges!", Role.APPS);
            putSign(MapId.MART, rx, 5, "Wait... no Hyper Potions here, just Android TV Settings & Apps!", Role.SETTINGS);
        }
    }

    private void initNpcs() {
        // Exterior Slateport Market stalls + townsfolk
        npcs.add(new Npc(MapId.EXT, 7, 38, 2, DIR_RIGHT, Role.APPS, "APPS", "Market Merchant",
                "Welcome to the Apps Stall! Pick any installed app to launch."));
        npcs.add(new Npc(MapId.EXT, 11, 38, 3, DIR_LEFT, Role.GAMES, "GAMES", "Youngster",
                "Yo! Ready to play? Here are all your Games & Consoles!"));
        npcs.add(new Npc(MapId.EXT, 5, 43, 4, DIR_DOWN, Role.MEDIA, "MEDIA", "Media Vendor",
                "Looking for Live TV, streaming video, or music? Step right up!"));
        npcs.add(new Npc(MapId.EXT, 11, 43, 5, DIR_LEFT, Role.INPUTS, "INPUTS", "Sailor",
                "Ahoy! Need to switch HDMI or live hardware TV inputs?"));
        npcs.add(new Npc(MapId.EXT, 5, 47, 6, DIR_RIGHT, Role.THEMES, "THEMES", "Style Coach",
                "Give your home screen a fresh coat of paint! Choose a console theme."));
        npcs.add(new Npc(MapId.EXT, 11, 47, 7, DIR_LEFT, Role.SETTINGS, "SETTINGS", "TV Tech",
                "Need Display, Wi-Fi, Audio, or Storage? I run the Settings bench."));

        npcs.add(new Npc(MapId.EXT, 8, 33, 8, DIR_UP, Role.MARKET_GREETER, null, "Market Lass",
                "Welcome to Slateport Market! Talk to any vendor ahead, or press Menu for quick jump!"));
        npcs.add(new Npc(MapId.EXT, 5, 51, 9, DIR_DOWN, Role.UTILITIES, "MORE", "Archive Keeper",
                "Looking for hidden apps or want to replay the GBA startup? Step closer!"));
        npcs.add(new Npc(MapId.EXT, 22, 57, 10, DIR_UP, Role.FLAVOR, null, "Beach Tuber",
                "The ocean breeze feels awesome! Have you explored inside the PokeCenter and Mart yet?"));
        npcs.add(new Npc(MapId.EXT, 21, 27, 11, DIR_LEFT, Role.FLAVOR, null, "Museum Fan",
                "I heard the PokeMart and Pokemon Center both have shortcuts for TV Apps and Themes!"));

        // Enterable Interiors
        npcs.add(new Npc(MapId.PC, 7, 2, 0, DIR_DOWN, Role.CENTER_NURSE, null, "Nurse Joy",
                "Welcome to the Pokemon Center! Want to switch themes, show hidden apps, or replay the intro?"));
        npcs.add(new Npc(MapId.MART, 1, 2, 1, DIR_DOWN, Role.MART_CLERK, null, "Mart Clerk",
                "Welcome to the Poke Mart! Looking for your installed TV Apps today?"));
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
        return directNpcAt(m, x, y) == null;
    }

    Npc directNpcAt(MapId m, int x, int y) {
        for (int i = 0; i < npcs.size(); i++) {
            Npc n = npcs.get(i);
            if (n.map == m && n.x == x && n.y == y) return n;
        }
        return null;
    }

    /**
     * Checks facing tile first, and also checks one extra tile behind a counter (#) so
     * Nurse Joy (at y=2 behind y=3 desk) and the PokeMart Clerk (at y=2 behind y=3 counter)
     * can be spoken to across the counter naturally.
     */
    Npc interactNpc(MapId m, int px, int py, int dir) {
        int tx = px + DX[dir], ty = py + DY[dir];
        Npc n = directNpcAt(m, tx, ty);
        if (n != null) return n;
        if (tileAt(m, tx, ty) == '#' && (m == MapId.PC || m == MapId.MART)) {
            return directNpcAt(m, tx + DX[dir], ty + DY[dir]);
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
