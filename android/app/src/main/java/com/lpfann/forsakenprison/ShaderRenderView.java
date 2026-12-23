package com.lpfann.forsakenprison;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ConfigurationInfo;
import android.opengl.GLSurfaceView;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/**
 * GLSurfaceView-Wrapper für die optionale OpenGL-ES-3.0-Pixel-Pipeline.
 * Liegt als unterste Ebene im Game-Container; GameView zeichnet im
 * Shader-Modus nur noch HUD/Steuerung transparent darüber. Schlägt
 * Initialisierung oder Zeichnen fehl, wird der Fehler auf den Main-Thread
 * gemeldet, damit die Activity automatisch auf den Canvas-Pfad zurückfällt.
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

    public ShaderRenderView(Context context, ShaderFrameBuffers buffers) {
        super(context);
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8, 8, 8, 8, 0, 0);
        setPreserveEGLContextOnPause(true);
        renderer = new PixelShaderRenderer(buffers, new PixelShaderRenderer.FailureListener() {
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

    /** Prüft, ob das Gerät OpenGL ES 3.0 meldet. */
    public static boolean isSupported(Context context) {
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
