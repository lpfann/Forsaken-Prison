package com.lpfann.forsakenprison;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.opengl.GLES11Ext;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * OpenGL-ES-3.0-Renderer für die GPU-Pixel-Pipeline:
 * HWUI-RenderNode-Welt in zwei Kanälen (Basis opak + Overlay transparent) ->
 * zwei external-OES SurfaceTextures -> Basis-Blitt in die Low-Res-Szene ->
 * GPU-Beleuchtung (Lightmap-FBO mit DST_OUT-Cutouts, premultipliziertes
 * Composite, additive Masken/Glows) -> Overlay-Blitt premultipliziert über
 * die beleuchtete Szene -> Bright-Pass (halbe Auflösung) -> separabler
 * 5-Tap-Gauß-Blur (2 Iterationen) -> Composite in Szenenauflösung ->
 * Default-Framebuffer mit Nearest-Upscale, optionalem Post-FX (Farb-Grade,
 * Bloom, Vignette, Filmkorn, Niedrig-HP-Rand) und Pixelgrid. Kein
 * Software-Welt-Bitmap-Upload mehr; Masken werden einmalig als Texturen
 * gecacht (LRU, Bitmap-Identität).
 *
 * <p>Bei ausgeschalteter Beleuchtung (postFx=false) werden weder GPU-Licht
 * noch Grade/Bloom/Vignette/Korn/Niedrig-HP angewandt; nur Basis+Overlay,
 * Nearest-Upscale und optional das Pixelgrid.
 */
public final class PixelShaderRenderer implements GLSurfaceView.Renderer {

    public interface FailureListener {
        void onFailure(String reason);
    }

    private static final String TAG = "ForsakenPrison";

    static final float BLOOM_THRESHOLD = 0.55f;
    static final float BLOOM_KNEE = 0.90f;
    static final float BLOOM_STRENGTH = 0.40f;
    static final int BLUR_ITERATIONS = 2;
    static final int MAX_BITMAP_TEXTURES = 96;

    private static final float[] QUAD = {
            // x, y, u, v  (v=0 = obere Bitmap-Zeile / NDC oben)
            -1f, -1f, 0f, 1f,
             1f, -1f, 1f, 1f,
            -1f,  1f, 0f, 0f,
             1f,  1f, 1f, 0f
    };

    private static final String VERTEX_SRC =
            "#version 300 es\n"
                    + "layout(location = 0) in vec2 aPos;\n"
                    + "layout(location = 1) in vec2 aUv;\n"
                    + "out highp vec2 vUv;\n"
                    + "void main() {\n"
                    + "    vUv = aUv;\n"
                    + "    gl_Position = vec4(aPos, 0.0, 1.0);\n"
                    + "}\n";

    private static final String BRIGHT_FRAG_SRC =
            "#version 300 es\n"
                    + "precision mediump float;\n"
                    + "uniform sampler2D uScene;\n"
                    + "uniform float uThreshold;\n"
                    + "uniform float uKnee;\n"
                    + "in highp vec2 vUv;\n"
                    + "out vec4 fragColor;\n"
                    + "void main() {\n"
                    + "    vec3 c = texture(uScene, vUv).rgb;\n"
                    + "    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));\n"
                    + "    float k = smoothstep(uThreshold, uKnee, l);\n"
                    + "    fragColor = vec4(c * k, 1.0);\n"
                    + "}\n";

    // Blur liest FBO-Texturen: FBO-Zeile 0 liegt unten, daher v spiegeln,
    // damit die Quelle top-origin bleibt.
    private static final String BLUR_FRAG_SRC =
            "#version 300 es\n"
                    + "precision mediump float;\n"
                    + "uniform sampler2D uTex;\n"
                    + "uniform highp vec2 uDir;\n"
                    + "in highp vec2 vUv;\n"
                    + "out vec4 fragColor;\n"
                    + "void main() {\n"
                    + "    highp vec2 uv = vec2(vUv.x, 1.0 - vUv.y);\n"
                    + "    vec4 c = texture(uTex, uv) * 0.227027;\n"
                    + "    c += (texture(uTex, uv + uDir * 1.3846154)\n"
                    + "        + texture(uTex, uv - uDir * 1.3846154)) * 0.3162162;\n"
                    + "    c += (texture(uTex, uv + uDir * 3.2307692)\n"
                    + "        + texture(uTex, uv - uDir * 3.2307692)) * 0.0702703;\n"
                    + "    fragColor = c;\n"
                    + "}\n";

    // Composite läuft auf Szene-/Low-Res-Auflösung (nicht Vollbild): Grade,
    // Bloom, Vignette und Niedrig-HP-Rand. Pixelgrid/Korn kommen im Upscale.
    private static final String COMPOSITE_FRAG_SRC =
            "#version 300 es\n"
                    + "precision mediump float;\n"
                    + "uniform sampler2D uScene;\n"
                    + "uniform sampler2D uBloom;\n"
                    + "uniform vec2 uSceneSize;\n"
                    + "uniform float uLowHp;\n"
                    + "uniform float uBloomStrength;\n"
                    + "in highp vec2 vUv;\n"
                    + "out vec4 fragColor;\n"
                    + "void main() {\n"
                    + "    highp vec2 uv = vUv;\n"
                    + "    vec3 col = texture(uScene, uv).rgb;\n"
                    + "    vec3 bloom = texture(uBloom, vec2(uv.x, 1.0 - uv.y)).rgb;\n"
                    + "    col = (col - 0.5) * 1.04 + 0.5;\n"
                    + "    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));\n"
                    + "    col = mix(vec3(luma), col, 1.06);\n"
                    + "    col += bloom * uBloomStrength * vec3(1.0, 0.94, 0.86);\n"
                    + "    col = clamp(col, 0.0, 1.0);\n"
                    + "    float aspect = uSceneSize.x / max(1.0, uSceneSize.y);\n"
                    + "    vec2 q = uv - 0.5;\n"
                    + "    q.x *= aspect;\n"
                    + "    float r = length(q) / length(vec2(0.5 * aspect, 0.5));\n"
                    + "    float vig = smoothstep(0.55, 1.0, r) * 0.28;\n"
                    + "    col *= 1.0 - vig;\n"
                    + "    float edge = smoothstep(0.62, 1.0, r);\n"
                    + "    col = mix(col, vec3(1.0, 0.125, 0.094), edge * uLowHp);\n"
                    + "    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);\n"
                    + "}\n";

