package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer für schattenwerfende Lichter: erzeugt eine quadratische
 * Lichtmaske (Byte-Alpha 0..255, Ursprung in der Mitte) aus radialem,
 * nichtlinearem Falloff multipliziert mit Line-of-Sight-Sichtbarkeit.
 *
 * <p>Occlusion: Nur echte Wände ({@code '*'}) und geschlossene Türen
 * ({@code 'D'}) blockieren Licht. Entity-Icons (Spieler, Monster, Truhen,
 * Gegenstände …) und offene Türen ({@code ' '}) sind transparent. Der Ursprung
 * darf seine eigene Startzelle verlassen, auch wenn diese selbst blockiert ist
 * (Fackeln sitzen auf {@code *}-Wand-Tiles). Danach blockiert jede weitere
 * Occluder-Zelle den Strahl (DDA-Grid-Traversal, konservativ an Zell-Ecken,
 * damit kein Licht durch Wanddiagonalen leckt).
 */
public final class LightOcclusion {

    /** Standard-Occlusion (volle Schattenwirkung) für die 5-Argument-Variante. */
    public static final double DEFAULT_OCCLUSION_STRENGTH = 1.0;

    private LightOcclusion() {
    }

    /** Ob eine Kartenzelle Licht blockiert (Wand oder geschlossene Tür). */
    public static boolean isOccluder(char cell) {
        return cell == '*' || cell == 'D';
    }

    /**
     * Deterministische Signatur aller Licht-Occluder ({@code '*'}/{@code 'D'})
     * inklusive Kartendimensionen. Entity-Icons und offene Türen gehen nicht
     * ein; Änderungen an Wänden oder Türen ändern die Signatur.
     */
    public static long occluderSignature(char[][] map) {
        long h = 0xcbf29ce484222325L;
        if (map == null) {
            return h;
        }
        h = mixSignature(h, map.length);
        for (int y = 0; y < map.length; y++) {
            char[] row = map[y];
            if (row == null) {
                h = mixSignature(h, -1L);
                continue;
            }
            h = mixSignature(h, row.length);
            for (int x = 0; x < row.length; x++) {
                char c = row[x];
                if (!isOccluder(c)) {
                    continue;
                }
                h = mixSignature(h, ((long) y << 32) ^ (x & 0xFFFFFFFFL));
                h = mixSignature(h, c);
            }
        }
        return h;
    }

    private static long mixSignature(long h, long value) {
        h ^= value;
        return h * 0x100000001b3L;
    }

    /**
     * Berechnet eine Maske der Größe {@code size x size} (row-major,
     * Index {@code y * size + x}) mit voller Schattenwirkung
     * ({@code occlusionStrength = 1}). Pixel außerhalb von {@code radiusTiles}
     * sind 0.
     */
    public static byte[] computeMask(char[][] map, float originTileX, float originTileY,
                                     float radiusTiles, int size) {
        return computeMask(map, originTileX, originTileY, radiusTiles, size,
                DEFAULT_OCCLUSION_STRENGTH);
    }

