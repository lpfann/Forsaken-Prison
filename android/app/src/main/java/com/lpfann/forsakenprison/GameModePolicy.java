package com.lpfann.forsakenprison;

/**
 * Android-freie Abbildung der {@code android.app.GameManager.GAME_MODE_*}
 * Konstanten auf Ziel-Bildrate und Anzeige-Label. Die Konstanten werden
 * gespiegelt, damit die Klasse ohne Android-Framework unit-testbar bleibt.
 */
public final class GameModePolicy {

    public static final int GAME_MODE_UNSUPPORTED = 0;
    public static final int GAME_MODE_STANDARD = 1;
    public static final int GAME_MODE_PERFORMANCE = 2;
    public static final int GAME_MODE_BATTERY = 3;
    public static final int GAME_MODE_CUSTOM = 4;

    private GameModePolicy() {
    }

    /**
     * Ziel-Bildrate aus Game Mode und Display-Zielrate (bereits aus der
     * maximalen Display-Wiederholrate gewählt, z. B. 60/90/120).
     *
     * <ul>
     *   <li>PERFORMANCE: Display-Maximum (bis 120 Hz)</li>
     *   <li>BATTERY: 60 Hz, sofern das Display 60 Hz kann, sonst Display-Ziel</li>
     *   <li>STANDARD / UNSUPPORTED / CUSTOM / unbekannt: Display-Ziel</li>
     * </ul>
     * Ergebnis ist auf [30, 120] Hz geklemmt.
     */
    public static int targetFps(int gameMode, int displayTargetFps) {
        int display = TargetFps.clamp(displayTargetFps);
        switch (gameMode) {
            case GAME_MODE_BATTERY:
                return display >= TargetFps.HZ_60 ? TargetFps.HZ_60 : display;
            case GAME_MODE_PERFORMANCE:
            case GAME_MODE_STANDARD:
            case GAME_MODE_UNSUPPORTED:
            case GAME_MODE_CUSTOM:
            default:
                return display;
        }
    }

    /** Lesbares Label für Debug-Overlay/Hilfe. */
    public static String label(int gameMode) {
        switch (gameMode) {
            case GAME_MODE_PERFORMANCE:
                return "Performance";
            case GAME_MODE_STANDARD:
                return "Standard";
            case GAME_MODE_BATTERY:
                return "Akku";
            case GAME_MODE_CUSTOM:
                return "Benutzerdefiniert";
            case GAME_MODE_UNSUPPORTED:
                return "Nicht unterstützt";
            default:
                return "Unbekannt";
        }
    }
}
