package com.lpfann.forsakenprison;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ConfigurationInfo;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/**
 * GLSurfaceView-Wrapper für die GPU-Pixel-Pipeline (HWUI-RenderNode →
 * SurfaceTexture → OpenGL ES 3.0 Post). Liegt als unterste Ebene im
 * Game-Container; GameView zeichnet im Shader-Modus die Welt in den
 * RenderNode und HUD/Steuerung transparent auf den Canvas. Schlägt
 * Initialisierung/Zeichnen fehl, wird der Fehler auf den Main-Thread
 * gemeldet, damit die Activity automatisch auf den klassischen Canvas-Pfad
 * zurückfällt.
 */
public final class ShaderRenderView extends GLSurfaceView {

    public interface StateListener {
        void onShaderFailed(String reason);
    }

    private static final String TAG = "ForsakenPrison";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final PixelShaderRenderer renderer;
    private StateListener stateListener;
    private boolean failed;
    private String failureReason;
    private boolean failureDelivered;

    public ShaderRenderView(Context context, HardwareWorldFrame frame) {
        super(context);
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8, 8, 8, 8, 0, 0);
        setPreserveEGLContextOnPause(true);
        renderer = new PixelShaderRenderer(frame, new PixelShaderRenderer.FailureListener() {
            @Override
            public void onFailure(final String reason) {
                reportFailure(reason);
            }
        });
        setRenderer(renderer);
        renderer.setRequestRenderCallback(new Runnable() {
            @Override
            public void run() {
                requestRender();
            }
        });
        // Nur bei neuen Frames oder Größen-/Lifecycle-Ereignissen zeichnen;
        // die Spielschleife läuft fest mit 60 Hz.
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setFocusable(false);
        setClickable(false);
    }

    /**
     * Prüft API 29+ (HardwareRenderer/RenderNode) und OpenGL ES 3.0.
     * Die external-OES-Erweiterung wird beim GL-Kontextaufbau geprüft;
     * fehlt sie, greift derselbe Fallback wie bei Shader-/FBO-Fehlern.
     */
    public static boolean isSupported(Context context) {
        if (Build.VERSION.SDK_INT < 29) {
            return false;
        }
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(
                    Context.ACTIVITY_SERVICE);
            if (am == null) {
                return false;
            }
            ConfigurationInfo info = am.getDeviceConfigurationInfo();
            return info != null && info.reqGlEsVersion >= 0x30000;
        } catch (Throwable t) {
            Log.w(TAG, "OpenGL ES 3.0 check failed", t);
            return false;
        }
    }

    public void setStateListener(StateListener listener) {
        this.stateListener = listener;
        if (failed && failureReason != null && !failureDelivered) {
            deliverFailure(failureReason);
        }
    }

    /** Gemeinsamer Debug-Zustand für GPU-Infos und GL-Timings. */
    public void setRenderDebugStats(RenderDebugStats stats) {
        renderer.setDebugStats(stats);
    }

    public RenderDebugStats getRenderDebugStats() {
        return renderer.getDebugStats();
    }

    public boolean hasFailed() {
        return failed;
    }

    /** Setzt den Fehlerzustand zurück und baut die GL-Ressourcen neu auf. */
    public void retry() {
        failed = false;
        failureDelivered = false;
        failureReason = null;
        queueEvent(new Runnable() {
            @Override
            public void run() {
                renderer.requestRetry();
            }
        });
        requestRender();
    }

    private void reportFailure(final String reason) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                failed = true;
                failureReason = reason;
                deliverFailure(reason);
            }
        });
    }

    private void deliverFailure(String reason) {
        if (stateListener != null) {
            failureDelivered = true;
            stateListener.onShaderFailed(reason);
        }
    }

    @Override
    public void onPause() {
        try {
            super.onPause();
        } catch (RuntimeException e) {
            Log.w(TAG, "GLSurfaceView.onPause failed", e);
        }
    }

    @Override
    public void onResume() {
        try {
            super.onResume();
            requestRender();
        } catch (RuntimeException e) {
            Log.w(TAG, "GLSurfaceView.onResume failed", e);
        }
    }
}
