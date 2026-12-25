package com.lpfann.forsakenprison;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Process;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Display;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lokaler Absturzbericht-Sammler (Android-Framework only, kein Netzwerk).
 *
 * Speichert Java-Abstürze über den globalen UncaughtExceptionHandler sowie
 * Prozessenden (nativer Absturz, ANR, ...) über ApplicationExitInfo unter
 * {@code getFilesDir()/crash_reports/}. Es werden höchstens die 10 neuesten
 * Berichte behalten; alle Einstiegspunkte sind fehlertolerant und werfen nie.
 */
public final class CrashReporter {

    private static final String TAG = "ForsakenPrison";
    private static final String DIR_NAME = "crash_reports";
    private static final String LAST_STATE_FILE = "last_state.txt";
    private static final String PREFS_SEEN = "crash_reports_seen";
    private static final String KEY_SEEN_EXIT_KEYS = "seen_exit_keys";
    private static final String KEY_UNSEEN_REPORT = "unseen_report";
    private static final int MAX_REPORT_FILES = 10;
    private static final int MAX_STATE_BYTES = 2048;
    private static final int MAX_RENDER_SUMMARY_CHARS = 2048;

    private static final Object STATE_LOCK = new Object();
    private static final Object BREADCRUMB_LOCK = new Object();
    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
    private static final ThreadLocal<Boolean> HANDLING_CRASH = new ThreadLocal<>();
    private static final ArrayDeque<String> BREADCRUMBS = new ArrayDeque<>();

    private static volatile Context appContext;
    private static volatile String currentState = "";
    private static volatile String lastWrittenState = "";
    private static volatile String renderSummary = "";

    private CrashReporter() {
    }

    /** Eintrag für Listen-/Detailanzeige; enthält den vollständigen Berichtstext. */
    public static final class Report {
        public final String fileName;
        public final long timestampMillis;
        public final String typeLabel;
        public final String content;

        public Report(String fileName, long timestampMillis, String typeLabel, String content) {
            this.fileName = fileName;
            this.timestampMillis = timestampMillis;
            this.typeLabel = typeLabel == null ? CrashReportText.TYPE_UNKNOWN : typeLabel;
            this.content = content == null ? "" : content;
        }
    }

    // --------------------------------------------------------------- install

