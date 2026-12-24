package com.lpfann.forsakenprison;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CrashReportTest {

    private static final TimeZone TZ_PLUS_1 = TimeZone.getTimeZone("GMT+01:00");
    private static final long TS = Instant.parse("2026-12-24T00:15:00Z").toEpochMilli();

    @Test
    public void sanitizeStripsBinaryAndControlCharacters() {
        String raw = "A\u0000B\u0007C\u001B[31mD\r\nE\rF\u007F\u0085\uFFFD\uFEFF\tG";
        assertEquals("ABC[31mD\nE\nF\tG", CrashReportText.sanitize(raw));

        assertEquals("", CrashReportText.sanitize(null));
        assertEquals("", CrashReportText.sanitize(""));

        // Ungepaarte Surrogates verschwinden, gültige Emoji bleiben.
        assertEquals("XY", CrashReportText.sanitize("X\uD800Y"));
        assertEquals("X\uD83D\uDE00Y", CrashReportText.sanitize("X\uD83D\uDE00Y"));

        // CRLF und lone CR werden zu LF normalisiert.
        assertEquals("a\nb\nc", CrashReportText.sanitize("a\r\nb\rc"));
    }

    @Test
    public void oneLineRemovesLineBreaksAndUsesFallback() {
        assertEquals("a b c", CrashReportText.oneLine("a\nb\tc", "?"));
        assertEquals("?", CrashReportText.oneLine("  ", "?"));
        assertEquals("?", CrashReportText.oneLine(" \n\t ", "?"));
        assertEquals("?", CrashReportText.oneLine(null, "?"));
        assertEquals("", CrashReportText.oneLine(null, ""));
    }

    @Test
    public void capRespectsUtf8ByteBudgetAndAddsMarker() {
        assertEquals("", CrashReportText.cap(null, 100));
        assertEquals("hello", CrashReportText.cap("hello", 10));
        assertEquals("", CrashReportText.cap("hello", 0));

        int max = 20;
        String capped = CrashReportText.cap(repeat("ä", 50), max);
        assertTrue(capped.endsWith(CrashReportText.TRUNCATION_MARKER));
        assertTrue(utf8Length(capped) <= max);
        int budget = max - utf8Length(CrashReportText.TRUNCATION_MARKER);
        assertTrue(utf8Length(capped.substring(0, capped.length() - CrashReportText.TRUNCATION_MARKER.length()))
                <= budget);

        // Sehr kleines Budget: keine Codepoint-Zerstückelung, Marker passt nicht.
        String tiny = CrashReportText.cap("äöü", 3);
        assertTrue(utf8Length(tiny) <= 3);
        assertFalse(tiny.contains("\uFFFD"));

        // Emoji bleibt intakt, wenn das Budget genau einen Codepoint erlaubt.
        String emoji = CrashReportText.cap("😀😀😀", 8);
        assertTrue(utf8Length(emoji) <= 8);
        assertFalse(emoji.contains("\uFFFD"));
    }

    @Test
    public void formatJavaCrashIncludesHeaderVersionDeviceStateAndStack() {
        CrashReportText.ReportFields f = sampleFields();
        f.throwable = new IllegalStateException("kaputt\nmit zeile");
        f.threadName = "main";
        f.threadId = 2L;

        String report = CrashReportText.formatJavaCrash(f);

        assertTrue(report.startsWith("Forsaken Prison Absturzbericht\n"));
        assertTrue(report.contains("Art: Absturz (Java)"));
        assertTrue(report.contains("Zeit: 2026-12-24T01:15:00+01:00 (24.12.2026 01:15:00)"));
        assertTrue(report.contains("Paket: com.lpfann.forsakenprison"));
        assertTrue(report.contains("Version: 1.10.0 (15)"));
        assertTrue(report.contains("Gerät: TestBrand Phone (Brand Test, hw/board)"));
        assertTrue(report.contains("Android: 15 (SDK 35)"));
        assertTrue(report.contains("ABIs: arm64-v8a, armeabi-v7a"));
        assertTrue(report.contains("Display: 2400x1080 120.0Hz 420dpi"));
        assertTrue(report.contains("Zustand: Spiel (Pause)"));
        assertTrue(report.contains("Render-Debug: Display: 2400x1080 120Hz | Ziel 120 Hz"));
        assertTrue(report.contains("Aktivitätsspur:\n"));
        assertTrue(report.contains("  - 12:00:01 Laden (Menü)"));
        assertTrue(report.contains("Abstürzender Thread: main (id 2)"));
        assertTrue(report.contains("Fehler: java.lang.IllegalStateException: kaputt mit zeile"));
        assertTrue(report.contains("Stacktrace:\n"));
        assertTrue(report.contains("java.lang.IllegalStateException"));
        assertTrue(report.contains("Caused by") || report.contains("at "));
        assertTrue(utf8Length(report) <= CrashReportText.MAX_REPORT_BYTES);
    }

    @Test
    public void formatJavaCrashIsNullSafeAndHandlesMissingFields() {
        String report = CrashReportText.formatJavaCrash(null);
        assertTrue(report.contains("Art: Absturz (Java)"));
        assertTrue(report.contains("Paket: ?"));
        assertTrue(report.contains("Version: ? (0)"));
        assertTrue(report.contains("Zustand: (unbekannt)"));
        assertTrue(report.contains("Render-Debug: (aus)"));
        assertTrue(report.contains("Aktivitätsspur:\n  (keine)\n"));
        assertTrue(report.contains("Fehler: Unbekannter Fehler"));
        assertTrue(report.contains("Kein Stacktrace verfügbar"));
        assertTrue(report.contains("Abstürzender Thread: ? (id -1)"));

        CrashReportText.ReportFields fields = new CrashReportText.ReportFields();
        fields.timeZone = TZ_PLUS_1;
        fields.breadcrumbs = Arrays.asList(null, "  ", "  - ok  ");
        fields.throwable = null;
        String sparse = CrashReportText.formatJavaCrash(fields);
        assertTrue(sparse.contains("  - - ok\n"));
        assertTrue(sparse.contains("Fehler: Unbekannter Fehler"));
    }

    @Test
    public void formatJavaCrashCapsHugeStackTraces() {
        CrashReportText.ReportFields f = sampleFields();
        f.throwable = new RuntimeException(repeat("X", 100_000));
        String report = CrashReportText.formatJavaCrash(f);
        assertTrue(utf8Length(report) <= CrashReportText.MAX_REPORT_BYTES);
        assertTrue(report.contains(CrashReportText.TRUNCATION_MARKER));
    }

    @Test
    public void exitReasonMappingCoversCrashLikeReasons() {
        assertTrue(CrashReportText.isCrashLike(CrashReportText.REASON_CRASH));
        assertTrue(CrashReportText.isCrashLike(CrashReportText.REASON_CRASH_NATIVE));
        assertTrue(CrashReportText.isCrashLike(CrashReportText.REASON_ANR));
        assertTrue(CrashReportText.isCrashLike(CrashReportText.REASON_INITIALIZATION_FAILURE));
        assertTrue(CrashReportText.isCrashLike(CrashReportText.REASON_EXCESSIVE_RESOURCE_USAGE));

        // Normale Beendigungen und sonstige Gründe werden nicht gemeldet.
        int[] ignored = {0, 1, 2, 3, 8, 10, 11, 12, 13, 14, 15, 16};
        for (int reason : ignored) {
            assertFalse("Grund " + reason, CrashReportText.isCrashLike(reason));
        }

        assertEquals("Absturz (Java)", CrashReportText.exitReasonLabel(CrashReportText.REASON_CRASH));
        assertEquals("Nativer Absturz", CrashReportText.exitReasonLabel(CrashReportText.REASON_CRASH_NATIVE));
        assertEquals("ANR", CrashReportText.exitReasonLabel(CrashReportText.REASON_ANR));
        assertEquals("Initialisierungsfehler",
                CrashReportText.exitReasonLabel(CrashReportText.REASON_INITIALIZATION_FAILURE));
        assertEquals("Ressourcenüberlastung",
                CrashReportText.exitReasonLabel(CrashReportText.REASON_EXCESSIVE_RESOURCE_USAGE));
        assertEquals("Unbekannt", CrashReportText.exitReasonLabel(11));

        assertEquals("REASON_CRASH", CrashReportText.exitReasonName(4));
        assertEquals("REASON_CRASH_NATIVE", CrashReportText.exitReasonName(5));
        assertEquals("REASON_ANR", CrashReportText.exitReasonName(6));
        assertEquals("REASON_INITIALIZATION_FAILURE", CrashReportText.exitReasonName(7));
        assertEquals("REASON_EXCESSIVE_RESOURCE_USAGE", CrashReportText.exitReasonName(9));
        assertEquals("REASON_UNKNOWN", CrashReportText.exitReasonName(11));
    }

    @Test
    public void formatExitIncludesExitMetadataAndCapsTrace() {
        CrashReportText.ReportFields f = sampleFields();
        f.timestampMillis = TS;
        f.state = "24.12.2026 01:14:00 — Spiel (Pause)";
        f.breadcrumbs = null;
        f.renderSummary = "";
        f.exitReason = CrashReportText.REASON_CRASH_NATIVE;
        f.exitDescription = "native crash in libfoo";
        f.exitImportance = 100;
        f.exitStatus = 1;
        f.processName = "com.lpfann.forsakenprison";
        f.exitTrace = "TRACE-START\u0000\u0001\n" + repeat("A", 100 * 400) + "\nTRACE-END";

        String report = CrashReportText.formatExit(f);

        assertTrue(report.contains("Art: Nativer Absturz"));
        assertTrue(report.contains("Zeit: 2026-12-24T01:15:00+01:00 (24.12.2026 01:15:00)"));
        assertTrue(report.contains("Zustand: 24.12.2026 01:14:00 — Spiel (Pause)"));
        assertTrue(report.contains("Ende-Grund: REASON_CRASH_NATIVE (5)"));
        assertTrue(report.contains("Beschreibung: native crash in libfoo"));
        assertTrue(report.contains("Prozess: com.lpfann.forsakenprison"));
        assertTrue(report.contains("Importance: 100"));
        assertTrue(report.contains("Status: 1"));
        assertTrue(report.contains("Trace:\nTRACE-START"));
        assertFalse(report.contains("\u0000"));
        assertTrue(report.contains(CrashReportText.TRUNCATION_MARKER));
        assertFalse(report.contains("TRACE-END"));
        assertTrue(utf8Length(report) <= CrashReportText.MAX_REPORT_BYTES);

        int traceStart = report.indexOf("Trace:\n") + "Trace:\n".length();
        int traceEnd = report.lastIndexOf('\n');
        int traceBytes = utf8Length(report.substring(traceStart, traceEnd));
        assertTrue(traceBytes <= CrashReportText.MAX_EXIT_TRACE_BYTES);
    }

    @Test
    public void formatExitIsNullSafeAndHandlesMissingTrace() {
        String report = CrashReportText.formatExit(null);
        assertTrue(report.contains("Art: Unbekannt"));
        assertTrue(report.contains("Ende-Grund: REASON_UNKNOWN (0)"));
        assertTrue(report.contains("Beschreibung: (keine)"));
        assertTrue(report.contains("Prozess: ?"));
        assertTrue(report.contains("Trace:\n(kein Trace verfügbar)"));
        assertTrue(utf8Length(report) <= CrashReportText.MAX_REPORT_BYTES);
    }

    @Test
    public void headerListLabelShareSubjectAndTypeExtraction() {
        assertEquals("24.12. 01:15 — Absturz (Java)",
                CrashReportText.listLabel(TS, "Absturz (Java)", TZ_PLUS_1));
        assertEquals("24.12. 01:15 — Absturz (Java)",
                CrashReportText.listLabel(TS, null, TZ_PLUS_1));
        assertEquals("Forsaken Prison Absturzbericht (v1.10.0)",
                CrashReportText.shareSubject("1.10.0"));
        assertEquals("Forsaken Prison Absturzbericht (v?)",
                CrashReportText.shareSubject(null));

        CrashReportText.ReportFields f = sampleFields();
        f.exitReason = CrashReportText.REASON_ANR;
        String exit = CrashReportText.formatExit(f);
        assertEquals("ANR", CrashReportText.extractTypeLabel(exit));
        String crash = CrashReportText.formatJavaCrash(f);
        assertEquals("Absturz (Java)", CrashReportText.extractTypeLabel(crash));
        assertEquals(CrashReportText.TYPE_JAVA_CRASH, CrashReportText.extractTypeLabel(null));
        assertEquals(CrashReportText.TYPE_JAVA_CRASH,
                CrashReportText.extractTypeLabel("ohne Kopfzeile"));
    }

    @Test
    public void previewTruncatesAtCodePointBoundaryAndEllipsizes() {
        assertEquals("", CrashReportText.preview(null, 10));
        assertEquals("", CrashReportText.preview("abcdef", 0));
        assertEquals("short", CrashReportText.preview("short", 10));
        assertEquals("0123456789…", CrashReportText.preview("0123456789ABC", 10));

        // "A😀B": bei maxChars=2 würde sonst das Surrogate-Paar zerschnitten.
        assertEquals("A…", CrashReportText.preview("A\uD83D\uDE00B", 2));
    }

    @Test
    public void breadcrumbsAreSanitizedTruncatedAndLimited() {
        assertEquals(Collections.emptyList(), CrashReportText.sanitizeBreadcrumbs(null));

        List<String> raw = new ArrayList<>();
        for (int i = 0; i < 70; i++) {
            raw.add("eintrag-" + i + "\u0000\nzeile2");
        }
        raw.add(5, repeat("L", 400));
        List<String> clean = CrashReportText.sanitizeBreadcrumbs(raw);

        assertEquals(CrashReportText.MAX_BREADCRUMBS, clean.size());
        // Neueste Einträge bleiben erhalten (Ringpuffer-Semantik).
        assertEquals("eintrag-69 zeile2", clean.get(clean.size() - 1));
        assertTrue(clean.get(0).startsWith("eintrag-6 "));
        for (String crumb : clean) {
            assertFalse(crumb.contains("\n"));
            assertFalse(crumb.contains("\u0000"));
            assertTrue(crumb.length() <= CrashReportText.MAX_BREADCRUMB_CHARS);
        }

        List<String> longCrumb = CrashReportText.sanitizeBreadcrumbs(
                Collections.singletonList(repeat("L", 400)));
        assertEquals(1, longCrumb.size());
        assertEquals(CrashReportText.MAX_BREADCRUMB_CHARS, longCrumb.get(0).length());
    }

    private static CrashReportText.ReportFields sampleFields() {
        CrashReportText.ReportFields f = new CrashReportText.ReportFields();
        f.timestampMillis = TS;
        f.timeZone = TZ_PLUS_1;
        f.packageName = "com.lpfann.forsakenprison";
        f.versionName = "1.10.0";
        f.versionCode = 15;
        f.device = "TestBrand Phone (Brand Test, hw/board)";
        f.android = "15 (SDK 35)";
        f.abis = "arm64-v8a, armeabi-v7a";
        f.display = "2400x1080 120.0Hz 420dpi";
        f.state = "Spiel (Pause)";
        f.breadcrumbs = Collections.singletonList("12:00:01 Laden (Menü)");
        f.renderSummary = "Display: 2400x1080 120Hz | Ziel 120 Hz";
        return f;
    }

    private static String repeat(String s, int count) {
        StringBuilder sb = new StringBuilder(s.length() * count);
        for (int i = 0; i < count; i++) {
            sb.append(s);
        }
        return sb.toString();
    }

    private static int utf8Length(String s) {
        return s.getBytes(StandardCharsets.UTF_8).length;
    }
}
