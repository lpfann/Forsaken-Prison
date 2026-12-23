package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer für schattenwerfende Lichter: erzeugt eine quadratische
 * Lichtmaske (Byte-Alpha 0..255, Ursprung in der Mitte) aus radialem,
 * nichtlinearem Falloff multipliziert mit Line-of-Sight-Sichtbarkeit.
 *
 * <p>Occlusion: Jede Karte-Zelle {@code != ' '} blockiert Licht (Wände,
 * Türen, …). Der Ursprung darf seine eigene Startzelle verlassen, auch wenn
 * diese selbst blockiert ist (Fackeln sitzen auf {@code *}-Wand-Tiles).
 * Danach blockiert jede weitere nicht-leere Zelle den Strahl (DDA-Grid-Traversal,
 * konservativ an Zell-Ecken, damit kein Licht durch Wanddiagonalen leckt).
 */
public final class LightOcclusion {

    /** Weichzeichnung der Maske (Box-Pass-Radius in Maskenpixeln, 2 Durchgänge). */
    private static final int PENUMBRA_RADIUS = 2;

    private LightOcclusion() {
    }

    /**
     * Berechnet eine Maske der Größe {@code size x size} (row-major,
     * Index {@code y * size + x}). Pixel außerhalb von {@code radiusTiles}
     * sind 0; enthalten ist der radiale Falloff
     * {@code (1 - (d/r)^2)^1.5} mal Sichtbarkeit (0 oder 1), anschließend
     * zweifach separiert weichgezeichnet (Penumbra an Schattengrenzen).
     *
     * @param map          Tile-Karte; {@code null} oder leer = keine Occlusion
     * @param originTileX  Lichtursprung in Tile-Einheiten (z. B. Tile + 0.5)
     * @param originTileY  Lichtursprung in Tile-Einheiten
     * @param radiusTiles  Lichtradius in Tiles
     * @param size         Kantenlänge der quadratischen Maske in Pixeln
     */
    public static byte[] computeMask(char[][] map, float originTileX, float originTileY,
                                     float radiusTiles, int size) {
        if (size <= 0) {
            return new byte[0];
        }
        byte[] mask = new byte[size * size];
        if (radiusTiles <= 0f || Float.isNaN(radiusTiles)
                || Float.isNaN(originTileX) || Float.isNaN(originTileY)) {
            return mask;
        }
        boolean occluded = hasCells(map);
        double half = size / 2.0;
        int[] buf = new int[size * size];
        for (int y = 0; y < size; y++) {
            double dy = ((y + 0.5) - half) / half * radiusTiles;
            int row = y * size;
            for (int x = 0; x < size; x++) {
                double dx = ((x + 0.5) - half) / half * radiusTiles;
                double dist = Math.sqrt(dx * dx + dy * dy);
                if (dist >= radiusTiles) {
                    continue;
                }
                double t = dist / radiusTiles;
                double falloff = Math.pow(1.0 - t * t, 1.5);
                if (falloff <= 0.0) {
                    continue;
                }
                if (occluded && !visible(map, originTileX, originTileY,
                        originTileX + dx, originTileY + dy)) {
                    continue;
                }
                int alpha = (int) Math.round(255.0 * falloff);
                if (alpha > 255) {
                    alpha = 255;
                }
                if (alpha > 0) {
                    buf[row + x] = alpha;
                }
            }
        }
        // Zwei separierbare Box-Pässe (horizontal + vertikal) als weiche Penumbra.
        int[] tmp = new int[size * size];
        for (int pass = 0; pass < 2; pass++) {
            blurHorizontal(buf, tmp, size, PENUMBRA_RADIUS);
            blurVertical(tmp, buf, size, PENUMBRA_RADIUS);
        }
        // Außerhalb des Radius bleibt die Maske exakt 0 (kein Leck am Rand).
        for (int y = 0; y < size; y++) {
            double dy = ((y + 0.5) - half) / half * radiusTiles;
            int row = y * size;
            for (int x = 0; x < size; x++) {
                double dx = ((x + 0.5) - half) / half * radiusTiles;
                if (dx * dx + dy * dy >= radiusTiles * radiusTiles) {
                    continue;
                }
                int a = buf[row + x];
                if (a > 0) {
                    if (a > 255) {
                        a = 255;
                    }
                    mask[row + x] = (byte) a;
                }
            }
        }
        return mask;
    }

    private static void blurHorizontal(int[] src, int[] dst, int size, int radius) {
        int window = 2 * radius + 1;
        for (int y = 0; y < size; y++) {
            int row = y * size;
            int sum = 0;
            for (int k = 0; k <= radius && k < size; k++) {
                sum += src[row + k];
            }
            for (int x = 0; x < size; x++) {
                dst[row + x] = sum / window;
                int add = x + radius + 1;
                if (add < size) {
                    sum += src[row + add];
                }
                int sub = x - radius;
                if (sub >= 0) {
                    sum -= src[row + sub];
                }
            }
        }
    }

