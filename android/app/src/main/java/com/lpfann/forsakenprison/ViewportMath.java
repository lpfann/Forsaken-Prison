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
     * Kamera-X (linke Weltkante) für eine Spielermitte. Der Spieler bleibt
     * immer exakt in der Mitte des Viewports, auch an oder nahe den
     * Kartengrenzen; außerhalb der Karte zeigt der View den dunklen Void.
     */
    public static float viewportX(float playerCenterX, float worldW) {
        if (worldW <= 0f || !Float.isFinite(worldW)) {
            return 0f;
        }
        if (!Float.isFinite(playerCenterX)) {
            return 0f;
        }
        return playerCenterX - worldW / 2f;
    }

    /** Kamera-Y (obere Weltkante), analog zu {@link #viewportX}. */
    public static float viewportY(float playerCenterY, float worldH) {
        if (worldH <= 0f || !Float.isFinite(worldH)) {
            return 0f;
        }
        if (!Float.isFinite(playerCenterY)) {
            return 0f;
        }
        return playerCenterY - worldH / 2f;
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
