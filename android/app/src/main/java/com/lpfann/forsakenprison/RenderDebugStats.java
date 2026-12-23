package com.lpfann.forsakenprison;

/**
 * Gemeinsamer, Android-freier Zustand für das Render-Debug-Overlay:
 * Geräte-/Display-/Render-Pfad-Infos, GPU/GL-Strings und gleitende
 * Zeitfenster für UI- und GL-Timings. Schreibzugriffe sind synchronisiert
 * und allokieren im Hot-Path nichts; Snapshots entstehen nur beim
 * Overlay-Refresh (~4 Hz).
 */
public final class RenderDebugStats {

    public static final int WINDOW_FRAMES = 60;

    private volatile boolean enabled;
    private volatile boolean glActive;

    private String deviceName = "";
    private String androidVersion = "";
    private int sdkInt;
    private String abis = "";
    private String hardware = "";

    private int displayW;
    private int displayH;
    private float refreshHz;
    private int targetFps = TargetFps.HZ_60;
    private int densityDpi;
    private String gameModeLabel =
            GameModePolicy.label(GameModePolicy.GAME_MODE_UNSUPPORTED);
    private boolean adpfActive;

    private String shaderStatus = "Aus";
    private String shaderFailReason = "";
    private String glesVersion = "?";
    private boolean pixelGrid = true;
    private boolean lighting = true;

    private int sceneW = -1;
    private int sceneH = -1;
    private int viewW;
    private int viewH;

    private int gpuState = RenderDebugData.GPU_UNKNOWN;
    private String gpuVendor = "";
    private String gpuRenderer = "";
    private String gpuVersion = "";
    private String gpuGlsl = "";
    private int gpuMaxTexture;
    private int gpuContextMajor;
    private int gpuContextMinor;
    private String gpuFailReason = "";

    private final RollingAverage uiMs = new RollingAverage(WINDOW_FRAMES);
    private final RollingAverage worldMs = new RollingAverage(WINDOW_FRAMES);
    private final RollingAverage hudMs = new RollingAverage(WINDOW_FRAMES);
    private final RollingAverage glCpuMs = new RollingAverage(WINDOW_FRAMES);
    private final RollingAverage uploadMs = new RollingAverage(WINDOW_FRAMES);
    private final RollingAverage postMs = new RollingAverage(WINDOW_FRAMES);
    private final RollingAverage upscaleMs = new RollingAverage(WINDOW_FRAMES);
    private final FpsCounter uiFps = new FpsCounter(WINDOW_FRAMES);
    private final FpsCounter glFps = new FpsCounter(WINDOW_FRAMES);

    private float lastUiMs = -1f;
    private float lastGlCpuMs = -1f;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public synchronized void resetTimings() {
        uiMs.reset();
        worldMs.reset();
        hudMs.reset();
        glCpuMs.reset();
        uploadMs.reset();
        postMs.reset();
        upscaleMs.reset();
        uiFps.reset();
        glFps.reset();
        lastUiMs = -1f;
        lastGlCpuMs = -1f;
    }

    // ------------------------------------------------------------ static info

    public synchronized void setDeviceInfo(String deviceName, String androidVersion,
                                           int sdkInt, String abis, String hardware) {
        this.deviceName = safe(deviceName);
        this.androidVersion = safe(androidVersion);
        this.sdkInt = sdkInt;
        this.abis = safe(abis);
        this.hardware = safe(hardware);
    }

    public synchronized void setDisplayInfo(int width, int height, float refreshHz,
                                            int densityDpi) {
        this.displayW = Math.max(0, width);
        this.displayH = Math.max(0, height);
        this.refreshHz = Float.isFinite(refreshHz) && refreshHz > 0f ? refreshHz : 0f;
        this.densityDpi = Math.max(0, densityDpi);
    }

    public synchronized void setTargetFps(int targetFps) {
        this.targetFps = TargetFps.clamp(targetFps);
    }

    public synchronized void setGameMode(String label) {
        this.gameModeLabel = label == null || label.isEmpty() ? "Unbekannt" : label;
    }

    public void setAdpfActive(boolean active) {
        this.adpfActive = active;
    }

    public synchronized void setShaderInfo(String shaderStatus, String shaderFailReason,
                                           String glesVersion) {
        this.shaderStatus = safe(shaderStatus);
        this.shaderFailReason = safe(shaderFailReason);
        this.glesVersion = safe(glesVersion);
    }

    public void setGlActive(boolean active) {
        this.glActive = active;
    }

    public boolean isGlActive() {
        return glActive;
    }

    public synchronized void setRuntimeInfo(int sceneW, int sceneH, int viewW, int viewH,
                                            boolean pixelGrid, boolean lighting) {
        this.sceneW = sceneW;
        this.sceneH = sceneH;
        this.viewW = viewW;
        this.viewH = viewH;
        this.pixelGrid = pixelGrid;
        this.lighting = lighting;
    }

    // ---------------------------------------------------------------- GPU info

