package com.lpfann.forsakenprison;

/**
 * Reine Java-Entscheidungen für die Wiederaufnahme einer aktiven Spielsitzung.
 * Die Werte werden in SharedPreferences bzw. dem Instance-State gespeichert.
 */
public final class SessionResumePolicy {

    public static final int NONE = -1;
    public static final int PLAYING = 0;
    public static final int PAUSE = 1;
    public static final int INVENTORY = 2;
    public static final int MAP = 3;

    private SessionResumePolicy() {
    }

    public static int resumeState(boolean activeMarker, boolean hasSave, int savedState) {
        if (!activeMarker || !hasSave) {
            return NONE;
        }
        if (savedState == PAUSE || savedState == INVENTORY || savedState == MAP) {
            return savedState;
        }
        // Ein unbekannter UI-Zustand darf nie einen gültigen Spielstand verwerfen.
        return PLAYING;
    }

    public static int backgroundState(boolean pauseOpen, boolean inventoryOpen,
                                      boolean mapOpen) {
        return mapOpen ? MAP : backgroundState(pauseOpen, inventoryOpen);
    }

    public static int backgroundState(boolean pauseOpen, boolean inventoryOpen) {
        if (inventoryOpen) {
            return INVENTORY;
        }
        if (pauseOpen) {
            return PAUSE;
        }
        return PLAYING;
    }
}
