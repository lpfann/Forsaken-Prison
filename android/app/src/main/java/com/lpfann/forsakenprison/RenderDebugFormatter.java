package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Formatiert {@link RenderDebugData} in kompakte, monospace-taugliche
 * Textzeilen (Android-frei, deterministisch mit Locale.US). Jede Zeile wird
 * auf {@code maxChars} geklemmt; lange GPU-/GL-Zeilen umbrechen nur an
 * Wort-/Segmentgrenzen auf höchstens drei Zeilen.
 */
public final class RenderDebugFormatter {

    private static final int GPU_MAX_LINES = 3;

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

        String display = String.format(Locale.US, "Display: %dx%d %s %ddpi",
                d.displayW, d.displayH, fmtHz(d.refreshHz), d.densityDpi);
        out.add(clamp(display, limit));

        String mode = "Spiel: " + (d.gameModeLabel.isEmpty() ? "Unbekannt" : d.gameModeLabel)
                + " | Ziel " + d.targetFps + " Hz";
        out.add(clamp(mode, limit));

        String render = "Render: Shader " + (d.shaderStatus.isEmpty() ? "?" : d.shaderStatus)
                + " | ES " + d.glesVersion;
        out.add(clamp(render, limit));

        String flags = "Grid " + onOff(d.pixelGrid)
                + " | Licht " + onOff(d.lighting)
                + (d.glActive && d.lighting ? " GPU" : "")
                + " | ADPF " + onOff(d.adpfActive);
        out.add(clamp(flags, limit));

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

        String gl = "GL ms: " + fmtMs(d.avgGlCpuMs)
                + " | Up " + fmtMs(d.avgUploadMs)
                + " | Post " + fmtMs(d.avgPostMs)
                + " | Scale " + fmtMs(d.avgUpscaleMs);
        out.add(clamp(gl, limit));

