package com.lpfann.forsakenprison;

/**
 * Reine Zeitrechnung für den Spiel-Loop, ohne Android-Abhängigkeiten.
 */
public final class LoopTiming {

    private LoopTiming() {
    }

    /**
     * Liefert die Schlafdauer in Millisekunden bis zum nächsten Tick.
     *
     * Ein negativer Delta (Zeitstempel aus einer anderen nanoTime-Epoche) oder
     * ein bereits verstrichener Tick führt zu 0, ebenso ein Delta, das einen Tick
     * oder mehr umfasst. Die Rückgabe ist nie negativ und nie größer als
     * {@code gameTick}.
     */
    public static long sleepMillis(long deltaNs, int gameTick) {
        if (gameTick <= 0 || deltaNs < 0) {
            return 0;
        }
        double elapsedMs = deltaNs / 1e6;
        if (elapsedMs >= gameTick) {
            return 0;
        }
        long sleep = (long) (gameTick - elapsedMs);
        if (sleep < 0) {
            return 0;
        }
        return Math.min(sleep, gameTick);
    }
}