    // Finaler Vollbild-Upscale: Nearest-Sampling der Szene bzw. Post-Textur,
    // optional Pixelgrid und (nur bei Post-FX) günstiges Filmkorn ohne sin().
    // Die Post-Textur ist im FBO vertikal gespiegelt abgelegt und wird daher
    // mit gespiegeltem V gelesen; die Szene direkt.
    private static final String UPSCALE_FRAG_SRC =
            "#version 300 es\n"
                    + "precision mediump float;\n"
                    + "uniform sampler2D uTex;\n"
                    + "uniform highp vec2 uSceneSize;\n"
                    + "uniform highp vec2 uResolution;\n"
                    + "uniform float uPixelGrid;\n"
                    + "uniform float uPostFx;\n"
                    + "uniform float uGrainBucket;\n"
                    + "in highp vec2 vUv;\n"
                    + "out vec4 fragColor;\n"
                    + "highp float hash(highp vec2 p) {\n"
                    + "    highp vec3 p3 = fract(vec3(p.xyx) * 0.1031);\n"
                    + "    p3 += dot(p3, p3.yzx + 33.33);\n"
                    + "    return fract((p3.x + p3.y) * p3.z);\n"
                    + "}\n"
                    + "void main() {\n"
                    + "    highp vec2 uv = vUv;\n"
                    + "    highp vec2 srcUv = uPostFx > 0.5 ? vec2(uv.x, 1.0 - uv.y) : uv;\n"
                    + "    vec3 col = texture(uTex, srcUv).rgb;\n"
                    + "    if (uPostFx > 0.5) {\n"
                    + "        highp vec2 px = floor(uv * uResolution);\n"
                    + "        float bucket = uGrainBucket;\n"
                    + "        highp float grain = hash(px + vec2(bucket * 17.0, bucket * 31.0));\n"
                    + "        col += (grain - 0.5) * 0.04;\n"
                    + "        col = clamp(col, 0.0, 1.0);\n"
                    + "    }\n"
                    + "    if (uPixelGrid > 0.5) {\n"
                    + "        highp vec2 p = uv * uSceneSize;\n"
                    + "        highp vec2 f = fract(p);\n"
                    + "        highp vec2 d = min(f, 1.0 - f);\n"
                    + "        highp vec2 px = uSceneSize / max(uResolution, vec2(1.0));\n"
                    + "        highp vec2 grid = 1.0 - smoothstep(px * 0.5, px * 1.5, d);\n"
                    + "        float gridAmt = max(grid.x, grid.y) * 0.10;\n"
                    + "        col *= 1.0 - gridAmt;\n"
                    + "    }\n"
                    + "    fragColor = vec4(col, 1.0);\n"
                    + "}\n";


    // Blit der HWUI-external-OES-Texture in die Szenen-FBO. Der Scene-
    // Konvention folgt: Texture-Zeile 0 (FBO-Unterseite) enthält die obere
    // Bildzeile, weshalb die Standard-Quad-UVs (v=0 an NDC oben) zusammen
    // mit der SurfaceTexture-Transformationsmatrix das Bild genau so in den
    // FBO schreiben, wie es zuvor der Bitmap-Upload tat. uOpaque=1 für den
    // opaken Basiskannal, uOpaque=0 für das transparente Overlay (premult.
    // RGBA wird unverändert an den Blend weitergegeben).
    private static final String BLIT_FRAG_SRC =
            "#version 300 es\n"
                    + "#extension GL_OES_EGL_image_external_essl3 : require\n"
                    + "precision mediump float;\n"
                    + "uniform samplerExternalOES uTex;\n"
                    + "uniform mat4 uTexMatrix;\n"
                    + "uniform float uOpaque;\n"
                    + "in highp vec2 vUv;\n"
                    + "out vec4 fragColor;\n"
                    + "void main() {\n"
                    + "    highp vec2 uv = (uTexMatrix * vec4(vUv, 0.0, 1.0)).xy;\n"
                    + "    vec4 c = texture(uTex, uv);\n"
                    + "    fragColor = vec4(c.rgb, mix(c.a, 1.0, uOpaque));\n"
                    + "}\n";

    // Masken-/Glow-Sprite: uRect ist (cx, cy, halfW, halfH) in Zielpixeln
    // (y nach unten), uTarget die Ziel-FBO-Größe. uFlipY=+1 schreibt in einen
    // normalen FBO (Lightmap, obere Bildzeile oben), uFlipY=-1 in die
    // gespiegelte Szenen-Textur (Zeile 0 = obere Bildzeile).
    private static final String SPRITE_VERTEX_SRC =
            "#version 300 es\n"
                    + "layout(location = 0) in vec2 aPos;\n"
                    + "layout(location = 1) in vec2 aUv;\n"
                    + "uniform highp vec4 uRect;\n"
                    + "uniform highp vec2 uTarget;\n"
                    + "uniform highp float uFlipY;\n"
                    + "out highp vec2 vUv;\n"
                    + "void main() {\n"
                    + "    vUv = aUv;\n"
                    + "    highp float x = 2.0 * (uRect.x + aPos.x * uRect.z)\n"
                    + "        / max(1.0, uTarget.x) - 1.0;\n"
                    + "    highp float yNorm = 1.0 - 2.0 * (uRect.y - aPos.y * uRect.w)\n"
                    + "        / max(1.0, uTarget.y);\n"
                    + "    gl_Position = vec4(x, yNorm * uFlipY, 0.0, 1.0);\n"
                    + "}\n";

    private static final String SPRITE_FRAG_SRC =
            "#version 300 es\n"
                    + "precision mediump float;\n"
                    + "uniform sampler2D uTex;\n"
                    + "uniform float uAlpha;\n"
                    + "in highp vec2 vUv;\n"
                    + "out vec4 fragColor;\n"
                    + "void main() {\n"
                    + "    vec4 c = texture(uTex, vUv);\n"
                    + "    fragColor = vec4(c.rgb * uAlpha, c.a * uAlpha);\n"
                    + "}\n";

    // Lightmap (normale FBO-Orientierung) über die gespiegelte Szene legen:
    // das Standard-Quad (v=0 an NDC oben) trifft damit Zeile für Zeile die
    // passende Bildzeile der Szene.
    private static final String LIGHTMAP_COMPOSITE_FRAG_SRC =
            "#version 300 es\n"
                    + "precision mediump float;\n"
                    + "uniform sampler2D uLightmap;\n"
                    + "in highp vec2 vUv;\n"
                    + "out vec4 fragColor;\n"
                    + "void main() {\n"
                    + "    fragColor = texture(uLightmap, vUv);\n"
                    + "}\n";

    private static final int EXTERNAL_OES = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;

    private final HardwareWorldFrame worldFrame;
    private final WorldFrameState.Snapshot frameSnap = new WorldFrameState.Snapshot();
    private final WorldLightingState.Snapshot lightingSnap =
            new WorldLightingState.Snapshot();
    private final float[] texMatrix = new float[16];
    private final float[] overlayTexMatrix = new float[16];
    private final LinkedHashMap<Bitmap, Integer> bitmapTextures =
            new LinkedHashMap<>(64, 0.75f, true);
    private final FailureListener failureListener;
    private final FloatBuffer quadBuffer;
    private final Context appContext;
    private volatile int targetFps = TargetFps.HZ_60;
    private FrameHintSession hintSession;
    private int hintTargetFps = TargetFps.HZ_60;
    private volatile boolean adpfActive;

