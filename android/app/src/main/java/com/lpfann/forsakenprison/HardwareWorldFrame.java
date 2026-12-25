package com.lpfann.forsakenprison;

import android.graphics.Canvas;
import android.graphics.HardwareRenderer;
import android.graphics.RenderNode;
import android.graphics.SurfaceTexture;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * GPU-native Welt-Bridge (API 29+): GameView zeichnet die bestehenden
 * World-Layer in zwei {@link RenderNode}s – Basis (opak: Void, Dungeon,
 * Fackeln, Entities) und Overlay (transparent: Atmosphäre, Fog, Effekte,
 * Animationen, Projektil). Jeder Kanal besitzt einen eigenen
 * {@link HardwareRenderer} und eine eigene external-OES
 * {@link SurfaceTexture}; {@link PixelShaderRenderer} bindet beide Texturen
 * auf dem GL-Thread ein, rendert dazwischen die GPU-Beleuchtung und
 * komponiert das Overlay premultipliziert über die beleuchtete Szene.
 *
 * <p>Analog zum offiziellen AndroidX-{@code SurfaceTextureRenderer}-Muster:
 * {@code SurfaceTexture(false)} als Subklasse (GC-Workaround), Surface auf
 * den SurfaceTexture, {@code HardwareRenderer.setSurface}/{@code
 * setContentRoot}/{@code start}, pro Frame {@code syncAndDraw()} mit
 * {@code setWaitForPresent(false)}. Kein Software-Welt-Bitmap mehr im Pfad.
 *
 * <p>Der UI-Thread besitzt alle Ressourcen und ruft {@link #beginFrame},
 * {@link #endFrame}, {@link #beginOverlayFrame}, {@link #endOverlayFrame},
 * {@link #cancelFrame}, {@link #release} und {@link #retry}. Der GL-Thread
 * liest nur die beiden SurfaceTextures, die synchronisierten Metadaten
 * ({@link WorldFrameState}, {@link WorldLightingState}) und konsumiert beide
 * Frame-Verfügbarkeits-Flaggen gemeinsam.
 */
public final class HardwareWorldFrame {

    public interface FailureListener {
        void onFailure(String reason);
    }

    private static final String TAG = "ForsakenPrison";
    private static final String NODE_NAME_BASE = "ForsakenWorldBase";
    private static final String NODE_NAME_OVERLAY = "ForsakenWorldOverlay";

    // Subklasse als Workaround (b/272751501): detached SurfaceTexture-
    // Instanzen der Basisklasse können nach längerer Idle-Zeit vorzeitig
    // vom GC eingesammelt werden.
    private static final class DetachedSurfaceTexture extends SurfaceTexture {
        DetachedSurfaceTexture() {
            super(false);
        }
    }

    private static final class Channel {
        final String name;
        final boolean opaque;
        final AtomicBoolean frameAvailable = new AtomicBoolean(false);
        RenderNode renderNode;
        HardwareRenderer hardwareRenderer;
        DetachedSurfaceTexture surfaceTexture;
        Surface surface;
        int width;
        int height;
        boolean recording;

        Channel(String name, boolean opaque) {
            this.name = name;
            this.opaque = opaque;
        }
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final WorldFrameState frameState = new WorldFrameState();
    private final WorldLightingState lightingState = new WorldLightingState();
    private final Object frameLock = new Object();
    private final Object frameThreadLock = new Object();

    private HandlerThread frameThread;
    private Handler frameHandler;

    private volatile Runnable requestRenderCallback;
    private volatile FailureListener failureListener;
    private volatile boolean failed;
    private volatile String failureReason = "";
    private volatile boolean failureDelivered;
    private volatile float lastSubmitMs = -1f;

    private Channel baseChannel;
    private Channel overlayChannel;
    private float frameSubmitMs;

    public void setRequestRenderCallback(Runnable callback) {
        requestRenderCallback = callback;
        if (callback != null && hasUnconsumedFrame()) {
            invokeRequestRender(callback);
        }
    }

    private static void invokeRequestRender(Runnable callback) {
        if (callback == null) {
            return;
        }
        try {
            callback.run();
        } catch (Throwable t) {
            Log.w(TAG, "requestRender callback failed", t);
        }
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

    /** Letzte kombinierte reine syncAndDraw()-Dauer beider Kanäle in ms (oder -1). */
    public float lastSubmitMs() {
        return lastSubmitMs;
    }

    public WorldFrameState getFrameState() {
        return frameState;
    }

    public WorldLightingState getLightingState() {
        return lightingState;
    }

    /** Aktuelle external-OES-Quelle der Basisschicht (null vor erstem Frame). */
    public SurfaceTexture getSurfaceTexture() {
        Channel channel = baseChannel;
        return channel != null ? channel.surfaceTexture : null;
    }

    /** Aktuelle external-OES-Quelle der transparenten Overlayschicht. */
    public SurfaceTexture getOverlaySurfaceTexture() {
        Channel channel = overlayChannel;
        return channel != null ? channel.surfaceTexture : null;
    }

    /** true, sobald mindestens ein gültiger Frame veröffentlicht wurde. */
    public boolean hasFrame() {
        return !failed && frameState.isValid();
    }

    private void markFrameAvailable(Channel channel) {
        if (channel == null) {
            return;
        }
        synchronized (frameLock) {
            channel.frameAvailable.set(true);
        }
        invokeRequestRender(requestRenderCallback);
    }

    private Handler ensureFrameThread() {
        synchronized (frameThreadLock) {
            if (frameThread != null && frameHandler != null && frameThread.isAlive()) {
                return frameHandler;
            }
            if (frameThread != null) {
                try {
                    frameThread.quitSafely();
                } catch (Throwable ignored) {
                }
            }
            HandlerThread thread = new HandlerThread("ForsakenWorldFrames");
            thread.start();
            frameThread = thread;
            frameHandler = new Handler(thread.getLooper());
            return frameHandler;
        }
    }

    private void stopFrameThread() {
        HandlerThread thread;
        Handler handler;
        synchronized (frameThreadLock) {
            thread = frameThread;
            handler = frameHandler;
            frameThread = null;
            frameHandler = null;
        }
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
        if (thread != null) {
            try {
                thread.quitSafely();
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Konsumiert beide Frame-Flaggen nur gemeinsam: solange einer der
     * Kanäle noch keinen neuen Frame gemeldet hat, bleibt alles stehen und
     * der nächste OnFrameAvailable-Callback fordert einen neuen Draw an.
     */
    public boolean consumeFrameAvailable() {
        Channel base = baseChannel;
        Channel overlay = overlayChannel;
        if (failed || base == null || overlay == null) {
            return false;
        }
        synchronized (frameLock) {
            if (!base.frameAvailable.get() || !overlay.frameAvailable.get()) {
                return false;
            }
            base.frameAvailable.set(false);
            overlay.frameAvailable.set(false);
            return true;
        }
    }

    /**
     * true, solange beide Kanäle einen noch nicht von GL konsumierten Frame
     * melden. Dient als begrenzte Backpressure: der UI-Thread überspringt
     * dann einen neuen Submit, statt RenderThread/Surface-Queues zu blockieren.
     */
    public boolean hasUnconsumedFrame() {
        Channel base = baseChannel;
        Channel overlay = overlayChannel;
        if (failed || base == null || overlay == null) {
            return false;
        }
        synchronized (frameLock) {
            return base.frameAvailable.get() && overlay.frameAvailable.get();
        }
    }

    /**
     * Beginnt die Aufnahme der opaken Basisschicht in deren RenderNode.
     * Liefert {@code null}, wenn deaktiviert/fehlgeschlagen/ungültige Größe.
     */
    public Canvas beginFrame(int width, int height, float lowHp, boolean postFx,
                             boolean pixelGrid, long timeMs) {
        if (failed || width <= 0 || height <= 0) {
            return null;
        }
        try {
            if (baseChannel == null || overlayChannel == null
                    || baseChannel.renderNode == null
                    || baseChannel.hardwareRenderer == null
                    || baseChannel.surfaceTexture == null
                    || baseChannel.surface == null
                    || overlayChannel.renderNode == null
                    || overlayChannel.hardwareRenderer == null
                    || overlayChannel.surfaceTexture == null
                    || overlayChannel.surface == null) {
                ensureCreated(width, height);
            }
            if (hasUnconsumedFrame()) {
                return null;
            }
            applySize(baseChannel, width, height);
            applySize(overlayChannel, width, height);
            if (!frameState.publish(lowHp, postFx, pixelGrid, timeMs, width, height)) {
                return null;
            }
            frameSubmitMs = 0f;
            if (baseChannel.recording) {
                try {
                    baseChannel.renderNode.endRecording();
                } catch (Throwable ignored) {
                }
                baseChannel.recording = false;
            }
            Canvas canvas = baseChannel.renderNode.beginRecording(width, height);
            baseChannel.recording = true;
            return canvas;
        } catch (Throwable t) {
            fail("HWUI beginFrame: " + t);
            return null;
        }
    }

    /** Beendet die Aufnahme der Basisschicht und reicht sie an den RenderThread. */
    public void endFrame() {
        Channel base = baseChannel;
        if (failed || base == null || !base.recording) {
            if (base != null) {
                base.recording = false;
            }
            return;
        }
        base.recording = false;
        float ms = submitChannel(base, "base");
        if (ms >= 0f) {
            frameSubmitMs += ms;
            lastSubmitMs = frameSubmitMs;
        }
    }

    /**
     * Beginnt die Aufnahme der transparenten Overlayschicht. Die Oberfläche
     * muss vor dem Zeichnen transparent geleert werden (CLEAR).
     */
    public Canvas beginOverlayFrame(int width, int height) {
        Channel overlay = overlayChannel;
        Channel base = baseChannel;
        if (failed || overlay == null || base == null
                || width <= 0 || height <= 0) {
            return null;
        }
        if (width != base.width || height != base.height) {
            fail("HWUI overlay size mismatch " + width + "x" + height
                    + " vs " + base.width + "x" + base.height);
            return null;
        }
        try {
            applySize(overlay, width, height);
            if (overlay.recording) {
                try {
                    overlay.renderNode.endRecording();
                } catch (Throwable ignored) {
                }
                overlay.recording = false;
            }
            Canvas canvas = overlay.renderNode.beginRecording(width, height);
            overlay.recording = true;
            return canvas;
        } catch (Throwable t) {
            fail("HWUI beginOverlayFrame: " + t);
            return null;
        }
    }

    /** Beendet die Overlay-Aufnahme und reicht sie an den RenderThread. */
    public void endOverlayFrame() {
        Channel overlay = overlayChannel;
        if (failed || overlay == null || !overlay.recording) {
            if (overlay != null) {
                overlay.recording = false;
            }
            return;
        }
        overlay.recording = false;
        float ms = submitChannel(overlay, "overlay");
        if (ms >= 0f) {
            frameSubmitMs += ms;
            lastSubmitMs = frameSubmitMs;
        }
    }

    private float submitChannel(Channel channel, String label) {
        try {
            channel.renderNode.endRecording();
            long startNs = System.nanoTime();
            int status = channel.hardwareRenderer.createRenderRequest()
                    .setWaitForPresent(false)
                    .syncAndDraw();
            float ms = (System.nanoTime() - startNs) / 1_000_000f;
            int fatal = status & (HardwareRenderer.SYNC_LOST_SURFACE_REWARD_IF_FOUND
                    | HardwareRenderer.SYNC_CONTEXT_IS_STOPPED);
            if (fatal != 0) {
                fail("HWUI " + label + " syncAndDraw status " + status);
                return -1f;
            } else if ((status & HardwareRenderer.SYNC_REDRAW_REQUESTED) != 0) {
                invokeRequestRender(requestRenderCallback);
            }
            return ms;
        } catch (Throwable t) {
            fail("HWUI " + label + " endFrame: " + t);
            return -1f;
        }
    }

    /** Bricht laufende Aufnahmen ab, ohne einen Frame zu submitten. */
    public void cancelFrame() {
        endRecordingQuietly(baseChannel);
        endRecordingQuietly(overlayChannel);
    }

    private static void endRecordingQuietly(Channel channel) {
        if (channel == null || !channel.recording) {
            return;
        }
        channel.recording = false;
        try {
            if (channel.renderNode != null) {
                channel.renderNode.endRecording();
            }
        } catch (Throwable ignored) {
        }
    }

    /** Beim Ausblenden: wartende Frames verwerfen (Ressourcen bleiben). */
    public void onHidden() {
        cancelFrame();
        clearFrameFlags();
        frameState.discard();
        lightingState.discard();
    }

    /** Setzt den Fehlerzustand zurück; der nächste beginFrame baut neu auf. */
    public void retry() {
        releaseResources();
        failed = false;
        failureReason = "";
        failureDelivered = false;
        lastSubmitMs = -1f;
        frameSubmitMs = 0f;
        clearFrameFlags();
        frameState.discard();
        lightingState.discard();
    }

    /** Gibt alle GPU-/Surface-Ressourcen beider Kanäle frei (idempotent, UI-Thread). */
    public void release() {
        cancelFrame();
        releaseResources();
        clearFrameFlags();
        frameState.discard();
        lightingState.discard();
        lastSubmitMs = -1f;
        frameSubmitMs = 0f;
    }

    private void clearFrameFlags() {
        synchronized (frameLock) {
            Channel base = baseChannel;
            Channel overlay = overlayChannel;
            if (base != null) {
                base.frameAvailable.set(false);
            }
            if (overlay != null) {
                overlay.frameAvailable.set(false);
            }
        }
    }

    private void ensureCreated(int width, int height) {
        releaseResources();
        Channel base = null;
        Channel overlay = null;
        try {
            base = createChannel(NODE_NAME_BASE, true, width, height);
            overlay = createChannel(NODE_NAME_OVERLAY, false, width, height);
        } catch (Throwable t) {
            releaseChannel(base);
            releaseChannel(overlay);
            stopFrameThread();
            throw t instanceof RuntimeException
                    ? (RuntimeException) t
                    : new RuntimeException(t);
        }
        synchronized (frameLock) {
            baseChannel = base;
            overlayChannel = overlay;
            base.frameAvailable.set(false);
            overlay.frameAvailable.set(false);
        }
    }

    private Channel createChannel(String name, boolean opaque, int width, int height) {
        final Channel channel = new Channel(name, opaque);
        channel.renderNode = new RenderNode(name);
        channel.renderNode.setPosition(0, 0, width, height);
        channel.hardwareRenderer = new HardwareRenderer();
        channel.hardwareRenderer.setName(name);
        channel.hardwareRenderer.setOpaque(opaque);
        channel.surfaceTexture = new DetachedSurfaceTexture();
        channel.surfaceTexture.setDefaultBufferSize(width, height);
        channel.surface = new Surface(channel.surfaceTexture);
        channel.hardwareRenderer.setSurface(channel.surface);
        channel.hardwareRenderer.setContentRoot(channel.renderNode);
        Handler listenerHandler = ensureFrameThread();
        channel.surfaceTexture.setOnFrameAvailableListener(
                new SurfaceTexture.OnFrameAvailableListener() {
                    @Override
                    public void onFrameAvailable(SurfaceTexture surfaceTexture) {
                        try {
                            markFrameAvailable(channel);
                        } catch (Throwable t) {
                            Log.w(TAG, "world frame listener failed", t);
                        }
                    }
                }, listenerHandler);
        channel.hardwareRenderer.start();
        channel.width = width;
        channel.height = height;
        channel.recording = false;
        return channel;
    }

    private static void applySize(Channel channel, int width, int height) {
        if (channel.width == width && channel.height == height) {
            return;
        }
        channel.surfaceTexture.setDefaultBufferSize(width, height);
        channel.renderNode.setPosition(0, 0, width, height);
        channel.width = width;
        channel.height = height;
    }

    private void releaseResources() {
        Channel base;
        Channel overlay;
        synchronized (frameLock) {
            base = baseChannel;
            overlay = overlayChannel;
            baseChannel = null;
            overlayChannel = null;
        }
        stopFrameThread();
        releaseChannel(base);
        releaseChannel(overlay);
        frameSubmitMs = 0f;
    }

    private void releaseChannel(Channel channel) {
        if (channel == null) {
            return;
        }
        HardwareRenderer renderer = channel.hardwareRenderer;
        RenderNode node = channel.renderNode;
        Surface target = channel.surface;
        DetachedSurfaceTexture texture = channel.surfaceTexture;
        channel.hardwareRenderer = null;
        channel.renderNode = null;
        channel.surface = null;
        channel.surfaceTexture = null;
        channel.recording = false;
        // Reihenfolge: Renderer zuerst stoppen/zerstören, dann Surface und
        // SurfaceTexture freigeben (wie AndroidX SurfaceTextureRenderer).
        if (renderer != null) {
            try {
                renderer.stop();
            } catch (Throwable t) {
                Log.w(TAG, "HardwareRenderer.stop failed (" + channel.name + ")", t);
            }
            try {
                renderer.destroy();
            } catch (Throwable t) {
                Log.w(TAG, "HardwareRenderer.destroy failed (" + channel.name + ")", t);
            }
        }
        if (target != null) {
            try {
                target.release();
            } catch (Throwable t) {
                Log.w(TAG, "World Surface release failed (" + channel.name + ")", t);
            }
        }
        if (texture != null) {
            try {
                texture.setOnFrameAvailableListener(null);
            } catch (Throwable ignored) {
            }
            try {
                if (!texture.isReleased()) {
                    texture.release();
                }
            } catch (Throwable t) {
                Log.w(TAG, "World SurfaceTexture release failed (" + channel.name + ")", t);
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
        cancelFrame();
        releaseResources();
        clearFrameFlags();
        frameState.discard();
        lightingState.discard();
        lastSubmitMs = -1f;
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