        return out;
    }

    private static String fmtHz(float hz) {
        if (!Float.isFinite(hz) || hz <= 0f) {
            return "?Hz";
        }
        return Math.round(hz) + "Hz";
    }

    private static void appendGpuLines(List<String> out, RenderDebugData d, int limit) {
        if (d.gpuState == RenderDebugData.GPU_OK) {
            String gpu = "GPU: " + trimJoin(d.gpuVendor.isEmpty() ? "?" : d.gpuVendor,
                    " | " + (d.gpuRenderer.isEmpty() ? "?" : d.gpuRenderer));
            out.addAll(wrap(gpu, limit, GPU_MAX_LINES));
            String gl = "GL: " + (d.gpuVersion.isEmpty() ? "?" : d.gpuVersion)
                    + " | GLSL " + (d.gpuGlsl.isEmpty() ? "?" : d.gpuGlsl)
                    + " | MaxTex " + d.gpuMaxTexture
                    + " | Kontext " + d.gpuContextMajor + "." + d.gpuContextMinor;
            out.addAll(wrap(gl, limit, GPU_MAX_LINES));
            return;
        }
        if (d.gpuState == RenderDebugData.GPU_RUNNING) {
            out.add(clamp("GPU: wird ermittelt...", limit));
            return;
        }
        if (d.gpuState == RenderDebugData.GPU_FAILED) {
            String reason = d.gpuFailReason.isEmpty() ? "unbekannt" : compact(d.gpuFailReason);
            out.addAll(wrap("GPU: n/a (" + reason + ")", limit, GPU_MAX_LINES));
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

    /**
     * Kürzt eine Zeile auf {@code maxChars}, mit "..." am Ende. Bevorzugt
     * Wort-/Segmentgrenzen; nur ein einzelnes überlanges Token wird
     * zeichenweise gekürzt.
     */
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
        int room = maxChars - 3;
        int space = text.lastIndexOf(' ', room);
        if (space > 0) {
            String prefix = stripTrailingSeparator(text.substring(0, space).trim());
            if (!prefix.isEmpty()) {
                return prefix + "...";
            }
        }
        return text.substring(0, room) + "...";
    }

    /**
     * Bricht eine Zeile auf höchstens {@code maxLines} Zeilen der Länge
     * {@code maxChars}. Es wird ausschließlich an Leerzeichen bzw. an
     * {@code " | "}-Grenzen umbrochen; Wörter und Werte bleiben intakt. Nur
     * ein einzelnes Token, das breiter als {@code maxChars} ist, wird mit
     * "..." gekürzt. Der letzte Rest wird bei Bedarf mit "..." markiert.
     */
    public static List<String> wrap(String text, int maxChars, int maxLines) {
        List<String> result = new ArrayList<>(Math.max(1, maxLines));
        if (text == null) {
            return result;
        }
        int limit = Math.max(1, maxChars);
        int allowed = Math.max(1, maxLines);
        String normalized = compact(text);
        if (normalized.isEmpty()) {
            result.add("");
            return result;
        }

        String[] words = normalized.split(" ");
        List<List<String>> raw = new ArrayList<>();
        List<String> current = new ArrayList<>();
        boolean pendingSep = false;

        for (String token : words) {
            if ("|".equals(token)) {
                if (!current.isEmpty()) {
                    pendingSep = true;
                }
                continue;
            }
            if (pendingSep) {
                if (joinTokens(current).length() + 3 + token.length() <= limit) {
                    current.add("|");
                    current.add(token);
                    pendingSep = false;
                    continue;
                }
                if (!current.isEmpty()) {
                    String last = current.get(current.size() - 1);
                    if (!"|".equals(last)
                            && last.length() + 3 + token.length() <= limit) {
                        current.remove(current.size() - 1);
                        if (!current.isEmpty()
                                && "|".equals(current.get(current.size() - 1))) {
                            current.remove(current.size() - 1);
                        }
                        List<String> next = new ArrayList<>();
                        next.add(last);
                        next.add("|");
                        next.add(token);
                        if (!current.isEmpty()) {
                            raw.add(current);
                        }
                        current = next;
                        pendingSep = false;
                        continue;
                    }
                }
                pendingSep = false;
            }
            if (token.length() > limit) {
                if (!current.isEmpty()) {
                    raw.add(current);
                    current = new ArrayList<>();
                }
                current.add(clamp(token, limit));
                raw.add(current);
                current = new ArrayList<>();
                continue;
            }
            String joined = joinTokens(current);
            if (current.isEmpty()) {
                current.add(token);
            } else if (joined.length() + 1 + token.length() <= limit) {
                current.add(token);
            } else {
                raw.add(current);
                current = new ArrayList<>();
                current.add(token);
            }
        }
        if (!current.isEmpty()) {
            raw.add(current);
        }

        if (raw.isEmpty()) {
            result.add("");
            return result;
        }

        if (raw.size() <= allowed) {
            for (List<String> tokens : raw) {
                result.add(joinTokens(tokens));
            }
            return result;
        }

        for (int i = 0; i < allowed - 1; i++) {
            result.add(joinTokens(raw.get(i)));
        }
        result.add(ellipsizeTokens(raw.get(allowed - 1), limit));
        return result;
    }

    private static String joinTokens(List<String> tokens) {
        if (tokens.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(tokens.get(i));
        }
        return sb.toString();
    }

    private static String stripTrailingSeparator(String text) {
        String out = text.trim();
        while (out.endsWith("|")) {
            out = out.substring(0, out.length() - 1).trim();
        }
        return out;
    }

    private static String ellipsizeTokens(List<String> source, int limit) {
        List<String> tokens = new ArrayList<>(source);
        while (!tokens.isEmpty() && "|".equals(tokens.get(tokens.size() - 1))) {
            tokens.remove(tokens.size() - 1);
        }
        String joined = joinTokens(tokens);
        if (limit <= 3) {
            return clamp(joined, limit);
        }
        if (joined.length() + 3 <= limit) {
            return joined.isEmpty() ? "..." : joined + "...";
        }
        while (!tokens.isEmpty()) {
            tokens.remove(tokens.size() - 1);
            while (!tokens.isEmpty() && "|".equals(tokens.get(tokens.size() - 1))) {
                tokens.remove(tokens.size() - 1);
            }
            joined = joinTokens(tokens);
            if (joined.length() + 3 <= limit) {
                return joined.isEmpty() ? "..." : joined + "...";
            }
        }
        return "...";
    }
}
