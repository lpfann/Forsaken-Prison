package com.lpfann.forsakenprison;

/**
 * Dreifach-Puffer zwischen UI-Thread (Welt in Low-Res-Bitmap zeichnen) und
 * GL-Thread (Bitmap hochladen). Reine Java-Zustandsmaschine ohne Bitmaps,
 * damit sie ohne Android-Unit-Testumgebung testbar ist.
 *
 * <p>Slots durchlaufen FREE -> WRITING -> PENDING -> READING -> FREE.
 * Pro Slot gibt es höchstens einen PENDING-Frame; publiziert der UI-Thread
 * einen neueren Frame, während noch ein älterer PENDING ist, wird der ältere
 * verworfen (Latest-Wins, kein Rückstau). Sind alle Slots belegt, liefert
 * {@link #acquire()} -1 und der Aufrufer überspringt das Welt-Update.
 */
public final class ShaderFrameRing {

    public static final int CAPACITY = 3;

    private static final int FREE = 0;
    private static final int WRITING = 1;
    private static final int PENDING = 2;
    private static final int READING = 3;

    private final int[] state = new int[CAPACITY];
    private final float[] lowHp = new float[CAPACITY];
    private final boolean[] postFx = new boolean[CAPACITY];
    private final boolean[] pixelGrid = new boolean[CAPACITY];
    private final long[] timeMs = new long[CAPACITY];
    private final int[] width = new int[CAPACITY];
    private final int[] height = new int[CAPACITY];

    public ShaderFrameRing() {
    }

    /** Reserviert einen freien Slot zum Schreiben oder liefert -1. */
    public synchronized int acquire() {
        for (int i = 0; i < CAPACITY; i++) {
            if (state[i] == FREE) {
                state[i] = WRITING;
                return i;
            }
        }
        return -1;
    }

    /** Gibt einen reservierten, aber nicht publizierten Slot wieder frei. */
    public synchronized void cancel(int slot) {
        if (isValid(slot) && state[slot] == WRITING) {
            state[slot] = FREE;
        }
    }

    /**
     * Beendet das Schreiben in {@code slot} und macht ihn als neuesten Frame
     * sichtbar. Ein eventuell noch wartender älterer PENDING-Frame wird
     * verworfen (Latest-Wins).
     */
    public synchronized void publish(int slot, float lowHp, boolean postFx,
                                     boolean pixelGrid, long timeMs, int width, int height) {
        if (!isValid(slot) || state[slot] != WRITING) {
            throw new IllegalStateException("slot not writable: " + slot);
        }
        for (int i = 0; i < CAPACITY; i++) {
            if (i != slot && state[i] == PENDING) {
                state[i] = FREE;
            }
        }
        this.lowHp[slot] = lowHp;
        this.postFx[slot] = postFx;
        this.pixelGrid[slot] = pixelGrid;
        this.timeMs[slot] = timeMs;
        this.width[slot] = width;
        this.height[slot] = height;
        state[slot] = PENDING;
    }

    /** Nimmt den neuesten Frame zum Hochladen oder liefert -1. */
    public synchronized int take() {
        for (int i = 0; i < CAPACITY; i++) {
            if (state[i] == PENDING) {
                state[i] = READING;
                return i;
            }
        }
        return -1;
    }

    /** Gibt einen hochgeladenen Slot wieder frei; andere Zustände bleiben unberührt. */
    public synchronized void release(int slot) {
        if (isValid(slot) && state[slot] == READING) {
            state[slot] = FREE;
        }
    }

    /** Verwirft einen wartenden Frame (z. B. beim Umschalten auf Canvas). */
    public synchronized void discardPending() {
        for (int i = 0; i < CAPACITY; i++) {
            if (state[i] == PENDING) {
                state[i] = FREE;
            }
        }
    }

    /**
     * Gibt PENDING- und READING-Slots frei (z. B. bei Surface-Verlust);
     * WRITING bleibt geschützt, damit der UI-Thread weiterzeichnen kann.
     */
    public synchronized void releaseAll() {
        for (int i = 0; i < CAPACITY; i++) {
            if (state[i] == PENDING || state[i] == READING) {
                state[i] = FREE;
            }
        }
    }

    public synchronized float readLowHp(int slot) {
        return lowHp[slot];
    }

    public synchronized boolean readPostFx(int slot) {
        return postFx[slot];
    }

    public synchronized boolean readPixelGrid(int slot) {
        return pixelGrid[slot];
    }

    public synchronized long readTimeMs(int slot) {
        return timeMs[slot];
    }

    public synchronized int readWidth(int slot) {
        return width[slot];
    }

    public synchronized int readHeight(int slot) {
        return height[slot];
    }

    private static boolean isValid(int slot) {
        return slot >= 0 && slot < CAPACITY;
    }
}
