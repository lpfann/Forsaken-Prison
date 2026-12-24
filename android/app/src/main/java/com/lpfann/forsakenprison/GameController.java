package com.lpfann.forsakenprison;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.WriteAbortedException;
import java.util.ArrayList;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.Entities.Player;

/**
 * Android-Port von Spiel.Controller.Controller: besitzt das MainModel und den
 * Spiel-Loop-Thread, kapselt Eingaben, Speichern und Laden.
 */
public final class GameController {

    public interface IoCallback {
        void onSuccess();

        void onError(String message);
    }

    private final File saveFile;
    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ArrayList<Observer> observers = new ArrayList<>();

    private MainModel model;
    private Thread thread;
    private volatile boolean running = true;
    private volatile int targetFps = TargetFps.HZ_60;
    private volatile boolean adpfActive;

    public GameController(File saveFile) {
        this(saveFile, TargetFps.HZ_60, null);
    }

    public GameController(File saveFile, int targetFps) {
        this(saveFile, targetFps, null);
    }

    /** Optionaler Kontext aktiviert ADPF-Performance-Hinweise im Loop-Thread. */
    public GameController(File saveFile, int targetFps, Context context) {
        this.saveFile = saveFile;
        this.targetFps = TargetFps.clamp(targetFps);
        Context app = null;
        if (context != null) {
            try {
                app = context.getApplicationContext();
            } catch (Throwable ignored) {
            }
            if (app == null) {
                app = context;
            }
        }
        this.appContext = app;
        this.model = new MainModel();
        ModelLifecycle.prepareForDisplay(this.model);
        this.thread = new Thread(new Runnable() {
            @Override
            public void run() {
                runLoop();
            }
        }, "ForsakenGameLoop");
        this.thread.start();
    }

    public int getTargetFps() {
        return targetFps;
    }

    /** True, solange die ADPF-Hint-Session des Loop-Threads aktiv ist. */
    public boolean isAdpfActive() {
        return adpfActive;
    }

    /** Setzt die Loop-Zielrate live (geklemmt auf [30, 120] Hz). */
    public void setTargetFps(int fps) {
        targetFps = TargetFps.clamp(fps);
    }

    public synchronized void setObserver(Observer observer) {
        addObserver(observer);
    }

    public synchronized void addObserver(Observer observer) {
        if (observer == null) {
            return;
        }
        if (!observers.contains(observer)) {
            observers.add(observer);
        }
        if (model != null && !model.getObserver().contains(observer)) {
            model.addObserver(observer);
        }
    }

    private void attachObservers(MainModel target) {
        target.setObserver(new ArrayList<Observer>());
        for (Observer o : observers) {
            target.getObserver().add(o);
        }
    }

    private void runLoop() {
        FrameHintSession hint = null;
        int hintTargetFps = targetFps;
        if (appContext != null) {
            try {
                hint = new FrameHintSession(appContext, hintTargetFps);
                adpfActive = hint.isActive();
            } catch (Throwable t) {
                hint = null;
                adpfActive = false;
            }
        }
        try {
            long deadlineNanos = LoopTiming.RESET_DEADLINE;
            while (running) {
                long frameNanos;
                long logicStartNs = 0L;
                long logicEndNs = 0L;
                synchronized (this) {
                    boolean waited = false;
                    while (running && model.isWait()) {
                        waited = true;
                        try {
                            wait();
                        } catch (InterruptedException e) {
                            if (!running) {
                                return;
                            }
                        }
                    }
                    if (!running) {
                        return;
                    }
                    MainModel m = model;
                    if (waited) {
                        deadlineNanos = LoopTiming.RESET_DEADLINE;
                        m.setLast(System.nanoTime());
                    }
                    logicStartNs = System.nanoTime();
                    m.computeDelta();
                    m.doSpiellogik();
                    m.moveNPCs();
                    logicEndNs = System.nanoTime();
                    frameNanos = LoopTiming.frameNanos(targetFps);
                }
                if (hint != null && hint.isActive()) {
                    int tf = targetFps;
                    if (tf != hintTargetFps) {
                        hintTargetFps = tf;
                        hint.updateTargetFps(tf);
                    }
                    hint.reportWorkNanos(logicEndNs - logicStartNs);
                }
                long now = System.nanoTime();
                deadlineNanos = LoopTiming.nextDeadline(deadlineNanos, now, frameNanos);
                long sleepNs = LoopTiming.sleepNanos(now, deadlineNanos);
                if (sleepNs > 0) {
                    try {
                        Thread.sleep(sleepNs / 1_000_000L, (int) (sleepNs % 1_000_000L));
                    } catch (InterruptedException e) {
                        if (!running) {
                            return;
                        }
                    }
                } else {
                    Thread.yield();
                }
            }
        } finally {
            if (hint != null) {
                hint.close();
            }
            adpfActive = false;
        }
    }

    public synchronized void pauseGame() {
        model.setWait(true);
    }

    public synchronized void resumeGame() {
        model.setLast(System.nanoTime());
        model.setWait(false);
        notifyAll();
    }

    public synchronized void restartGame() {
        model.setWait(true);
        MainModel fresh = new MainModel();
        fresh.setWait(true);
        attachObservers(fresh);
        ModelLifecycle.prepareForDisplay(fresh);
        model = fresh;
        fresh.notifyAllObservers();
        fresh.setWait(false);
        notifyAll();
    }

