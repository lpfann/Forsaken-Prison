package com.lpfann.forsakenprison;

/**
 * Wählt die Ziel-Bildrate des Game-Loops aus der maximalen
 * Display-Wiederholrate (Android-frei, deterministisch).
 */
public final class TargetFps {

    public static final int HZ_60 = 60;
    public static final int HZ_90 = 90;
    public static final int HZ_120 = 120;

    private TargetFps() {
    }

    /**
     * 120 Hz ab 119,5 Hz, 90 Hz ab 89,5 Hz, sonst 60 Hz. Ungültige Werte
     * (NaN, unendlich, 0 oder negativ) fallen auf 60 Hz zurück.
     */
    public static int choose(float maxRefreshHz) {
        if (!Float.isFinite(maxRefreshHz) || maxRefreshHz <= 0f) {
            return HZ_60;
        }
        if (maxRefreshHz >= 119.5f) {
            return HZ_120;
        }
        if (maxRefreshHz >= 89.5f) {
            return HZ_90;
        }
        return HZ_60;
    }

    /** Klemmt eine Zielrate auf das unterstützte Fenster [30, 120] Hz. */
    public static int clamp(int fps) {
        if (fps < 30) {
            return 30;
        }
        if (fps > HZ_120) {
            return HZ_120;
        }
        return fps;
    }
}
