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

    private static boolean isCurrentlyVisible(boolean[][] currentFog, int x, int y) {
        return contains(currentFog, x, y) && !currentFog[y][x];
    }

    private static boolean contains(boolean[][] array, int x, int y) {
        return array != null && y >= 0 && y < array.length && array[y] != null
                && x >= 0 && x < array[y].length;
    }
}