    /**
     * Berechnet eine Maske der Größe {@code size x size} (row-major,
     * Index {@code y * size + x}). Pixel außerhalb von {@code radiusTiles}
     * sind 0; enthalten ist der radiale Falloff
     * {@code (1 - (d/r)^2)^1.5} multipliziert mit
     * {@code 1 - occlusionStrength + occlusionStrength * visibility}
     * (visibility 0 oder 1 vor dem Blur), anschließend zweifach separiert
     * weichgezeichnet (breitere Penumbra an Schattengrenzen).
     *
     * <p>{@code occlusionStrength = 0} liefert reines Radiallicht (Wände
     * wirkungslos), {@code 1} die volle Blockade. Werte nahe 1 (z. B. 0,91/0,95)
     * lassen hinter Wänden nur einen minimalen Rest (~1 - strength), der von
     * der Penumbra-Blur weich ausläuft; nur {@code '*'}/{@code 'D'} blockieren.
     *
     * @param map          Tile-Karte; {@code null} oder leer = keine Occlusion
     * @param originTileX  Lichtursprung in Tile-Einheiten (z. B. Tile + 0.5)
     * @param originTileY  Lichtursprung in Tile-Einheiten
     * @param radiusTiles  Lichtradius in Tiles
     * @param size         Kantenlänge der quadratischen Maske in Pixeln
     * @param occlusionStrength Schattenstärke 0..1 (geklemmt)
     */
    public static byte[] computeMask(char[][] map, float originTileX, float originTileY,
                                     float radiusTiles, int size, double occlusionStrength) {
        if (size <= 0) {
            return new byte[0];
        }
        byte[] mask = new byte[size * size];
        if (radiusTiles <= 0f || Float.isNaN(radiusTiles)
                || Float.isNaN(originTileX) || Float.isNaN(originTileY)) {
            return mask;
        }
        double strength = occlusionStrength;
        if (Double.isNaN(strength) || strength < 0.0) {
            strength = 0.0;
        } else if (strength > 1.0) {
            strength = 1.0;
        }
        double shadowFloor = 1.0 - strength;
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
                double visibility = 1.0;
                if (occluded && !visible(map, originTileX, originTileY,
                        originTileX + dx, originTileY + dy)) {
                    visibility = 0.0;
                }
                double factor = shadowFloor + strength * visibility;
                int alpha = (int) Math.round(255.0 * falloff * factor);
                if (alpha > 255) {
                    alpha = 255;
                }
                if (alpha > 0) {
                    buf[row + x] = alpha;
                }
            }
        }
        // Zwei separierbare Box-Pässe (horizontal + vertikal) als weiche
        // Penumbra; Radius skaliert mit der Maskengröße (192 -> 6 px).
        int blurRadius = Math.max(2, Math.round(size / 32f));
        int[] tmp = new int[size * size];
        for (int pass = 0; pass < 2; pass++) {
            blurHorizontal(buf, tmp, size, blurRadius);
            blurVertical(tmp, buf, size, blurRadius);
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

    /**
     * Kombinierte Spielermaske aus Radiallicht ({@code baseRadiusTiles}) und
     * gerichtetem Lichtkegel ({@code coneRadiusTiles}, {@code coneHalfAngleDeg})
     * in Blickrichtung {@code (dirX, dirY)}. Beide Anteile nutzen
     * {@link HeroLightCone#distanceAttenuation(double)} und werden pro Pixel
     * mit derselben DDA-Sichtbarkeit und {@code occlusionStrength} gewichtet.
     * Wand-/Tuerpixel erhalten zusaetzlich die Lambert-Antwort aus
     * {@link #wallLightResponse}. Das Maximum wird wie bei
     * {@link #computeMask} zweifach weich geblurt; ausserhalb des groesseren
     * Radius bleibt die Maske 0.
     */
    public static byte[] computeHeroMask(char[][] map, float originTileX, float originTileY,
                                         float baseRadiusTiles, float coneRadiusTiles,
                                         float coneHalfAngleDeg, float dirX, float dirY,
                                         float coneStrength, int size,
                                         double occlusionStrength) {
        if (size <= 0) {
            return new byte[0];
        }
        byte[] mask = new byte[size * size];
        if (Float.isNaN(originTileX) || Float.isNaN(originTileY)
                || Float.isNaN(baseRadiusTiles) || Float.isNaN(coneRadiusTiles)) {
            return mask;
        }
        double baseR = Math.max(0.0, baseRadiusTiles);
        double coneR = Math.max(0.0, coneRadiusTiles);
        double outerR = Math.max(baseR, coneR);
        if (outerR <= 0.0) {
            return mask;
        }
        double coneScale = coneStrength;
        if (Float.isNaN(coneStrength) || coneScale < 0.0) {
            coneScale = 0.0;
        } else if (coneScale > 1.0) {
            coneScale = 1.0;
        }
        double halfAngle = coneHalfAngleDeg;
        if (Float.isNaN(coneHalfAngleDeg) || halfAngle < 0.0) {
            halfAngle = 0.0;
        } else if (halfAngle > 180.0) {
            halfAngle = 180.0;
        }
        double strength = occlusionStrength;
        if (Double.isNaN(strength) || strength < 0.0) {
            strength = 0.0;
        } else if (strength > 1.0) {
            strength = 1.0;
        }
        double shadowFloor = 1.0 - strength;
        boolean occluded = hasCells(map);
        double half = size / 2.0;
        int[] buf = new int[size * size];
        for (int y = 0; y < size; y++) {
            double dy = ((y + 0.5) - half) / half * outerR;
            int row = y * size;
            for (int x = 0; x < size; x++) {
                double dx = ((x + 0.5) - half) / half * outerR;
                double dist = Math.sqrt(dx * dx + dy * dy);
                if (dist >= outerR) {
                    continue;
                }
                double base = dist < baseR
                        ? Math.pow(1.0 - (dist / baseR) * (dist / baseR), 1.5)
                        * HeroLightCone.distanceAttenuation(dist)
                        : 0.0;
                double cone = 0.0;
                if (coneR > 0.0 && halfAngle > 0.0 && coneScale > 0.0) {
                    cone = HeroLightCone.alphaFactor(dx, dy, dirX, dirY,
                            coneR, halfAngle) * coneScale;
                }
                double intensity = Math.max(base, cone);
                if (intensity <= 0.0) {
                    continue;
                }
                double targetX = originTileX + dx;
                double targetY = originTileY + dy;
                double surface = occluded
                        ? wallLightResponse(map, originTileX, originTileY, targetX, targetY)
                        : 1.0;
                if (surface <= 0.0) {
                    continue;
                }
                double visibility = 1.0;
                if (occluded && !visible(map, originTileX, originTileY, targetX, targetY)) {
                    visibility = 0.0;
                }
                double factor = shadowFloor + strength * visibility;
                int alpha = (int) Math.round(255.0 * intensity * surface * factor);
                if (alpha > 255) {
                    alpha = 255;
                }
                if (alpha > 0) {
                    buf[row + x] = alpha;
                }
            }
        }
        int blurRadius = Math.max(2, Math.round(size / 32f));
        int[] tmp = new int[size * size];
        for (int pass = 0; pass < 2; pass++) {
            blurHorizontal(buf, tmp, size, blurRadius);
            blurVertical(tmp, buf, size, blurRadius);
        }
        for (int y = 0; y < size; y++) {
            double dy = ((y + 0.5) - half) / half * outerR;
            int row = y * size;
            for (int x = 0; x < size; x++) {
                double dx = ((x + 0.5) - half) / half * outerR;
                if (dx * dx + dy * dy >= outerR * outerR) {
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

    /**
     * Lambert-artige direkte Wandantwort fuer die Spielermaske. Boden und
     * Entity-Zellen liefern 1. Auf einer Wand/geschlossenen Tuer wird die
     * beste zur Karte hin freiliegende 4-Nachbar-Flaechennormale verwendet;
     * ihre Antwort ist {@code max(0, normal dot toLight)}. Dadurch werden
     * streifend oder von hinten getroffene Wandflächen gedimmt, ohne Fackeln
     * oder die unoccludierte Fallback-Maske zu veraendern.
     */
    public static double wallLightResponse(char[][] map, double originX, double originY,
                                           double targetX, double targetY) {
        if (!hasCells(map)) {
            return 1.0;
        }
        if (!Double.isFinite(originX) || !Double.isFinite(originY)
                || !Double.isFinite(targetX) || !Double.isFinite(targetY)) {
            return 0.0;
        }
        int tileX = (int) Math.floor(targetX);
        int tileY = (int) Math.floor(targetY);
        if (!blocking(map, tileX, tileY)) {
            return 1.0;
        }
        double lightX = originX - targetX;
        double lightY = originY - targetY;
        double distance = Math.sqrt(lightX * lightX + lightY * lightY);
        if (!Double.isFinite(distance)) {
            return 0.0;
        }
        if (distance < 1e-9) {
            return 1.0;
        }
        double best = 0.0;
        if (!blocking(map, tileX - 1, tileY)) {
            best = Math.max(best, -lightX / distance);
        }
        if (!blocking(map, tileX + 1, tileY)) {
            best = Math.max(best, lightX / distance);
        }
        if (!blocking(map, tileX, tileY - 1)) {
            best = Math.max(best, -lightY / distance);
        }
        if (!blocking(map, tileX, tileY + 1)) {
            best = Math.max(best, lightY / distance);
        }
        return Math.min(1.0, Math.max(0.0, best));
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
        return isOccluder(row[x]);
    }
}