    public synchronized void setPlayerDirection(boolean up, boolean down, boolean left, boolean right) {
        Player p = model.getPlayer();
        if (p == null) {
            return;
        }
        p.setUp(up);
        p.setDown(down);
        p.setLeft(left);
        p.setRight(right);
    }

    public synchronized void attack() {
        Player p = model.getPlayer();
        if (p != null) {
            p.attackmonster();
        }
    }

    public synchronized void slash() {
        Player p = model.getPlayer();
        if (p != null) {
            p.slash();
        }
    }

    public synchronized void action() {
        Player p = model.getPlayer();
        if (p != null) {
            p.action();
        }
    }

    public synchronized void usePotion() {
        Player p = model.getPlayer();
        if (p != null) {
            p.usePotion();
        }
    }

    public synchronized void shootBow() {
        Player p = model.getPlayer();
        if (p != null) {
            p.shootBow();
        }
    }

    public synchronized Player getPlayer() {
        return model.getPlayer();
    }

    public boolean hasSave() {
        return saveFile.exists() && saveFile.length() > 0;
    }

    public synchronized boolean isGameOver() {
        return model == null || model.isGameover();
    }

    /**
     * Synchrones Speichern für den Hintergrundwechsel: blockiert den Game-Loop
     * über die Controller-Sperre, pausiert ihn nur bei Bedarf und stellt den
     * vorherigen Pausenzustand wieder her. Wirft nie.
     */
    public synchronized boolean saveForBackground() {
        if (model == null || model.isGameover()) {
            return false;
        }
        boolean wasPaused = model.isWait();
        model.setWait(true);
        try {
            writeModel(model);
            return true;
        } catch (Throwable t) {
            android.util.Log.w("ForsakenPrison",
                    "Hintergrund-Speichern fehlgeschlagen: " + messageOf(t));
            return false;
        } finally {
            if (!wasPaused) {
                model.setWait(false);
                notifyAll();
            }
        }
    }

    public void saveAsync(final IoCallback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String error = null;
                try {
                    synchronized (GameController.this) {
                        boolean wasPaused = model.isWait();
                        model.setWait(true);
                        try {
                            writeModel(model);
                        } finally {
                            if (!wasPaused) {
                                model.setWait(false);
                                GameController.this.notifyAll();
                            }
                        }
                    }
                } catch (Throwable t) {
                    error = messageOf(t);
                }
                final String err = error;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (err == null) {
                            callback.onSuccess();
                        } else {
                            callback.onError(err);
                        }
                    }
                });
            }
        }, "ForsakenSave").start();
    }

    public void loadAsync(final IoCallback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String error = null;
                try {
                    if (!hasSave()) {
                        throw new IOException("Kein Speicherstand vorhanden");
                    }
                    MainModel loaded;
                    try (ObjectInputStream in = new ObjectInputStream(
                            new BufferedInputStream(new FileInputStream(saveFile)))) {
                        Object o = in.readObject();
                        if (!(o instanceof MainModel)) {
                            throw new IOException("Ungültiger Speicherstand");
                        }
                        loaded = (MainModel) o;
                    }
                    synchronized (GameController.this) {
                        loaded.setWait(true);
                        attachObservers(loaded);
                        ModelLifecycle.prepareForDisplay(loaded);
                        model = loaded;
                        loaded.notifyAllObservers();
                    }
                } catch (Throwable t) {
                    if (isIncompatibleSave(t)) {
                        error = "Spielstand ist mit dieser Version nicht kompatibel";
                    } else {
                        error = messageOf(t);
                    }
                }
                final String err = error;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (err == null) {
                            callback.onSuccess();
                        } else {
                            callback.onError(err);
                        }
                    }
                });
            }
        }, "ForsakenLoad").start();
    }

    private void writeModel(MainModel m) throws IOException {
        File dir = saveFile.getParentFile();
        if (dir != null && !dir.exists()) {
            dir.mkdirs();
        }
        File tmp = new File(dir, saveFile.getName() + ".tmp");
        if (tmp.exists()) {
            tmp.delete();
        }
        try {
            try (ObjectOutputStream out = new ObjectOutputStream(
                    new BufferedOutputStream(new FileOutputStream(tmp)))) {
                out.writeObject(m);
            }
            if (saveFile.exists() && !saveFile.delete()) {
                throw new IOException("Alter Speicherstand konnte nicht ersetzt werden");
            }
            if (!tmp.renameTo(saveFile)) {
                throw new IOException("Umbenennen der Speicherdatei fehlgeschlagen");
            }
        } catch (IOException e) {
            tmp.delete();
            throw e;
        }
    }

    private static boolean isIncompatibleSave(Throwable t) {
        int depth = 0;
        while (t != null && depth++ < 20) {
            if (t instanceof InvalidClassException) {
                return true;
            }
            if (t instanceof WriteAbortedException) {
                Exception detail = ((WriteAbortedException) t).detail;
                if (detail != null && detail != t && isIncompatibleSave(detail)) {
                    return true;
                }
            }
            Throwable cause = t.getCause();
            if (cause == t) {
                break;
            }
            t = cause;
        }
        return false;
    }

    private static String messageOf(Throwable t) {
        String msg = t.getMessage();
        return msg != null ? msg : t.getClass().getSimpleName();
    }

    public void shutdown() {
        Thread t;
        synchronized (this) {
            running = false;
            model.setWait(false);
            notifyAll();
            t = thread;
        }
        if (t != null) {
            t.interrupt();
            try {
                t.join(500);
            } catch (InterruptedException ignored) {
            }
        }
    }
}
