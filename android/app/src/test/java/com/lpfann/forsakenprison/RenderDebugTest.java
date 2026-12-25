package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RenderDebugTest {

    @Test
    public void fpsCounterComputesRollingFps() {
        FpsCounter c = new FpsCounter(4);
        assertEquals(-1f, c.fps(0L), 0.0001f);
        long t = 1_000_000_000L;
        for (int i = 0; i < 4; i++) {
            c.record(t + i * 16_000_000L);
        }
        assertEquals(62.5f, c.fps(t + 48_000_000L), 0.01f);
        // out-of-order timestamp ignored
        c.record(t + 10_000_000L);
        assertEquals(4, c.count());
    }

    @Test
    public void fpsCounterCapsAndGoesStale() {
        FpsCounter c = new FpsCounter(8);
        c.record(100L);
        c.record(101L);
        assertEquals(FpsCounter.MAX_FPS, c.fps(101L), 0.0001f);
        assertEquals(0f, c.fps(101L + FpsCounter.STALE_NANOS + 1L), 0.0001f);
        c.reset();
        assertEquals(-1f, c.fps(0L), 0.0001f);
    }

    @Test
    public void rollingAverageClampsAndEvicts() {
        RollingAverage r = new RollingAverage(3);
        assertEquals(-1f, r.average(), 0.0001f);
        assertEquals(-1f, r.max(), 0.0001f);
        r.add(2f);
        r.add(-5f);
        r.add(Float.NaN);
        assertEquals(2f / 3f, r.average(), 0.0001f);
        assertEquals(2f, r.max(), 0.0001f);
        r.add(12f);
        // evicts first 2f -> [0, 0, 12]
        assertEquals(4f, r.average(), 0.0001f);
        assertEquals(12f, r.max(), 0.0001f);
        r.add(Float.POSITIVE_INFINITY);
        assertEquals(RollingAverage.MAX_MS, RollingAverage.clampMs(Float.POSITIVE_INFINITY), 0.001f);
        assertEquals(3, r.count());
    }

    @Test
    public void statsRecordsTimingsAndState() {
        RenderDebugStats stats = new RenderDebugStats();
        stats.setEnabled(true);
        assertTrue(stats.isEnabled());
        stats.setDeviceInfo("Test Phone", "14", 34, "arm64-v8a", "hw/board");
        stats.setDisplayInfo(2400, 1080, 60f, 420);
        assertEquals(60, stats.snapshot().targetFps);
        stats.setTargetFps(120);
        assertEquals(120, stats.snapshot().targetFps);
        stats.setTargetFps(5);
        assertEquals(30, stats.snapshot().targetFps);
        stats.setTargetFps(120);
        stats.setShaderInfo("An", "", "3.0");
        stats.setRuntimeInfo(964, 400, 2400, 1080, false, true);
        stats.setGlActive(false);

        long base = System.nanoTime();
        for (int i = 0; i < 6; i++) {
            stats.recordUiFrame(base + (i + 1) * 16_000_000L, 8f + i, 5f, 1f);
        }
        stats.recordGlFrame(base + 1_016_000_000L, 4f, 1f, 2f, 0.5f);
        stats.recordGlFrame(base + 2_016_000_000L, 6f, -1f, -1f, 1.5f);

        RenderDebugData d = stats.snapshot();
        assertEquals("Test Phone", d.deviceName);
        assertEquals("arm64-v8a", d.abis);
        assertEquals(2400, d.displayW);
        assertEquals(964, d.sceneW);
        assertEquals(2400, d.viewW);
        assertFalse(d.pixelGrid);
        assertTrue(d.lighting);
        assertFalse(d.glActive);
        assertEquals(-1f, d.glFps, 0.0001f);
        assertEquals(10.5f, d.avgUiMs, 0.001f);
        assertEquals(5f, d.avgWorldMs, 0.001f);
        assertEquals(1f, d.avgHudMs, 0.001f);
        assertEquals(5f, d.avgGlCpuMs, 0.001f);
        // second GL frame skipped upload/post -> average stays 1f and 2f
        assertEquals(1f, d.avgUploadMs, 0.001f);
        assertEquals(2f, d.avgPostMs, 0.001f);
        assertEquals(1f, d.avgUpscaleMs, 0.001f);
        assertEquals(13f, d.lastUiMs, 0.001f);
        assertEquals(6f, d.lastGlCpuMs, 0.001f);

        stats.setGlActive(true);
        d = stats.snapshot();
        assertTrue(d.glActive);
        assertEquals(1.0f, d.glFps, 0.001f); // 2 frames im Abstand von 1 s
        stats.resetTimings();
        d = stats.snapshot();
        assertEquals(-1f, d.avgUiMs, 0.001f);
    }

    @Test
    public void gpuInfoPublishRules() {
        RenderDebugStats stats = new RenderDebugStats();
        assertTrue(stats.tryBeginGpuProbe());
        assertFalse(stats.tryBeginGpuProbe());
        stats.publishGpuFailure("EGL kaputt");
        assertFalse(stats.hasGpuInfo());
        assertFalse(stats.tryBeginGpuProbe());
        RenderDebugData failed = stats.snapshot();
        assertEquals(RenderDebugData.GPU_FAILED, failed.gpuState);
        assertEquals("EGL kaputt", failed.gpuFailReason);

        stats.publishGpuInfo("Qualcomm", "Adreno (TM) 740", "OpenGL ES 3.2",
                "OpenGL ES GLSL ES 3.20", 16384, 3, 2);
        assertTrue(stats.hasGpuInfo());
        RenderDebugData ok = stats.snapshot();
        assertEquals(RenderDebugData.GPU_OK, ok.gpuState);
        assertEquals("Adreno (TM) 740", ok.gpuRenderer);
        assertEquals(16384, ok.gpuMaxTexture);

        // first successful info wins
        stats.publishGpuInfo("Other", "Other", "v", "glsl", 1, 1, 0);
        assertEquals("Qualcomm", stats.snapshot().gpuVendor);
    }

    @Test
    public void formatterRendersAllSections() {
        RenderDebugData d = sampleData();
        int maxChars = 200;
        List<String> lines = RenderDebugFormatter.format(d, maxChars);
        String joined = String.join("\n", lines);
        assertTrue(joined.contains("Gerät: TestCorp Pixel 9 | Android 15 (API 35)"));
        assertTrue(joined.contains("ABIs: arm64-v8a | HW: hw/board"));
        assertTrue(joined.contains("Display: 2400x1080 60Hz 420dpi"));
        assertTrue(joined.contains("Spiel: Standard | Ziel 120 Hz"));
        assertTrue(joined.contains("Render: Shader An | ES 3.0"));
        assertTrue(joined.contains("Grid An | Licht Aus | ADPF An"));
        assertTrue(joined.contains("Welt: 964x400 -> 2400x1080 (2.49x Nearest)"));
        assertTrue(joined.contains("GPU: SwiftShader | Google SwiftShader"));
        assertTrue(joined.contains("GL: OpenGL ES 3.0 | GLSL OpenGL ES GLSL ES 3.00 | MaxTex 4096 | Kontext 3.0"));
        assertTrue(joined.contains("FPS: UI 60.0 | GL 60.0"));
        assertTrue(joined.contains("CPU ms: UI 8.0 | Welt 5.0 | HUD 1.0"));
        assertTrue(joined.contains("GL ms: 4.0 | Up 1.0 | Post 2.0 | Scale 0.5"));
        assertFalse(joined.contains("Shader-Fehler"));
    }

    @Test
    public void formatterHandlesFailureUnknownAndInactive() {
        RenderDebugData d = sampleData();
        d.shaderStatus = "Fehlgeschlagen";
        d.shaderFailReason = "program link failed (bright): very long reason";
        d.glActive = false;
        d.gpuState = RenderDebugData.GPU_FAILED;
        d.gpuFailReason = "eglInitialize fehlgeschlagen";
        d.avgGlCpuMs = -1f;
        d.avgUploadMs = -1f;
        d.avgPostMs = -1f;
        d.avgUpscaleMs = -1f;
        String joined = String.join("\n", RenderDebugFormatter.format(d, 200));
        assertTrue(joined.contains("Shader-Fehler: program link failed"));
        assertTrue(joined.contains("FPS: UI 60.0 | GL -"));
        assertTrue(joined.contains("GPU: n/a (eglInitialize fehlgeschlagen)"));
        assertTrue(joined.contains("GL ms: - | Up - | Post - | Scale -"));
        assertTrue(joined.contains("Grid An | Licht Aus | ADPF An"));

        d.gpuState = RenderDebugData.GPU_UNKNOWN;
        joined = String.join("\n", RenderDebugFormatter.format(d, 200));
        assertTrue(joined.contains("GPU: -"));

        d.gpuState = RenderDebugData.GPU_RUNNING;
        joined = String.join("\n", RenderDebugFormatter.format(d, 200));
        assertTrue(joined.contains("GPU: wird ermittelt"));

        d.sceneW = 0;
        d.sceneH = 0;
        joined = String.join("\n", RenderDebugFormatter.format(d, 200));
        assertTrue(joined.contains("Welt: n/a"));
    }

    @Test
    public void formatterKeepsTargetAndLightingIndicatorVisible() {
        // Emulator overlay width: 57 monospace chars before the ellipsis kicks in.
        int overlayLimit = 57;
        RenderDebugData d = sampleData();
        d.displayW = 2400;
        d.displayH = 1080;
        d.refreshHz = 60f;
        d.densityDpi = 420;
        d.targetFps = 60;
        d.lighting = true;
        d.glActive = true;

        List<String> lines = RenderDebugFormatter.format(d, overlayLimit);
        assertEquals("Display: 2400x1080 60Hz 420dpi", lines.get(2));
        assertEquals("Spiel: Standard | Ziel 60 Hz", lines.get(3));
        assertEquals("Render: Shader An | ES 3.0", lines.get(4));
        assertEquals("Grid An | Licht An GPU | ADPF An", lines.get(5));
        assertFalse(lines.get(2).contains("..."));
        assertFalse(lines.get(3).contains("..."));
        assertFalse(lines.get(4).contains("..."));
        assertFalse(lines.get(5).contains("..."));

        // Shader off: lighting preference stays on, but no GPU indicator.
        d.glActive = false;
        lines = RenderDebugFormatter.format(d, overlayLimit);
        assertEquals("Grid An | Licht An | ADPF An", lines.get(5));
        d.glActive = true;

        // Lighting off: no GPU indicator even with active GPU path.
        d.lighting = false;
        lines = RenderDebugFormatter.format(d, overlayLimit);
        assertEquals("Grid An | Licht Aus | ADPF An", lines.get(5));
    }

    @Test
    public void formatterFitsNarrowPhoneOverlayWithoutLosingKeyFields() {
        RenderDebugData d = sampleData();
        d.deviceName = "Pixel 9";
        d.displayW = 3168;
        d.displayH = 1440;
        d.refreshHz = 120f;
        d.densityDpi = 560;
        d.targetFps = 120;
        d.gameModeLabel = "Performance";
        d.lighting = true;
        d.glActive = true;
        d.adpfActive = true;

        int limit = 45;
        List<String> lines = RenderDebugFormatter.format(d, limit);
        for (String line : lines) {
            assertTrue("line too long (" + line.length() + "): " + line,
                    line.length() <= limit);
        }
        String joined = String.join("\n", lines);
        assertTrue(joined.contains("Display: 3168x1440 120Hz 560dpi"));
        assertTrue(joined.contains("Spiel: Performance | Ziel 120 Hz"));
        assertTrue(joined.contains("Render: Shader An | ES 3.0"));
        assertTrue(joined.contains("Grid An | Licht An GPU | ADPF An"));
        assertTrue(joined.contains("GL ms: 4.0 | Up 1.0 | Post 2.0 | Scale 0.5"));
        assertFalse(joined.contains("..."));

        d.gameModeLabel = "Benutzerdefiniert";
        joined = String.join("\n", RenderDebugFormatter.format(d, limit));
        assertTrue(joined.contains("Spiel: Benutzerdefiniert | Ziel 120 Hz"));
        assertFalse(joined.contains("..."));
    }

    @Test
    public void formatterClampsAndWrapsLongLines() {
        assertEquals("abcdef", RenderDebugFormatter.clamp("abcdef", 6));
        assertEquals("abc...", RenderDebugFormatter.clamp("abcdefghij", 6));
        assertEquals("abc", RenderDebugFormatter.clamp("abcdef", 3));
        assertEquals("GPU:...", RenderDebugFormatter.clamp("GPU: verylongtoken", 8));
        assertEquals("FPS: 60...", RenderDebugFormatter.clamp("FPS: 60 | verylongtoken", 12));

        // Normale Zeilen bleiben unverändert.
        assertEquals(Collections.singletonList("GPU: Vendor | Renderer"),
                RenderDebugFormatter.wrap("GPU: Vendor | Renderer", 100, 3));

        // Umbruch nur an Leerzeichen, Wörter bleiben vollständig.
        List<String> wrapped = RenderDebugFormatter.wrap("alpha beta gamma delta", 11, 5);
        assertEquals(Arrays.asList("alpha beta", "gamma delta"), wrapped);

        // " | "-Segmente: keine hängenden Trenner, Logcat-Join bleibt sauber.
        String segmented = "GPU: VendorName | RendererName | Version 3.2";
        List<String> segLines = RenderDebugFormatter.wrap(segmented, 18, 5);
        assertNoMidWordBreaks(segmented, segLines);
        for (String line : segLines) {
            assertTrue("line too long: " + line, line.length() <= 18);
            assertFalse(line.startsWith("|"));
            assertFalse(line.endsWith("|"));
        }
        assertEquals(segmented, String.join(" | ", segLines));

        // Beim Verschieben des letzten Segmentworts darf kein "|" am Zeilenende bleiben.
        String moveSeg = "GPU: Vendor | Renderer | Version";
        List<String> moveLines = RenderDebugFormatter.wrap(moveSeg, 24, 3);
        assertEquals(Arrays.asList("GPU: Vendor", "Renderer | Version"), moveLines);
        assertNoMidWordBreaks(moveSeg, moveLines);
        assertEquals(moveSeg, String.join(" | ", moveLines));

        // Zu langes Einzel-Token wird als eigenes Token mit "..." gekürzt.
        List<String> longTok = RenderDebugFormatter.wrap(
                "short supercalifragilisticexpialidocious end", 10, 5);
        assertEquals(3, longTok.size());
        assertEquals("short", longTok.get(0));
        assertTrue(longTok.get(1).length() <= 10);
        assertTrue(longTok.get(1).endsWith("..."));
        assertEquals("end", longTok.get(2));
        assertNoMidWordBreaks("short supercalifragilisticexpialidocious end", longTok);

        List<String> singleLong = RenderDebugFormatter.wrap(
                "supercalifragilisticexpialidocious", 8, 2);
        assertEquals(1, singleLong.size());
        assertTrue(singleLong.get(0).length() <= 8);
        assertTrue(singleLong.get(0).endsWith("..."));

        // Lange GPU-/GL-Strings: Wortgrenzen, lesbare Werte, begrenzte Zeilenzahl.
        RenderDebugData d = sampleData();
        d.gpuVendor = "A very long GPU vendor string with spaces and words";
        d.gpuRenderer = "An extremely long renderer name that keeps going and going";
        d.gpuVersion = "OpenGL ES 3.2 build 1.2.3.4.5.6.7 extremely long version";
        d.gpuGlsl = "OpenGL ES GLSL ES 3.20 super long language version string";
        int limit = 44;
        List<String> lines = RenderDebugFormatter.format(d, limit);
        for (String line : lines) {
            assertTrue("line too long: " + line, line.length() <= limit);
        }
        int gpuIndex = indexOfPrefix(lines, "GPU:");
        int glIndex = indexOfPrefix(lines, "GL:");
        assertTrue(gpuIndex >= 0 && glIndex > gpuIndex);
        List<String> gpuLines = lines.subList(gpuIndex, glIndex);
        assertTrue(gpuLines.size() >= 1 && gpuLines.size() <= 3);
        assertNoMidWordBreaks("GPU: " + d.gpuVendor + " | " + d.gpuRenderer, gpuLines);

        int fpsIndex = indexOfPrefix(lines, "FPS:");
        assertTrue(fpsIndex > glIndex);
        List<String> glLines = lines.subList(glIndex, fpsIndex);
        assertTrue(glLines.size() >= 1 && glLines.size() <= 3);
        assertNoMidWordBreaks("GL: " + d.gpuVersion + " | GLSL " + d.gpuGlsl
                + " | MaxTex 4096 | Kontext 3.0", glLines);
        assertTrue(lines.get(lines.size() - 2).startsWith("CPU ms:"));
    }

    private static int indexOfPrefix(List<String> lines, String prefix) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                return i;
            }
        }
        return -1;
    }

    private static void assertNoMidWordBreaks(String source, List<String> lines) {
        List<String> vocab = Arrays.asList(source.split(" "));
        for (String line : lines) {
            assertFalse("leading space: " + line, line.startsWith(" "));
            assertFalse("trailing space: " + line, line.endsWith(" "));
            assertFalse("double space: " + line, line.contains("  "));
            assertFalse("dangling separator: " + line,
                    line.startsWith("|") || line.endsWith("|"));
            assertFalse("duplicate separator: " + line, line.contains("| |"));
            for (String tok : line.split(" ")) {
                if ("|".equals(tok)) {
                    continue;
                }
                boolean ellipsized = tok.endsWith("...");
                String core = ellipsized ? tok.substring(0, tok.length() - 3) : tok;
                boolean known = false;
                for (String word : vocab) {
                    if (ellipsized ? word.startsWith(core) : word.equals(tok)) {
                        known = true;
                        break;
                    }
                }
                assertTrue("mid-word break '" + tok + "' in: " + line, known);
            }
        }
    }

    private static RenderDebugData sampleData() {
        RenderDebugData d = new RenderDebugData();
        d.deviceName = "TestCorp Pixel 9";
        d.androidVersion = "15";
        d.sdkInt = 35;
        d.abis = "arm64-v8a";
        d.hardware = "hw/board";
        d.displayW = 2400;
        d.displayH = 1080;
        d.refreshHz = 60f;
        d.targetFps = 120;
        d.densityDpi = 420;
        d.gameModeLabel = "Standard";
        d.adpfActive = true;
        d.shaderStatus = "An";
        d.glesVersion = "3.0";
        d.pixelGrid = true;
        d.lighting = false;
        d.glActive = true;
        d.sceneW = 964;
        d.sceneH = 400;
        d.viewW = 2400;
        d.viewH = 1080;
        d.gpuState = RenderDebugData.GPU_OK;
        d.gpuVendor = "SwiftShader";
        d.gpuRenderer = "Google SwiftShader";
        d.gpuVersion = "OpenGL ES 3.0";
        d.gpuGlsl = "OpenGL ES GLSL ES 3.00";
        d.gpuMaxTexture = 4096;
        d.gpuContextMajor = 3;
        d.gpuContextMinor = 0;
        d.uiFps = 60f;
        d.glFps = 60f;
        d.avgUiMs = 8f;
        d.avgWorldMs = 5f;
        d.avgHudMs = 1f;
        d.avgGlCpuMs = 4f;
        d.avgUploadMs = 1f;
        d.avgPostMs = 2f;
        d.avgUpscaleMs = 0.5f;
        d.lastUiMs = 7.5f;
        d.lastGlCpuMs = 3.8f;
        return d;
    }
}
