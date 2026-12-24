package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Reine Java-Helfer für die dynamische Beleuchtung: deterministische
 * Fackelpositionen auf Dungeonwänden, Sichtbarkeitsprüfung anhand des
 * Fog-of-War sowie Flacker-/Flammenkurven. Android-frei und unit-testbar.
 */
public final class LightingLayout {

    /** Mindestabstand zwischen zwei Fackeln in Tiles (Chebyshev-Distanz). */
    public static final int MIN_TORCH_DISTANCE = 4;
    /** Anzahl Frames in resources/torch.png (16x32 pro Frame). */
    public static final int FLAME_FRAMES = 4;
    /** Flammentempo in Frames pro Sekunde. */
    public static final float FLAME_FPS = 8f;

    private static final double TAU = Math.PI * 2.0;

    private LightingLayout() {
    }

    /**
     * Liefert deterministisch eine Liste von Wand-Tiles ({x, y}), die
     * 4-nachbarlich an begehbaren Boden (' ') grenzen, nicht an einer Tür
     * ('D') liegen und mindestens {@link #MIN_TORCH_DISTANCE} Tiles
     * auseinanderliegen. Die Kandidaten werden über einen Koordinaten-Hash
     * gemischt, damit die Fackeln gleichmäßig über den Dungeon verteilt sind.
     */
    public static List<int[]> torchTiles(char[][] map) {
        List<int[]> result = new ArrayList<>();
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
                if (row[x] != '*') {
                    continue;
                }
                if (!wallAdjacentToFloor(map, x, y) || DungeonDecor.isPillar(map, x, y)) {
                    continue;
                }
                if (nearDoor(map, x, y)) {
                    continue;
                }
                candidates.add(new int[]{x, y});
            }
        }
        Collections.sort(candidates, new Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                long ha = tileHash(a[0], a[1]);
                long hb = tileHash(b[0], b[1]);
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
            boolean farEnough = true;
            for (int j = 0; j < result.size(); j++) {
                int[] chosen = result.get(j);
                int dx = Math.abs(c[0] - chosen[0]);
                int dy = Math.abs(c[1] - chosen[1]);
                if (Math.max(dx, dy) < MIN_TORCH_DISTANCE) {
                    farEnough = false;
                    break;
                }
            }
            if (farEnough) {
                result.add(c);
            }
        }
        return result;
    }

    private static boolean wallAdjacentToFloor(char[][] map, int x, int y) {
        return isTile(map, x, y - 1, ' ') || isTile(map, x, y + 1, ' ')
                || isTile(map, x - 1, y, ' ') || isTile(map, x + 1, y, ' ');
    }

    private static boolean nearDoor(char[][] map, int x, int y) {
        return isTile(map, x, y, 'D')
                || isTile(map, x, y - 1, 'D') || isTile(map, x, y + 1, 'D')
                || isTile(map, x - 1, y, 'D') || isTile(map, x + 1, y, 'D');
    }

    private static boolean isTile(char[][] map, int x, int y, char expected) {
        if (map == null || y < 0 || y >= map.length || map[y] == null
                || x < 0 || x >= map[y].length) {
            return false;
        }
        return map[y][x] == expected;
    }

    /**
     * Eine Fackel beleuchtet nur, wenn mindestens ein angrenzendes Boden-Tile
     * bereits erkundet ist (fog[y][x] == false). Unerforschte Bereiche bleiben
     * dunkel, bis der Spieler sie entdeckt.
     */
    public static boolean isTorchLit(int tileX, int tileY, char[][] map, boolean[][] fog) {
        if (map == null || fog == null) {
            return false;
        }
        return exploredFloor(map, fog, tileX, tileY - 1)
                || exploredFloor(map, fog, tileX, tileY + 1)
                || exploredFloor(map, fog, tileX - 1, tileY)
                || exploredFloor(map, fog, tileX + 1, tileY);
    }

    private static boolean exploredFloor(char[][] map, boolean[][] fog, int x, int y) {
        if (!isTile(map, x, y, ' ')) {
            return false;
        }
        if (y < 0 || y >= fog.length || fog[y] == null || x < 0 || x >= fog[y].length) {
            return false;
        }
        return !fog[y][x];
    }

    /** 1-basierte deterministische Mischfunktion über die Tile-Koordinaten. */
    private static long tileHash(int x, int y) {
        long h = x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL;
        h ^= (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h ^= (h >>> 33);
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= (h >>> 33);
        return h;
    }

    private static double phase(int tileX, int tileY, int salt) {
        long h = tileHash(tileX + salt * 7919, tileY - salt * 104729);
        return ((h & 0xFFFFFFFFL) / (double) 0x100000000L) * TAU;
    }

    /** Flammen-Frame 0..FLAME_FRAMES-1 für die gegebene Zeit. */
    public static int flameFrame(long timeMillis, float fps) {
        if (fps <= 0f) {
            return 0;
        }
        long frame = (long) Math.floor((timeMillis / 1000.0) * fps);
        int idx = (int) (frame % FLAME_FRAMES);
        return idx < 0 ? idx + FLAME_FRAMES : idx;
    }

    /**
     * Fackel-Flackern als Radius-/Intensitätsmultiplikator (~0.90..1.10).
     * Deterministische Phase pro Tile, weiche Überlagerung mehrerer Sinus-
     * Terme (~3-7 Hz), kein Stroboskop.
     */
    public static float torchFlicker(int tileX, int tileY, long timeMillis) {
        double t = timeMillis / 1000.0;
        double p1 = phase(tileX, tileY, 1);
        double p2 = phase(tileX, tileY, 2);
        double p3 = phase(tileX, tileY, 3);
        double v = 0.5 * Math.sin(t * TAU * 3.1 + p1)
                + 0.3 * Math.sin(t * TAU * 5.7 + p2)
                + 0.2 * Math.sin(t * TAU * 7.3 + p3);
        return 1.0f + 0.10f * (float) v;
    }

    /** Spielerlicht atmet leicht (~0.96..1.04), unabhängig von Tile-Koordinaten. */
    public static float playerPulse(long timeMillis) {
        double t = timeMillis / 1000.0;
        double v = 0.6 * Math.sin(t * TAU * 0.8)
                + 0.4 * Math.sin(t * TAU * 1.9 + 1.3);
        return 1.0f + 0.04f * (float) v;
    }

    /** Weicher 0..1-Puls (~1,6 Hz) für den roten Niedrig-HP-Rand. */
    public static float lowHpPulse(long timeMillis) {
        double t = timeMillis / 1000.0;
        return (float) (0.5 - 0.5 * Math.cos(t * TAU * 1.6));
    }
}
