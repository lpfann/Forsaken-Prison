package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reine Java-Helfer für deterministische Dungeon-/Gefängnis-Dekoration:
 * platziert Boden-Props (Betten, Fässer, Säcke, Werkzeug, Knochen ...) an
 * wandnahen Boden-Tiles und Wand-Props (vergitterte Fenster, Ketten, Fesseln,
 * Spinnweben ...) an Fackel-freien Wand-Tiles. Android-frei und unit-testbar.
 *
 * Frames sind 32x32-Kacheln in resources/props.png (5 Spalten x 4 Zeilen,
 * Reihenfolge col = frame % 5, row = frame / 5).
 */
public final class DungeonProps {

    // Boden-Frames (0..11)
    public static final int STRAW_BED = 0;
    public static final int BUCKET = 1;
    public static final int BARREL = 2;
    /** Frame in props.png, wird nicht mehr platziert (erinnert an Truhe/Container). */
    public static final int CRATE = 3;
    public static final int TABLE = 4;
    public static final int STOOL = 5;
    public static final int WEAPON_RACK = 6;
    public static final int SACK = 7;
    public static final int BONES = 8;
    public static final int RUBBLE = 9;
    public static final int BROKEN_CHAIR = 10;
    public static final int CHAIN_PILE = 11;

    // Wand-Frames (12..19)
    public static final int BARRED_WINDOW = 12;
    public static final int WALL_CHAINS = 13;
    public static final int MANACLES = 14;
    public static final int COBWEB = 15;
    public static final int HANGING_CAGE = 16;
    public static final int WALL_MOSS = 17;
    public static final int WALL_LEAK = 18;
    public static final int WALL_GRATE = 19;

    public static final int FLOOR_FIRST = STRAW_BED;
    public static final int FLOOR_LAST = CHAIN_PILE;
    public static final int WALL_FIRST = BARRED_WINDOW;
    public static final int WALL_LAST = WALL_GRATE;
    public static final int FRAME_COUNT = 20;
    public static final int SHEET_COLS = 5;
    public static final int SHEET_ROWS = 4;

    /** Anteil der Kandidaten, an denen ein Boden-Prop gewürfelt wird. */
    public static final float FLOOR_PROP_CHANCE = 0.23f;
    /** Anteil der Wand-Kandidaten, an denen ein Wand-Prop gewürfelt wird. */
    public static final float WALL_PROP_CHANCE = 0.16f;
    /** Minimaler Chebyshev-Abstand zwischen zwei Boden-Props. */
    public static final int FLOOR_MIN_SPACING = 2;

    private static final int[] PRISON_POOL = {
            STRAW_BED, STRAW_BED, BUCKET, BONES, BROKEN_CHAIR, CHAIN_PILE, STOOL
    };
    private static final int[] STORAGE_POOL = {
            BARREL, BARREL, SACK, TABLE, STOOL, BUCKET, BUCKET
    };
    private static final int[] DUNGEON_POOL = {
            BONES, BONES, RUBBLE, RUBBLE, WEAPON_RACK, CHAIN_PILE, BROKEN_CHAIR
    };
    private static final int[] WALL_POOL = {
            BARRED_WINDOW, BARRED_WINDOW, WALL_CHAINS, MANACLES, COBWEB,
            HANGING_CAGE, WALL_MOSS, WALL_LEAK, WALL_GRATE
    };

    private static final int SALT_FLOOR_ORDER = 0x211;
    private static final int SALT_FLOOR_SELECT = 0x223;
    private static final int SALT_FLOOR_FRAME = 0x239;
    private static final int SALT_FLOOR_THEME = 0x24B;
    private static final int SALT_WALL_SELECT = 0x263;
    private static final int SALT_WALL_FRAME = 0x277;

    private DungeonProps() {
    }

    /** Ein platzierter Prop an Tile-Koordinaten mit Sprite-Frame. */
    public static final class Prop {
        public final int x;
        public final int y;
        public final int frame;

        public Prop(int x, int y, int frame) {
            this.x = x;
            this.y = y;
            this.frame = frame;
        }

        public boolean isWallProp() {
            return frame >= WALL_FIRST && frame <= WALL_LAST;
        }
    }