    /**
     * Installiert den globalen UncaughtExceptionHandler idempotent. Ein
     * Bericht wird synchron und größenbegrenzt geschrieben; danach wird immer
     * an den vorherigen Handler delegiert (Systemverhalten bleibt erhalten).
     */
    public static void install(Context context) {
        if (context == null) {
            return;
        }
        try {
            final Context app = applicationContext(context);
            if (appContext == null) {
                appContext = app;
            }
            if (!INSTALLED.compareAndSet(false, true)) {
                return;
            }
            final Thread.UncaughtExceptionHandler previous =
                    Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread thread, Throwable throwable) {
                    if (Boolean.TRUE.equals(HANDLING_CRASH.get())) {
                        delegate(previous, thread, throwable);
                        return;
                    }
                    HANDLING_CRASH.set(Boolean.TRUE);
                    try {
                        writeCrashReport(app, thread, throwable);
                    } catch (Throwable ignored) {
                    } finally {
                        HANDLING_CRASH.remove();
                    }
                    delegate(previous, thread, throwable);
                }
            });
        } catch (Throwable t) {
            INSTALLED.set(false);
        }
    }

    private static void delegate(Thread.UncaughtExceptionHandler previous, Thread thread,
                                 Throwable throwable) {
        if (previous != null) {
            try {
                previous.uncaughtException(thread, throwable);
                return;
            } catch (Throwable ignored) {
            }
        }
        try {
            Log.e(TAG, "Unbehandelte Ausnahme", throwable);
        } catch (Throwable ignored) {
        }
        try {
            Process.killProcess(Process.myPid());
        } catch (Throwable ignored) {
        }
        System.exit(10);
    }

    private static void writeCrashReport(Context context, Thread thread, Throwable throwable) {
        long now = System.currentTimeMillis();
        CrashReportText.ReportFields f = baseFields(context, now);
        f.state = currentState;
        f.breadcrumbs = snapshotBreadcrumbs();
        f.renderSummary = renderSummary;
        f.threadName = thread == null ? "?" : thread.getName();
        f.threadId = thread == null ? -1L : thread.getId();
        f.throwable = throwable;
        String text = CrashReportText.formatJavaCrash(f);

        File dir = reportsDir(context);
        if (dir == null) {
            return;
        }
        long fileTs = now;
        File file = new File(dir, "crash-" + fileTs + ".txt");
        while (file.exists() && fileTs < now + 1000L) {
            fileTs++;
            file = new File(dir, "crash-" + fileTs + ".txt");
        }
        if (!writeFileSync(file, text)) {
            return;
        }
        pruneReports(dir, MAX_REPORT_FILES);
        markUnseen(context, file.getName(), fileTs);
    }

    // ----------------------------------------------------------- exit reasons

    /**
     * Liest crash-artige Prozessenden (API 30+) aus ApplicationExitInfo,
     * schreibt für jeden neuen Grund einen Bericht und merkt sich den
     * Dedupe-Schlüssel (Paket, Zeitstempel, Grund) dauerhaft.
     */
    public static void collectExitReasons(Context context) {
        if (context == null) {
            return;
        }
        try {
            Context app = applicationContext(context);
            if (appContext == null) {
                appContext = app;
            }
            File dir = reportsDir(app);
            if (dir != null) {
                pruneReports(dir, MAX_REPORT_FILES);
            }
            if (Build.VERSION.SDK_INT >= 30) {
                Api30.collectExitReasons(app);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Gekapselt, damit ApplicationExitInfo auf API < 30 nie geladen wird. */
    private static final class Api30 {
        static void collectExitReasons(Context context) {
            try {
                ActivityManager am = (ActivityManager) context.getSystemService(
                        Context.ACTIVITY_SERVICE);
                if (am == null) {
                    return;
                }
                List<ApplicationExitInfo> infos = am.getHistoricalProcessExitReasons(
                        context.getPackageName(), 0, 10);
                if (infos == null || infos.isEmpty()) {
                    return;
                }
                File dir = reportsDir(context);
                if (dir == null) {
                    return;
                }
                SharedPreferences prefs = context.getSharedPreferences(
                        PREFS_SEEN, Context.MODE_PRIVATE);
                Set<String> seen = new HashSet<>(
                        prefs.getStringSet(KEY_SEEN_EXIT_KEYS, Collections.<String>emptySet()));
                Set<String> originalSeen = new HashSet<>(seen);
                Set<String> currentKeys = new HashSet<>();
                String lastState = readLastState(context);
                String packageName = context.getPackageName();

                String newestNewFile = null;
                long newestNewTs = -1L;
                // Rückwärts (älteste zuerst), damit der neueste neue Bericht
                // zuletzt den Unseen-Marker setzt.
                for (int i = infos.size() - 1; i >= 0; i--) {
                    ApplicationExitInfo info = infos.get(i);
                    if (info == null) {
                        continue;
                    }
                    int reason = info.getReason();
                    if (!CrashReportText.isCrashLike(reason)) {
                        continue;
                    }
                    long ts = info.getTimestamp();
                    String key = packageName + "|" + ts + "|" + reason;
                    currentKeys.add(key);
                    if (seen.contains(key)) {
                        continue;
                    }
                    File file = new File(dir, "exit-" + ts + ".txt");
                    boolean ok = file.isFile();
                    if (!ok) {
                        if (reason == CrashReportText.REASON_CRASH) {
                            File crashFile = findCrashReportNear(dir, ts);
                            if (crashFile != null) {
                                // Der eigene UncaughtExceptionHandler hat diesen
                                // Java-Absturz bereits mit Stacktrace und
                                // Unseen-Marker gespeichert; keinen zweiten
                                // Bericht anlegen und den Marker nicht erneut
                                // setzen (sonst würde ein bereits gezeigter
                                // Bericht bei verspätetem Exit-Eintrag erneut
                                // erscheinen).
                                seen.add(key);
                                continue;
                            }
                        }
                        CrashReportText.ReportFields f = baseFields(context, ts);
                        f.state = lastState;
                        f.breadcrumbs = null;
                        f.renderSummary = "";
                        f.exitReason = reason;
                        f.exitDescription = safe(info.getDescription());
                        f.exitImportance = info.getImportance();
                        f.exitStatus = info.getStatus();
                        f.processName = safe(info.getProcessName());
                        f.exitTrace = readTrace(info);
                        String text = CrashReportText.formatExit(f);
                        ok = writeFileSync(file, text);
                    }
                    if (ok) {
                        seen.add(key);
                        if (ts >= newestNewTs) {
                            newestNewTs = ts;
                            newestNewFile = file.getName();
                        }
                    }
                }
                // Nur Schlüssel behalten, die noch in der aktuellen Historie
                // liegen; verhindert unbegrenztes Wachstum der Prefs.
                seen.retainAll(currentKeys);
                if (!seen.equals(originalSeen)) {
                    prefs.edit().putStringSet(KEY_SEEN_EXIT_KEYS, seen).commit();
                }
                pruneReports(dir, MAX_REPORT_FILES);
                if (newestNewFile != null) {
                    markUnseen(context, newestNewFile, newestNewTs);
                }
            } catch (Throwable ignored) {
            }
        }

        private static File findCrashReportNear(File dir, long timestampMillis) {
            try {
                File[] files = dir.listFiles();
                if (files == null) {
                    return null;
                }
                for (File f : files) {
                    if (f == null || !f.isFile()) {
                        continue;
                    }
                    String name = f.getName();
                    if (!name.startsWith("crash-") || !isReportName(name)) {
                        continue;
                    }
                    long crashTs = parseTimestamp(name, -1L);
                    if (crashTs >= 0 && Math.abs(crashTs - timestampMillis) <= 10000L) {
                        return f;
                    }
                }
            } catch (Throwable ignored) {
            }
            return null;
        }

        private static String readTrace(ApplicationExitInfo info) {
            InputStream in = null;
            try {
                in = info.getTraceInputStream();
                if (in == null) {
                    return "";
                }
                return readStreamCapped(in, CrashReportText.MAX_EXIT_TRACE_BYTES + 1);
            } catch (Throwable t) {
                return "";
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------- state/UI API

    /** Aktueller Bildschirm-/Render-Zustand; schreibt last_state.txt für native Abstürze. */
    public static void setState(String state) {
        try {
            String clean = CrashReportText.oneLine(state, "");
            if (clean.isEmpty()) {
                return;
            }
            synchronized (STATE_LOCK) {
                currentState = clean;
                if (clean.equals(lastWrittenState)) {
                    return;
                }
                lastWrittenState = clean;
                Context ctx = appContext;
                if (ctx == null) {
                    return;
                }
                File dir = reportsDir(ctx);
                if (dir == null) {
                    return;
                }
                String stamp = CrashReportText.formatLocal(
                        System.currentTimeMillis(), TimeZone.getDefault());
                writeFileSync(new File(dir, LAST_STATE_FILE), stamp + " — " + clean + "\n");
            }
        } catch (Throwable ignored) {
        }
    }

    /** Ringpuffer (max. 64) mit den letzten Schlüsselereignissen. */
    public static void breadcrumb(String message) {
        try {
            String clean = CrashReportText.oneLine(message, "");
            if (clean.isEmpty()) {
                return;
            }
            if (clean.length() > CrashReportText.MAX_BREADCRUMB_CHARS) {
                clean = clean.substring(0, CrashReportText.MAX_BREADCRUMB_CHARS);
            }
            String entry = CrashReportText.formatClock(
                    System.currentTimeMillis(), TimeZone.getDefault()) + " " + clean;
            synchronized (BREADCRUMB_LOCK) {
                BREADCRUMBS.addLast(entry);
                while (BREADCRUMBS.size() > CrashReportText.MAX_BREADCRUMBS) {
                    BREADCRUMBS.removeFirst();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static List<String> snapshotBreadcrumbs() {
        synchronized (BREADCRUMB_LOCK) {
            return new ArrayList<>(BREADCRUMBS);
        }
    }

    /** Kompakte Render-Debug-Zusammenfassung (~4 Hz von GameView aktualisiert). */
    public static void setRenderSummary(String summary) {
        try {
            if (summary == null || summary.isEmpty()) {
                renderSummary = "";
                return;
            }
            renderSummary = summary.length() > MAX_RENDER_SUMMARY_CHARS
                    ? summary.substring(0, MAX_RENDER_SUMMARY_CHARS)
                    : summary;
        } catch (Throwable ignored) {
        }
    }

    /** Nimmt den neuesten noch nicht angezeigten Bericht und markiert ihn als gesehen. */
    public static Report takeUnseenReport(Context context) {
        if (context == null) {
            return null;
        }
        try {
            Context app = applicationContext(context);
            SharedPreferences prefs = app.getSharedPreferences(PREFS_SEEN, Context.MODE_PRIVATE);
            String name = prefs.getString(KEY_UNSEEN_REPORT, null);
            if (name == null || name.isEmpty()) {
                return null;
            }
            prefs.edit().remove(KEY_UNSEEN_REPORT).commit();
            if (!isSafeFileName(name)) {
                return null;
            }
            File dir = reportsDir(app);
            if (dir == null) {
                return null;
            }
            File file = new File(dir, name);
            if (!file.isFile()) {
                return null;
            }
            String content = readTextCapped(file, CrashReportText.MAX_REPORT_BYTES);
            if (content == null) {
                return null;
            }
            long ts = parseTimestamp(file.getName(), file.lastModified());
            return new Report(file.getName(), ts,
                    CrashReportText.extractTypeLabel(content), content);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Alle gespeicherten Berichte, neueste zuerst (max. 10). */
    public static List<Report> listReports(Context context) {
        List<Report> out = new ArrayList<>();
        if (context == null) {
            return out;
        }
        try {
            Context app = applicationContext(context);
            File dir = reportsDir(app);
            if (dir == null) {
                return out;
            }
            List<File> files = reportFiles(dir);
            for (File file : files) {
                if (out.size() >= MAX_REPORT_FILES) {
                    break;
                }
                String content = readTextCapped(file, CrashReportText.MAX_REPORT_BYTES);
                if (content == null) {
                    continue;
                }
                long ts = parseTimestamp(file.getName(), file.lastModified());
                out.add(new Report(file.getName(), ts,
                        CrashReportText.extractTypeLabel(content), content));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    // --------------------------------------------------------------- internals

    private static Context applicationContext(Context context) {
        Context app = context.getApplicationContext();
        return app != null ? app : context;
    }

    private static void markUnseen(Context context, String fileName, long timestampMillis) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS_SEEN, Context.MODE_PRIVATE);
            String current = prefs.getString(KEY_UNSEEN_REPORT, null);
            if (current != null && !current.equals(fileName)) {
                File dir = reportsDir(context);
                if (dir != null) {
                    File existing = new File(dir, current);
                    if (existing.isFile()
                            && parseTimestamp(current, existing.lastModified()) > timestampMillis) {
                        return;
                    }
                }
            }
            prefs.edit().putString(KEY_UNSEEN_REPORT, fileName).commit();
        } catch (Throwable ignored) {
        }
    }

    private static String readLastState(Context context) {
        try {
            File dir = reportsDir(context);
            if (dir == null) {
                return "";
            }
            File file = new File(dir, LAST_STATE_FILE);
            if (!file.isFile()) {
                return "";
            }
            String text = readTextCapped(file, MAX_STATE_BYTES);
            if (text == null) {
                return "";
            }
            return CrashReportText.oneLine(text, "");
        } catch (Throwable t) {
            return "";
        }
    }

    private static CrashReportText.ReportFields baseFields(Context context, long timestampMillis) {
        CrashReportText.ReportFields f = new CrashReportText.ReportFields();
        f.timestampMillis = timestampMillis;
        f.timeZone = TimeZone.getDefault();
        try {
            String pkg = context.getPackageName();
            f.packageName = safe(pkg);
            PackageInfo info = context.getPackageManager().getPackageInfo(pkg, 0);
            f.versionName = info == null || info.versionName == null ? "?" : info.versionName;
            if (Build.VERSION.SDK_INT >= 28) {
                f.versionCode = info == null ? 0 : (int) info.getLongVersionCode();
            } else {
                f.versionCode = info == null ? 0 : info.versionCode;
            }
        } catch (Throwable t) {
            if (f.packageName == null) {
                f.packageName = "?";
            }
            if (f.versionName == null) {
                f.versionName = "?";
            }
        }
        f.device = deviceSummary();
        f.android = (Build.VERSION.RELEASE == null ? "?" : Build.VERSION.RELEASE)
                + " (SDK " + Build.VERSION.SDK_INT + ")";
        try {
            f.abis = Build.SUPPORTED_ABIS == null
                    ? "?" : TextUtils.join(", ", Build.SUPPORTED_ABIS);
        } catch (Throwable t) {
            f.abis = "?";
        }
        f.display = displaySummary(context);
        return f;
    }

    private static String deviceSummary() {
        try {
            return safe(Build.MANUFACTURER) + " " + safe(Build.MODEL)
                    + " (Brand " + safe(Build.BRAND) + ", "
                    + safe(Build.HARDWARE) + "/" + safe(Build.BOARD) + ")";
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String displaySummary(Context context) {
        try {
            DisplayMetrics metrics = context.getResources().getDisplayMetrics();
            int w = metrics.widthPixels;
            int h = metrics.heightPixels;
            int dpi = metrics.densityDpi;
            float hz = 0f;
            try {
                DisplayManager dm = (DisplayManager) context.getSystemService(
                        Context.DISPLAY_SERVICE);
                Display display = dm == null ? null : dm.getDisplay(Display.DEFAULT_DISPLAY);
                if (display != null) {
                    DisplayMetrics real = new DisplayMetrics();
                    display.getRealMetrics(real);
                    if (real.widthPixels > 0 && real.heightPixels > 0) {
                        w = real.widthPixels;
                        h = real.heightPixels;
                        if (real.densityDpi > 0) {
                            dpi = real.densityDpi;
                        }
                    }
                    hz = display.getRefreshRate();
                }
            } catch (Throwable ignored) {
            }
            StringBuilder sb = new StringBuilder();
            sb.append(w).append('x').append(h);
            if (hz > 0f && !Float.isNaN(hz) && !Float.isInfinite(hz)) {
                sb.append(' ').append(String.format(Locale.US, "%.1f", hz)).append("Hz");
            }
            sb.append(' ').append(dpi).append("dpi");
            return sb.toString();
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String safe(String value) {
        return value == null ? "?" : value;
    }

    private static File reportsDir(Context context) {
        try {
            File dir = new File(context.getFilesDir(), DIR_NAME);
            if (dir.isDirectory()) {
                return dir;
            }
            if (dir.mkdirs() || dir.isDirectory()) {
                return dir;
            }
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean isSafeFileName(String name) {
        return name != null && !name.isEmpty()
                && !name.contains("/") && !name.contains("\\") && !name.contains("..");
    }

    private static boolean isReportName(String name) {
        if (name == null || !name.endsWith(".txt")) {
            return false;
        }
        String prefix;
        if (name.startsWith("crash-")) {
            prefix = "crash-";
        } else if (name.startsWith("exit-")) {
            prefix = "exit-";
        } else {
            return false;
        }
        int start = prefix.length();
        int end = name.length() - 4;
        if (end <= start) {
            return false;
        }
        for (int i = start; i < end; i++) {
            char c = name.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    private static List<File> reportFiles(File dir) {
        List<File> out = new ArrayList<>();
        try {
            File[] files = dir.listFiles();
            if (files == null) {
                return out;
            }
            for (File f : files) {
                if (f != null && f.isFile() && isReportName(f.getName())) {
                    out.add(f);
                }
            }
            Collections.sort(out, new Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    long ta = parseTimestamp(a.getName(), a.lastModified());
                    long tb = parseTimestamp(b.getName(), b.lastModified());
                    if (ta != tb) {
                        return ta > tb ? -1 : 1;
                    }
                    return b.getName().compareTo(a.getName());
                }
            });
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void pruneReports(File dir, int max) {
        try {
            List<File> files = reportFiles(dir);
            for (int i = max; i < files.size(); i++) {
                try {
                    files.get(i).delete();
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    static long parseTimestamp(String name, long fallback) {
        if (name == null) {
            return fallback;
        }
        String s = name;
        if (s.startsWith("crash-")) {
            s = s.substring(6);
        } else if (s.startsWith("exit-")) {
            s = s.substring(5);
        } else {
            return fallback;
        }
        if (!s.endsWith(".txt")) {
            return fallback;
        }
        s = s.substring(0, s.length() - 4);
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String readStreamCapped(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        while (total < maxBytes) {
            int want = Math.min(buf.length, maxBytes - total);
            int n = in.read(buf, 0, want);
            if (n < 0) {
                break;
            }
            out.write(buf, 0, n);
            total += n;
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String readTextCapped(File file, int maxBytes) {
        try (FileInputStream in = new FileInputStream(file)) {
            return readStreamCapped(in, maxBytes);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean writeFileSync(File file, String text) {
        byte[] data = text == null ? new byte[0] : text.getBytes(StandardCharsets.UTF_8);
        File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(data);
            out.flush();
            try {
                out.getFD().sync();
            } catch (Throwable ignored) {
            }
        } catch (Throwable t) {
            return writeDirect(file, data);
        }
        try {
            if (tmp.renameTo(file)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        boolean ok = writeDirect(file, data);
        try {
            tmp.delete();
        } catch (Throwable ignored) {
        }
        return ok;
    }

    private static boolean writeDirect(File file, byte[] data) {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(data);
            out.flush();
            try {
                out.getFD().sync();
            } catch (Throwable ignored) {
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
