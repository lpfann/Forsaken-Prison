package com.lpfann.forsakenprison;

import android.content.Context;
import android.os.Build;
import android.os.PerformanceHintManager;
import android.os.Process;

/**
 * Dünner, defensiver Wrapper um {@link PerformanceHintManager.Session}
 * (ADPF, API 31+). Muss auf dem Thread erzeugt werden, der die Arbeit
 * ausführt ({@link Process#myTid()}). Auf älteren APIs oder bei jedem Fehler
 * bleibt die Session inaktiv (No-op) und beeinflusst nie das Frame-Timing.
 * Keine Allokationen in {@link #reportWorkNanos(long)} / {@link #updateTargetFps(int)}.
 */
public final class FrameHintSession {

    private Object handle;
    private int targetFps;
    private volatile boolean active;

    public FrameHintSession(Context context, int targetFps) {
        this.targetFps = TargetFps.clamp(targetFps);
        if (Build.VERSION.SDK_INT < 31 || context == null) {
            return;
        }
        try {
            Object session = Api31.create(context, frameIntervalNanos(this.targetFps));
            if (session != null) {
                handle = session;
                active = true;
            }
        } catch (Throwable t) {
            handle = null;
            active = false;
        }
    }

    public boolean isActive() {
        return active;
    }

    /** Aktualisiert die Ziel-Work-Dauer; gleiche Rate ist ein No-op. */
    public void updateTargetFps(int fps) {
        int clamped = TargetFps.clamp(fps);
        if (!active || clamped == targetFps) {
            return;
        }
        targetFps = clamped;
        try {
            Api31.update(handle, frameIntervalNanos(clamped));
        } catch (Throwable ignored) {
        }
    }

    /** Meldet die tatsächliche Arbeitsdauer eines Frames (Nanosekunden). */
    public void reportWorkNanos(long actualNanos) {
        if (!active || actualNanos <= 0L) {
            return;
        }
        try {
            Api31.report(handle, actualNanos);
        } catch (Throwable ignored) {
        }
    }

    public void close() {
        if (!active) {
            return;
        }
        active = false;
        Object h = handle;
        handle = null;
        try {
            Api31.close(h);
        } catch (Throwable ignored) {
        }
    }

    static long frameIntervalNanos(int fps) {
        return 1_000_000_000L / TargetFps.clamp(fps);
    }

    /** Kapselt alle API-31-Referenzen, damit ältere ART-Versionen sie nie laden. */
    private static final class Api31 {
        static Object create(Context context, long targetNanos) {
            PerformanceHintManager manager =
                    context.getSystemService(PerformanceHintManager.class);
            if (manager == null) {
                return null;
            }
            return manager.createHintSession(new int[]{Process.myTid()}, targetNanos);
        }

        static void update(Object session, long targetNanos) {
            ((PerformanceHintManager.Session) session).updateTargetWorkDuration(targetNanos);
        }

        static void report(Object session, long actualNanos) {
            ((PerformanceHintManager.Session) session).reportActualWorkDuration(actualNanos);
        }

        static void close(Object session) {
            ((PerformanceHintManager.Session) session).close();
        }
    }
}
