package com.lpfann.forsakenprison;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import Spiel.model.MainModel;
import Spiel.model.Room;
import Spiel.model.Skill;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Items.Langbogen;
import Spiel.model.Entities.Items.Schwert;
import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Ork;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;

/**
 * Kämpfe mit einem einfachen, geskripteten Helden auf offenem Feld. Gleiche
 * Ausrüstung für alle Zweige; Nahkämpfer laufen heran, der Jäger hält Abstand.
 */
final class BalanceSim {

    static final int GROUP = 0;
    static final int BOSS = 1;
    static final int CRAMPED = 2;

    private static final int SIZE = 40;
    private static final int TICK_MS = 20;
    private static final int LIMIT_MS = 180_000;
    private static final int REACTION_MS = 320;
    /** Nur jeder so vielte Angriff wird nicht rechtzeitig gesehen (Prozent). */
    private static final int MISS_PERCENT = 35;

    /** Reihenfolge, in der die Punkte vergeben werden; Unbekanntes wird übergangen. */
    private static final String[][] ORDER = {
            {"KRAFT", "PRAEZISION", "WIRBELSCHLAG", "BLUTRAUSCH", "SCHWERE_HIEBE",
                    "HINRICHTEN", "BERSERKER"},
            {"SCHARFSCHUETZE", "FAECHERSCHUSS", "DURCHSCHLAG", "JAEGERAUGE", "PFEILHAGEL",
                    "ABPRALLER", "SPARSAM", "FLINKE_FUESSE"},
            {"ZAEHIGKEIT", "DICKE_HAUT", "DORNEN", "BARRIERE", "MEDITATION", "ALCHEMIE",
                    "VERGELTUNG"}};

    static final class Result {
        double seconds;
        double damage;
        /** Erlittener Schaden als Anteil der maximalen LP, bezogen auf die eigenen. */
        double share;
        int deaths;
    }

    static Result average(Skill.Branch build, int heroLevel, int floor, int arena,
                          boolean dodges, int seeds) throws Exception {
        Result sum = new Result();
        for (int seed = 0; seed < seeds; seed++) {
            Result r = fight(build, heroLevel, floor, arena, dodges, seed);
            sum.seconds += r.seconds / seeds;
            sum.damage += r.damage / seeds;
            sum.share += r.share / seeds;
            sum.deaths += r.deaths;
        }
        return sum;
    }

    private static void set(MainModel model, String name, Object value) throws Exception {
        Field field = MainModel.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(model, value);
    }

    private static void place(NPC e, int x, int y) {
        e.setX(x * SIZE);
        e.setY(y * SIZE);
        e.setTargetx(x * SIZE);
        e.setTargety(y * SIZE);
    }

