package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer für prozedurale Dungeon-Deko (Boden-/Wandvariationen,
 * Risse, Pfützen, Moos, Geröll). Alle Werte sind deterministisch aus den
 * Tile-Koordinaten abgeleitet und Android-frei.
 */
public final class DungeonDecor {

    public static final float CRACK_CHANCE = 0.12f;
    public static final float PUDDLE_CHANCE = 0.04f;
    public static final float MOSS_CHANCE = 0.10f;
    public static final float DEBRIS_CHANCE = 0.08f;
    public static final float WALL_VARIANT_CHANCE = 0.18f;
    public static final float WALL_CRACK_CHANCE = 0.10f;
    public static final float WALL_MOSS_CHANCE = 0.10f;

    public static final int FLOOR_TINT_MAX = 10;
    public static final int WALL_TINT_MAX = 8;
    public static final int WALL_VARIANT_CODES = 3;

    private static final int SALT_FLOOR_TINT = 0x11;
    private static final int SALT_CRACK = 0x21;
    private static final int SALT_PUDDLE = 0x31;
    private static final int SALT_MOSS = 0x41;
    private static final int SALT_DEBRIS = 0x51;
    private static final int SALT_WALL_TINT = 0x61;
    private static final int SALT_WALL_VARIANT = 0x71;
    private static final int SALT_WALL_CRACK = 0x81;
    private static final int SALT_WALL_MOSS = 0x91;

    private DungeonDecor() {
    }

    /** Deterministischer Hash aus Tile-Koordinaten und Salt. */
    public static int hash(int x, int y, int salt) {
        int h = x * 73856093 ^ y * 19349663 ^ salt * 83492791;
        h ^= (h >>> 16);
        h *= 0x7feb352d;
        h ^= (h >>> 15);
        h *= 0x846ca68b;
        h ^= (h >>> 16);
        return h;
    }

    /** Deterministischer Wert in [0, 1). */
    public static float hash01(int x, int y, int salt) {
        return (hash(x, y, salt) >>> 8) * (1f / 16777216f);
    }

    /**
     * Dezente Boden-Tönung im Bereich [-FLOOR_TINT_MAX, FLOOR_TINT_MAX];
     * negativ = abdunkeln, positiv = aufhellen, 0 = neutral.
     */
    public static int floorTint(int x, int y) {
        int h = hash(x, y, SALT_FLOOR_TINT);
        if ((h & 0xFF) < 64) {
            return 0;
        }
        int mag = 1 + ((h >>> 8) % FLOOR_TINT_MAX);
        return ((h & 0x100) == 0) ? mag : -mag;
    }

    /** Dezente Wand-Tönung im Bereich [-WALL_TINT_MAX, WALL_TINT_MAX]. */
    public static int wallTint(int x, int y) {
        int h = hash(x, y, SALT_WALL_TINT);
        if ((h & 0xFF) < 90) {
            return 0;
        }
        int mag = 1 + ((h >>> 8) % WALL_TINT_MAX);
        return ((h & 0x100) == 0) ? mag : -mag;
    }

    /** Wandvariante 0 (Standard) oder 1..WALL_VARIANT_CODES. */
    public static int wallVariantCode(int x, int y) {
        int r = (hash(x, y, SALT_WALL_VARIANT) >>> 8) % 100;
        if (r >= (int) (WALL_VARIANT_CHANCE * 100f)) {
            return 0;
        }
        return 1 + (r % WALL_VARIANT_CODES);
    }

    /** Haarrisse auf Boden-Tiles (~12 %). */
    public static boolean hasCrack(int x, int y) {
        return hash01(x, y, SALT_CRACK) < CRACK_CHANCE;
    }

    /** Pfützen auf Boden-Tiles (~4 %), nie auf Wänden oder neben Türen. */
    public static boolean hasPuddle(int x, int y, char[][] map) {
        if (!isFloor(map, x, y)) {
            return false;
        }
        if (isDoor(map, x, y) || isDoor(map, x, y - 1) || isDoor(map, x, y + 1)
                || isDoor(map, x - 1, y) || isDoor(map, x + 1, y)) {
            return false;
        }
        return hash01(x, y, SALT_PUDDLE) < PUDDLE_CHANCE;
    }

