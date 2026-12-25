package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.List;

import Spiel.model.Entities.Boss;
import Spiel.model.Entities.BossChest;
import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Door;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Stairs;
import Spiel.model.MainModel;

/** Momentaufnahme der Karte: enthält ausschließlich bereits Erkundetes. */
final class MapSnapshot {

    static final byte UNKNOWN = 0;
    static final byte WALL = 1;
    static final byte FLOOR = 2;
    static final byte DOOR = 3;
    static final byte DOOR_OPEN = 4;

    enum Type {
        HERO, STAIRS, KEY, CHEST, CHEST_OPEN, MERCHANT, BOSS_ROOM, BOSS, MINI_BOSS
    }

    static final class Marker {
        final Type type;
        final int x;
        final int y;

        Marker(Type type, int x, int y) {
            this.type = type;
            this.x = x;
            this.y = y;
        }
    }

    private static final int FIELDSIZE = ViewportMath.FIELDSIZE;

    final int width;
    final int height;
    final List<Marker> markers = new ArrayList<>();
    private final byte[][] cells;
    /** Der Schlüssel des Levels ist schon eingesammelt. */
    boolean keyFound;

    private MapSnapshot(int width, int height) {
        this.width = width;
        this.height = height;
        cells = new byte[height][width];
    }

    byte cell(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height ? cells[y][x] : UNKNOWN;
    }

    /** Erkundete Nicht-Wand mit direktem Nachbarn, den der Held noch nie sah. */
    boolean isFrontier(int x, int y) {
        byte c = cell(x, y);
        return c != UNKNOWN && c != WALL
                && (unknownInside(x - 1, y) || unknownInside(x + 1, y)
                || unknownInside(x, y - 1) || unknownInside(x, y + 1));
    }

    private boolean unknownInside(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height && cells[y][x] == UNKNOWN;
    }

    static MapSnapshot terrain(char[][] map, boolean[][] unseen) {
        int h = map.length;
        int w = h > 0 ? map[0].length : 0;
        MapSnapshot s = new MapSnapshot(w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!explored(unseen, x, y)) {
                    continue;
                }
                char c = map[y][x];
                s.cells[y][x] = c == '*' ? WALL : c == 'D' ? DOOR : FLOOR;
            }
        }
        return s;
    }

    static MapSnapshot of(MainModel model) {
        boolean[][] unseen = model.getUnseenFogofwar();
        MapSnapshot s = terrain(model.map, unseen);
        Stairs stairs = model.getDungeon().getStairs();
        if (stairs != null) {
            s.mark(unseen, Type.STAIRS, stairs);
            s.keyFound = !stairs.isLocked();
        }
        for (NPC e : model.getEntities()) {
            if (e instanceof Door) {
                int x = e.getX() / FIELDSIZE;
                int y = e.getY() / FIELDSIZE;
                if (((Door) e).getOpen() && s.cell(x, y) != UNKNOWN) {
                    s.cells[y][x] = DOOR_OPEN;
                }
            } else if (e instanceof Key && !e.isRemovethis()) {
                s.mark(unseen, Type.KEY, e);
            } else if (e instanceof Monster) {
                s.markBoss(unseen, (Monster) e);
            } else if (e instanceof BossChest) {
                s.mark(unseen, Type.BOSS_ROOM, e);
            } else if (e instanceof Chest) {
                s.mark(unseen, ((Chest) e).isOpened() ? Type.CHEST_OPEN : Type.CHEST, e);
            } else if (e instanceof Merchant) {
                s.mark(unseen, Type.MERCHANT, e);
            }
        }
        Player p = model.getPlayer();
        if (p != null) {
            s.markers.add(new Marker(Type.HERO, p.getX() / FIELDSIZE, p.getY() / FIELDSIZE));
        }
        return s;
    }

    /** Einmal gesehene Bosse bleiben auf der Karte. */
    private void markBoss(boolean[][] unseen, Monster m) {
        boolean boss = m instanceof Boss;
        int x = m.getX() / FIELDSIZE;
        int y = m.getY() / FIELDSIZE;
        if ((boss || m.isElite()) && (m.isSeen() || boss && explored(unseen, x, y))) {
            markers.add(new Marker(boss ? Type.BOSS : Type.MINI_BOSS, x, y));
        }
    }

    private void mark(boolean[][] unseen, Type type, NPC e) {
        int x = e.getX() / FIELDSIZE;
        int y = e.getY() / FIELDSIZE;
        if (explored(unseen, x, y)) {
            markers.add(new Marker(type, x, y));
        }
    }

    static boolean explored(boolean[][] unseen, int x, int y) {
        return unseen != null && y >= 0 && y < unseen.length && unseen[y] != null
                && x >= 0 && x < unseen[y].length && !unseen[y][x];
    }
}