    static Result fight(Skill.Branch build, int heroLevel, int floor, int arena,
                        boolean dodges, int seed) throws Exception {
        boolean bossFight = arena == BOSS;
        Random random = new Random(seed * 31L + floor);
        seedDice(seed);
        MainModel model = new MainModel();
        model.setCurrentDungeonLevel(floor - 1);
        model.changeLevel();
        Boss boss = null;
        for (NPC e : model.getEntities()) {
            if (e instanceof Boss) {
                boss = (Boss) e;
            }
        }
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        for (Room room : model.getDungeon().getTree()) {
            room.getEntities().clear();
        }
        // Arena: das Zimmer des Bosses, sonst ein freies Feld.
        int left = 2, top = 2, right = 16, bottom = 14;
        if (bossFight) {
            Room room = boss.getRoom();
            left = room.getX1() + 1;
            top = room.getY1() + 1;
            right = room.getX1() + room.getBreite() - 1;
            bottom = room.getY1() + room.getHoehe() - 1;
        }
        if (arena == CRAMPED) {
            right = left + 4;
            bottom = top + 4;
        }
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                boolean inside = x >= left && x <= right && y >= top && y <= bottom;
                model.map[y][x] = inside ? ' ' : '*';
            }
        }
        Player p = model.getPlayer();
        p.setUp(false);
        p.setDown(false);
        p.setLeft(false);
        p.setRight(false);
        int startX = bossFight ? left + 1 : (left + right) / 2;
        place(p, startX, (top + bottom) / 2);
        p.setOrientierung(MainModel.Richtung.RIGHT);
        model.map[(top + bottom) / 2][startX] = 'P';
        model.getEntities().add(p);
        equip(p, build, heroLevel, floor);

        List<Monster> monsters = new ArrayList<>();
        if (bossFight) {
            place(boss, right - 1, (top + bottom) / 2);
            boss.getRoom().getEntities().add(boss);
            monsters.add(boss);
        } else if (arena == CRAMPED) {
            // Kleine Kammer voller Zwischenbosse: kein Platz, Abstand zu halten.
            monsters.add(new Ork(left, top, 1, 1, model));
            monsters.add(new Ork(right, bottom, 1, 1, model));
            monsters.add(new Troll(right, top, 1, 1, model));
            monsters.add(new Troll(left, bottom, 1, 1, model));
            for (Monster m : monsters) {
                if (m instanceof Ork) {
                    m.makeElite(Monster.Trait.SCHNELL);
                }
            }
        } else {
            // Der Held steht mitten im Raum, die Gegner kommen von allen Seiten.
            int cx = (left + right) / 2;
            int cy = (top + bottom) / 2;
            int[][] spots = {{-5, -4}, {5, -4}, {-5, 4}, {5, 4}, {0, -5}, {0, 5}, {-6, 0},
                    {6, 0}, {-3, -5}, {3, -5}, {-3, 5}, {3, 5}, {-6, -2}, {6, 2}};
            int count = floor >= 8 ? 14 : floor >= 6 ? 12 : 10;
            for (int n = 0; n < count; n++) {
                int x = cx + spots[n][0];
                int y = cy + spots[n][1];
                if (n % 5 == 0) {
                    monsters.add(new Troll(x, y, 1, 1, model));
                } else if (n % 5 == 1) {
                    monsters.add(new Skelett(x, y, 1, 1, model));
                } else if (n % 5 == 2 && floor >= 4) {
                    monsters.add(new EvilMonk(x, y, 1, 1, model));
                } else if (n % 5 == 3 && floor >= 6) {
                    monsters.add(new Knight(x, y, 1, 1, model));
                } else {
                    monsters.add(new Ork(x, y, 1, 1, model));
                }
            }
        }
        int i = 0;
        for (Monster m : monsters) {
            m.seedAi(seed * 7919393L + i++ * 104729L);
            model.getEntities().add(m);
            model.map[m.getY() / SIZE][m.getX() / SIZE] = m.getIcon();
        }

        Result result = new Result();
        int time = 0;
        int threatened = 0;
        boolean missed = false;
        int hp = p.getHp();
        for (; time < LIMIT_MS; time += TICK_MS) {
            List<Monster> alive = new ArrayList<>();
            for (NPC e : model.getEntities()) {
                if (e instanceof Monster && e.getHp() > 0) {
                    alive.add((Monster) e);
                }
            }
            if (alive.isEmpty()) {
                break;
            }
            boolean danger = dangerous(alive, p.getX() / SIZE, p.getY() / SIZE);
            if (danger && threatened == 0) {
                missed = random.nextInt(100) < MISS_PERCENT;
            }
            threatened = danger ? threatened + TICK_MS : 0;
            act(model, p, build, alive, danger && dodges && !missed && threatened >= REACTION_MS);
            hp = p.getHp();
            set(model, "delta", TICK_MS * 1_000_000L);
            model.runTick();
            result.damage += Math.max(0, hp - p.getHp());
            if (model.isGameover()) {
                result.deaths = 1;
                time = LIMIT_MS;
                break;
            }
        }
        result.seconds = time / 1000.0;
        result.share = result.damage / p.getMaxhp();
        return result;
    }

    private static void seedDice(int seed) {
        try {
            NPC.class.getDeclaredMethod("seedDice", long.class).invoke(null, (long) seed);
        } catch (ReflectiveOperationException e) {
            // Stand ohne Würfel-Saat: nur die Rundung des Schadens schwankt.
        }
    }

    private static void equip(Player p, Skill.Branch build, int heroLevel, int floor) {
        while (p.getLvl() < heroLevel) {
            p.increaseLevel();
        }
        Schwert sword = heroLevel < 9 ? new Schwert.Kurzschwert()
                : heroLevel < 13 ? new Schwert.Flammenschwert() : new Schwert.Frostschwert();
        sword.setPlayer(p);
        p.setWeapon(sword);
        Langbogen bow = new Langbogen();
        bow.setPlayer(p);
        p.setBogen(bow);
        p.setDefence(floor / 2);
        for (String name : ORDER[build.ordinal()]) {
            for (Skill s : Skill.values()) {
                if (s.name().equals(name)) {
                    p.learn(s);
                }
            }
        }
        p.setHp(p.getMaxhp());
    }

    private static boolean dangerous(List<Monster> alive, int x, int y) {
        for (Monster m : alive) {
            for (int[] t : m.getTelegraphTiles()) {
                if (t[0] == x && t[1] == y) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean free(MainModel model, List<Monster> alive, int x, int y) {
        if (model.map[y][x] == '*') {
            return false;
        }
        for (Monster m : alive) {
            if (m.getX() / SIZE == x && m.getY() / SIZE == y
                    || m.getTargetx() / SIZE == x && m.getTargety() / SIZE == y) {
                return false;
            }
        }
        return true;
    }

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final MainModel.Richtung[] FACE = {MainModel.Richtung.RIGHT,
            MainModel.Richtung.LEFT, MainModel.Richtung.DOWN, MainModel.Richtung.UP};

    private static void walk(Player p, int dir) {
        p.setRight(dir == 0);
        p.setLeft(dir == 1);
        p.setDown(dir == 2);
        p.setUp(dir == 3);
    }

    private static void act(MainModel model, Player p, Skill.Branch build,
                            List<Monster> alive, boolean evade) {
        walk(p, -1);
        if (p.getMovex() != 0 || p.getMovey() != 0) {
            return;
        }
        int x = p.getX() / SIZE;
        int y = p.getY() / SIZE;
        boolean hunter = build == Skill.Branch.JAEGER;
        Monster near = null;
        int best = Integer.MAX_VALUE;
        int adjacent = 0;
        for (Monster m : alive) {
            int dx = m.getX() / SIZE - x;
            int dy = m.getY() / SIZE - y;
            if (Math.max(Math.abs(dx), Math.abs(dy)) <= 1) {
                adjacent++;
            }
            int d = Math.abs(dx) + Math.abs(dy);
            if (d < best) {
                best = d;
                near = m;
            }
        }
        if (evade) {
            for (int d = 0; d < 4; d++) {
                int tx = x + DIRS[d][0];
                int ty = y + DIRS[d][1];
                if (free(model, alive, tx, ty) && !dangerous(alive, tx, ty)) {
                    walk(p, d);
                    return;
                }
            }
            p.setOrientierung(FACE[(x + y) % 4]);
            p.dodge();
            return;
        }
        int dx = near.getX() / SIZE - x;
        int dy = near.getY() / SIZE - y;
        int toward = Math.abs(dx) >= Math.abs(dy) ? (dx > 0 ? 0 : 1) : (dy > 0 ? 2 : 3);
        p.setOrientierung(FACE[toward]);
        if (p.getHp() < p.getMaxhp() * 7 / 10 && adjacent > 0) {
            p.useSkill(Skill.BARRIERE);
        }
        if (adjacent > 0) {
            p.useSkill(Skill.WIRBELSCHLAG);
        }
        boolean lined = dx == 0 || dy == 0;
        if (lined && best <= 4) {
            p.useSkill(Skill.FAECHERSCHUSS);
        }
        if (best <= 5) {
            p.useSkill(Skill.PFEILHAGEL);
        }
        if (hunter) {
            // Abstand halten, solange hinter dem Helden Platz ist.
            if (best <= 1) {
                for (int d = 0; d < 4; d++) {
                    int tx = x + DIRS[d][0];
                    int ty = y + DIRS[d][1];
                    int now = Math.abs(dx - DIRS[d][0]) + Math.abs(dy - DIRS[d][1]);
                    if (now > best && free(model, alive, tx, ty) && p.getDelay() < 300) {
                        walk(p, d);
                        return;
                    }
                }
                p.shootBow();
            } else if (lined && best <= 6) {
                p.shootBow();
            } else if (best > 2) {
                // In eine Schusslinie treten.
                int side = dx == 0 || dy != 0 && Math.abs(dy) < Math.abs(dx)
                        ? (dy > 0 ? 2 : 3) : (dx > 0 ? 0 : 1);
                if (free(model, alive, x + DIRS[side][0], y + DIRS[side][1])) {
                    walk(p, side);
                }
            }
        } else if (best == 1) {
            p.slash();
        } else if (free(model, alive, x + DIRS[toward][0], y + DIRS[toward][1])) {
            walk(p, toward);
        }
    }
}