    /**
     * Deterministische Boden-Props: nur begehbare Boden-Tiles (' '), die
     * 4-nachbarlich an eine Wand grenzen, nicht an/neben Türen liegen und
     * mindestens {@link #FLOOR_MIN_SPACING} Chebyshev-Tiles auseinanderliegen.
     */
    public static List<Prop> floorProps(char[][] map) {
        List<Prop> result = new ArrayList<>();
        if (map == null || map.length == 0) {
            return result;
        }
        List<int[]> candidates = new ArrayList<>();
        for (int y = 0; y < map.length; y++) {
            char[] row = map[y];
            if (row == null) {
                continue;
            }
            for (int x = 0; x < row.length; x++) {
                if (isFloorPropCandidate(map, x, y)) {
                    candidates.add(new int[]{x, y});
                }
            }
        }
        Collections.sort(candidates, new Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                long ha = tileHash(a[0], a[1], SALT_FLOOR_ORDER);
                long hb = tileHash(b[0], b[1], SALT_FLOOR_ORDER);
                if (ha != hb) {
                    return ha < hb ? -1 : 1;
                }
                if (a[1] != b[1]) {
                    return a[1] - b[1];
                }
                return a[0] - b[0];
            }
        });
        for (int i = 0; i < candidates.size(); i++) {
            int[] c = candidates.get(i);
            int x = c[0];
            int y = c[1];
            if (hash01(x, y, SALT_FLOOR_SELECT) >= FLOOR_PROP_CHANCE) {
                continue;
            }
            boolean free = true;
            for (int j = 0; j < result.size(); j++) {
                Prop p = result.get(j);
                if (Math.max(Math.abs(x - p.x), Math.abs(y - p.y)) < FLOOR_MIN_SPACING) {
                    free = false;
                    break;
                }
            }
            if (!free) {
                continue;
            }
            result.add(new Prop(x, y, pickFloorFrame(map, x, y)));
        }
        return result;
    }

    /** Wand-Props; schließt die Fackelpositionen aus LightingLayout aus. */
    public static List<Prop> wallProps(char[][] map) {
        return wallProps(map, LightingLayout.torchTiles(map));
    }

    /** Wand-Props mit vorgegebener Fackel-Liste (z. B. gecachte torchTiles). */
    public static List<Prop> wallProps(char[][] map, List<int[]> torchTiles) {
        List<Prop> result = new ArrayList<>();
        if (map == null || map.length == 0) {
            return result;
        }
        Set<Long> torches = new HashSet<>();
        if (torchTiles != null) {
            for (int i = 0; i < torchTiles.size(); i++) {
                int[] t = torchTiles.get(i);
                torches.add(tileKey(t[0], t[1]));
            }
        }
        for (int y = 0; y < map.length; y++) {
            char[] row = map[y];
            if (row == null) {
                continue;
            }
            for (int x = 0; x < row.length; x++) {
                if (!isWallPropCandidate(map, x, y, torches)) {
                    continue;
                }
                if (hash01(x, y, SALT_WALL_SELECT) >= WALL_PROP_CHANCE) {
                    continue;
                }
                result.add(new Prop(x, y, pickWallFrame(map, x, y)));
            }
        }
        return result;
    }

    /** Prüft, ob ein Boden-Tile ein gültiger Prop-Kandidat ist. */
    public static boolean isFloorPropCandidate(char[][] map, int x, int y) {
        if (tileAt(map, x, y) != ' ') {
            return false;
        }
        if (!adjacentToWall(map, x, y)) {
            return false;
        }
        if (nearDoor(map, x, y)) {
            return false;
        }
        // Schmale Flure und Torbögen samt Vorfeld bleiben frei.
        return !DungeonDecor.isPassage(map, x, y)
                && !DungeonDecor.isPassage(map, x - 1, y) && !DungeonDecor.isPassage(map, x + 1, y)
                && !DungeonDecor.isPassage(map, x, y - 1) && !DungeonDecor.isPassage(map, x, y + 1);
    }

    private static boolean isWallPropCandidate(char[][] map, int x, int y,
                                               Set<Long> torches) {
        if (tileAt(map, x, y) != '*') {
            return false;
        }
        if (!adjacentToFloor(map, x, y) || DungeonDecor.isPillar(map, x, y)) {
            return false;
        }
        if (nearDoor(map, x, y)) {
            return false;
        }
        return !torches.contains(tileKey(x, y));
    }

    private static int pickFloorFrame(char[][] map, int x, int y) {
        int theme = (int) (hash01(x / 6, y / 6, SALT_FLOOR_THEME) * 3f);
        int wallNeighbors = (isWall(map, x, y - 1) ? 1 : 0)
                + (isWall(map, x, y + 1) ? 1 : 0)
                + (isWall(map, x - 1, y) ? 1 : 0)
                + (isWall(map, x + 1, y) ? 1 : 0);
        if (theme == 0 && wallNeighbors >= 2) {
            // Gefängniszelle: Strohmatratze in die Ecke.
            return STRAW_BED;
        }
        int[] pool;
        if (theme == 0) {
            pool = PRISON_POOL;
        } else if (theme == 1) {
            pool = STORAGE_POOL;
        } else {
            pool = DUNGEON_POOL;
        }
        int idx = (int) (hash01(x, y, SALT_FLOOR_FRAME) * pool.length);
        if (idx >= pool.length) {
            idx = pool.length - 1;
        }
        return pool[idx];
    }

    private static int pickWallFrame(char[][] map, int x, int y) {
        int idx = (int) (hash01(x, y, SALT_WALL_FRAME) * WALL_POOL.length);
        if (idx >= WALL_POOL.length) {
            idx = WALL_POOL.length - 1;
        }
        return WALL_POOL[idx];
    }

    /**
     * Ob ein Boden-Frame ueberhaupt in einem der Themen-Pools (inkl.
     * Strohmatratze) verwendet wird. {@link #CRATE} ist bewusst nicht dabei.
     */
    public static boolean isFloorFrameUsed(int frame) {
        if (frame == STRAW_BED) {
            return true;
        }
        return inPool(PRISON_POOL, frame)
                || inPool(STORAGE_POOL, frame)
                || inPool(DUNGEON_POOL, frame);
    }

    private static boolean inPool(int[] pool, int frame) {
        for (int i = 0; i < pool.length; i++) {
            if (pool[i] == frame) {
                return true;
            }
        }
        return false;
    }

    /** Deterministischer 64-Bit-Hash über Koordinaten und Salt. */
    public static long tileHash(int x, int y, int salt) {
        long h = x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL
                + salt * 0x165667B19E3779F9L;
        h ^= (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h ^= (h >>> 33);
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= (h >>> 33);
        return h;
    }

    /** Deterministischer Wert in [0, 1). */
    public static float hash01(int x, int y, int salt) {
        return ((tileHash(x, y, salt) >>> 40) & 0xFFFFFFL) * (1f / 16777216f);
    }

    private static long tileKey(int x, int y) {
        return ((long) y << 32) ^ (x & 0xFFFFFFFFL);
    }

    private static boolean adjacentToWall(char[][] map, int x, int y) {
        return isWall(map, x, y - 1) || isWall(map, x, y + 1)
                || isWall(map, x - 1, y) || isWall(map, x + 1, y);
    }

    private static boolean adjacentToFloor(char[][] map, int x, int y) {
        return tileAt(map, x, y - 1) == ' ' || tileAt(map, x, y + 1) == ' '
                || tileAt(map, x - 1, y) == ' ' || tileAt(map, x + 1, y) == ' ';
    }

    private static boolean nearDoor(char[][] map, int x, int y) {
        return tileAt(map, x, y) == 'D'
                || tileAt(map, x, y - 1) == 'D' || tileAt(map, x, y + 1) == 'D'
                || tileAt(map, x - 1, y) == 'D' || tileAt(map, x + 1, y) == 'D';
    }

    private static boolean isWall(char[][] map, int x, int y) {
        return tileAt(map, x, y) == '*';
    }

    private static char tileAt(char[][] map, int x, int y) {
        if (map == null || y < 0 || y >= map.length) {
            return '\0';
        }
        char[] row = map[y];
        if (row == null || x < 0 || x >= row.length) {
            return '\0';
        }
        return row[x];
    }
}
