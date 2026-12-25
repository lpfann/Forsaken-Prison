package com.lpfann.forsakenprison;

import android.graphics.Bitmap;

/**
 * Synchronisierter, letzter-gewinnt-Zustand der GPU-Beleuchtung für genau
 * einen Weltframe. Der UI-Thread baut die Quellen in einem wiederverwendbaren
 * {@link Buffer} (ohne Allokationen pro Frame) und veröffentlicht sie; der
 * GL-Thread liest sie in einen ebenfalls wiederverwendbaren {@link Snapshot}.
 * Alle Quellen sind auf feste Obergrenzen gekappt; Alpha-Werte werden wie im
 * Canvas-Pfad auf 0..255 gerundet/geklemmt und als 0..1 normiert.
 *
 * <p>Cutout-Quellen liegen bereits in Lightmap-Pixeln vor (Mitte/Halbe),
 * additive Quellen in Welt-Low-Res-Pixeln (1:1 zur Szene). Die Dunkelfarbe
 * wird als premultipliziertes RGBA (r*a, g*a, b*a, a) geführt.
 */
public final class WorldLightingState {

    public static final int MAX_CUTOUTS = 48;
    public static final int MAX_ADDITIVE = 96;
    public static final int MAX_DIMENSION = 16384;

    /** Vom UI-Thread wiederverwendeter Schreibpuffer (feste Arrays). */
    public static final class Buffer {
        public int cutoutCount;
        public final Bitmap[] cutoutBitmap = new Bitmap[MAX_CUTOUTS];
        public final float[] cutoutCx = new float[MAX_CUTOUTS];
        public final float[] cutoutCy = new float[MAX_CUTOUTS];
        public final float[] cutoutHalf = new float[MAX_CUTOUTS];
        public final float[] cutoutAlpha = new float[MAX_CUTOUTS];

        public int additiveCount;
        public final Bitmap[] additiveBitmap = new Bitmap[MAX_ADDITIVE];
        public final float[] additiveCx = new float[MAX_ADDITIVE];
        public final float[] additiveCy = new float[MAX_ADDITIVE];
        public final float[] additiveHalf = new float[MAX_ADDITIVE];
        public final float[] additiveAlpha = new float[MAX_ADDITIVE];

        public void clear() {
            for (int i = 0; i < cutoutCount; i++) {
                cutoutBitmap[i] = null;
            }
            for (int i = 0; i < additiveCount; i++) {
                additiveBitmap[i] = null;
            }
            cutoutCount = 0;
            additiveCount = 0;
        }

        public boolean addCutout(Bitmap bitmap, float cx, float cy, float half,
                                 float alpha255) {
            if (cutoutCount >= MAX_CUTOUTS) {
                return false;
            }
            int i = cutoutCount++;
            cutoutBitmap[i] = bitmap;
            cutoutCx[i] = finiteOrZero(cx);
            cutoutCy[i] = finiteOrZero(cy);
            cutoutHalf[i] = sanitizeHalf(half);
            cutoutAlpha[i] = normalizeAlpha(alpha255);
            return true;
        }

        /** Skaliert eine Weltkoordinate/einen Radius in Lightmap-Pixel und fügt sie ein. */
        public boolean addScaledCutout(Bitmap bitmap, float worldCx, float worldCy,
                                       float worldHalf, float alpha255, float lightScale) {
            if (!(lightScale > 0f) || !Float.isFinite(lightScale)) {
                return false;
            }
            return addCutout(bitmap, worldCx * lightScale, worldCy * lightScale,
                    worldHalf * lightScale, alpha255);
        }

        public boolean addAdditive(Bitmap bitmap, float cx, float cy, float half,
                                   float alpha255) {
            if (additiveCount >= MAX_ADDITIVE) {
                return false;
            }
            int i = additiveCount++;
            additiveBitmap[i] = bitmap;
            additiveCx[i] = finiteOrZero(cx);
            additiveCy[i] = finiteOrZero(cy);
            additiveHalf[i] = sanitizeHalf(half);
            additiveAlpha[i] = normalizeAlpha(alpha255);
            return true;
        }
    }

    /** Vom GL-Thread wiederverwendeter Lesepuffer (feste Arrays). */
    public static final class Snapshot {
        public long sequence;
        public boolean valid;
        public boolean enabled;
        public float darkR;
        public float darkG;
        public float darkB;
        public float darkA;
        public int lightmapW;
        public int lightmapH;
        public int sceneW;
        public int sceneH;

        public int cutoutCount;
        public final Bitmap[] cutoutBitmap = new Bitmap[MAX_CUTOUTS];
        public final float[] cutoutCx = new float[MAX_CUTOUTS];
        public final float[] cutoutCy = new float[MAX_CUTOUTS];
        public final float[] cutoutHalf = new float[MAX_CUTOUTS];
        public final float[] cutoutAlpha = new float[MAX_CUTOUTS];

        public int additiveCount;
        public final Bitmap[] additiveBitmap = new Bitmap[MAX_ADDITIVE];
        public final float[] additiveCx = new float[MAX_ADDITIVE];
        public final float[] additiveCy = new float[MAX_ADDITIVE];
        public final float[] additiveHalf = new float[MAX_ADDITIVE];
        public final float[] additiveAlpha = new float[MAX_ADDITIVE];
    }

    private final Snapshot current = new Snapshot();
    private long sequence;

