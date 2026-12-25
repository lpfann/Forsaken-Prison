package com.lpfann.forsakenprison;

/** Android-freie Regeln für den lokalen Lichthof um Schlüssel und Treppe. */
final class TileGlow {
    enum Mode { NONE, STATIC, PULSE }

    static final int GOLD = 0xFFFFD447;
    static final int RED = 0xFFFF5A48;
    static final int GREEN = 0xFF52F282;
    static final long PERIOD_MILLIS = 1800L;

    private TileGlow() {
    }

    /**
     * Pulsieren gibt es nur in Sicht; erkundete Treppen außer Sicht behalten
     * eine stille Markierung.
     */
    static Mode mode(String type, boolean visible, boolean explored) {
        boolean stairs = "Stairs".equals(type);
        if (!stairs && !"Key".equals(type)) {
            return Mode.NONE;
        }
        if (visible) {
            return Mode.PULSE;
        }
        return stairs && explored ? Mode.STATIC : Mode.NONE;
    }

    static int color(String type, boolean locked) {
        if ("Key".equals(type)) {
            return GOLD;
        }
        return locked ? RED : GREEN;
    }

    /** Sanftes Pulsieren zwischen 0,65 und 1. */
    static float strength(long millis) {
        double phase = (millis % PERIOD_MILLIS) / (double) PERIOD_MILLIS;
        return (float) (0.825 + 0.175 * Math.sin(phase * 2.0 * Math.PI));
    }
}
