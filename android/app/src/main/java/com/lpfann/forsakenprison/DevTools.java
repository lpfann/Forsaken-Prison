package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import Spiel.model.MainModel;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.BossChest;
import Spiel.model.Entities.Corpse;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Stairs;

/**
 * Cheats des Entwickler-Modus. Jede Änderung markiert den Lauf; nach dem Tod
 * bewirkt nichts mehr etwas. Nur unter der Sperre des GameControllers aufrufen.
 */
final class DevTools {

    static final int MAX_FLOOR = 30;
    static final int KILL_RADIUS = 4;

    enum Target {
        STAIRS("Treppe", "stairs"), KEY("Schlüssel", "key"), MERCHANT("Händler", "merchant"),
        MINI_BOSS("Zwischenboss", "miniboss"), BOSS("Boss", "boss"),
        BOSS_CHEST("Bosstruhe", "bosschest");

        final String label;
        private final String key;

        Target(String label, String key) {
            this.label = label;
            this.key = key;
        }

        static Target parse(String name) {
            for (Target t : values()) {
                if (t.key.equalsIgnoreCase(name)) {
                    return t;
                }
            }
            return null;
        }
    }

    private DevTools() {
    }

    private static boolean live(MainModel m) {
        return m != null && !m.isGameover() && m.getPlayer() != null;
    }

    private static void changed(MainModel m) {
        m.markCheated();
        m.notifyAllObservers();
    }

    static boolean jumpToFloor(MainModel m, int floor) {
        if (!live(m)) {
            return false;
        }
        m.effects.clear();
        m.getTempEntities().clear();
        halt(m.getPlayer());
        m.setCurrentDungeonLevel(Math.max(1, Math.min(MAX_FLOOR, floor)) - 1);
        m.changeLevel();
        halt(m.getPlayer());
        changed(m);
        return true;
    }

    /** Beendet einen laufenden Schritt an der aktuellen Kachel. */
    private static void halt(Player p) {
        p.setMovex(0);
        p.setMovey(0);
        p.setTargetx(p.getX());
        p.setTargety(p.getY());
    }

    private static NPC find(MainModel m, Target target) {
        if (target == Target.STAIRS) {
            return m.getDungeon().getStairs();
        }
        for (NPC e : m.getEntities()) {
            if (e.isRemovethis()) {
                continue;
            }
            boolean match;
            switch (target) {
                case KEY:
                    match = e instanceof Key;
                    break;
                case MERCHANT:
                    match = e instanceof Merchant;
                    break;
                case MINI_BOSS:
                    match = e instanceof Monster && !(e instanceof Boss)
                            && ((Monster) e).isElite() && e.getHp() > 0;
                    break;
                case BOSS:
                    match = e instanceof Boss && e.getHp() > 0;
                    break;
                default:
                    match = e instanceof BossChest;
                    break;
            }
            if (match) {
                return e;
            }
        }
        return null;
    }

    static boolean has(MainModel m, Target target) {
        return live(m) && find(m, target) != null;
    }

    /**
     * Auf die nächstgelegene freie Kachel neben dem Ziel. Die Suche läuft nur
     * über Boden, damit der Held nicht hinter einer Wand landet.
     */
    static boolean teleportNear(MainModel m, Target target) {
        NPC goal = live(m) ? find(m, target) : null;
        if (goal == null) {
            return false;
        }
        int size = m.getFIELDSIZE();
        char[][] map = m.map;
        boolean[][] seen = new boolean[map.length][map[0].length];
        LinkedList<int[]> queue = new LinkedList<>();
        int[] start = {goal.getX() / size, goal.getY() / size};
        seen[start[1]][start[0]] = true;
        queue.add(start);
        int[][] steps = {{0, 1}, {-1, 0}, {1, 0}, {0, -1}};
        while (!queue.isEmpty()) {
            int[] t = queue.removeFirst();
            for (int[] s : steps) {
                int x = t[0] + s[0];
                int y = t[1] + s[1];
                if (y < 0 || y >= map.length || x < 0 || x >= map[y].length
                        || seen[y][x] || map[y][x] == '*' || map[y][x] == 'D') {
                    continue;
                }
                seen[y][x] = true;
                if (teleport(m, x, y)) {
                    return true;
                }
                queue.add(new int[]{x, y});
            }
        }
        return false;
    }

