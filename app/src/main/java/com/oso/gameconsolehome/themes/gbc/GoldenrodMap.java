package com.oso.gameconsolehome.themes.gbc;

import com.oso.gameconsolehome.core.PokeKeys;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Authentic 40 x 36 Pokemon Crystal Goldenrod City map (built directly from the Crystal ROM block
 * layout and Tileset Day/Night sheets) plus 5 enterable interiors, 15 functional doors, 12 signs,
 * and Goldenrod NPCs.
 */
final class GoldenrodMap {
    static final int DIR_DOWN = PokeKeys.DOWN;
    static final int DIR_UP = PokeKeys.UP;
    static final int DIR_LEFT = PokeKeys.LEFT;
    static final int DIR_RIGHT = PokeKeys.RIGHT;

    static final int[] DX = {0, 0, -1, 1};
    static final int[] DY = {1, -1, 0, 0};

    enum MapId {
        EXT("GOLDENROD CITY", 40, 36, "gbc/goldenrod_day.png"),
        PC("POKEMON CENTER", 10, 8, "gbc/pc_int.png"),
        DEPT("DEPT. STORE", 16, 8, "gbc/dept_int.png"),
        RADIO("RADIO TOWER", 18, 8, "gbc/radio_int.png"),
        GYM("GOLDENROD GYM", 20, 18, "gbc/gym_int.png"),
        STATION("TRAIN STATION", 20, 18, "gbc/station_int.png");

        final String bannerTitle;
        final int cols;
        final int rows;
        final String assetPath;

        MapId(String bannerTitle, int cols, int rows, String assetPath) {
            this.bannerTitle = bannerTitle;
            this.cols = cols;
            this.rows = rows;
            this.assetPath = assetPath;
        }
    }

    enum Role {
        APPS, GAMES, MEDIA, INPUTS, THEMES, SETTINGS,
        HEAL, BIKE, TRAIN_RIDE, CYCLE_TIME, TOGGLE_TRAINER, TOGGLE_SHELL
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
        final int x, y;
        final String text;
        final Role role;