    private boolean failed;
    private boolean glReady;
    private boolean haveFrame;
    private boolean retryPending;

    private int surfaceW;
    private int surfaceH;

    private int sceneW = -1;
    private int sceneH = -1;
    private int bloomW = 1;
    private int bloomH = 1;

    private int quadVao;
    private int quadVbo;

    private int sceneTex;
    private int sceneFbo;
    private int externalTex;
    private int overlayExternalTex;
    private int lightmapTex;
    private int lightmapFbo;
    private int lightmapW = -1;
    private int lightmapH = -1;
    private int bloomTexA;
    private int bloomTexB;
    private int bloomFboA;
    private int bloomFboB;
    private int postTex;
    private int postFbo;

    private int blitProg;
    private int uBlitTex;
    private int uBlitMatrix;
    private int uBlitOpaque;
    private SurfaceTexture attachedSurface;
    private int attachedTex;
    private SurfaceTexture overlayAttachedSurface;
    private int overlayAttachedTex;

    private int spriteProg;
    private int uSpriteTex;
    private int uSpriteRect;
    private int uSpriteTarget;
    private int uSpriteFlipY;
    private int uSpriteAlpha;
    private int lightmapProg;
    private int uLightmapTex;

    private int brightProg;
    private int blurProg;
    private int compositeProg;
    private int upscaleProg;

    private int uBrightScene;
    private int uBrightThreshold;
    private int uBrightKnee;
    private int uBlurTex;
    private int uBlurDir;
    private int uCompScene;
    private int uCompBloom;
    private int uCompSceneSize;
    private int uCompLowHp;
    private int uCompBloomStrength;
    private int uUpTex;
    private int uUpSceneSize;
    private int uUpResolution;
    private int uUpPixelGrid;
    private int uUpPostFx;
    private int uUpGrainBucket;

    private volatile Runnable requestRenderCallback;
    private volatile RenderDebugStats debugStats;

    private float lastLowHp;
    private boolean lastPostFx;
    private boolean lastPixelGrid;
    private long lastTimeMs;

    public PixelShaderRenderer(HardwareWorldFrame worldFrame, Context context,
                               FailureListener failureListener) {
        this.worldFrame = worldFrame;
        this.failureListener = failureListener;
        Context app = null;
        if (context != null) {
            try {
                app = context.getApplicationContext();
            } catch (Throwable ignored) {
            }
            if (app == null) {
                app = context;
            }
        }
        this.appContext = app;
        ByteBuffer bb = ByteBuffer.allocateDirect(QUAD.length * 4);
        bb.order(ByteOrder.nativeOrder());
        quadBuffer = bb.asFloatBuffer();
        quadBuffer.put(QUAD);
        quadBuffer.position(0);
    }

    /** Ziel-Bildrate für ADPF (vom UI-Thread gesetzt, vom GL-Thread gelesen). */
    public void setTargetFps(int fps) {
        targetFps = TargetFps.clamp(fps);
    }

    /** True, solange die ADPF-Hint-Session des GL-Threads aktiv ist. */
    public boolean isAdpfActive() {
        return adpfActive;
    }

    /** Callback für einen erneuten Draw, z. B. nach Größenänderung. */
    public void setRequestRenderCallback(Runnable callback) {
        requestRenderCallback = callback;
    }

    /** Gemeinsamer Debug-Zustand (kann null sein = kein Debug). */
    public void setDebugStats(RenderDebugStats stats) {
        debugStats = stats;
    }

    public RenderDebugStats getDebugStats() {
        return debugStats;
    }

    private void captureGpuInfo() {
        RenderDebugStats stats = debugStats;
        if (stats == null) {
            return;
        }
        try {
            String vendor = safeGlString(GLES30.glGetString(GLES30.GL_VENDOR));
            String renderer = safeGlString(GLES30.glGetString(GLES30.GL_RENDERER));
            String version = safeGlString(GLES30.glGetString(GLES30.GL_VERSION));
            String glsl = safeGlString(GLES30.glGetString(GLES30.GL_SHADING_LANGUAGE_VERSION));
            int[] maxTex = new int[1];
            GLES30.glGetIntegerv(GLES30.GL_MAX_TEXTURE_SIZE, maxTex, 0);
            int major = 0;
            int minor = 0;
            try {
                int[] v = new int[1];
                GLES30.glGetIntegerv(GLES30.GL_MAJOR_VERSION, v, 0);
                major = v[0];
                GLES30.glGetIntegerv(GLES30.GL_MINOR_VERSION, v, 0);
                minor = v[0];
            } catch (Throwable ignored) {
            }
            stats.publishGpuInfo(vendor, renderer, version, glsl, maxTex[0], major, minor);
        } catch (Throwable t) {
            stats.publishGpuFailure("GL-Abfrage: " + t.getClass().getSimpleName());
        }
    }

    private static String safeGlString(String value) {
        return value == null ? "?" : value;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        captureGpuInfo();
        if (hintSession != null) {
            hintSession.close();
            hintSession = null;
        }
        if (appContext != null) {
            try {
                hintTargetFps = targetFps;
                hintSession = new FrameHintSession(appContext, hintTargetFps);
            } catch (Throwable t) {
                hintSession = null;
            }
        }
        adpfActive = hintSession != null && hintSession.isActive();
        failed = false;
        glReady = false;
        haveFrame = false;
        retryPending = false;
        sceneW = -1;
        sceneH = -1;
        surfaceW = 0;
        surfaceH = 0;
        sceneTex = 0;
        sceneFbo = 0;
        externalTex = 0;
        overlayExternalTex = 0;
        lightmapTex = 0;
        lightmapFbo = 0;
        lightmapW = -1;
        lightmapH = -1;
        attachedSurface = null;
        attachedTex = 0;
        overlayAttachedSurface = null;
        overlayAttachedTex = 0;
        bitmapTextures.clear();
        blitProg = 0;
        uBlitTex = -1;
        uBlitMatrix = -1;
        uBlitOpaque = -1;
        spriteProg = 0;
        uSpriteTex = -1;
        uSpriteRect = -1;
        uSpriteTarget = -1;
        uSpriteFlipY = -1;
        uSpriteAlpha = -1;
        lightmapProg = 0;
        uLightmapTex = -1;
        bloomTexA = 0;
        bloomTexB = 0;
        bloomFboA = 0;
        bloomFboB = 0;
        postTex = 0;
        postFbo = 0;
        brightProg = 0;
        blurProg = 0;
        compositeProg = 0;
        upscaleProg = 0;
        quadVao = 0;
        quadVbo = 0;
        try {
            GLES30.glClearColor(0f, 0f, 0f, 1f);
            if (!initGl()) {
                return;
            }
            glReady = true;
        } catch (Throwable t) {
            fail("init exception: " + t);
        }
    }

