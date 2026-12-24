package com.lpfann.forsakenprison;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Android-freie Aufbereitung von Absturzberichten: Bereinigung von
 * Steuer-/Binärzeichen, bytegenaues Kürzen, Zeit-/Ursachenbeschriftungen
 * sowie die vollständige Textformatierung für Java- und Prozessend-Berichte.
 */
public final class CrashReportText {

    public static final int MAX_REPORT_BYTES = 32 * 1024;
    public static final int MAX_EXIT_TRACE_BYTES = 16 * 1024;
    public static final int PREVIEW_CHARS = 1500;
    public static final int MAX_BREADCRUMBS = 64;
    public static final int MAX_BREADCRUMB_CHARS = 240;

    public static final String TRUNCATION_MARKER = "\n[... gekürzt]";
    public static final String TYPE_JAVA_CRASH = "Absturz (Java)";
    public static final String TYPE_UNKNOWN = "Unbekannt";

    // Stabile öffentliche Werte von android.app.ApplicationExitInfo (API 30+).
    public static final int REASON_CRASH = 4;
    public static final int REASON_CRASH_NATIVE = 5;
    public static final int REASON_ANR = 6;
    public static final int REASON_INITIALIZATION_FAILURE = 7;
    public static final int REASON_EXCESSIVE_RESOURCE_USAGE = 9;

    private CrashReportText() {
    }

    /** Alle Rohdaten eines Berichts; null-Felder werden toleriert. */
    public static final class ReportFields {
        public long timestampMillis;
        public TimeZone timeZone;
        public String packageName;
        public String versionName;
        public int versionCode;
        public String device;
        public String android;
        public String abis;
        public String display;
        public String state;
        public List<String> breadcrumbs;
        public String renderSummary;
        public String threadName;
        public long threadId = -1L;
        public Throwable throwable;
        public int exitReason;
        public String exitDescription;
        public int exitImportance;
        public int exitStatus;
        public String processName;
        public String exitTrace;
    }

    public static String formatJavaCrash(ReportFields fields) {
        ReportFields f = fields == null ? new ReportFields() : fields;
        StringBuilder sb = new StringBuilder();
        appendHeader(sb, f, TYPE_JAVA_CRASH);

        String thread = oneLine(f.threadName, "?");
        sb.append("Abstürzender Thread: ").append(thread)
                .append(" (id ").append(f.threadId).append(")\n");
        sb.append("Fehler: ").append(describeThrowable(f.throwable)).append('\n');
        sb.append("Stacktrace:\n");
        sb.append(stackTrace(f.throwable));
        return cap(sanitize(sb.toString()), MAX_REPORT_BYTES);
    }

    public static String formatExit(ReportFields fields) {
        ReportFields f = fields == null ? new ReportFields() : fields;
        StringBuilder sb = new StringBuilder();
        appendHeader(sb, f, exitReasonLabel(f.exitReason));

        sb.append("Ende-Grund: ").append(exitReasonName(f.exitReason))
                .append(" (").append(f.exitReason).append(")\n");
        sb.append("Beschreibung: ").append(oneLine(f.exitDescription, "(keine)")).append('\n');
        sb.append("Prozess: ").append(oneLine(f.processName, "?")).append('\n');
        sb.append("Importance: ").append(f.exitImportance).append('\n');
        sb.append("Status: ").append(f.exitStatus).append('\n');

        String trace = sanitize(f.exitTrace);
        sb.append("Trace:\n");
        if (trace.trim().isEmpty()) {
            sb.append("(kein Trace verfügbar)\n");
        } else {
            sb.append(cap(trace, MAX_EXIT_TRACE_BYTES)).append('\n');
        }
        return cap(sanitize(sb.toString()), MAX_REPORT_BYTES);
    }

    private static void appendHeader(StringBuilder sb, ReportFields f, String typeLabel) {
        long ts = f.timestampMillis;
        TimeZone tz = f.timeZone != null ? f.timeZone : TimeZone.getDefault();

        sb.append("Forsaken Prison Absturzbericht\n");
        sb.append("Art: ").append(oneLine(typeLabel, TYPE_UNKNOWN)).append('\n');
        sb.append("Zeit: ").append(formatIso(ts, tz))
                .append(" (").append(formatLocal(ts, tz)).append(")\n");
        sb.append("Paket: ").append(oneLine(f.packageName, "?")).append('\n');
        sb.append("Version: ").append(oneLine(f.versionName, "?"))
                .append(" (").append(f.versionCode).append(")\n");
        sb.append("Gerät: ").append(oneLine(f.device, "?")).append('\n');
        sb.append("Android: ").append(oneLine(f.android, "?")).append('\n');
        sb.append("ABIs: ").append(oneLine(f.abis, "?")).append('\n');
        sb.append("Display: ").append(oneLine(f.display, "?")).append('\n');
        sb.append("Zustand: ").append(oneLine(f.state, "(unbekannt)")).append('\n');

        String render = oneLine(f.renderSummary, "");
        sb.append("Render-Debug: ").append(render.isEmpty() ? "(aus)" : render).append('\n');

        sb.append("Aktivitätsspur:\n");
        List<String> crumbs = sanitizeBreadcrumbs(f.breadcrumbs);
        if (crumbs.isEmpty()) {
            sb.append("  (keine)\n");
        } else {
            for (String crumb : crumbs) {
                sb.append("  - ").append(crumb).append('\n');
            }
        }
    }