    /**
     * Veröffentlicht die neuesten Beleuchtungsdaten. Liefert {@code false}
     * (ohne Sequenz- oder Zustandsänderung), wenn Lightmap-/Szenenmaße
     * ungültig sind. Bei {@code enabled == false} werden keine Quellen
     * übernommen.
     */
    public synchronized boolean publish(boolean enabled, int darkArgb,
                                        int lightmapW, int lightmapH,
                                        int sceneW, int sceneH, Buffer src) {
        if (!isValidDimension(lightmapW) || !isValidDimension(lightmapH)
                || !isValidDimension(sceneW) || !isValidDimension(sceneH)) {
            return false;
        }
        sequence++;
        current.sequence = sequence;
        current.enabled = enabled;
        current.lightmapW = lightmapW;
        current.lightmapH = lightmapH;
        current.sceneW = sceneW;
        current.sceneH = sceneH;
        float a = ((darkArgb >>> 24) & 0xFF) / 255f;
        float r = ((darkArgb >> 16) & 0xFF) / 255f;
        float g = ((darkArgb >> 8) & 0xFF) / 255f;
        float b = (darkArgb & 0xFF) / 255f;
        current.darkR = r * a;
        current.darkG = g * a;
        current.darkB = b * a;
        current.darkA = a;

        int oldCutouts = current.cutoutCount;
        int oldAdditive = current.additiveCount;
        int newCutouts = 0;
        int newAdditive = 0;
        if (enabled && src != null) {
            newCutouts = Math.min(src.cutoutCount, MAX_CUTOUTS);
            for (int i = 0; i < newCutouts; i++) {
                current.cutoutBitmap[i] = src.cutoutBitmap[i];
                current.cutoutCx[i] = src.cutoutCx[i];
                current.cutoutCy[i] = src.cutoutCy[i];
                current.cutoutHalf[i] = src.cutoutHalf[i];
                current.cutoutAlpha[i] = src.cutoutAlpha[i];
            }
            newAdditive = Math.min(src.additiveCount, MAX_ADDITIVE);
            for (int i = 0; i < newAdditive; i++) {
                current.additiveBitmap[i] = src.additiveBitmap[i];
                current.additiveCx[i] = src.additiveCx[i];
                current.additiveCy[i] = src.additiveCy[i];
                current.additiveHalf[i] = src.additiveHalf[i];
                current.additiveAlpha[i] = src.additiveAlpha[i];
            }
        }
        for (int i = newCutouts; i < oldCutouts; i++) {
            current.cutoutBitmap[i] = null;
        }
        for (int i = newAdditive; i < oldAdditive; i++) {
            current.additiveBitmap[i] = null;
        }
        current.cutoutCount = newCutouts;
        current.additiveCount = newAdditive;
        current.valid = true;
        return true;
    }

    /** Verwirft den aktuellen Zustand (z. B. beim Ausblenden des Shaders). */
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
            out.enabled = false;
            out.cutoutCount = 0;
            out.additiveCount = 0;
            return false;
        }
        out.sequence = current.sequence;
        out.enabled = current.enabled;
        out.darkR = current.darkR;
        out.darkG = current.darkG;
        out.darkB = current.darkB;
        out.darkA = current.darkA;
        out.lightmapW = current.lightmapW;
        out.lightmapH = current.lightmapH;
        out.sceneW = current.sceneW;
        out.sceneH = current.sceneH;

        int oldCutouts = out.cutoutCount;
        int oldAdditive = out.additiveCount;
        int cutouts = current.cutoutCount;
        for (int i = 0; i < cutouts; i++) {
            out.cutoutBitmap[i] = current.cutoutBitmap[i];
            out.cutoutCx[i] = current.cutoutCx[i];
            out.cutoutCy[i] = current.cutoutCy[i];
            out.cutoutHalf[i] = current.cutoutHalf[i];
            out.cutoutAlpha[i] = current.cutoutAlpha[i];
        }
        for (int i = cutouts; i < oldCutouts; i++) {
            out.cutoutBitmap[i] = null;
        }
        out.cutoutCount = cutouts;

        int additive = current.additiveCount;
        for (int i = 0; i < additive; i++) {
            out.additiveBitmap[i] = current.additiveBitmap[i];
            out.additiveCx[i] = current.additiveCx[i];
            out.additiveCy[i] = current.additiveCy[i];
            out.additiveHalf[i] = current.additiveHalf[i];
            out.additiveAlpha[i] = current.additiveAlpha[i];
        }
        for (int i = additive; i < oldAdditive; i++) {
            out.additiveBitmap[i] = null;
        }
        out.additiveCount = additive;
        out.valid = true;
        return true;
    }

    public synchronized boolean isValid() {
        return current.valid;
    }

    public synchronized long sequence() {
        return sequence;
    }

    /** Pixelmaßstab Welt -> Lightmap (Lightmap-Höhe / Welthöhe). */
    public static float lightmapScale(int lightmapHeight, float worldHeight) {
        if (lightmapHeight <= 0 || !(worldHeight > 0f)
                || !Float.isFinite(worldHeight)) {
            return 0f;
        }
        return lightmapHeight / worldHeight;
    }

    /** Wie Canvas-clampAlpha: auf 0..255 runden/klemmen, als 0..1 normieren. */
    public static float normalizeAlpha(float alpha255) {
        if (Float.isNaN(alpha255) || alpha255 <= 0f) {
            return 0f;
        }
        if (alpha255 >= 255f) {
            return 1f;
        }
        int rounded = Math.round(alpha255);
        if (rounded <= 0) {
            return 0f;
        }
        if (rounded >= 255) {
            return 1f;
        }
        return rounded / 255f;
    }

    private static float finiteOrZero(float value) {
        return Float.isFinite(value) ? value : 0f;
    }

    private static float sanitizeHalf(float value) {
        if (!Float.isFinite(value) || value < 0f) {
            return 0f;
        }
        return value;
    }

    private static boolean isValidDimension(int value) {
        return value > 0 && value <= MAX_DIMENSION;
    }
}