    private boolean initGl() {
        int vs = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SRC, "vertex");
        if (vs == 0) {
            return false;
        }
        int spriteVs = compileShader(GLES30.GL_VERTEX_SHADER, SPRITE_VERTEX_SRC,
                "sprite-vertex");
        if (spriteVs == 0) {
            GLES30.glDeleteShader(vs);
            return false;
        }
        blitProg = linkProgram(vs, BLIT_FRAG_SRC, "blit-oes");
        if (blitProg == 0) {
            GLES30.glDeleteShader(vs);
            GLES30.glDeleteShader(spriteVs);
            return false;
        }
        brightProg = linkProgram(vs, BRIGHT_FRAG_SRC, "bright");
        blurProg = linkProgram(vs, BLUR_FRAG_SRC, "blur");
        compositeProg = linkProgram(vs, COMPOSITE_FRAG_SRC, "composite");
        upscaleProg = linkProgram(vs, UPSCALE_FRAG_SRC, "upscale");
        spriteProg = linkProgram(spriteVs, SPRITE_FRAG_SRC, "sprite");
        lightmapProg = linkProgram(vs, LIGHTMAP_COMPOSITE_FRAG_SRC,
                "lightmap-composite");
        GLES30.glDeleteShader(vs);
        GLES30.glDeleteShader(spriteVs);
        if (brightProg == 0 || blurProg == 0 || compositeProg == 0
                || upscaleProg == 0 || spriteProg == 0 || lightmapProg == 0) {
            fail("shader program link failed");
            return false;
        }
        setupQuad();

        float[] identity = {1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f};
        System.arraycopy(identity, 0, texMatrix, 0, 16);
        System.arraycopy(identity, 0, overlayTexMatrix, 0, 16);

        uBlitTex = GLES30.glGetUniformLocation(blitProg, "uTex");
        uBlitMatrix = GLES30.glGetUniformLocation(blitProg, "uTexMatrix");
        uBlitOpaque = GLES30.glGetUniformLocation(blitProg, "uOpaque");
        GLES30.glUseProgram(blitProg);
        if (uBlitTex >= 0) {
            GLES30.glUniform1i(uBlitTex, 0);
        }
        if (uBlitMatrix >= 0) {
            GLES30.glUniformMatrix4fv(uBlitMatrix, 1, false, identity, 0);
        }
        if (uBlitOpaque >= 0) {
            GLES30.glUniform1f(uBlitOpaque, 1f);
        }
        externalTex = createExternalTexture();
        if (externalTex == 0) {
            fail("external OES texture creation failed");
            return false;
        }
        overlayExternalTex = createExternalTexture();
        if (overlayExternalTex == 0) {
            fail("overlay external OES texture creation failed");
            return false;
        }

        uSpriteTex = GLES30.glGetUniformLocation(spriteProg, "uTex");
        uSpriteRect = GLES30.glGetUniformLocation(spriteProg, "uRect");
        uSpriteTarget = GLES30.glGetUniformLocation(spriteProg, "uTarget");
        uSpriteFlipY = GLES30.glGetUniformLocation(spriteProg, "uFlipY");
        uSpriteAlpha = GLES30.glGetUniformLocation(spriteProg, "uAlpha");
        GLES30.glUseProgram(spriteProg);
        if (uSpriteTex >= 0) {
            GLES30.glUniform1i(uSpriteTex, 0);
        }

        uLightmapTex = GLES30.glGetUniformLocation(lightmapProg, "uLightmap");
        GLES30.glUseProgram(lightmapProg);
        if (uLightmapTex >= 0) {
            GLES30.glUniform1i(uLightmapTex, 0);
        }

        uBrightScene = GLES30.glGetUniformLocation(brightProg, "uScene");
        uBrightThreshold = GLES30.glGetUniformLocation(brightProg, "uThreshold");
        uBrightKnee = GLES30.glGetUniformLocation(brightProg, "uKnee");
        GLES30.glUseProgram(brightProg);
        if (uBrightScene >= 0) {
            GLES30.glUniform1i(uBrightScene, 0);
        }
        if (uBrightThreshold >= 0) {
            GLES30.glUniform1f(uBrightThreshold, BLOOM_THRESHOLD);
        }
        if (uBrightKnee >= 0) {
            GLES30.glUniform1f(uBrightKnee, BLOOM_KNEE);
        }

        uBlurTex = GLES30.glGetUniformLocation(blurProg, "uTex");
        uBlurDir = GLES30.glGetUniformLocation(blurProg, "uDir");
        GLES30.glUseProgram(blurProg);
        if (uBlurTex >= 0) {
            GLES30.glUniform1i(uBlurTex, 0);
        }

        uCompScene = GLES30.glGetUniformLocation(compositeProg, "uScene");
        uCompBloom = GLES30.glGetUniformLocation(compositeProg, "uBloom");
        uCompSceneSize = GLES30.glGetUniformLocation(compositeProg, "uSceneSize");
        uCompLowHp = GLES30.glGetUniformLocation(compositeProg, "uLowHp");
        uCompBloomStrength = GLES30.glGetUniformLocation(compositeProg, "uBloomStrength");
        GLES30.glUseProgram(compositeProg);
        if (uCompScene >= 0) {
            GLES30.glUniform1i(uCompScene, 0);
        }
        if (uCompBloom >= 0) {
            GLES30.glUniform1i(uCompBloom, 1);
        }
        if (uCompBloomStrength >= 0) {
            GLES30.glUniform1f(uCompBloomStrength, BLOOM_STRENGTH);
        }

        uUpTex = GLES30.glGetUniformLocation(upscaleProg, "uTex");
        uUpSceneSize = GLES30.glGetUniformLocation(upscaleProg, "uSceneSize");
        uUpResolution = GLES30.glGetUniformLocation(upscaleProg, "uResolution");
        uUpPixelGrid = GLES30.glGetUniformLocation(upscaleProg, "uPixelGrid");
        uUpPostFx = GLES30.glGetUniformLocation(upscaleProg, "uPostFx");
        uUpGrainBucket = GLES30.glGetUniformLocation(upscaleProg, "uGrainBucket");
        GLES30.glUseProgram(upscaleProg);
        if (uUpTex >= 0) {
            GLES30.glUniform1i(uUpTex, 0);
        }

