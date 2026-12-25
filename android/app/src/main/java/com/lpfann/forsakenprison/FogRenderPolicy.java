package com.lpfann.forsakenprison;

/**
 * Android-freie Sichtbarkeitsregeln fuer den dreistufigen Fog-of-War.
 * Beide Arrays verwenden die Modellkonvention {@code true = verdeckt}.
 */
public final class FogRenderPolicy {
    public static final int VISIBLE = 0;
    public static final int REMEMBERED = 1;
    public static final int UNSEEN = 2;

    public static final int UNSEEN_COLOR = 0xFF000000;
    public static final float REMEMBERED_RED_SCALE = 0.32f;
    public static final float REMEMBERED_GREEN_SCALE = 0.35f;
    public static final float REMEMBERED_BLUE_SCALE = 0.42f;

    private FogRenderPolicy() {
    }

    /** Aktuelle Sicht hat Vorrang; danach trennt das Erkundungsgedaechtnis REMEMBERED von UNSEEN. */
    public static int stateAt(boolean[][] currentFog, boolean[][] unseenFog, int x, int y) {
        if (isCurrentlyVisible(currentFog, x, y)) {
            return VISIBLE;
        }
        if (contains(unseenFog, x, y) && !unseenFog[y][x]) {
            return REMEMBERED;
        }
        return UNSEEN;
    }

    /** Nur aktuell sichtbare Entities werden gezeichnet; der Held bleibt immer sichtbar. */
    public static boolean shouldDrawEntity(boolean[][] currentFog, String type, int x, int y) {
        return "Player".equals(type) || isCurrentlyVisible(currentFog, x, y);
    }

    /** Effekte, Animationen und Projektile gibt es nur in aktuell sichtbaren Kacheln. */
    public static boolean shouldDrawEffect(boolean[][] currentFog, int x, int y) {
        return isCurrentlyVisible(currentFog, x, y);
    }

    /**
     * Wie {@link #shouldDrawEntity(boolean[][], String, int, int)}, aber in
     * Weltpixeln: gezeichnet wird auch, was nur ins Sichtpolygon hineinragt.
     * Den verdeckten Rest schneidet die Maske des Renderers ab.
     */
    public static boolean shouldDrawEntity(boolean[][] currentFog, VisibilityPolygon view,
                                           String type, int px, int py, int tileSize) {
        return "Player".equals(type) || shouldDrawEffect(currentFog, view, px, py, tileSize);
    }

    /** Effekt/Objekt mit Kachelbox ab (px, py): sichtbare Kachel oder Polygonschnitt. */
    public static boolean shouldDrawEffect(boolean[][] currentFog, VisibilityPolygon view,
                                           int px, int py, int tileSize) {
        if (isCurrentlyVisible(currentFog, px / tileSize, py / tileSize)) {
            return true;
        }
        float size = tileSize;
        return view != null && view.intersectsBox(px / size, py / size,
                px / size + 1f, py / size + 1f);
    }

    /**
     * Schwebetexte liegen ueber Fog und Licht und duerfen deshalb nichts
     * Verdecktes verraten: Belohnungen, die der Spieler selbst ausgeloest hat,
     * erscheinen immer; Schadenszahlen nur, wenn ihre Ursprungskachel sichtbar
     * ist. Der Text steigt hoechstens eine halbe Kachel ueber den Ursprung.
     */
    public static boolean shouldDrawText(boolean[][] currentFog, String text, int px, int py,
                                         int tileSize) {
        if (text == null) {
            return false;
        }
        if (text.startsWith("+") || text.endsWith(" gefunden") || text.equals("LEVEL UP!")) {
            return true;
        }
        return isCurrentlyVisible(currentFog, px / tileSize, (py + tileSize / 2) / tileSize);
    }

    private static boolean isCurrentlyVisible(boolean[][] currentFog, int x, int y) {
        return contains(currentFog, x, y) && !currentFog[y][x];
    }

    private static boolean contains(boolean[][] array, int x, int y) {
        return array != null && y >= 0 && y < array.length && array[y] != null
                && x >= 0 && x < array[y].length;
    }
}
