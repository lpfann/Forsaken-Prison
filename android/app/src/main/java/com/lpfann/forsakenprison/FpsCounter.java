package com.lpfann.forsakenprison;

/**
 * FPS-Zähler über ein gleitendes Zeitfenster (Android-frei).
 * Nicht-monotone Zeitstempel werden ignoriert; ein veraltetes Fenster
 * (länger als {@link #STALE_NANOS} kein Frame) liefert 0 FPS.
 */
public final class FpsCounter {

    public static final int DEFAULT_WINDOW = 60;
    public static final float MAX_FPS = 1000f;
    public static final long STALE_NANOS = 2_000_000_000L;

    private final long[] timesNanos;
    private int count;
    private int next;
    private boolean hasLast;
    private long lastNanos;

    public FpsCounter() {
        this(DEFAULT_WINDOW);
    }

    public FpsCounter(int capacity) {
        timesNanos = new long[Math.max(2, capacity)];
    }

    public void record(long nanoTime) {
        if (hasLast && nanoTime <= lastNanos) {
            return;
        }
        hasLast = true;
        lastNanos = nanoTime;
        if (count == timesNanos.length) {
            timesNanos[next] = nanoTime;
        } else {
            timesNanos[count++] = nanoTime;
        }
        next = (next + 1) % timesNanos.length;
    }

    /**
     * FPS über das aktuelle Fenster: (Anzahl Intervalle) / (neueste - älteste).
     * -1 bei weniger als zwei Frames, 0 bei veraltetem Fenster.
     */
    public float fps(long nowNanos) {
        if (count < 2) {
            return -1f;
        }
        long oldest;
        long newest;
        if (count < timesNanos.length) {
            oldest = timesNanos[0];
            newest = timesNanos[count - 1];
        } else {
            oldest = timesNanos[next];
            int newestIndex = next == 0 ? timesNanos.length - 1 : next - 1;
            newest = timesNanos[newestIndex];
        }
        if (nowNanos > newest && nowNanos - newest > STALE_NANOS) {
            return 0f;
        }
        long span = newest - oldest;
        if (span <= 0L) {
            return 0f;
        }
        double fps = (count - 1) * 1_000_000_000.0 / span;
        if (!Double.isFinite(fps) || fps < 0.0) {
            return 0f;
        }
        return (float) Math.min(fps, MAX_FPS);
    }

    public int count() {
        return count;
    }

    public void reset() {
        count = 0;
        next = 0;
        hasLast = false;
        lastNanos = 0L;
    }
}
