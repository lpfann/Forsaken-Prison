package com.lpfann.forsakenprison;

import android.app.Application;

/**
 * Früher Einstiegspunkt: installiert den Absturzbericht-Sammler und liest
 * Prozessenden des letzten Laufs, bevor irgendeine Activity startet.
 */
public class ForsakenPrisonApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        CrashReporter.install(this);
        CrashReporter.collectExitReasons(this);
    }
}