        GLES30.glUseProgram(0);
        if (GLES30.glGetError() != GLES30.GL_NO_ERROR) {
            fail("GL error during init");
            return false;
        }
        return true;
    }

    private int compileShader(int type, String src, String label) {
        int shader = GLES30.glCreateShader(type);
        if (shader == 0) {
            fail("glCreateShader failed (" + label + ")");
            return 0;
        }
        GLES30.glShaderSource(shader, src);
        GLES30.glCompileShader(shader);
        int[] status = new int[1];
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) {
            String log = safeShaderLog(shader);
            GLES30.glDeleteShader(shader);
            fail("shader compile failed (" + label + "): " + log);
            return 0;
        }
        return shader;
    }

    private String safeShaderLog(int shader) {
        try {
            String log = GLES30.glGetShaderInfoLog(shader);
            return log != null && !log.isEmpty() ? log : "(no log)";
        } catch (Throwable t) {
            return "(log unavailable: " + t + ")";
        }
    }

    private int linkProgram(int vertexShader, String fragSrc, String label) {
        int fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc, label);
        if (fs == 0) {
            return 0;
        }
        int prog = GLES30.glCreateProgram();
        if (prog == 0) {
            GLES30.glDeleteShader(fs);
            fail("glCreateProgram failed (" + label + ")");
            return 0;
        }
        GLES30.glAttachShader(prog, vertexShader);
        GLES30.glAttachShader(prog, fs);
        GLES30.glLinkProgram(prog);
        int[] status = new int[1];
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0);
        GLES30.glDeleteShader(fs);
        if (status[0] == 0) {
            String log = safeProgramLog(prog);
            GLES30.glDeleteProgram(prog);
            fail("program link failed (" + label + "): " + log);
            return 0;
        }
        return prog;
    }

    private String safeProgramLog(int prog) {
        try {
            String log = GLES30.glGetProgramInfoLog(prog);
            return log != null && !log.isEmpty() ? log : "(no log)";
        } catch (Throwable t) {
            return "(log unavailable: " + t + ")";
        }
    }

    private void setupQuad() {
        int[] ids = new int[2];
        GLES30.glGenVertexArrays(1, ids, 0);
        quadVao = ids[0];
        GLES30.glGenBuffers(1, ids, 0);
        quadVbo = ids[0];
        GLES30.glBindVertexArray(quadVao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo);
        quadBuffer.position(0);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, QUAD.length * 4,
                quadBuffer, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8);
        GLES30.glBindVertexArray(0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        surfaceW = Math.max(0, width);
        surfaceH = Math.max(0, height);
        try {
            if (!failed) {
                GLES30.glViewport(0, 0, Math.max(1, surfaceW), Math.max(1, surfaceH));
                if (requestRenderCallback != null) {
                    requestRenderCallback.run();
                }
            }
        } catch (Throwable t) {
            fail("surface change exception: " + t);
        }
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        RenderDebugStats stats = debugStats;
        boolean debug = stats != null && stats.isEnabled();
        long frameStartNs = System.nanoTime();
        float uploadMs = -1f;
        float postMs = -1f;
        float upscaleMs = -1f;
        if (retryPending) {
            retryPending = false;
            failed = false;
            try {
                cleanupGl();
                if (initGl()) {
                    glReady = true;
                } else {
                    failed = true;
                }
            } catch (Throwable t) {
                fail("retry init exception: " + t);
            }
        }
        if (failed || !glReady) {
            clearBlack();
            return;
        }
        try {
            boolean newFrame = false;
            SurfaceTexture source = worldFrame != null ? worldFrame.getSurfaceTexture() : null;
            SurfaceTexture overlaySource = worldFrame != null
                    ? worldFrame.getOverlaySurfaceTexture() : null;
            if (source != null && overlaySource != null
                    && externalTex != 0 && overlayExternalTex != 0) {
                if (!ensureSurfaceAttached(source)) {
                    clearBlack();
                    return;
                }
                if (!ensureOverlaySurfaceAttached(overlaySource)) {
                    clearBlack();
                    return;
                }
            }
            if (source != null && overlaySource != null
                    && externalTex != 0 && overlayExternalTex != 0
                    && worldFrame.consumeFrameAvailable()) {
                long uploadStartNs = debug ? System.nanoTime() : 0L;
                try {
                    source.updateTexImage();
                    source.getTransformMatrix(texMatrix);
                    overlaySource.updateTexImage();
                    overlaySource.getTransformMatrix(overlayTexMatrix);
                } catch (Throwable t) {
                    fail("updateTexImage exception: " + t);
                    clearBlack();
                    return;
                }
                if (worldFrame.getFrameState().read(frameSnap)) {
                    if (frameSnap.width != sceneW || frameSnap.height != sceneH) {
                        ensureSceneSize(frameSnap.width, frameSnap.height);
                        if (failed) {
                            clearBlack();
                            return;
                        }
                    }
                    boolean lightingValid = worldFrame.getLightingState().read(lightingSnap);
                    blitExternalToScene();
                    if (failed) {
                        clearBlack();
                        return;
                    }
                    if (frameSnap.postFx && lightingValid && lightingSnap.enabled) {
                        renderLighting();
                        if (failed) {
                            clearBlack();
                            return;
                        }
                    }
                    blitOverlayToScene();
                    if (failed) {
                        clearBlack();
                        return;
                    }
                    lastLowHp = frameSnap.lowHp;
                    lastPostFx = frameSnap.postFx;
                    lastPixelGrid = frameSnap.pixelGrid;
                    lastTimeMs = frameSnap.timeMs;
                    newFrame = true;
                }
                if (debug) {
                    uploadMs = (System.nanoTime() - uploadStartNs) / 1_000_000f;
                }
            }
            if (newFrame) {
                if (lastPostFx) {
                    long postStartNs = debug ? System.nanoTime() : 0L;
                    renderBloom();
                    if (failed) {
                        clearBlack();
                        return;
                    }
                    renderPost();
                    if (failed) {
                        clearBlack();
                        return;
                    }
                    if (debug) {
                        postMs = (System.nanoTime() - postStartNs) / 1_000_000f;
                    }
                }
                haveFrame = true;
            }
            if (!haveFrame || surfaceW <= 0 || surfaceH <= 0) {
                clearBlack();
                return;
            }
            long upscaleStartNs = debug ? System.nanoTime() : 0L;
            drawUpscale();
            if (debug) {
                upscaleMs = (System.nanoTime() - upscaleStartNs) / 1_000_000f;
            }
        } catch (Throwable t) {
            fail("draw exception: " + t);
            clearBlack();
            return;
        }
        long endNs = System.nanoTime();
        if (debug) {
            stats.recordGlFrame(endNs, (endNs - frameStartNs) / 1_000_000f,
                    uploadMs, postMs, upscaleMs);
        }
        FrameHintSession hint = hintSession;
        if (hint != null && hint.isActive()) {
            int tf = targetFps;
            if (tf != hintTargetFps) {
                hintTargetFps = tf;
                hint.updateTargetFps(tf);
            }
            hint.reportWorkNanos(endNs - frameStartNs);
        }
    }

    /**
     * Verbindet die SurfaceTexture des HardwareWorldFrame mit unserer
     * external-OES-Texture. Bei neuem EGL-Kontext/Retry wird eine eventuell
     * alte Bindung zuerst gelöst (try/catch, da der alte Kontext weg sein
     * kann) und dann neu attacht. Fehler führen zum klassischen Fallback.
     */
    private boolean ensureSurfaceAttached(SurfaceTexture source) {
        if (attachedSurface == source && attachedTex == externalTex) {
            return true;
        }
        if (attachedSurface != null) {
            try {
                attachedSurface.detachFromGLContext();
            } catch (Throwable ignored) {
            }
            attachedSurface = null;
            attachedTex = 0;
        }
        try {
            source.detachFromGLContext();
        } catch (Throwable ignored) {
        }
        try {
            source.attachToGLContext(externalTex);
            attachedSurface = source;
            attachedTex = externalTex;
            return true;
        } catch (Throwable t) {
            fail("SurfaceTexture attach failed: " + t);
            return false;
        }
    }

    private boolean ensureOverlaySurfaceAttached(SurfaceTexture source) {
        if (overlayAttachedSurface == source && overlayAttachedTex == overlayExternalTex) {
            return true;
        }
        if (overlayAttachedSurface != null) {
            try {
                overlayAttachedSurface.detachFromGLContext();
            } catch (Throwable ignored) {
            }
            overlayAttachedSurface = null;
            overlayAttachedTex = 0;
        }
        try {
            source.detachFromGLContext();
        } catch (Throwable ignored) {
        }
        try {
            source.attachToGLContext(overlayExternalTex);
            overlayAttachedSurface = source;
            overlayAttachedTex = overlayExternalTex;
            return true;
        } catch (Throwable t) {
            fail("Overlay SurfaceTexture attach failed: " + t);
            return false;
        }
    }

    private void blitExternalToScene() {
        if (failed || blitProg == 0 || sceneFbo == 0 || externalTex == 0) {
            return;
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo);
        GLES30.glViewport(0, 0, sceneW, sceneH);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glColorMask(true, true, true, true);
        GLES30.glUseProgram(blitProg);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(EXTERNAL_OES, externalTex);
        if (uBlitTex >= 0) {
            GLES30.glUniform1i(uBlitTex, 0);
        }
        if (uBlitMatrix >= 0) {
            GLES30.glUniformMatrix4fv(uBlitMatrix, 1, false, texMatrix, 0);
        }
        if (uBlitOpaque >= 0) {
            GLES30.glUniform1f(uBlitOpaque, 1f);
        }
        drawQuad();
        GLES30.glBindTexture(EXTERNAL_OES, 0);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    /**
     * Blittet das transparente Overlay (external OES, premultipliziertes
     * RGBA) mit SRC_OVER über die bereits beleuchtete Szene.
     */
    private void blitOverlayToScene() {
        if (failed || blitProg == 0 || sceneFbo == 0 || overlayExternalTex == 0) {
            return;
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo);
        GLES30.glViewport(0, 0, sceneW, sceneH);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendEquation(GLES30.GL_FUNC_ADD);
        GLES30.glBlendFuncSeparate(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
                GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glColorMask(true, true, true, true);
        GLES30.glUseProgram(blitProg);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(EXTERNAL_OES, overlayExternalTex);
        if (uBlitTex >= 0) {
            GLES30.glUniform1i(uBlitTex, 0);
        }
        if (uBlitMatrix >= 0) {
            GLES30.glUniformMatrix4fv(uBlitMatrix, 1, false, overlayTexMatrix, 0);
        }
        if (uBlitOpaque >= 0) {
            GLES30.glUniform1f(uBlitOpaque, 0f);
        }
        drawQuad();
        GLES30.glBindTexture(EXTERNAL_OES, 0);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    /**
     * Fordert auf dem GL-Thread einen vollständigen Neuaufbau der
     * GL-Ressourcen an. Nötig, weil ein mit erhaltenem EGL-Kontext erneut
     * sichtbar gemachtes GLSurfaceView kein onSurfaceCreated mehr erhält.
     */
    public void requestRetry() {
        failed = false;
        glReady = false;
        retryPending = true;
    }

    private void cleanupGl() {
        if (attachedSurface != null) {
            try {
                attachedSurface.detachFromGLContext();
            } catch (Throwable ignored) {
            }
            attachedSurface = null;
            attachedTex = 0;
        }
        if (overlayAttachedSurface != null) {
            try {
                overlayAttachedSurface.detachFromGLContext();
            } catch (Throwable ignored) {
            }
            overlayAttachedSurface = null;
            overlayAttachedTex = 0;
        }
        if (externalTex != 0) {
            GLES30.glDeleteTextures(1, new int[]{externalTex}, 0);
            externalTex = 0;
        }
        if (overlayExternalTex != 0) {
            GLES30.glDeleteTextures(1, new int[]{overlayExternalTex}, 0);
            overlayExternalTex = 0;
        }
        deleteLightmapResources();
        deleteBitmapTextures();
        if (blitProg != 0) {
            GLES30.glDeleteProgram(blitProg);
            blitProg = 0;
        }
        uBlitTex = -1;
        uBlitMatrix = -1;
        uBlitOpaque = -1;
        if (spriteProg != 0) {
            GLES30.glDeleteProgram(spriteProg);
            spriteProg = 0;
        }
        uSpriteTex = -1;
        uSpriteRect = -1;
        uSpriteTarget = -1;
        uSpriteFlipY = -1;
        uSpriteAlpha = -1;
        if (lightmapProg != 0) {
            GLES30.glDeleteProgram(lightmapProg);
            lightmapProg = 0;
        }
        uLightmapTex = -1;
        if (brightProg != 0) {
            GLES30.glDeleteProgram(brightProg);
            brightProg = 0;
        }
        if (blurProg != 0) {
            GLES30.glDeleteProgram(blurProg);
            blurProg = 0;
        }
        if (compositeProg != 0) {
            GLES30.glDeleteProgram(compositeProg);
            compositeProg = 0;
        }
        if (upscaleProg != 0) {
            GLES30.glDeleteProgram(upscaleProg);
            upscaleProg = 0;
        }
        if (quadVbo != 0) {
            GLES30.glDeleteBuffers(1, new int[]{quadVbo}, 0);
            quadVbo = 0;
        }
        if (quadVao != 0) {
            GLES30.glDeleteVertexArrays(1, new int[]{quadVao}, 0);
            quadVao = 0;
        }
        deleteSceneResources();
        sceneW = -1;
        sceneH = -1;
        haveFrame = false;
    }

    private void clearBlack() {
        try {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            GLES30.glViewport(0, 0, Math.max(1, surfaceW), Math.max(1, surfaceH));
            GLES30.glClearColor(0f, 0f, 0f, 1f);
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
        } catch (Throwable ignored) {
        }
    }

    private void ensureSceneSize(int w, int h) {
        deleteSceneResources();
        sceneW = w;
        sceneH = h;
        bloomW = ShaderPipelineMath.halfRes(w);
        bloomH = ShaderPipelineMath.halfRes(h);
        haveFrame = false;

        sceneTex = createTexture(w, h, true);
        int[] sceneFboIds = new int[1];
        GLES30.glGenFramebuffers(1, sceneFboIds, 0);
        sceneFbo = sceneFboIds[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, sceneTex, 0);
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
                != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            fail("scene FBO incomplete");
            return;
        }
        bloomTexA = createTexture(bloomW, bloomH, false);
        bloomTexB = createTexture(bloomW, bloomH, false);
        postTex = createTexture(w, h, true);

        int[] fbo = new int[1];
        GLES30.glGenFramebuffers(1, fbo, 0);
        bloomFboA = fbo[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, bloomTexA, 0);
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
                != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            fail("bloom FBO A incomplete");
            return;
        }
        GLES30.glGenFramebuffers(1, fbo, 0);
        bloomFboB = fbo[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, bloomTexB, 0);
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
                != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            fail("bloom FBO B incomplete");
            return;
        }
        GLES30.glGenFramebuffers(1, fbo, 0);
        postFbo = fbo[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, postFbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, postTex, 0);
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
                != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            fail("post FBO incomplete");
            return;
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    private void deleteSceneResources() {
        if (sceneTex != 0) {
            GLES30.glDeleteTextures(1, new int[]{sceneTex}, 0);
            sceneTex = 0;
        }
        if (sceneFbo != 0) {
            GLES30.glDeleteFramebuffers(1, new int[]{sceneFbo}, 0);
            sceneFbo = 0;
        }
        if (bloomTexA != 0) {
            GLES30.glDeleteTextures(1, new int[]{bloomTexA}, 0);
            bloomTexA = 0;
        }
        if (bloomTexB != 0) {
            GLES30.glDeleteTextures(1, new int[]{bloomTexB}, 0);
            bloomTexB = 0;
        }
        if (postTex != 0) {
            GLES30.glDeleteTextures(1, new int[]{postTex}, 0);
            postTex = 0;
        }
        if (bloomFboA != 0) {
            GLES30.glDeleteFramebuffers(1, new int[]{bloomFboA}, 0);
            bloomFboA = 0;
        }
        if (bloomFboB != 0) {
            GLES30.glDeleteFramebuffers(1, new int[]{bloomFboB}, 0);
            bloomFboB = 0;
        }
        if (postFbo != 0) {
            GLES30.glDeleteFramebuffers(1, new int[]{postFbo}, 0);
            postFbo = 0;
        }
    }

    private int createExternalTexture() {
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        if (tex[0] == 0) {
            return 0;
        }
        GLES30.glBindTexture(EXTERNAL_OES, tex[0]);
        GLES30.glTexParameteri(EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glBindTexture(EXTERNAL_OES, 0);
        return tex[0];
    }

    private int createTexture(int w, int h, boolean nearest) {
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        int filter = nearest ? GLES30.GL_NEAREST : GLES30.GL_LINEAR;
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0]);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, filter);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, filter);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
        return tex[0];
    }

    private void ensureLightmapSize(int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w == lightmapW && h == lightmapH
                && lightmapTex != 0 && lightmapFbo != 0) {
            return;
        }
        deleteLightmapResources();
        lightmapW = w;
        lightmapH = h;
        lightmapTex = createTexture(w, h, false);
        int[] ids = new int[1];
        GLES30.glGenFramebuffers(1, ids, 0);
        lightmapFbo = ids[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, lightmapFbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, lightmapTex, 0);
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
                != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            fail("lightmap FBO incomplete");
            return;
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    private void deleteLightmapResources() {
        if (lightmapTex != 0) {
            GLES30.glDeleteTextures(1, new int[]{lightmapTex}, 0);
            lightmapTex = 0;
        }
        if (lightmapFbo != 0) {
            GLES30.glDeleteFramebuffers(1, new int[]{lightmapFbo}, 0);
            lightmapFbo = 0;
        }
        lightmapW = -1;
        lightmapH = -1;
    }

    private void deleteBitmapTextures() {
        if (!bitmapTextures.isEmpty()) {
            for (Integer tex : bitmapTextures.values()) {
                if (tex != null && tex != 0) {
                    GLES30.glDeleteTextures(1, new int[]{tex}, 0);
                }
            }
            bitmapTextures.clear();
        }
    }

    /**
     * Liefert die gecachte GL-Textur einer Android-Bitmap (Identität als
     * Schlüssel, LRU). Neue Masken werden genau einmal hochgeladen;
     * recycelte/ungültige Bitmaps werden still übersprungen.
     */
    private int getBitmapTexture(Bitmap bitmap) {
        if (bitmap == null) {
            return 0;
        }
        int created = 0;
        try {
            if (bitmap.isRecycled()) {
                Integer stale = bitmapTextures.remove(bitmap);
                if (stale != null) {
                    GLES30.glDeleteTextures(1, new int[]{stale}, 0);
                }
                return 0;
            }
            Integer cached = bitmapTextures.get(bitmap);
            if (cached != null) {
                return cached;
            }
            int[] ids = new int[1];
            GLES30.glGenTextures(1, ids, 0);
            if (ids[0] == 0) {
                return 0;
            }
            created = ids[0];
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, created);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER,
                    GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER,
                    GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S,
                    GLES30.GL_CLAMP_TO_EDGE);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T,
                    GLES30.GL_CLAMP_TO_EDGE);
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
            int err = GLES30.glGetError();
            if (err != GLES30.GL_NO_ERROR) {
                GLES30.glDeleteTextures(1, new int[]{created}, 0);
                return 0;
            }
            bitmapTextures.put(bitmap, created);
            while (bitmapTextures.size() > MAX_BITMAP_TEXTURES) {
                Iterator<Map.Entry<Bitmap, Integer>> it =
                        bitmapTextures.entrySet().iterator();
                Map.Entry<Bitmap, Integer> eldest = it.next();
                it.remove();
                int evicted = eldest.getValue();
                GLES30.glDeleteTextures(1, new int[]{evicted}, 0);
            }
            return created;
        } catch (Throwable t) {
            Log.w(TAG, "Mask texture upload skipped", t);
            if (created != 0) {
                try {
                    GLES30.glDeleteTextures(1, new int[]{created}, 0);
                } catch (Throwable ignored) {
                }
            }
            return 0;
        }
    }

    private void bindTexture2D(int tex) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex);
    }

    /**
     * GPU-Beleuchtung: Lightmap-FBO mit Ambient-Dunkelfarbe clearen, Cutouts
     * per DST_OUT ausstanzen, Lightmap premultipliziert über die Szene legen
     * und additive Masken/Glows addieren. Spiegelt die Canvas-Lichtschicht
     * (drawLighting) inklusive Alpha-/Blend-Semantik.
     */
    private void renderLighting() {
        if (failed || spriteProg == 0 || lightmapProg == 0 || sceneFbo == 0) {
            return;
        }
        WorldLightingState.Snapshot ls = lightingSnap;
        ensureLightmapSize(ls.lightmapW, ls.lightmapH);
        if (failed) {
            return;
        }

        // 1) Lightmap: Ambient + Cutouts (DST_OUT)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, lightmapFbo);
        GLES30.glViewport(0, 0, lightmapW, lightmapH);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glColorMask(true, true, true, true);
        GLES30.glClearColor(ls.darkR, ls.darkG, ls.darkB, ls.darkA);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);

        if (ls.cutoutCount > 0) {
            GLES30.glEnable(GLES30.GL_BLEND);
            GLES30.glBlendEquation(GLES30.GL_FUNC_ADD);
            GLES30.glBlendFuncSeparate(GLES30.GL_ZERO, GLES30.GL_ONE_MINUS_SRC_ALPHA,
                    GLES30.GL_ZERO, GLES30.GL_ONE_MINUS_SRC_ALPHA);
            GLES30.glUseProgram(spriteProg);
            if (uSpriteTex >= 0) {
                GLES30.glUniform1i(uSpriteTex, 0);
            }
            if (uSpriteTarget >= 0) {
                GLES30.glUniform2f(uSpriteTarget, lightmapW, lightmapH);
            }
            if (uSpriteFlipY >= 0) {
                GLES30.glUniform1f(uSpriteFlipY, 1f);
            }
            for (int i = 0; i < ls.cutoutCount; i++) {
                float half = ls.cutoutHalf[i];
                if (!(half > 0f)) {
                    continue;
                }
                int tex = getBitmapTexture(ls.cutoutBitmap[i]);
                if (tex == 0) {
                    continue;
                }
                bindTexture2D(tex);
                if (uSpriteRect >= 0) {
                    GLES30.glUniform4f(uSpriteRect, ls.cutoutCx[i],
                            ls.cutoutCy[i], half, half);
                }
                if (uSpriteAlpha >= 0) {
                    GLES30.glUniform1f(uSpriteAlpha, ls.cutoutAlpha[i]);
                }
                drawQuad();
            }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        }

        // 2) Lightmap premultipliziert über die Szene
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo);
        GLES30.glViewport(0, 0, sceneW, sceneH);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendEquation(GLES30.GL_FUNC_ADD);
        GLES30.glBlendFuncSeparate(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
                GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glUseProgram(lightmapProg);
        if (uLightmapTex >= 0) {
            GLES30.glUniform1i(uLightmapTex, 0);
        }
        bindTexture2D(lightmapTex);
        drawQuad();

        // 3) Additive Masken/Glows auf die Szene (ADD)
        if (ls.additiveCount > 0) {
            GLES30.glBlendFuncSeparate(GLES30.GL_ONE, GLES30.GL_ONE,
                    GLES30.GL_ZERO, GLES30.GL_ONE);
            GLES30.glUseProgram(spriteProg);
            if (uSpriteTex >= 0) {
                GLES30.glUniform1i(uSpriteTex, 0);
            }
            if (uSpriteTarget >= 0) {
                GLES30.glUniform2f(uSpriteTarget, sceneW, sceneH);
            }
            if (uSpriteFlipY >= 0) {
                GLES30.glUniform1f(uSpriteFlipY, -1f);
            }
            for (int i = 0; i < ls.additiveCount; i++) {
                float half = ls.additiveHalf[i];
                if (!(half > 0f)) {
                    continue;
                }
                int tex = getBitmapTexture(ls.additiveBitmap[i]);
                if (tex == 0) {
                    continue;
                }
                bindTexture2D(tex);
                if (uSpriteRect >= 0) {
                    GLES30.glUniform4f(uSpriteRect, ls.additiveCx[i],
                            ls.additiveCy[i], half, half);
                }
                if (uSpriteAlpha >= 0) {
                    GLES30.glUniform1f(uSpriteAlpha, ls.additiveAlpha[i]);
                }
                drawQuad();
            }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        }

        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        int err = GLES30.glGetError();
        if (err != GLES30.GL_NO_ERROR) {
            fail("lighting GL error 0x" + Integer.toHexString(err));
        }
    }

    private void renderBloom() {
        if (failed || sceneTex == 0 || bloomFboA == 0 || bloomFboB == 0) {
            return;
        }
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glColorMask(true, true, true, true);

        // 1) Bright-Pass: Szene -> bloomA (halbe Auflösung)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA);
        GLES30.glViewport(0, 0, bloomW, bloomH);
        GLES30.glUseProgram(brightProg);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex);
        drawQuad();

        // 2) Separabler Gauß-Blur, 2 Iterationen
        GLES30.glUseProgram(blurProg);
        for (int i = 0; i < BLUR_ITERATIONS; i++) {
            // horizontal: bloomA -> bloomB
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB);
            GLES30.glViewport(0, 0, bloomW, bloomH);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA);
            if (uBlurDir >= 0) {
                GLES30.glUniform2f(uBlurDir, 1f / bloomW, 0f);
            }
            drawQuad();
            // vertikal: bloomB -> bloomA
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA);
            GLES30.glViewport(0, 0, bloomW, bloomH);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexB);
            if (uBlurDir >= 0) {
                GLES30.glUniform2f(uBlurDir, 0f, 1f / bloomH);
            }
            drawQuad();
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    private void renderPost() {
        if (failed || compositeProg == 0 || sceneTex == 0 || bloomTexA == 0
                || postFbo == 0 || postTex == 0) {
            return;
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, postFbo);
        GLES30.glViewport(0, 0, sceneW, sceneH);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glColorMask(true, true, true, true);

        GLES30.glUseProgram(compositeProg);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA);
        if (uCompSceneSize >= 0) {
            GLES30.glUniform2f(uCompSceneSize, sceneW, sceneH);
        }
        if (uCompLowHp >= 0) {
            GLES30.glUniform1f(uCompLowHp, lastLowHp);
        }
        drawQuad();
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
    }

    private void drawUpscale() {
        if (failed || upscaleProg == 0 || sceneTex == 0) {
            return;
        }
        boolean usePost = lastPostFx && postTex != 0;
        int source = usePost ? postTex : sceneTex;
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glViewport(0, 0, Math.max(1, surfaceW), Math.max(1, surfaceH));
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glColorMask(true, true, true, true);

        GLES30.glUseProgram(upscaleProg);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, source);
        if (uUpSceneSize >= 0) {
            GLES30.glUniform2f(uUpSceneSize, sceneW, sceneH);
        }
        if (uUpResolution >= 0) {
            GLES30.glUniform2f(uUpResolution, surfaceW, surfaceH);
        }
        if (uUpPixelGrid >= 0) {
            GLES30.glUniform1f(uUpPixelGrid, lastPixelGrid ? 1f : 0f);
        }
        if (uUpPostFx >= 0) {
            GLES30.glUniform1f(uUpPostFx, usePost ? 1f : 0f);
        }
        if (uUpGrainBucket >= 0) {
            float bucket = (float) (((lastTimeMs * 11L) / 1000L) % 23L);
            GLES30.glUniform1f(uUpGrainBucket, bucket);
        }
        drawQuad();
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
    }

    private void drawQuad() {
        GLES30.glBindVertexArray(quadVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
        GLES30.glBindVertexArray(0);
    }

    private void fail(String reason) {
        if (failed) {
            return;
        }
        failed = true;
        glReady = false;
        Log.e(TAG, "Pixel shader pipeline disabled: " + reason);
        if (failureListener != null) {
            failureListener.onFailure(reason);
        }
    }
}