    private static void blurVertical(int[] src, int[] dst, int size, int radius) {
        int window = 2 * radius + 1;
        for (int x = 0; x < size; x++) {
            int sum = 0;
            for (int k = 0; k <= radius && k < size; k++) {
                sum += src[k * size + x];
            }
            for (int y = 0; y < size; y++) {
                dst[y * size + x] = sum / window;
                int add = y + radius + 1;
                if (add < size) {
                    sum += src[add * size + x];
                }
                int sub = y - radius;
                if (sub >= 0) {
                    sum -= src[sub * size + x];
                }
            }
        }
    }

    /** Radialer Falloff-Anteil ohne Occlusion (0 an/außerhalb r, 1 im Zentrum). */
    public static double radialFalloff(double distTiles, double radiusTiles) {
        if (radiusTiles <= 0.0 || distTiles < 0.0 || distTiles >= radiusTiles) {
            return 0.0;
        }
        double t = distTiles / radiusTiles;
        return Math.pow(1.0 - t * t, 1.5);
    }

    private static boolean hasCells(char[][] map) {
        if (map == null || map.length == 0) {
            return false;
        }
        for (int y = 0; y < map.length; y++) {
            if (map[y] != null && map[y].length > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Sichtbarkeit vom Ursprung zum Ziel via DDA. Die Startzelle wird nicht
     * als Blocker gewertet; die Zielzelle selbst darf eine Wand sein (Wand-
     * flächen werden angestrahlt), dazwischenliegende Blocker stoppen den Strahl.
     */
    private static boolean visible(char[][] map, double ox, double oy, double tx, double ty) {
        int originX = (int) Math.floor(ox);
        int originY = (int) Math.floor(oy);
        int targetX = (int) Math.floor(tx);
        int targetY = (int) Math.floor(ty);
        if (originX == targetX && originY == targetY) {
            return true;
        }
        double dx = tx - ox;
        double dy = ty - oy;
        if (dx == 0.0 && dy == 0.0) {
            return true;
        }
        int stepX = dx > 0.0 ? 1 : (dx < 0.0 ? -1 : 0);
        int stepY = dy > 0.0 ? 1 : (dy < 0.0 ? -1 : 0);
        double tDeltaX = stepX != 0 ? Math.abs(1.0 / dx) : Double.POSITIVE_INFINITY;
        double tDeltaY = stepY != 0 ? Math.abs(1.0 / dy) : Double.POSITIVE_INFINITY;
        double tMaxX;
        if (stepX > 0) {
            tMaxX = (originX + 1 - ox) / dx;
        } else if (stepX < 0) {
            tMaxX = (originX - ox) / dx;
        } else {
            tMaxX = Double.POSITIVE_INFINITY;
        }
        double tMaxY;
        if (stepY > 0) {
            tMaxY = (originY + 1 - oy) / dy;
        } else if (stepY < 0) {
            tMaxY = (originY - oy) / dy;
        } else {
            tMaxY = Double.POSITIVE_INFINITY;
        }

        int cellX = originX;
        int cellY = originY;
        // Sicherheitsgrenze gegen Rundungs-Nichtterminierung (Map-Größe reicht).
        int maxSteps = Math.abs(targetX - originX) + Math.abs(targetY - originY) + 8;
        for (int step = 0; step < maxSteps; step++) {
            if (cellX == targetX && cellY == targetY) {
                return true;
            }
            if (Math.abs(tMaxX - tMaxY) <= 1e-12) {
                // Exakt durch eine Zellecke: beide Seitenzellen prüfen, damit
                // kein Licht durch Diagonalwände leckt.
                if (blocking(map, cellX + stepX, cellY)
                        || blocking(map, cellX, cellY + stepY)) {
                    return false;
                }
                cellX += stepX;
                cellY += stepY;
                tMaxX += tDeltaX;
                tMaxY += tDeltaY;
            } else if (tMaxX < tMaxY) {
                cellX += stepX;
                tMaxX += tDeltaX;
            } else {
                cellY += stepY;
                tMaxY += tDeltaY;
            }
            if (cellX == targetX && cellY == targetY) {
                return true;
            }
            if (blocking(map, cellX, cellY)) {
                return false;
            }
        }
        return cellX == targetX && cellY == targetY;
    }

    private static boolean blocking(char[][] map, int x, int y) {
        if (y < 0 || y >= map.length) {
            return true;
        }
        char[] row = map[y];
        if (row == null || x < 0 || x >= row.length) {
            return true;
        }
        return row[x] != ' ';
    }
}