    /** Nur auf freien Boden; alles andere lässt den Lauf unverändert. */
    static boolean teleport(MainModel m, int x, int y) {
        if (!live(m) || y < 0 || y >= m.map.length || x < 0 || x >= m.map[y].length
                || m.map[y][x] != ' ') {
            return false;
        }
        int size = m.getFIELDSIZE();
        Player p = m.getPlayer();
        for (NPC e : m.getEntities()) {
            if (e != p && !(e instanceof Corpse) && !e.isRemovethis()
                    && e.getX() / size == x && e.getY() / size == y) {
                return false;
            }
        }
        clearHero(m, p.getX() / size, p.getY() / size);
        clearHero(m, p.getTargetx() / size, p.getTargety() / size);
        p.setX(x * size);
        p.setY(y * size);
        halt(p);
        m.map[y][x] = p.getIcon();
        p.setRoom(p.findRoomLocation());
        m.updateFogofWar();
        m.setFogofwarrepaint(true);
        changed(m);
        return true;
    }

    private static void clearHero(MainModel m, int x, int y) {
        if (y >= 0 && y < m.map.length && x >= 0 && x < m.map[y].length
                && m.map[y][x] == m.getPlayer().getIcon()) {
            m.map[y][x] = ' ';
        }
    }

    static void setGod(MainModel m, boolean on) {
        if (!live(m)) {
            return;
        }
        m.setGodMode(on);
        if (on) {
            changed(m);
        }
    }

    static void levelUp(MainModel m) {
        if (!live(m)) {
            return;
        }
        Player p = m.getPlayer();
        int next = p.getLevelThreshold(p.getLvl());
        if (next > p.getXp()) {
            p.setXp(next);
        } else {
            p.increaseLevel();
        }
        changed(m);
    }

    static void addCoins(MainModel m, int amount) {
        if (!live(m)) {
            return;
        }
        Player p = m.getPlayer();
        p.setCoins(Math.max(0, p.getCoins() + amount));
        changed(m);
    }

    static void giveKey(MainModel m) {
        if (!live(m)) {
            return;
        }
        NPC key = find(m, Target.KEY);
        if (key != null) {
            ((Key) key).use(m.getPlayer());
        } else if (m.getDungeon().getStairs() != null) {
            m.getDungeon().getStairs().setLocked(false);
        }
        changed(m);
    }

    static void fill(MainModel m) {
        if (!live(m)) {
            return;
        }
        Player p = m.getPlayer();
        p.setHp(p.getMaxhp());
        p.setMana(p.getMaxMana());
        changed(m);
    }

    static void revealMap(MainModel m) {
        if (!live(m)) {
            return;
        }
        m.revealMap();
        changed(m);
    }

    /** @return Zahl der getöteten Monster im Umkreis */
    static int killNearby(MainModel m) {
        if (!live(m)) {
            return 0;
        }
        int size = m.getFIELDSIZE();
        Player p = m.getPlayer();
        List<Monster> near = new ArrayList<>();
        for (NPC e : m.getEntities()) {
            if (e instanceof Monster && e.getHp() > 0
                    && Math.abs(e.getX() / size - p.getX() / size) <= KILL_RADIUS
                    && Math.abs(e.getY() / size - p.getY() / size) <= KILL_RADIUS) {
                near.add((Monster) e);
            }
        }
        for (Monster monster : near) {
            monster.setHp(0);
        }
        if (!near.isEmpty()) {
            changed(m);
        }
        return near.size();
    }
}
