package com.lpfann.forsakenprison;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;

import Spiel.model.Entities.Key;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Stairs;
import Spiel.model.MainModel;

/**
 * Verbindet Modell und {@link WaypointGuide} und hält die aktive Spielzeit der
 * Ebene in einer Nebendatei zum Spielstand (ohne neue serialisierte Felder).
 */
final class WaypointTracker {

    private static final int FIELDSIZE = ViewportMath.FIELDSIZE;

    private WaypointTracker() {
    }

    /** Entdeckt ist, was laut gespeichertem Erkundungsgedächtnis je gesehen wurde. */
    static void update(WaypointGuide guide, MainModel model, long activeDeltaNanos) {
        if (model == null || model.getDungeon() == null) {
            return;
        }
        guide.beginLevel(model.getDungeon());
        guide.advanceActiveTimeNanos(activeDeltaNanos);

        Stairs stairs = model.getDungeon().getStairs();
        Key key = null;
        for (NPC e : model.getEntities()) {
            if (e instanceof Key && !e.isRemovethis()) {
                key = (Key) e;
                break;
            }
        }
        boolean[][] unseen = model.getUnseenFogofwar();
        guide.update(key != null,
                key != null ? key.getX() + FIELDSIZE / 2f : 0f,
                key != null ? key.getY() + FIELDSIZE / 2f : 0f,
                stairs != null && !stairs.isLocked(),
                stairs != null,
                stairs != null ? stairs.getX() + FIELDSIZE / 2f : 0f,
                stairs != null ? stairs.getY() + FIELDSIZE / 2f : 0f,
                stairs != null && isExplored(unseen, stairs),
                key != null && isExplored(unseen, key));
    }

    private static boolean isExplored(boolean[][] unseen, NPC e) {
        return MapSnapshot.explored(unseen, e.getX() / FIELDSIZE, e.getY() / FIELDSIZE);
    }

    static void save(File file, WaypointGuide guide, MainModel model) throws IOException {
        long[] times = guide.exportTimes(model.getDungeon());
        AtomicSaveFile.writeObject(file,
                new long[]{fingerprint(model), times[0], times[1]});
    }

    /** Fehlende, defekte oder fremde Daten: die Ebene beginnt bei null. */
    static void restore(File file, WaypointGuide guide, MainModel model) {
        long active = 0L;
        long stairsAt = -1L;
        if (file.exists()) {
            try {
                Object value = AtomicSaveFile.readObject(file);
                if (value instanceof long[] && ((long[]) value).length == 3
                        && ((long[]) value)[0] == fingerprint(model)) {
                    active = ((long[]) value)[1];
                    stairsAt = ((long[]) value)[2];
                }
            } catch (IOException | ClassNotFoundException | RuntimeException ignored) {
                // Nur ein Komfortwert; der Spielstand selbst bleibt gültig.
            }
        }
        guide.restore(model.getDungeon(), active, stairsAt);
    }

    /** Erkennt die Ebene wieder: Nummer, Wände und Treppenposition ändern sich nie. */
    private static long fingerprint(MainModel model) {
        long hash = model.getCurrentDungeonLevel();
        for (char[] row : model.map) {
            boolean[] walls = new boolean[row.length];
            for (int x = 0; x < row.length; x++) {
                walls[x] = row[x] == '*';
            }
            hash = hash * 1_000_003L + Arrays.hashCode(walls);
        }
        Stairs stairs = model.getDungeon().getStairs();
        if (stairs != null) {
            hash = hash * 1_000_003L + stairs.getX();
            hash = hash * 1_000_003L + stairs.getY();
        }
        return hash;
    }
}
