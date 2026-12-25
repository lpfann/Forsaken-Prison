package com.lpfann.forsakenprison;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLES30;

/**
 * Einmalige Offscreen-GPU-Abfrage über einen 1×1-EGL-Pbuffer, damit
 * Vendor/Renderer/GL-Version/MaxTex auch im klassischen Canvas-Modus
 * (Shader aus) auf dem Debug-Overlay erscheinen. Läuft auf einem
 * Daemon-Thread und meldet das Ergebnis an {@link RenderDebugStats}.
 */
final class GpuInfoProbe {

    private static final int EGL_OPENGL_ES3_BIT_KHR = 0x0040;

    private GpuInfoProbe() {
    }

    static void probeAsync(final RenderDebugStats stats) {
        if (stats == null || !stats.tryBeginGpuProbe()) {
            return;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                probe(stats);
            }
        }, "gpu-info-probe");
        t.setDaemon(true);
        t.start();
    }

    private static void probe(RenderDebugStats stats) {
        EGLDisplay display = EGL14.EGL_NO_DISPLAY;
        EGLContext context = EGL14.EGL_NO_CONTEXT;
        EGLSurface surface = EGL14.EGL_NO_SURFACE;
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            if (display == null || display == EGL14.EGL_NO_DISPLAY) {
                stats.publishGpuFailure("kein EGL-Display");
                return;
            }
            int[] version = new int[2];
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                stats.publishGpuFailure("eglInitialize fehlgeschlagen");
                return;
            }

            int requestedVersion = 3;
            EGLConfig config = chooseConfig(display, EGL_OPENGL_ES3_BIT_KHR);
            if (config == null) {
                requestedVersion = 2;
                config = chooseConfig(display, EGL14.EGL_OPENGL_ES2_BIT);
            }
            if (config == null) {
                stats.publishGpuFailure("keine passende EGL-Config");
                return;
            }

            context = createContext(display, config, requestedVersion);
            if (context == EGL14.EGL_NO_CONTEXT && requestedVersion == 3) {
                requestedVersion = 2;
                config = chooseConfig(display, EGL14.EGL_OPENGL_ES2_BIT);
                if (config != null) {
                    context = createContext(display, config, 2);
                }
            }
            if (context == null || context == EGL14.EGL_NO_CONTEXT) {
                stats.publishGpuFailure("EGL-Kontext fehlgeschlagen");
                return;
            }

            int[] surfaceAttribs = {
                    EGL14.EGL_WIDTH, 1,
                    EGL14.EGL_HEIGHT, 1,
                    EGL14.EGL_NONE
            };
            surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttribs, 0);
            if (surface == null || surface == EGL14.EGL_NO_SURFACE) {
                stats.publishGpuFailure("Pbuffer fehlgeschlagen");
                return;
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                stats.publishGpuFailure("eglMakeCurrent fehlgeschlagen");
                return;
            }

            String vendor = safeGlString(GLES20.glGetString(GLES20.GL_VENDOR));
            String renderer = safeGlString(GLES20.glGetString(GLES20.GL_RENDERER));
            String glVersion = safeGlString(GLES20.glGetString(GLES20.GL_VERSION));
            String glsl = safeGlString(GLES20.glGetString(GLES20.GL_SHADING_LANGUAGE_VERSION));
            int[] maxTex = new int[1];
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTex, 0);

            int major = requestedVersion;
            int minor = 0;
            if (requestedVersion >= 3) {
                try {
                    int[] v = new int[1];
                    GLES30.glGetIntegerv(GLES30.GL_MAJOR_VERSION, v, 0);
                    major = v[0];
                    GLES30.glGetIntegerv(GLES30.GL_MINOR_VERSION, v, 0);
                    minor = v[0];
                } catch (Throwable ignored) {
                    major = 3;
                    minor = 0;
                }
            }
            stats.publishGpuInfo(vendor, renderer, glVersion, glsl, maxTex[0], major, minor);
        } catch (Throwable t) {
            stats.publishGpuFailure(shortError(t));
        } finally {
            if (display != null && display != EGL14.EGL_NO_DISPLAY) {
                try {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE,
                            EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                } catch (Throwable ignored) {
                }
                if (surface != null && surface != EGL14.EGL_NO_SURFACE) {
                    try {
                        EGL14.eglDestroySurface(display, surface);
                    } catch (Throwable ignored) {
                    }
                }
                if (context != null && context != EGL14.EGL_NO_CONTEXT) {
                    try {
                        EGL14.eglDestroyContext(display, context);
                    } catch (Throwable ignored) {
                    }
                }
                // Kein eglTerminate: der Default-Display wird auch vom
                // GLSurfaceView-Kontext genutzt; nur die eigenen Objekte abbauen.
            }
        }
    }

    private static EGLConfig chooseConfig(EGLDisplay display, int renderableType) {
        try {
            int[] attribs = {
                    EGL14.EGL_RENDERABLE_TYPE, renderableType,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_NONE
            };
            EGLConfig[] configs = new EGLConfig[1];
            int[] num = new int[1];
            if (!EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, num, 0)
                    || num[0] <= 0) {
                return null;
            }
            return configs[0];
        } catch (Throwable t) {
            return null;
        }
    }

    private static EGLContext createContext(EGLDisplay display, EGLConfig config, int version) {
        try {
            int[] attribs = {
                    EGL14.EGL_CONTEXT_CLIENT_VERSION, version,
                    EGL14.EGL_NONE
            };
            return EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, attribs, 0);
        } catch (Throwable t) {
            return EGL14.EGL_NO_CONTEXT;
        }
    }

    private static String safeGlString(String value) {
        return value == null ? "?" : value;
    }

    private static String shortError(Throwable t) {
        String msg = t.getMessage();
        String name = t.getClass().getSimpleName();
        if (msg == null || msg.isEmpty()) {
            return name;
        }
        return name + ": " + msg;
    }
}
