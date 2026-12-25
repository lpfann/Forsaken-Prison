package com.lpfann.forsakenprison;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Random;

import Spiel.model.Biome;
import Spiel.model.DungeonGenerator;
import Spiel.model.FloorCurve;
import Spiel.model.MainModel;
import Spiel.model.Terrain;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Schwierigkeit je Ebene, gemessen an erzeugten Leveln (Simulation). */
public class FloorCurveTest {

    private static final int FLOORS = 20;
    private static final int SEEDS = 60;

    private static MainModel level(long seed, int floor, Biome biome) throws Exception {
        MainModel model = new MainModel();
        model.setCurrentDungeonLevel(floor);
        DungeonGenerator dungeon = new DungeonGenerator(MainModel.LEVEL_SIZE,
                MainModel.LEVEL_SIZE, model, new Random(seed * 977L + floor), biome);
        set(model, "dungeon", dungeon);
        model.map = dungeon.getMap();
        model.getEntities().clear();
        dungeon.addEntities();
        model.getEntities().addAll(dungeon.getEntitiesinLevel());
        dungeon.placePlayer(model.getPlayer());
        model.getEntities().add(model.getPlayer());
        int i = 0;
        for (NPC e : model.getEntities()) {
            if (e instanceof Monster) {
                ((Monster) e).seedAi(seed * 7919393L + i++ * 104729L);
            }
        }
        model.startArrivalGrace();
        return model;
    }

    private static void set(MainModel model, String name, Object value) throws Exception {
        Field field = MainModel.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(model, value);
    }

    /** Treffer je Sekunde (mit Flächenbonus) laut Angriffstakt. */
    private static double rate(Monster m) {
        if (m instanceof Boss) {
            return 1 / 2.0;
        }
        if (m instanceof Troll || m instanceof EvilMonk) {
            return 1.5 / 3.0;
        }
        return m instanceof Skelett ? 1 / 2.1 : 1 / 1.35;
    }

    /** Summe aus LP mal Schaden je Sekunde, dazu die schadenden Bodenkacheln. */
    private static double threat(MainModel model) {
        double threat = 0;
        for (NPC e : model.getEntities()) {
            if (e instanceof Monster) {
                threat += e.getHp() * e.getDmg() * rate((Monster) e);
            }
        }
        int floor = model.getCurrentDungeonLevel();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                char t = model.terrainAt(x, y);
                if (t == Terrain.LAVA) {
                    threat += FloorCurve.lavaPercent(floor) / 10.0;
                } else if (t == Terrain.SPIKE) {
                    threat += FloorCurve.spikePercent(floor) / 10.0;
                }
            }
        }
        return threat;
    }

    private static double average(int floor, Biome biome) throws Exception {
        double sum = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            sum += threat(level(seed, floor, biome));
        }
        return sum / SEEDS;
    }

    @Test(timeout = 600000)
    public void threatRisesSteadilyWithTheFloor() throws Exception {
        double previous = average(1, Biome.forFloor(1));
        int previousFloor = 1;
        for (int floor = 2; floor <= FLOORS; floor++) {
            double now = average(floor, Biome.forFloor(floor));
            String id = "floor " + previousFloor + " -> " + floor + ": " + previous + " -> " + now;
            if (Boss.isBossFloor(floor)) {
                // Die Lebenspunkte des Bosses sind 2,5-fach (Kampfdauer).
                assertTrue(id, now > previous && now < previous * 7);
                continue;
            }
            assertTrue(id, now > previous);
            // Über eine Bossebene hinweg zählen zwei Schritte.
            assertTrue(id, now <= previous * Math.pow(1.25, floor - previousFloor));
            previous = now;
            previousFloor = floor;
        }
    }

    @Test(timeout = 600000)
    public void biomesChangeFlavourButNotTotalThreat() throws Exception {
        for (int floor : new int[]{2, 4, 7, 13}) {
            double base = average(floor, Biome.KERKER);
            for (Biome biome : Biome.values()) {
                double now = average(floor, biome);
                assertTrue(biome + " floor " + floor + ": " + now + " vs " + base,
                        Math.abs(now / base - 1) < 0.15);
            }
        }
    }

    @Test(timeout = 600000)
    public void idleHeroIsSafeAfterArrival() throws Exception {
        for (int floor = 1; floor <= 6; floor++) {
            double damage = 0;
            for (int seed = 0; seed < 40; seed++) {
                MainModel model = level(seed, floor, Biome.forFloor(floor));
                Player player = model.getPlayer();
                for (NPC e : model.getEntities()) {
                    if (e instanceof Monster) {
                        double dx = (e.getX() - player.getX()) / 40.0;
                        double dy = (e.getY() - player.getY()) / 40.0;
                        assertTrue("floor " + floor + " seed " + seed,
                                Math.sqrt(dx * dx + dy * dy) > 8);
                    }
                }
                int start = player.getHp();
                for (int tick = 0; tick < 15 * 30; tick++) {
                    set(model, "delta", 1_000_000_000L / 30);
                    model.runTick();
                }
                assertTrue("floor " + floor + " seed " + seed, !model.isGameover());
                damage += start - player.getHp();
            }
            assertTrue("floor " + floor + " damage " + damage / 40, damage / 40 <= 5);
        }
    }

    @Test
    public void bossesLastLongAndStayOrdered() throws Exception {
        int[] floors = {5, 10, 15};
        // Früher 180, 330 und 560 Lebenspunkte; der Schaden ist unverändert.
        int[] hp = {450, 825, 1400};
        int[] damage = {12, 18, 28};
        for (int i = 0; i < floors.length; i++) {
            Boss boss = null;
            for (NPC e : level(i, floors[i], Biome.forFloor(floors[i])).getEntities()) {
                if (e instanceof Boss) {
                    boss = (Boss) e;
                }
            }
            assertEquals(hp[i], boss.getMaxHp());
            assertEquals(damage[i], boss.getDmg());
        }
    }

    @Test
    public void arrivalGraceEndsAfterThreeSeconds() throws Exception {
        MainModel model = new MainModel();
        model.startArrivalGrace();
        for (int tick = 0; tick < 29; tick++) {
            set(model, "delta", 100_000_000L);
            model.runTick();
        }
        assertTrue(model.isArrivalGrace());
        set(model, "delta", 200_000_000L);
        model.runTick();
        assertEquals(false, model.isArrivalGrace());
    }

    @Test
    public void strongMonstersArePhasedIn() throws Exception {
        for (int floor = 1; floor < FloorCurve.KNIGHT_FLOOR; floor++) {
            for (Biome biome : Biome.values()) {
                for (NPC e : level(floor, floor, biome).getEntities()) {
                    assertTrue(biome + " floor " + floor, !(e instanceof Knight));
                    assertTrue(biome + " floor " + floor,
                            floor >= FloorCurve.MONK_FLOOR || !(e instanceof EvilMonk));
                }
            }
        }
    }
}
