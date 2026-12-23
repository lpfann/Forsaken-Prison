package com.lpfann.forsakenprison;

import android.graphics.Canvas;
import android.graphics.HardwareRenderer;
import android.graphics.RenderNode;
import android.graphics.SurfaceTexture;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * GPU-nativer Welt-Bridge (API 29+): GameView zeichnet die bestehenden
 * World-Layer direkt in den {@link RenderNode} eines {@link HardwareRenderer};
 * HWUI rastersiert das DisplayList auf der RenderThread/GPU in eine
 * {@link SurfaceTexture} (external OES). {@link PixelShaderRenderer} bindet
 * diese Texture auf dem GL-Thread über {@code attachToGLContext} ein.
 *
 * <p>Analog zum offiziellen AndroidX-{@code SurfaceTextureRenderer}-Muster:
 * {@code SurfaceTexture(false)} als Subklasse (GC-Workaround), Surface auf
 * den SurfaceTexture, {@code HardwareRenderer.setSurface}/{@code
 * setContentRoot}/{@code start}, pro Frame {@code syncAndDraw()} mit
 * {@code setWaitForPresent(false)}. Kein Software-Bitmap mehr im Pfad.
 *
 * <p>Der UI-Thread besitzt alle Ressourcen und ruft {@link #beginFrame},
 * {@link #endFrame}, {@link #cancelFrame}, {@link #release} und
 * {@link #retry}. Der GL-Thread liest nur {@link #getSurfaceTexture()},
 * {@link #getFrameState()} und die atomare Frame-Verfügbarkeits-Flagge.
 */
public final class HardwareWorldFrame {

    public interface FailureListener {
        void onFailure(String reason);
    }

    private static final String TAG = "ForsakenPrison";
    private static final String NODE_NAME = "ForsakenWorld";

    // Subklasse als Workaround (b/272751501): detached SurfaceTexture-
    // Instanzen der Basisklasse können nach längerer Idle-Zeit vorzeitig
    // vom GC eingesammelt werden.
    private static final class DetachedSurfaceTexture extends SurfaceTexture {
        DetachedSurfaceTexture() {
            super(false);
        }
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final WorldFrameState frameState = new WorldFrameState();
    private final AtomicBoolean frameAvailable = new AtomicBoolean(false);

    private final SurfaceTexture.OnFrameAvailableListener frameListener =
            new SurfaceTexture.OnFrameAvailableListener() {
                @Override
                public void onFrameAvailable(SurfaceTexture surfaceTexture) {
                    markFrameAvailable();
                    Runnable callback = requestRenderCallback;
                    if (callback != null) {
                        callback.run();
                    }
                }
            };

    private volatile Runnable requestRenderCallback;
    private volatile FailureListener failureListener;
    private volatile boolean failed;
    private volatile String failureReason = "";
    private volatile boolean failureDelivered;
    private volatile float lastSubmitMs = -1f;

    private RenderNode renderNode;
    private HardwareRenderer hardwareRenderer;
    private volatile DetachedSurfaceTexture surfaceTexture;
    private Surface surface;
    private int bufferWidth;
    private int bufferHeight;
    private boolean recording;

    public void setRequestRenderCallback(Runnable callback) {
        requestRenderCallback = callback;
    }

    public void setFailureListener(FailureListener listener) {
        failureListener = listener;
        if (listener != null) {
            String reason = failureReason;
            if (failed && !failureDelivered && reason != null) {
                deliverFailure(listener, reason);
            }
        }
    }

    public boolean hasFailed() {
        return failed;
    }

    public String getFailureReason() {
        return failureReason;
    }

    /** Letzte reine syncAndDraw()-Dauer auf dem UI-Thread in ms (oder -1). */
    public float lastSubmitMs() {
        return lastSubmitMs;
    }

    public WorldFrameState getFrameState() {
        return frameState;
    }

    /** Aktuelle external-OES-Quelle für den GL-Thread (null vor erstem Frame). */
    public SurfaceTexture getSurfaceTexture() {
        return surfaceTexture;
    }

    /** true, sobald mindestens ein gültiger Frame veröffentlicht wurde. */
    public boolean hasFrame() {
        return !failed && frameState.isValid();
    }

    public void markFrameAvailable() {
        frameAvailable.set(true);
    }

    public boolean consumeFrameAvailable() {
        return frameAvailable.getAndSet(false);
    }

    /**
     * Beginnt die Aufnahme eines Weltframes in den RenderNode. Liefert
     * {@code null}, wenn deaktiviert/fehlgeschlagen/ungültige Größe; in dem
     * Fall überspringt GameView den Frame.
     */
    public Canvas beginFrame(int width, int height, float lowHp, boolean postFx,
                             boolean pixelGrid, long timeMs) {
        if (failed || width <= 0 || height <= 0) {
            return null;
        }
        try {
            if (renderNode == null || hardwareRenderer == null
                    || surfaceTexture == null || surface == null) {
                ensureCreated(width, height);
            }
            if (width != bufferWidth || height != bufferHeight) {
                surfaceTexture.setDefaultBufferSize(width, height);
                renderNode.setPosition(0, 0, width, height);
                bufferWidth = width;
                bufferHeight = height;
            }
            if (!frameState.publish(lowHp, postFx, pixelGrid, timeMs, width, height)) {
                return null;
            }
            if (recording) {
                try {
                    renderNode.endRecording();
                } catch (Throwable ignored) {
                }
                recording = false;
            }
            Canvas canvas = renderNode.beginRecording(width, height);
            recording = true;
            return canvas;
        } catch (Throwable t) {
            fail("HWUI beginFrame: " + t);
            return null;
        }
    }

    /** Beendet die Aufnahme und reicht den GPU-Frame an den RenderThread. */
    public void endFrame() {
        if (failed || !recording) {
            recording = false;
            return;
        }
        recording = false;
        try {
            renderNode.endRecording();
            long startNs = System.nanoTime();
            int status = hardwareRenderer.createRenderRequest()
                    .setWaitForPresent(false)
                    .syncAndDraw();
            lastSubmitMs = (System.nanoTime() - startNs) / 1_000_000f;
            int fatal = status & (HardwareRenderer.SYNC_LOST_SURFACE_REWARD_IF_FOUND
                    | HardwareRenderer.SYNC_CONTEXT_IS_STOPPED);
            if (fatal != 0) {
                fail("HWUI syncAndDraw status " + status);
            } else if ((status & HardwareRenderer.SYNC_REDRAW_REQUESTED) != 0) {
                Runnable callback = requestRenderCallback;
                if (callback != null) {
                    callback.run();
                }
            }
        } catch (Throwable t) {
            fail("HWUI endFrame: " + t);
        }
    }

    /** Bricht eine laufende Aufnahme ab, ohne einen Frame zu submitten. */
    public void cancelFrame() {
        if (!recording) {
            return;
        }
        recording = false;
        try {
            if (renderNode != null) {
                renderNode.endRecording();
            }
        } catch (Throwable ignored) {
        }
    }

    /** Beim Ausblenden: wartenden Frame verwerfen (Ressourcen bleiben). */
    public void onHidden() {
        cancelFrame();
        frameAvailable.set(false);
        frameState.discard();
    }

    /** Setzt den Fehlerzustand zurück; der nächste beginFrame baut neu auf. */
    public void retry() {
        releaseResources();
        failed = false;
        failureReason = "";
        failureDelivered = false;
        lastSubmitMs = -1f;
        frameAvailable.set(false);
        frameState.discard();
    }

    /** Gibt alle GPU-/Surface-Ressourcen frei (idempotent, UI-Thread). */
    public void release() {
        cancelFrame();
        releaseResources();
        frameAvailable.set(false);
        frameState.discard();
        lastSubmitMs = -1f;
    }

    private void ensureCreated(int width, int height) {
        releaseResources();
        renderNode = new RenderNode(NODE_NAME);
        renderNode.setPosition(0, 0, width, height);
        hardwareRenderer = new HardwareRenderer();
        hardwareRenderer.setName(NODE_NAME);
        hardwareRenderer.setOpaque(true);
        surfaceTexture = new DetachedSurfaceTexture();
        surfaceTexture.setDefaultBufferSize(width, height);
        surface = new Surface(surfaceTexture);
        hardwareRenderer.setSurface(surface);
        hardwareRenderer.setContentRoot(renderNode);
        surfaceTexture.setOnFrameAvailableListener(frameListener, mainHandler);
        hardwareRenderer.start();
        bufferWidth = width;
        bufferHeight = height;
        recording = false;
    }

    private void releaseResources() {
        HardwareRenderer renderer = hardwareRenderer;
        RenderNode node = renderNode;
        Surface target = surface;
        DetachedSurfaceTexture texture = surfaceTexture;
        hardwareRenderer = null;
        renderNode = null;
        surface = null;
        surfaceTexture = null;
        bufferWidth = 0;
        bufferHeight = 0;
        recording = false;
        // Reihenfolge: Renderer zuerst stoppen/zerstören, dann Surface und
        // SurfaceTexture freigeben (wie AndroidX SurfaceTextureRenderer).
        if (renderer != null) {
            try {
                renderer.stop();
            } catch (Throwable t) {
                Log.w(TAG, "HardwareRenderer.stop failed", t);
            }
            try {
                renderer.destroy();
            } catch (Throwable t) {
                Log.w(TAG, "HardwareRenderer.destroy failed", t);
            }
        }
        if (target != null) {
            try {
                target.release();
            } catch (Throwable t) {
                Log.w(TAG, "World Surface release failed", t);
            }
        }
        if (texture != null) {
            try {
                if (!texture.isReleased()) {
                    texture.release();
                }
            } catch (Throwable t) {
                Log.w(TAG, "World SurfaceTexture release failed", t);
            }
        }
        if (node != null) {
            try {
                node.discardDisplayList();
            } catch (Throwable ignored) {
            }
        }
    }

    private void fail(String reason) {
        String safeReason = reason == null ? "unbekannt" : reason;
        boolean wasFailed = failed;
        failed = true;
        failureReason = safeReason;
        releaseResources();
        frameAvailable.set(false);
        frameState.discard();
        if (!wasFailed) {
            Log.e(TAG, "GPU world path disabled: " + safeReason);
        }
        FailureListener listener = failureListener;
        if (listener != null && !failureDelivered) {
            deliverFailure(listener, safeReason);
        } else if (!wasFailed) {
            final String delivered = safeReason;
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    FailureListener current = failureListener;
                    if (current != null && !failureDelivered) {
                        deliverFailure(current, delivered);
                    }
                }
            });
        }
    }

    private void deliverFailure(FailureListener listener, String reason) {
        if (failureDelivered || listener == null) {
            return;
        }
        failureDelivered = true;
        listener.onFailure(reason);
    }
}
