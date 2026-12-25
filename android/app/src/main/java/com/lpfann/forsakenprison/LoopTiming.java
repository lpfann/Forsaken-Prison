package com.lpfann.forsakenprison;

/**
 * Reine Zeitrechnung für den Spiel-Loop, ohne Android-Abhängigkeiten.
 */
public final class LoopTiming {

    /** Sentinel für einen zurückgesetzten Deadline-Zustand (z. B. nach Pause). */
    public static final long RESET_DEADLINE = Long.MIN_VALUE;

    private LoopTiming() {
    }

    /** Feste Frame-Länge in Nanosekunden für {@code fps} (0 bei ungültigem fps). */
    public static long frameNanos(int fps) {
        if (fps <= 0) {
            return 0L;
        }
        return 1_000_000_000L / fps;
    }

    /**
     * Nächste feste Deadline in Nanosekunden. Ein Sentinel
     * {@link #RESET_DEADLINE} startet neu bei {@code now + frameNanos}.
     * Sonst wird die vorherige Deadline um genau {@code frameNanos}
     * fortgeschrieben; liegt sie mehr als einen Frame zurück, wird auf
     * {@code now} geklemmt, damit der Loop nicht in einen Aufhol-Burst verfällt.
     */
    public static long nextDeadline(long previousDeadline, long nowNanos, long frameNanos) {
        if (frameNanos <= 0L) {
            return nowNanos;
        }
        if (previousDeadline == RESET_DEADLINE) {
            return nowNanos + frameNanos;
        }
        if (previousDeadline > Long.MAX_VALUE - frameNanos) {
            return nowNanos + frameNanos;
        }
        long candidate = previousDeadline + frameNanos;
        if (nowNanos - candidate > frameNanos) {
            return nowNanos;
        }
        return candidate;
    }

    /** Schlafdauer bis zur Deadline in Nanosekunden (0, wenn bereits erreicht). */
    public static long sleepNanos(long nowNanos, long deadlineNanos) {
        if (deadlineNanos <= nowNanos) {
            return 0L;
        }
        return deadlineNanos - nowNanos;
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
