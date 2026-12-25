package com.lpfann.forsakenprison;

/**
 * Unveränderlicher Schnappschuss der Render-Debug-Daten für das Overlay.
 * Wird nur etwa 4×/s von {@link RenderDebugStats#snapshot()} erzeugt.
 */
public final class RenderDebugData {

    public static final int GPU_UNKNOWN = 0;
    public static final int GPU_RUNNING = 1;
    public static final int GPU_OK = 2;
    public static final int GPU_FAILED = 3;

    public String deviceName = "";
    public String androidVersion = "";
    public int sdkInt;
    public String abis = "";
    public String hardware = "";

    public int displayW;
    public int displayH;
    public float refreshHz;
    public int targetFps = 60;
    public int densityDpi;
    public String gameModeLabel = "Nicht unterstützt";
    public boolean adpfActive;

    public String shaderStatus = "Aus";
    public String shaderFailReason = "";
    public String glesVersion = "?";
    public boolean pixelGrid = true;
    public boolean lighting = true;
    public boolean glActive;

    public int sceneW = -1;
    public int sceneH = -1;
    public int viewW;
    public int viewH;

    public int gpuState = GPU_UNKNOWN;
    public String gpuVendor = "";
    public String gpuRenderer = "";
    public String gpuVersion = "";
    public String gpuGlsl = "";
    public int gpuMaxTexture;
    public int gpuContextMajor;
    public int gpuContextMinor;
    public String gpuFailReason = "";

    public float uiFps = -1f;
    public float glFps = -1f;
    public float avgUiMs = -1f;
    public float avgWorldMs = -1f;
    public float avgHudMs = -1f;
    public float avgGlCpuMs = -1f;
    public float avgUploadMs = -1f;
    public float avgPostMs = -1f;
    public float avgUpscaleMs = -1f;
    public float lastUiMs = -1f;
    public float lastGlCpuMs = -1f;
}