    /** Moos auf wandnahen Boden-Tiles (~10 %). */
    public static boolean hasMoss(int x, int y, char[][] map) {
        return isFloor(map, x, y) && adjacentToWall(map, x, y)
                && hash01(x, y, SALT_MOSS) < MOSS_CHANCE;
    }

    /** Geröll/Steinchen auf wandnahen Boden-Tiles (~8 %). */
    public static boolean hasDebris(int x, int y, char[][] map) {
        return isFloor(map, x, y) && adjacentToWall(map, x, y)
                && hash01(x, y, SALT_DEBRIS) < DEBRIS_CHANCE;
    }

    /** Riss auf einem Wand-Tile (~10 %). */
    public static boolean hasWallCrack(int x, int y) {
        return hash01(x, y, SALT_WALL_CRACK) < WALL_CRACK_CHANCE;
    }

    /** Moosbewuchs auf einem Wand-Tile (~10 %). */
    public static boolean hasWallMoss(int x, int y) {
        return hash01(x, y, SALT_WALL_MOSS) < WALL_MOSS_CHANCE;
    }

    /** Prüft, ob ein Tile im Kartenarray begehbarer Boden (' ') ist. */
    public static boolean isFloor(char[][] map, int x, int y) {
        return tileAt(map, x, y) == ' ';
    }

    /** Prüft, ob ein Tile im Kartenarray Wand ('*') ist. */
    public static boolean isWall(char[][] map, int x, int y) {
        return tileAt(map, x, y) == '*';
    }

    /** Säule: freistehende Wandkachel mit Boden auf allen vier Seiten. */
    public static boolean isPillar(char[][] map, int x, int y) {
        return isWall(map, x, y) && isOpen(map, x - 1, y) && isOpen(map, x + 1, y)
                && isOpen(map, x, y - 1) && isOpen(map, x, y + 1);
    }

    /** Schmaler Durchgang: Wände auf zwei Gegenseiten, offen auf den anderen. */
    public static boolean isPassage(char[][] map, int x, int y) {
        return passageAxis(map, x, y) != 0;
    }

    /**
     * Torbogen: ein genau eine Kachel langer, türloser Durchgang durch eine
     * Wand. Längere Flure zählen nicht.
     *
     * @return 0 = keiner, 1 = Durchgang waagrecht, 2 = Durchgang senkrecht
     */
    public static int archway(char[][] map, int x, int y) {
        int axis = passageAxis(map, x, y);
        if (axis == 0 || isDoor(map, x, y)) {
            return 0;
        }
        int dx = axis == 1 ? 1 : 0;
        int dy = axis == 1 ? 0 : 1;
        // Nachbarn dürfen beliebig belegt sein: die Karte enthält auch Objekte.
        if (isDoor(map, x - dx, y - dy) || isDoor(map, x + dx, y + dy)
                || passageAxis(map, x - dx, y - dy) == axis
                || passageAxis(map, x + dx, y + dy) == axis) {
            return 0;
        }
        return axis;
    }

    private static int passageAxis(char[][] map, int x, int y) {
        if (!isOpen(map, x, y)) {
            return 0;
        }
        if (isWall(map, x, y - 1) && isWall(map, x, y + 1)
                && isOpen(map, x - 1, y) && isOpen(map, x + 1, y)) {
            return 1;
        }
        if (isWall(map, x - 1, y) && isWall(map, x + 1, y)
                && isOpen(map, x, y - 1) && isOpen(map, x, y + 1)) {
            return 2;
        }
        return 0;
    }

    private static boolean isOpen(char[][] map, int x, int y) {
        char c = tileAt(map, x, y);
        return c != '\0' && c != '*';
    }

    private static boolean isDoor(char[][] map, int x, int y) {
        return tileAt(map, x, y) == 'D';
    }

    private static boolean adjacentToWall(char[][] map, int x, int y) {
        return isWall(map, x, y - 1) || isWall(map, x, y + 1)
                || isWall(map, x - 1, y) || isWall(map, x + 1, y);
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
