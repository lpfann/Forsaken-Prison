package com.lpfann.forsakenprison;

/**
 * Reine Entscheidungslogik für das automatische Speichern beim Wechsel in den
 * Hintergrund, ohne Android-Abhängigkeiten.
 */
public final class BackgroundSavePolicy {

    private BackgroundSavePolicy() {
    }

    public static boolean shouldSaveOnPause(boolean screenIsGame,
                                            boolean gameOverVisible,
                                            boolean modelGameOver) {
        return screenIsGame && !gameOverVisible && !modelGameOver;
    }
}
