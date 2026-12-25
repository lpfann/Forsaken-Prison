package com.lpfann.forsakenprison;

import android.graphics.Bitmap;

/**
 * Android-seitige Besitzer der drei Low-Res-Bitmaps für {@link ShaderFrameRing}.
 * Alle Zugriffe sind synchronisiert; ein Bitmap wird nur dann ersetzt, wenn
 * sein Slot WRITING ist (also weder hochgeladen noch gelesen wird).
 */
public final class ShaderFrameBuffers {

    private final ShaderFrameRing ring = new ShaderFrameRing();
    private final Bitmap[] bitmaps = new Bitmap[ShaderFrameRing.CAPACITY];
    private Runnable frameListener;

    /**
     * Wird nach jedem {@link #publish} außerhalb des Locks aufgerufen, damit
     * der GL-Thread einen Render anfordern kann.
     */
    public synchronized void setFrameListener(Runnable listener) {
        frameListener = listener;
    }

    public synchronized int acquire(int w, int h) {
        int slot = ring.acquire();
        if (slot < 0) {
            return -1;
        }
        if (w <= 0 || h <= 0) {
            ring.cancel(slot);
            return -1;
        }
        Bitmap b = bitmaps[slot];
        if (b == null || b.isRecycled() || b.getWidth() != w || b.getHeight() != h) {
            if (b != null && !b.isRecycled()) {
                b.recycle();
            }
            try {
                b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            } catch (OutOfMemoryError | RuntimeException e) {
                bitmaps[slot] = null;
                ring.cancel(slot);
                return -1;
            }
            bitmaps[slot] = b;
        }
        return slot;
    }

    public synchronized void cancel(int slot) {
        ring.cancel(slot);
    }

    public synchronized Bitmap bitmap(int slot) {
        if (slot < 0 || slot >= ShaderFrameRing.CAPACITY) {
            return null;
        }
        Bitmap b = bitmaps[slot];
        return b == null || b.isRecycled() ? null : b;
    }

    public void publish(int slot, float lowHp, boolean postFx,
                        boolean pixelGrid, long timeMs, int w, int h) {
        Runnable listener;
        synchronized (this) {
            ring.publish(slot, lowHp, postFx, pixelGrid, timeMs, w, h);
            listener = frameListener;
        }
        if (listener != null) {
            listener.run();
        }
    }

    public synchronized int take() {
        return ring.take();
    }

    public synchronized void release(int slot) {
        ring.release(slot);
    }

    public synchronized void discardPending() {
        ring.discardPending();
    }

    public synchronized void releaseAll() {
        ring.releaseAll();
    }

    public synchronized float lowHp(int slot) {
        return ring.readLowHp(slot);
    }

    public synchronized boolean postFx(int slot) {
        return ring.readPostFx(slot);
    }

    public synchronized boolean pixelGrid(int slot) {
        return ring.readPixelGrid(slot);
    }

    public synchronized long timeMs(int slot) {
        return ring.readTimeMs(slot);
    }

    public synchronized int width(int slot) {
        return ring.readWidth(slot);
    }

    public synchronized int height(int slot) {
        return ring.readHeight(slot);
    }
}
