package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Formatiert {@link RenderDebugData} in kompakte, monospace-taugliche
 * Textzeilen (Android-frei, deterministisch mit Locale.US). Jede Zeile wird
 * auf {@code maxChars} geklemmt; lange GPU-/GL-Zeilen dürfen auf höchstens
 * zwei Zeilen umbrechen.
 */
public final class RenderDebugFormatter {

    private RenderDebugFormatter() {
    }

    public static List<String> format(RenderDebugData d, int maxChars) {
        int limit = Math.max(4, maxChars);
        List<String> out = new ArrayList<>(14);

        String device = trimJoin(d.deviceName, " | Android " + d.androidVersion
                + (d.sdkInt > 0 ? " (API " + d.sdkInt + ")" : ""));
        out.add(clamp("Gerät: " + device, limit));

        StringBuilder abisLine = new StringBuilder("ABIs: ");
        abisLine.append(d.abis.isEmpty() ? "?" : d.abis);
        if (!d.hardware.isEmpty()) {
            abisLine.append(" | HW: ").append(d.hardware);
        }
        out.add(clamp(abisLine.toString(), limit));

        String display = String.format(Locale.US, "Display: %dx%d @ %.1fHz / %ddpi",
                d.displayW, d.displayH, d.refreshHz, d.densityDpi);
        out.add(clamp(display, limit));

        String render = "Render: Shader " + (d.shaderStatus.isEmpty() ? "?" : d.shaderStatus)
                + " | GLES " + d.glesVersion
                + " | Pixelgrid " + onOff(d.pixelGrid)
                + " | Licht " + onOff(d.lighting);
        out.add(clamp(render, limit));

        if (!d.shaderFailReason.isEmpty()) {
            out.add(clamp("Shader-Fehler: " + compact(d.shaderFailReason), limit));
        }

        out.add(clamp(formatWorld(d), limit));

        appendGpuLines(out, d, limit);

        String fps = "FPS: UI " + fmt(d.uiFps) + " | GL " + (d.glActive ? fmt(d.glFps) : "-");
        out.add(clamp(fps, limit));

        String cpu = "CPU ms: UI " + fmtMs(d.avgUiMs)
                + " | Welt " + fmtMs(d.avgWorldMs)
                + " | HUD " + fmtMs(d.avgHudMs);
        out.add(clamp(cpu, limit));

        String gl = "GL-CPU ms: " + fmtMs(d.avgGlCpuMs)
                + " | Upload " + fmtMs(d.avgUploadMs)
                + " | Post " + fmtMs(d.avgPostMs)
                + " | Upscale " + fmtMs(d.avgUpscaleMs);
        out.add(clamp(gl, limit));

        return out;
    }

    private static void appendGpuLines(List<String> out, RenderDebugData d, int limit) {
        if (d.gpuState == RenderDebugData.GPU_OK) {
            String gpu = "GPU: " + trimJoin(d.gpuVendor.isEmpty() ? "?" : d.gpuVendor,
                    " | " + (d.gpuRenderer.isEmpty() ? "?" : d.gpuRenderer));
            out.addAll(wrap(gpu, limit, 2));
            String gl = "GL: " + (d.gpuVersion.isEmpty() ? "?" : d.gpuVersion)
                    + " | GLSL " + (d.gpuGlsl.isEmpty() ? "?" : d.gpuGlsl)
                    + " | MaxTex " + d.gpuMaxTexture
                    + " | Kontext " + d.gpuContextMajor + "." + d.gpuContextMinor;
            out.addAll(wrap(gl, limit, 2));
            return;
        }
        if (d.gpuState == RenderDebugData.GPU_RUNNING) {
            out.add(clamp("GPU: wird ermittelt...", limit));
            return;
        }
        if (d.gpuState == RenderDebugData.GPU_FAILED) {
            String reason = d.gpuFailReason.isEmpty() ? "unbekannt" : compact(d.gpuFailReason);
            out.addAll(wrap("GPU: n/a (" + reason + ")", limit, 2));
            return;
        }
        out.add(clamp("GPU: -", limit));
    }

    private static String formatWorld(RenderDebugData d) {
        if (d.sceneW <= 0 || d.sceneH <= 0 || d.viewW <= 0 || d.viewH <= 0) {
            return "Welt: n/a";
        }
        float scale = d.viewW / (float) d.sceneW;
        return String.format(Locale.US, "Welt: %dx%d -> %dx%d (%.2fx Nearest)",
                d.sceneW, d.sceneH, d.viewW, d.viewH, scale);
    }

    private static String trimJoin(String a, String b) {
        if (a == null || a.isEmpty()) {
            return b == null ? "" : b;
        }
        return a + b;
    }

    private static String onOff(boolean on) {
        return on ? "An" : "Aus";
    }

    private static String compact(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        boolean lastSpace = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t') {
                c = ' ';
            }
            boolean space = c == ' ';
            if (space && lastSpace) {
                continue;
            }
            sb.append(c);
            lastSpace = space;
        }
        return sb.toString().trim();
    }

    private static String fmt(float value) {
        if (!Float.isFinite(value) || value < 0f) {
            return "-";
        }
        return String.format(Locale.US, "%.1f", value);
    }

    private static String fmtMs(float value) {
        if (!Float.isFinite(value) || value < 0f) {
            return "-";
        }
        return String.format(Locale.US, "%.1f", value);
    }

    /** Kürzt eine Zeile auf {@code maxChars}, mit "..." am Ende. */
    public static String clamp(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        if (maxChars <= 0) {
            return "";
        }
        if (text.length() <= maxChars) {
            return text;
        }
        if (maxChars <= 3) {
            return text.substring(0, maxChars);
        }
        return text.substring(0, maxChars - 3) + "...";
    }

    /**
     * Bricht eine Zeile auf höchstens {@code maxLines} Zeilen der Länge
     * {@code maxChars}; der letzte Rest wird bei Bedarf mit "..." gekürzt.
     */
    public static List<String> wrap(String text, int maxChars, int maxLines) {
        List<String> lines = new ArrayList<>(Math.max(1, maxLines));
        if (text == null) {
            return lines;
        }
        int limit = Math.max(1, maxChars);
        int allowed = Math.max(1, maxLines);
        int pos = 0;
        while (pos < text.length() && lines.size() < allowed) {
            int remainingChars = text.length() - pos;
            if (remainingChars <= limit) {
                lines.add(text.substring(pos));
                break;
            }
            if (lines.size() == allowed - 1) {
                lines.add(clamp(text.substring(pos), limit));
                break;
            }
            lines.add(text.substring(pos, pos + limit));
            pos += limit;
        }
        if (text.isEmpty()) {
            lines.add("");
        }
        return lines;
    }
}
