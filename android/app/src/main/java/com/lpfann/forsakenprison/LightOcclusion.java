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
        double[] lights = occluded ? wallLightOrigins(map, originTileX, originTileY) : null;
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
                if (occluded) {
                    double targetX = originTileX + dx;
                    double targetY = originTileY + dy;
                    if (isWallTarget(map, originTileX, originTileY, targetX, targetY)) {
                        if (wallResponse(map, lights, targetX, targetY, true) <= 0.0) {
                            visibility = 0.0;
                        }
                    } else if (!visible(map, originTileX, originTileY, targetX, targetY)) {
                        visibility = 0.0;
                    }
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
     * Wand-/Tuerpixel werden gegen ihre freiliegende, dem Licht zugewandte
     * Flaeche getestet, erhalten die Antwort aus {@link #wallLightResponse}
     * und sind durch {@link #wallCap} gedeckelt. Das Maximum wird wie bei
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
        double[] lights = occluded ? wallLightOrigins(map, originTileX, originTileY) : null;
        double half = size / 2.0;
        int[] buf = new int[size * size];
        // Abdunklung (1 - Wandantwort) je Pixel; wird erst nach dem Blur
        // angewandt, sonst mischt der Blur seitliche Antworten in die Fläche
        // vor dem Helden und sie würde beim Zurücktreten heller.
        float[] dim = new float[size * size];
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
                double factor = shadowFloor + strength;
                if (occluded) {
                    double targetX = originTileX + dx;
                    double targetY = originTileY + dy;
                    if (isWallTarget(map, originTileX, originTileY, targetX, targetY)) {
                        intensity = Math.min(intensity, wallCap(dist));
                        double surface = wallResponse(map, lights, targetX, targetY, true);
                        if (surface <= 0.0) {
                            // Zugewandt, aber verschattet: nur der Restanteil.
                            surface = wallResponse(map, lights, targetX, targetY, false);
                            if (surface > 0.0) {
                                factor = shadowFloor;
                            }
                        }
                        dim[row + x] = (float) (1.0 - surface);
                    } else if (!visible(map, originTileX, originTileY, targetX, targetY)) {
                        factor = shadowFloor;
                    }
                }
                int alpha = (int) Math.round(255.0 * intensity * factor);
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
                int a = Math.round(buf[row + x] * (1f - dim[row + x]));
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
     * Weiche (Wrap-)Wandantwort. Boden und Entity-Zellen liefern 1. Auf einer
     * Wand/geschlossenen Tür zählt die beste freiliegende, dem Licht
     * zugewandte 4-Nachbar-Fläche mit {@code 0.5 + 0.5 * (normal dot toLight)},
     * gemessen an dem auf diese Fläche projizierten Zielpunkt; abgewandte
     * Flächen liefern 0. Verschattung wird hier nicht geprüft.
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
        if (!blocking(map, (int) Math.floor(targetX), (int) Math.floor(targetY))) {
            return 1.0;
        }
        return wallResponse(map, new double[]{originX, originY}, targetX, targetY, false);
    }

    /** Abstand eines projizierten Flächenpunkts vom Tile-Rand. */
    private static final double FACE_OFFSET = 1e-3;
    /** Abstand des Ersatzursprungs eines Wandlichts vor seiner Fläche. */
    private static final double WALL_LIGHT_PUSH = 0.25;

    /**
     * Deckel für die Helligkeit von Wandflächen: Das Kegelprofil steigt bis zum
     * Fokus an, eine Wand direkt vor dem Helden darf beim Zurücktreten aber
     * nicht heller werden.
     */
    private static double wallCap(double distTiles) {
        return Math.max(0.0, 0.95 - 0.03 * distTiles);
    }

    /** Ob das Ziel in einer Wand liegt (außer in der Zelle des Lichts selbst). */
    private static boolean isWallTarget(char[][] map, double ox, double oy,
                                        double tx, double ty) {
        int x = (int) Math.floor(tx);
        int y = (int) Math.floor(ty);
        return blocking(map, x, y)
                && (x != (int) Math.floor(ox) || y != (int) Math.floor(oy));
    }

    /**
     * Lichtursprünge (x/y-Paare) für Wandflächen. Liegt das Licht in einer Wand
     * (Fackel), läge es hinter der Ebene der Nachbarwände; es wird dann knapp
     * vor jede freiliegende Fläche seiner Zelle geschoben.
     */
    private static double[] wallLightOrigins(char[][] map, double ox, double oy) {
        int x = (int) Math.floor(ox);
        int y = (int) Math.floor(oy);
        if (!blocking(map, x, y)) {
            return new double[]{ox, oy};
        }
        double[] found = new double[8];
        int n = 0;
        if (!blocking(map, x - 1, y)) {
            found[n++] = x - WALL_LIGHT_PUSH;
            found[n++] = oy;
        }
        if (!blocking(map, x + 1, y)) {
            found[n++] = x + 1 + WALL_LIGHT_PUSH;
            found[n++] = oy;
        }
        if (!blocking(map, x, y - 1)) {
            found[n++] = ox;
            found[n++] = y - WALL_LIGHT_PUSH;
        }
        if (!blocking(map, x, y + 1)) {
            found[n++] = ox;
            found[n++] = y + 1 + WALL_LIGHT_PUSH;
        }
        return java.util.Arrays.copyOf(found, n);
    }

    /**
     * Beste Wrap-Antwort eines Wandpunkts über alle Ursprünge und alle ihnen
     * zugewandten freiliegenden Flächen der Zielzelle. Mit {@code trace} zählen
     * nur Flächen, deren projizierter Punkt vom Ursprung aus sichtbar ist.
     */
    private static double wallResponse(char[][] map, double[] lights,
                                       double tx, double ty, boolean trace) {
        int x = (int) Math.floor(tx);
        int y = (int) Math.floor(ty);
        boolean left = !blocking(map, x - 1, y);
        boolean right = !blocking(map, x + 1, y);
        boolean up = !blocking(map, x, y - 1);
        boolean down = !blocking(map, x, y + 1);
        double best = 0.0;
        for (int i = 0; i + 1 < lights.length; i += 2) {
            double ox = lights[i];
            double oy = lights[i + 1];
            if (left && ox < x) {
                best = faceResponse(map, ox, oy, x - FACE_OFFSET, ty, x - ox,
                        true, trace, best);
            }
            if (right && ox > x + 1) {
                best = faceResponse(map, ox, oy, x + 1 + FACE_OFFSET, ty, ox - (x + 1),
                        true, trace, best);
            }
            if (up && oy < y) {
                best = faceResponse(map, ox, oy, tx, y - FACE_OFFSET, y - oy,
                        false, trace, best);
            }
            if (down && oy > y + 1) {
                best = faceResponse(map, ox, oy, tx, y + 1 + FACE_OFFSET, oy - (y + 1),
                        false, trace, best);
            }
        }
        return best;
    }

    /** Maximum aus {@code best} und der Antwort einer Fläche im Abstand {@code height}. */
    private static double faceResponse(char[][] map, double ox, double oy,
                                       double faceX, double faceY, double height,
                                       boolean vertical, boolean trace, double best) {
        // Seitlicher Versatz entlang der Fläche (ohne den FACE_OFFSET).
        double along = vertical ? faceY - oy : faceX - ox;
        double cos = height / Math.hypot(height, along);
        double response = 0.5 + 0.5 * cos;
        if (response <= best || (trace && !visible(map, ox, oy, faceX, faceY))) {
            return best;
        }
        return response;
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
