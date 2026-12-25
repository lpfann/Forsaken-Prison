package com.lpfann.forsakenprison;

/**
 * Android-freier, synchronisierter Metadaten-Zustand für genau einen
 * GPU-Weltframe (Latest-Wins). Der UI-Thread veröffentlicht vor dem
 * RenderNode-Recording die Metadaten; der GL-Thread liest sie beim
 * Upload/Blit in einen wiederverwendbaren {@link Snapshot}, ohne pro Frame
 * zu allokieren. Ungültige Dimensionen werden abgelehnt, {@code lowHp} wird
 * auf 0..1 geklemmt und {@code timeMs} auf >= 0 begrenzt. Die Sequenznummer
 * steigt bei jedem akzeptierten Publish streng monoton.
 */
public final class WorldFrameState {

    /** Obergrenze für Low-Res-Dimensionen (Texture-/FBO-Grenzen). */
    public static final int MAX_DIMENSION = 16384;

    /** Vom Konsumenten wiederverwendbarer Lesepuffer. */
    public static final class Snapshot {
        public long sequence;
        public float lowHp;
        public boolean postFx;
        public boolean pixelGrid;
        public long timeMs;
        public int width;
        public int height;
        public boolean valid;
    }

    private final Snapshot current = new Snapshot();
    private long sequence;

    /**
     * Veröffentlicht die neuesten Frame-Metadaten. Liefert {@code false}
     * (und ändert nichts, insbesondere keine Sequenz), wenn Breite/Höhe
     * ungültig sind.
     */
    public synchronized boolean publish(float lowHp, boolean postFx,
                                        boolean pixelGrid, long timeMs,
                                        int width, int height) {
        if (!isValidDimension(width) || !isValidDimension(height)) {
            return false;
        }
        float hp;
        if (!Float.isFinite(lowHp)) {
            hp = 0f;
        } else if (lowHp < 0f) {
            hp = 0f;
        } else if (lowHp > 1f) {
            hp = 1f;
        } else {
            hp = lowHp;
        }
        sequence++;
        current.sequence = sequence;
        current.lowHp = hp;
        current.postFx = postFx;
        current.pixelGrid = pixelGrid;
        current.timeMs = Math.max(0L, timeMs);
        current.width = width;
        current.height = height;
        current.valid = true;
        return true;
    }

    /** Verwirft den aktuellen Frame (z. B. beim Ausblenden des Shaders). */
    public synchronized void discard() {
        current.valid = false;
    }

    /**
     * Kopiert den aktuellen Zustand nach {@code out} (ohne Allokation) und
     * liefert {@code true}, wenn ein gültiger Frame vorliegt.
     */
    public synchronized boolean read(Snapshot out) {
        if (out == null) {
            return false;
        }
        if (!current.valid) {
            out.valid = false;
            return false;
        }
        out.sequence = current.sequence;
        out.lowHp = current.lowHp;
        out.postFx = current.postFx;
        out.pixelGrid = current.pixelGrid;
        out.timeMs = current.timeMs;
        out.width = current.width;
        out.height = current.height;
        out.valid = true;
        return true;
    }

    /** Bequemer Snapshot (allokiert; für Tests/Diagnose, nicht im Hot-Path). */
    public synchronized Snapshot snapshot() {
        Snapshot s = new Snapshot();
        read(s);
        return s;
    }

    public synchronized boolean isValid() {
        return current.valid;
    }

    /** Sequenz des zuletzt akzeptierten Frames (auch nach {@link #discard()}). */
    public synchronized long sequence() {
        return sequence;
    }

    private static boolean isValidDimension(int value) {
        return value > 0 && value <= MAX_DIMENSION;
    }
}