    public synchronized boolean hasGpuInfo() {
        return gpuState == RenderDebugData.GPU_OK;
    }

    /** Startet die Offscreen-Probe höchstens einmal (bis ein Ergebnis vorliegt). */
    public synchronized boolean tryBeginGpuProbe() {
        if (gpuState != RenderDebugData.GPU_UNKNOWN) {
            return false;
        }
        gpuState = RenderDebugData.GPU_RUNNING;
        return true;
    }

    public synchronized void publishGpuInfo(String vendor, String renderer, String version,
                                            String glslVersion, int maxTextureSize,
                                            int contextMajor, int contextMinor) {
        if (gpuState == RenderDebugData.GPU_OK) {
            return;
        }
        gpuState = RenderDebugData.GPU_OK;
        gpuVendor = safe(vendor);
        gpuRenderer = safe(renderer);
        gpuVersion = safe(version);
        gpuGlsl = safe(glslVersion);
        gpuMaxTexture = Math.max(0, maxTextureSize);
        gpuContextMajor = Math.max(0, contextMajor);
        gpuContextMinor = Math.max(0, contextMinor);
        gpuFailReason = "";
    }

    public synchronized void publishGpuFailure(String reason) {
        if (gpuState == RenderDebugData.GPU_OK) {
            return;
        }
        gpuState = RenderDebugData.GPU_FAILED;
        gpuFailReason = safe(reason);
    }

    // --------------------------------------------------------------- timings

    /**
     * Ein UI-Frame (GameView.onDraw). worldMs/hudMs < 0 werden nicht
     * aufgenommen (z. B. wenn kein Weltzustand vorliegt).
     */
    public synchronized void recordUiFrame(long nowNanos, float totalMs,
                                           float worldMsValue, float hudMsValue) {
        uiFps.record(nowNanos);
        float total = RollingAverage.clampMs(totalMs);
        lastUiMs = total;
        uiMs.add(total);
        if (worldMsValue >= 0f) {
            worldMs.add(worldMsValue);
        }
        if (hudMsValue >= 0f) {
            hudMs.add(hudMsValue);
        }
    }

    /**
     * Ein GL-Draw (PixelShaderRenderer.onDrawFrame). Optionale Stufen < 0
     * bedeuten "nicht ausgeführt" (z. B. Post-FX bei ausgeschaltetem Licht).
     */
    public synchronized void recordGlFrame(long nowNanos, float cpuMsValue,
                                           float uploadMsValue, float postMsValue,
                                           float upscaleMsValue) {
        glFps.record(nowNanos);
        float cpu = RollingAverage.clampMs(cpuMsValue);
        lastGlCpuMs = cpu;
        glCpuMs.add(cpu);
        if (uploadMsValue >= 0f) {
            uploadMs.add(uploadMsValue);
        }
        if (postMsValue >= 0f) {
            postMs.add(postMsValue);
        }
        if (upscaleMsValue >= 0f) {
            upscaleMs.add(upscaleMsValue);
        }
    }

    public synchronized RenderDebugData snapshot() {
        RenderDebugData d = new RenderDebugData();
        d.deviceName = deviceName;
        d.androidVersion = androidVersion;
        d.sdkInt = sdkInt;
        d.abis = abis;
        d.hardware = hardware;
        d.displayW = displayW;
        d.displayH = displayH;
        d.refreshHz = refreshHz;
        d.targetFps = targetFps;
        d.densityDpi = densityDpi;
        d.gameModeLabel = gameModeLabel;
        d.adpfActive = adpfActive;
        d.shaderStatus = shaderStatus;
        d.shaderFailReason = shaderFailReason;
        d.glesVersion = glesVersion;
        d.pixelGrid = pixelGrid;
        d.lighting = lighting;
        d.glActive = glActive;
        d.sceneW = sceneW;
        d.sceneH = sceneH;
        d.viewW = viewW;
        d.viewH = viewH;
        d.gpuState = gpuState;
        d.gpuVendor = gpuVendor;
        d.gpuRenderer = gpuRenderer;
        d.gpuVersion = gpuVersion;
        d.gpuGlsl = gpuGlsl;
        d.gpuMaxTexture = gpuMaxTexture;
        d.gpuContextMajor = gpuContextMajor;
        d.gpuContextMinor = gpuContextMinor;
        d.gpuFailReason = gpuFailReason;
        long now = System.nanoTime();
        d.uiFps = uiFps.fps(now);
        d.glFps = glActive ? glFps.fps(now) : -1f;
        d.avgUiMs = uiMs.average();
        d.avgWorldMs = worldMs.average();
        d.avgHudMs = hudMs.average();
        d.avgGlCpuMs = glCpuMs.average();
        d.avgUploadMs = uploadMs.average();
        d.avgPostMs = postMs.average();
        d.avgUpscaleMs = upscaleMs.average();
        d.lastUiMs = lastUiMs;
        d.lastGlCpuMs = lastGlCpuMs;
        return d;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