    private static String describeThrowable(Throwable throwable) {
        if (throwable == null) {
            return "Unbekannter Fehler";
        }
        String message = throwable.getMessage();
        String name = throwable.getClass() == null ? "?" : throwable.getClass().getName();
        return oneLine(message == null || message.isEmpty() ? name : name + ": " + message, "?");
    }

    private static String stackTrace(Throwable throwable) {
        if (throwable == null) {
            return "Kein Stacktrace verfügbar\n";
        }
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            throwable.printStackTrace(pw);
            pw.flush();
            return sw.toString();
        } catch (Throwable t) {
            return "Stacktrace nicht verfügbar\n";
        }
    }

    /**
     * Entfernt Steuer-/Binärzeichen (NUL, ESC, C0/C1, Ersatzzeichen,
     * ungepaarte Surrogates) und normalisiert Zeilenenden auf '\n'.
     * Zeilenumbrüche und Tabs bleiben erhalten. Null-sicher.
     */
    public static String sanitize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r') {
                if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    continue;
                }
                sb.append('\n');
                continue;
            }
            if (c == '\n' || c == '\t') {
                sb.append(c);
                continue;
            }
            if (c < 0x20 || c == 0x7F || (c >= 0x80 && c <= 0x9F)
                    || c == '\uFFFD' || c == '\uFEFF') {
                continue;
            }
            if (Character.isHighSurrogate(c)) {
                if (i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
                    sb.append(c).append(text.charAt(i + 1));
                    i++;
                }
                continue;
            }
            if (Character.isLowSurrogate(c)) {
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /** Bereinigte, einzeilige Darstellung; leerer Text fällt auf fallback zurück. */
    public static String oneLine(String text, String fallback) {
        String s = sanitize(text).replace('\n', ' ').replace('\t', ' ').trim();
        return s.isEmpty() ? fallback : s;
    }

    /**
     * Kürzt {@code text} bytegenau (UTF-8) auf höchstens {@code maxBytes} und
     * hängt einen Kürzungsvermerk an. Codepoint-Grenzen bleiben erhalten.
     */
    public static String cap(String text, int maxBytes) {
        String s = text == null ? "" : text;
        if (maxBytes <= 0) {
            return "";
        }
        byte[] raw = s.getBytes(StandardCharsets.UTF_8);
        if (raw.length <= maxBytes) {
            return s;
        }
        String marker = TRUNCATION_MARKER;
        int markerBytes = marker.getBytes(StandardCharsets.UTF_8).length;
        if (maxBytes <= markerBytes) {
            return cutUtf8(s, maxBytes);
        }
        int budget = maxBytes - markerBytes;
        StringBuilder sb = new StringBuilder(s.length());
        int used = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            int n = Character.charCount(cp);
            String piece = s.substring(i, i + n);
            int pieceBytes = piece.getBytes(StandardCharsets.UTF_8).length;
            if (used + pieceBytes > budget) {
                break;
            }
            sb.append(piece);
            used += pieceBytes;
            i += n;
        }
        return sb.append(marker).toString();
    }

    private static String cutUtf8(String s, int maxBytes) {
        StringBuilder sb = new StringBuilder(s.length());
        int used = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            int n = Character.charCount(cp);
            String piece = s.substring(i, i + n);
            int pieceBytes = piece.getBytes(StandardCharsets.UTF_8).length;
            if (used + pieceBytes > maxBytes) {
                break;
            }
            sb.append(piece);
            used += pieceBytes;
            i += n;
        }
        return sb.toString();
    }

    /** Vorschau für den Dialog: erste {@code maxChars} Zeichen plus "…". */
    public static String preview(String content, int maxChars) {
        String s = sanitize(content);
        if (maxChars <= 0) {
            return "";
        }
        if (s.length() <= maxChars) {
            return s;
        }
        int end = maxChars;
        if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(0, end) + "…";
    }

    /** Liest die Zeile "Art: ..." aus einem Bericht; Fallback für alte Dateien. */
    public static String extractTypeLabel(String reportText) {
        String s = sanitize(reportText);
        int idx = 0;
        while (idx < s.length()) {
            int nl = s.indexOf('\n', idx);
            String line = nl < 0 ? s.substring(idx) : s.substring(idx, nl);
            if (line.startsWith("Art:")) {
                String value = line.substring(4).trim();
                if (!value.isEmpty()) {
                    return value;
                }
            }
            if (nl < 0) {
                break;
            }
            idx = nl + 1;
        }
        return TYPE_JAVA_CRASH;
    }

    public static boolean isCrashLike(int reason) {
        switch (reason) {
            case REASON_CRASH:
            case REASON_CRASH_NATIVE:
            case REASON_ANR:
            case REASON_INITIALIZATION_FAILURE:
            case REASON_EXCESSIVE_RESOURCE_USAGE:
                return true;
            default:
                return false;
        }
    }

    /** Kurzer Typname für Berichtsliste und Berichtskopf. */
    public static String exitReasonLabel(int reason) {
        switch (reason) {
            case REASON_CRASH:
                return TYPE_JAVA_CRASH;
            case REASON_CRASH_NATIVE:
                return "Nativer Absturz";
            case REASON_ANR:
                return "ANR";
            case REASON_INITIALIZATION_FAILURE:
                return "Initialisierungsfehler";
            case REASON_EXCESSIVE_RESOURCE_USAGE:
                return "Ressourcenüberlastung";
            default:
                return TYPE_UNKNOWN;
        }
    }

    /** Konstanter Name des Prozessend-Grunds für den Bericht. */
    public static String exitReasonName(int reason) {
        switch (reason) {
            case REASON_CRASH:
                return "REASON_CRASH";
            case REASON_CRASH_NATIVE:
                return "REASON_CRASH_NATIVE";
            case REASON_ANR:
                return "REASON_ANR";
            case REASON_INITIALIZATION_FAILURE:
                return "REASON_INITIALIZATION_FAILURE";
            case REASON_EXCESSIVE_RESOURCE_USAGE:
                return "REASON_EXCESSIVE_RESOURCE_USAGE";
            default:
                return "REASON_UNKNOWN";
        }
    }

    /** Listeneintrag: "24.12. 00:15 — Absturz (Java)". */
    public static String listLabel(long timestampMillis, String typeLabel, TimeZone tz) {
        TimeZone zone = tz != null ? tz : TimeZone.getDefault();
        return formatListTimestamp(timestampMillis, zone) + " — "
                + oneLine(typeLabel, TYPE_JAVA_CRASH);
    }

    public static String shareSubject(String versionName) {
        return "Forsaken Prison Absturzbericht (v" + oneLine(versionName, "?") + ")";
    }

    public static String formatIso(long timestampMillis, TimeZone tz) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
            fmt.setTimeZone(tz != null ? tz : TimeZone.getDefault());
            return fmt.format(new Date(timestampMillis));
        } catch (Throwable t) {
            return "?";
        }
    }

    public static String formatLocal(long timestampMillis, TimeZone tz) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY);
            fmt.setTimeZone(tz != null ? tz : TimeZone.getDefault());
            return fmt.format(new Date(timestampMillis));
        } catch (Throwable t) {
            return "?";
        }
    }

    public static String formatListTimestamp(long timestampMillis, TimeZone tz) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY);
            fmt.setTimeZone(tz != null ? tz : TimeZone.getDefault());
            return fmt.format(new Date(timestampMillis));
        } catch (Throwable t) {
            return "??.??. ??:??";
        }
    }

    public static String formatClock(long timestampMillis, TimeZone tz) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.GERMANY);
            fmt.setTimeZone(tz != null ? tz : TimeZone.getDefault());
            return fmt.format(new Date(timestampMillis));
        } catch (Throwable t) {
            return "--:--:--";
        }
    }

    /** Bereinigte, gekürzte und auf {@link #MAX_BREADCRUMBS} begrenzte Spur. */
    public static List<String> sanitizeBreadcrumbs(List<String> breadcrumbs) {
        List<String> out = new ArrayList<>();
        if (breadcrumbs == null) {
            return out;
        }
        for (String crumb : breadcrumbs) {
            String clean = oneLine(crumb, "");
            if (clean.isEmpty()) {
                continue;
            }
            if (clean.length() > MAX_BREADCRUMB_CHARS) {
                clean = clean.substring(0, MAX_BREADCRUMB_CHARS);
            }
            out.add(clean);
        }
        if (out.size() > MAX_BREADCRUMBS) {
            return new ArrayList<>(out.subList(out.size() - MAX_BREADCRUMBS, out.size()));
        }
        return out;
    }
}
