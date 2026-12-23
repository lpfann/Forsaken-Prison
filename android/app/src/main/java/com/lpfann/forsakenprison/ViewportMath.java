package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer für den dynamischen, randlosen Spiel-Viewport.
 * Die Welthöhe bleibt bei 10 Tiles (quadratische Tile-Pixel), die sichtbare
 * Breite folgt aus dem Seitenverhältnis des tatsächlichen GameView.
 */
public final class ViewportMath {

    public static final int FIELDSIZE = 40;
    public static final int VISIBLE_ROWS = 10;
    public static final float WORLD_HEIGHT = VISIBLE_ROWS * (float) FIELDSIZE;
    public static final int LIGHTMAP_HEIGHT = 200;

    private ViewportMath() {
    }

    /** Pixel-pro-Welteinheit; die Höhe zeigt immer {@link #VISIBLE_ROWS} Tiles. */
    public static float scale(int viewW, int viewH) {
        int h = Math.max(1, viewH);
        return h / WORLD_HEIGHT;
    }

    /** Sichtbare Welthöhe in logischen Einheiten (immer 10 Tiles). */
    public static float worldHeight(int viewW, int viewH) {
        return WORLD_HEIGHT;
    }

    /** Sichtbare Weltbreite in logischen Einheiten, passend zur View-Breite. */
    public static float worldWidth(int viewW, int viewH) {
        int w = Math.max(0, viewW);
        int h = Math.max(1, viewH);
        return w * WORLD_HEIGHT / (float) h;
    }

    /** Sichtbare Spalten in Tiles. */
    public static float visibleCols(int viewW, int viewH) {
        return worldWidth(viewW, viewH) / FIELDSIZE;
    }

    /** Sichtbare Zeilen in Tiles. */
    public static float visibleRows(int viewW, int viewH) {
        return worldHeight(viewW, viewH) / FIELDSIZE;
    }

    /**
     * Kamera-X (linke Weltkante) für eine Spielermitte. Kleiner als die Welt:
     * an die Kartenränder geklemmt. Ist die Karte schmaler als der Viewport,
     * wird sie mittig zentriert (negativer Offset).
     */
    public static float viewportX(float playerCenterX, float mapWidthLogical, float worldW) {
        if (worldW <= 0f) {
            return 0f;
        }
        if (mapWidthLogical <= worldW) {
            return (mapWidthLogical - worldW) / 2f;
        }
        float max = mapWidthLogical - worldW;
        float v = playerCenterX - worldW / 2f;
        if (v < 0f) {
            return 0f;
        }
        if (v > max) {
            return max;
        }
        return v;
    }

    /** Kamera-Y (obere Weltkante), analog zu {@link #viewportX}. */
    public static float viewportY(float playerCenterY, float mapHeightLogical, float worldH) {
        if (worldH <= 0f) {
            return 0f;
        }
        if (mapHeightLogical <= worldH) {
            return (mapHeightLogical - worldH) / 2f;
        }
        float max = mapHeightLogical - worldH;
        float v = playerCenterY - worldH / 2f;
        if (v < 0f) {
            return 0f;
        }
        if (v > max) {
            return max;
        }
        return v;
    }

    /**
     * Lichtkartenbreite mit fester Höhe {@code lightmapH} und gleichem
     * Pixelmaßstab wie die Höhe. Aufgerundet, damit die Welt vollständig
     * abgedeckt ist; die Maske wird mit identischem Skalierungsfaktor in X/Y
     * gezeichnet (keine Verzerrung).
     */
    public static int lightmapWidth(float worldW, float worldH, int lightmapH) {
        if (worldH <= 0f || worldW <= 0f || lightmapH <= 0) {
            return Math.max(1, lightmapH);
        }
        int w = (int) Math.ceil(worldW * lightmapH / worldH);
        return Math.max(1, w);
    }
}