        Sign(int x, int y, String text, Role role) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.role = role;
        }
    }

    static final class Npc {
        final MapId map;
        final String name;
        final int spriteRow; // row in assets/gbc/npcs.png (0..15)
        final String dialogue;
        final Role role;
        final int homeX, homeY;
        final int roamRadius;
        final boolean talksOverCounter;

        int x, y;
        int fromX, fromY;
        int dir;
        boolean moving;
        long moveStartMs;
        long nextMoveMs;
        boolean stepParity;

        Npc(MapId map, String name, int spriteRow, int x, int y, int dir, int roamRadius,
            boolean talksOverCounter, String dialogue, Role role) {
            this.map = map;
            this.name = name;
            this.spriteRow = spriteRow;
            this.homeX = x;
            this.homeY = y;
            this.x = x;
            this.y = y;
            this.fromX = x;
            this.fromY = y;
            this.dir = dir;
            this.roamRadius = roamRadius;
            this.talksOverCounter = talksOverCounter;
            this.dialogue = dialogue;
            this.role = role;
        }
    }

    // Authentic 40 x 36 Goldenrod City collision grid derived directly from GoldenrodCity.blk +
    // johto_modern_collision.asm ('.' walkable/door, '~' pure open-water harbor tiles, '#' solid)
    private static final String[] EXT_GRID = {
            "##############...######.....######....#.", //  0
            "##############...##.###.....######....#.", //  1
            "######..##..####.#....#...........#####.", //  2
            "######..##..####.#....#...........#####.", //  3
            "##################....##########......#.", //  4
            "#########.########....#######.##......#.", //  5
            "~~####..#.....####....#######.#.####..#.", //  6
            "~~####......#.#.##....##.####......#..#.", //  7
            "~~####..........................####..#.", //  8
            "~~####....................#.....#.##..##", //  9
            "##~~##########.....................#....", // 10
            "##~~##############....##################", // 11
            "~~~~##############....##################", // 12
            "~~~~#####.########....##################", // 13
            "~#######..#.######....##################", // 14
            "~##.#.##................########..####..", // 15
            "~##...............................######", // 16
            "~##.#.............................#####.", // 17
            "~##.........######....#.####....####..#.", // 18
            "~#####......######......####....####..#.", // 19
            "~#################....######..####..###.", // 20
            "~~~~~#########.###....######..#.##..###.", // 21
            "##~~~###........#.....######......#####.", // 22
            "##~~~###..............######......#####.", // 23
            "~#######..########....##########...####.", // 24
            "~##.#.##..########....##########...####.", // 25
            "~##...........####....##########..##..#.", // 26
            "~##...........#.##....##.#######..##..#.", // 27
            "~#######..####..............####...####.", // 28
            "~#######..#.##..............#.##...####.", // 29
            "~#####......#.####........###....######.", // 30
            "~~~###........####........##.....######.", // 31
            "##~#..########..##....####.#########..#.", // 32
            "##~#..########..##....####.#########..##", // 33
            "~~~###...#########....########.###..##..", // 34
            "~~~###...###.....#....#.....##.###..##.."  // 35
    };

    // Canonical pret/pokecrystal interior collision grids
    private static final String[] PC_GRID = {
            "##########", //  0
            "###..#...#", //  1
            "######....", //  2
            "..........", //  3
            "..........", //  4
            ".......##.", //  5
            "..........", //  6
            ".......##."  //  7
    };

    private static final String[] DEPT_GRID = {
            "##.############.", //  0
            ".........#..#...", //  1
            "#........####...", //  2
            "#...............", //  3
            "..#.#...........", //  4
            "..#.#...........", //  5
            "#.#.#...........", //  6
            "#.#.#..........."  //  7
    };

    private static final String[] RADIO_GRID = {
            "###############.##", //  0
            "#....###.###.....#", //  1
            "..................", //  2
            "..................", //  3
            "..................", //  4
            "....##########....", //  5
            "....#........#....", //  6
            "....#........#...."  //  7
    };

    private static final String[] GYM_GRID = {
            "####################", //  0
            "##................##", //  1
            ".......#####........", //  2
            "..######....######..", //  3
            "...###.#..###.###..#", //  4
            ".#..#....##....#....", //  5
            ".#..#.........#.....", //  6
            "....#..#..#...#.##..", //  7
            ".####..#..#...#..##.", //  8
            "..#...........##..#.", //  9
            "...##.#.##..#...#.#.", // 10
            ".#..#..........##.#.", // 11
            "..#.##........#...#.", // 12
            "#....#..........##..", // 13
            ".#..#.#.####..###.#.", // 14
            ".#..#.###..##.#.....", // 15
            "#......##....##.#...", // 16
            "..........##......##"  // 17
    };

    private static final String[] STATION_GRID = {
            "####################", //  0
            "####################", //  1
            "....................", //  2
            "....................", //  3
            "####################", //  4
            "######.####.########", //  5
            "....................", //  6
            "....................", //  7
            "........#.#.........", //  8
            "#########.##########", //  9
            "########.....#######", // 10
            "####.........#######", // 11
            "########.....#######", // 12
            "####.........#######", // 13
            "#####.........######", // 14
            "#####.........######", // 15
            "#####.........######", // 16
            "#####.........######"  // 17
    };

    private final Map<MapId, String[]> grids = new EnumMap<>(MapId.class);
    private final Map<MapId, Map<Integer, Warp>> warps = new EnumMap<>(MapId.class);
    private final Map<MapId, List<Sign>> signs = new EnumMap<>(MapId.class);
    final List<Npc> npcs = new ArrayList<>();

    GoldenrodMap() {
        grids.put(MapId.EXT, EXT_GRID);
        grids.put(MapId.PC, PC_GRID);
        grids.put(MapId.DEPT, DEPT_GRID);
        grids.put(MapId.RADIO, RADIO_GRID);
        grids.put(MapId.GYM, GYM_GRID);
        grids.put(MapId.STATION, STATION_GRID);

        for (MapId id : MapId.values()) {
            warps.put(id, new java.util.HashMap<>());
            signs.put(id, new ArrayList<>());
        }

        // Canonical Goldenrod City enterable landmarks -> Authentic Crystal interiors
        addWarp(MapId.EXT, 15, 27, new Warp(MapId.PC, 3, 6, DIR_UP));
        addWarp(MapId.EXT, 24, 27, new Warp(MapId.DEPT, 7, 6, DIR_UP));
        addWarp(MapId.EXT, 5, 15, new Warp(MapId.RADIO, 2, 6, DIR_UP));
        addWarp(MapId.EXT, 24, 7, new Warp(MapId.GYM, 2, 16, DIR_UP));
        addWarp(MapId.EXT, 9, 13, new Warp(MapId.STATION, 8, 16, DIR_UP));

        // Goldenrod Underground Tunnel: fast-travel shortcut connecting North (9,5) <-> South (11,29)!
        addWarp(MapId.EXT, 9, 5, new Warp(MapId.EXT, 11, 30, DIR_DOWN));
        addWarp(MapId.EXT, 11, 29, new Warp(MapId.EXT, 9, 6, DIR_DOWN));

        // Authentic interior exit mats -> Exact exterior doorway tiles
        addWarp(MapId.PC, 3, 7, new Warp(MapId.EXT, 15, 28, DIR_DOWN));
        addWarp(MapId.PC, 4, 7, new Warp(MapId.EXT, 15, 28, DIR_DOWN));
        addWarp(MapId.DEPT, 7, 7, new Warp(MapId.EXT, 24, 28, DIR_DOWN));
        addWarp(MapId.DEPT, 8, 7, new Warp(MapId.EXT, 24, 28, DIR_DOWN));
        addWarp(MapId.RADIO, 2, 7, new Warp(MapId.EXT, 5, 16, DIR_DOWN));
        addWarp(MapId.RADIO, 3, 7, new Warp(MapId.EXT, 5, 16, DIR_DOWN));
        addWarp(MapId.GYM, 2, 17, new Warp(MapId.EXT, 24, 8, DIR_DOWN));
        addWarp(MapId.GYM, 3, 17, new Warp(MapId.EXT, 24, 8, DIR_DOWN));
        addWarp(MapId.STATION, 8, 17, new Warp(MapId.EXT, 9, 14, DIR_DOWN));
        addWarp(MapId.STATION, 9, 17, new Warp(MapId.EXT, 9, 14, DIR_DOWN));

        // Interactive specialty doors across Goldenrod City (every building has a purpose!)
        addSign(MapId.EXT, 29, 29, "MIRACLE CYCLE: Hop on or fold away your Bicycle!", Role.BIKE);
        addSign(MapId.EXT, 14, 21, "GOLDENROD GAME CORNER! Opening Games & Consoles...", Role.GAMES);
        addSign(MapId.EXT, 5, 25, "BILL'S FAMILY HOUSE! Connecting to Bill's PC TV Apps...", Role.APPS);
        addSign(MapId.EXT, 29, 5, "GOLDENROD FLOWER SHOP! Cycling sky time mode (Auto/Day/Dusk/Night)...", Role.CYCLE_TIME);
        addSign(MapId.EXT, 15, 7, "NAME RATER'S HOUSE! Switching active trainer (Kris / Ethan)...", Role.TOGGLE_TRAINER);
        addSign(MapId.EXT, 31, 21, "HAPPINESS RATER! Toggling Game Boy Color Shell / Widescreen...", Role.TOGGLE_SHELL);
        addSign(MapId.EXT, 33, 9, "A cozy Goldenrod home. Radio music plays softly inside.", null);
        addSign(MapId.EXT, 19, 1, "NORTH GATE to Route 35 and the National Park!", null);

        // All 12 canonical Goldenrod City street signs (from GoldenrodCity.asm)
        addSign(MapId.EXT, 10, 14, "MAGNET TRAIN STATION - High-speed express to Saffron City!", null);
        addSign(MapId.EXT, 4, 17, "GOLDENROD RADIO TOWER - Johto's Voice! Media & Live TV inside.", Role.MEDIA);
        addSign(MapId.EXT, 26, 27, "GOLDENROD DEPT. STORE - Games, Consoles & TV Inputs inside!", null);
        addSign(MapId.EXT, 26, 9, "GOLDENROD POKEMON GYM - Leader: Whitney! Themes & Settings inside.", Role.THEMES);
        addSign(MapId.EXT, 22, 18, "GOLDENROD CITY - The Festive City of Opulent Charm!", null);
        addSign(MapId.EXT, 28, 30, "MIRACLE CYCLE - Goldenrod Bike Shop! Step to the door to ride.", Role.BIKE);
        addSign(MapId.EXT, 16, 22, "GOLDENROD GAME CORNER - Your Playground for Games & Consoles!", Role.GAMES);
        addSign(MapId.EXT, 12, 7, "NAME RATER - Step inside to switch between Kris and Ethan!", null);
        addSign(MapId.EXT, 8, 6, "UNDERGROUND ENTRANCE (NORTH) - Shortcut to South Goldenrod!", null);
        addSign(MapId.EXT, 12, 30, "UNDERGROUND ENTRANCE (SOUTH) - Shortcut to North Goldenrod!", null);
        addSign(MapId.EXT, 16, 27, "POKEMON CENTER - Heal your Pokemon & open TV Apps on Bill's PC!", Role.APPS);
        addSign(MapId.EXT, 30, 6, "GOLDENROD FLOWER SHOP - Real-world sunrise & sunset sky control!", null);

        // Indoor interactive signs & PC terminals
        addSign(MapId.PC, 9, 1, "Booted up BILL'S PC! Opening your TV Apps catalog...", Role.APPS);
        addSign(MapId.DEPT, 14, 0, "1F: Service Counter - Talk to the clerks for Games & TV Inputs!", null);
        addSign(MapId.RADIO, 3, 0, "GOLDENROD RADIO TOWER 1F - Talk to DJ Mary for Media & Live TV!", Role.MEDIA);
        addSign(MapId.GYM, 1, 15, "GOLDENROD POKEMON GYM - Leader: Whitney! Follow the Clefairy path!", null);
        addSign(MapId.GYM, 4, 15, "GOLDENROD POKEMON GYM - Certified Trainers: Kris, Ethan.", null);
        addSign(MapId.STATION, 6, 5, "Boarding the Magnet Train! Sit back and enjoy the ride. Press any button to return!", Role.TRAIN_RIDE);
        addSign(MapId.STATION, 11, 5, "Boarding the Magnet Train! Sit back and enjoy the ride. Press any button to return!", Role.TRAIN_RIDE);

        // Goldenrod City NPCs & Overworld Pokemon (all placed on verified walkable tiles!)
        // Sprite rows: 0=Nurse, 1=Clerk, 2=Silver, 3=Elm, 4=Lass, 5=Pokefan, 6=Nerd,
        // 7=Youngster, 8=Schoolboy, 9=Gentleman, 10=Fisher, 11=Cooltrainer, 12=Twin, 13=Whitney, 14=Clefairy, 15=Pikachu
        npcs.add(new Npc(MapId.EXT, "SILVER", 2, 11, 16, DIR_RIGHT, 1, false,
                "The Magnet Train zooms right out of the station here. Need to switch console themes?", Role.THEMES));
        npcs.add(new Npc(MapId.EXT, "COOLTRAINER", 11, 20, 26, DIR_LEFT, 2, false,
                "Welcome to Goldenrod City! Dept. Store is east, Pokemon Center is west!", null));
        npcs.add(new Npc(MapId.EXT, "YOUNGSTER", 7, 19, 17, DIR_DOWN, 2, false,
                "Watch the tracks just north! The Magnet Train passes right across the boulevard!", null));
        npcs.add(new Npc(MapId.EXT, "LASS", 4, 17, 10, DIR_RIGHT, 2, false,
                "Goldenrod lights up so beautifully after real-world sunset!", null));
        npcs.add(new Npc(MapId.EXT, "POKEFAN", 5, 11, 23, DIR_UP, 1, false,
                "Step into the Game Corner or Dept. Store to browse all your Games!", Role.GAMES));
        npcs.add(new Npc(MapId.EXT, "BIKE OWNER", 9, 27, 29, DIR_DOWN, 0, false,
                "MIRACLE CYCLE! Want to hop on a Bicycle to cruise Goldenrod twice as fast?", Role.BIKE));
        npcs.add(new Npc(MapId.EXT, "SCHOOLBOY", 8, 29, 17, DIR_LEFT, 2, false,
                "Press Start, Menu, or B anytime for Quick Actions, Themes, and Shell toggle!", null));
        npcs.add(new Npc(MapId.EXT, "FISHER", 10, 4, 18, DIR_LEFT, 0, false,
                "I love listening to the waves at Goldenrod Harbor beneath the Radio Tower.", null));
        npcs.add(new Npc(MapId.EXT, "TWIN", 12, 23, 9, DIR_DOWN, 1, false,
                "Whitney is inside Goldenrod Gym! She can help you switch Themes or Settings!", null));
        npcs.add(new Npc(MapId.EXT, "PIKACHU", 15, 33, 4, DIR_DOWN, 1, false,
                "Pika! Pikachu! (It loves playing in the Flower Shop's garden!)", null));

        // Interior NPCs (matched to exact pokecrystal interior rooms)
        npcs.add(new Npc(MapId.PC, "NURSE JOY", 0, 3, 1, DIR_DOWN, 0, true,
                "Welcome to Goldenrod Pokemon Center! Let me restore your team to full energy!", Role.HEAL));
        npcs.add(new Npc(MapId.PC, "BILL'S HELPER", 6, 7, 4, DIR_LEFT, 1, false,
                "Check Bill's PC in the top-right corner for all your TV Apps, or let me open them now!", Role.APPS));

        npcs.add(new Npc(MapId.DEPT, "GAMES CLERK", 1, 10, 1, DIR_DOWN, 0, true,
                "Welcome to Goldenrod Dept. Store! Ready to browse Games & Consoles?", Role.GAMES));
        npcs.add(new Npc(MapId.DEPT, "INPUT CLERK", 1, 11, 1, DIR_DOWN, 0, true,
                "Need to switch HDMI or TV Inputs? Opening the Input directory!", Role.INPUTS));
        npcs.add(new Npc(MapId.DEPT, "SHOPPER", 12, 6, 4, DIR_LEFT, 1, false,
                "Goldenrod Dept. Store is the biggest shop in all of Johto!", null));

        npcs.add(new Npc(MapId.RADIO, "DJ MARY", 4, 6, 6, DIR_UP, 0, true,
                "You're live on Goldenrod Radio! Tuning into Media & Live TV!", Role.MEDIA));
        npcs.add(new Npc(MapId.RADIO, "ENGINEER", 6, 11, 6, DIR_UP, 0, true,
                "Our transmitter tracks real-world sunrise and sunset across Johto!", null));
        npcs.add(new Npc(MapId.RADIO, "VISITOR", 7, 15, 3, DIR_LEFT, 1, false,
                "Step up to the lobby desk to tune into Media & Live TV!", null));

        npcs.add(new Npc(MapId.GYM, "WHITNEY", 13, 8, 3, DIR_DOWN, 0, false,
                "Hi! I'm Whitney! Ready to switch console themes?", Role.THEMES));
        npcs.add(new Npc(MapId.GYM, "CLEFAIRY", 14, 9, 3, DIR_DOWN, 0, false,
                "Pippi! Clefairy! (Opening TV Settings for you!)", Role.SETTINGS));
        npcs.add(new Npc(MapId.GYM, "GYM GUIDE", 9, 5, 15, DIR_DOWN, 0, false,
                "Yo, Champ in making! Follow the Clefairy path to reach Whitney for Themes & Settings!", null));

        npcs.add(new Npc(MapId.STATION, "CONDUCTOR", 1, 8, 7, DIR_DOWN, 0, false,
                "All aboard the Magnet Train! Sit back and enjoy the ride. Press any button to return to Goldenrod!", Role.TRAIN_RIDE));
        npcs.add(new Npc(MapId.STATION, "PASSENGER", 9, 11, 14, DIR_LEFT, 1, false,
                "Pass through the ticket gate north to see the Magnet Train up close!", null));
    }

    private void addWarp(MapId map, int x, int y, Warp w) {
        warps.get(map).put(y * 100 + x, w);
    }

    private void addSign(MapId map, int x, int y, String text, Role role) {
        signs.get(map).add(new Sign(x, y, text, role));
    }

    Warp warpAt(MapId map, int x, int y) {
        return warps.get(map).get(y * 100 + x);
    }

    Sign signAt(MapId map, int x, int y) {
        for (Sign s : signs.get(map)) {
            if (s.x == x && s.y == y) return s;
        }
        return null;
    }

    boolean isWater(MapId map, int x, int y) {
        String[] g = grids.get(map);
        if (g == null || y < 0 || y >= g.length || x < 0 || x >= g[0].length()) return false;
        return g[y].charAt(x) == '~';
    }

    boolean isTileSolid(MapId map, int x, int y) {
        String[] g = grids.get(map);
        if (g == null || y < 0 || y >= g.length || x < 0 || x >= g[0].length()) return true;
        return g[y].charAt(x) != '.';
    }

    boolean isWalkable(MapId map, int x, int y) {
        if (isTileSolid(map, x, y)) return false;
        for (Npc n : npcs) {
            if (n.map != map) continue;
            if ((n.x == x && n.y == y) || (n.moving && n.fromX == x && n.fromY == y)) {
                return false;
            }
        }
        return true;
    }

    Npc interactNpc(MapId map, int px, int py, int dir) {
        int tx = px + DX[dir];
        int ty = py + DY[dir];
        for (Npc n : npcs) {
            if (n.map == map && n.x == tx && n.y == ty) return n;
        }
        if (isTileSolid(map, tx, ty)) {
            int tx2 = tx + DX[dir];
            int ty2 = ty + DY[dir];
            for (Npc n : npcs) {
                if (n.map == map && n.talksOverCounter && n.x == tx2 && n.y == ty2) return n;
            }
        }
        return null;
    }

    boolean stepNpcs(MapId activeMap, int px, int py, int pFromX, int pFromY, boolean pMoving,
                     long nowMs, long stepMs, boolean frozen) {
        boolean anyMoving = false;
        for (int i = 0; i < npcs.size(); i++) {
            Npc n = npcs.get(i);
            if (n.map != activeMap) continue;
            if (n.moving) {
                if (nowMs - n.moveStartMs >= stepMs) {
                    n.moving = false;
                    n.fromX = n.x;
                    n.fromY = n.y;
                    n.nextMoveMs = nowMs + 1600L + ((i * 733L + nowMs) % 2400L);
                } else {
                    anyMoving = true;
                }
                continue;
            }
            if (frozen || n.roamRadius <= 0) continue;
            if (n.nextMoveMs == 0L) {
                n.nextMoveMs = nowMs + 1000L + (i * 521L % 2200L);
                continue;
            }
            if (nowMs < n.nextMoveMs) continue;

            int tryDir = (int) ((nowMs / 17L + i * 5L) & 3);
            int nx = n.x + DX[tryDir];
            int ny = n.y + DY[tryDir];
            n.dir = tryDir;
            boolean inBounds = Math.abs(nx - n.homeX) <= n.roamRadius
                    && Math.abs(ny - n.homeY) <= n.roamRadius;
            boolean hitsPlayer = (nx == px && ny == py) || (pMoving && nx == pFromX && ny == pFromY);
            if (inBounds && !hitsPlayer && warpAt(activeMap, nx, ny) == null
                    && signAt(activeMap, nx, ny) == null && isWalkable(activeMap, nx, ny)) {
                n.fromX = n.x;
                n.fromY = n.y;
                n.x = nx;
                n.y = ny;
                n.moving = true;
                n.moveStartMs = nowMs;
                n.stepParity = !n.stepParity;
                anyMoving = true;
            } else {
                n.nextMoveMs = nowMs + 1200L + ((i * 419L) % 1600L);
            }
        }
        return anyMoving;
    }
}
