package com.lpfann.forsakenprison;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Random;

import Spiel.model.Biome;
import Spiel.model.DungeonGenerator;
import Spiel.model.MainModel;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertTrue;

/** XP und Münzen je Ebene: Simulation eines Helden, der 80 % jeder Ebene räumt. */
public class ProgressionTest {

    private static final int FLOORS = 15;
    private static final int RUNS = 30;
    private static final double CLEARED = 0.8;

    private static MainModel level(long seed, int floor) throws Exception {
        MainModel model = new MainModel();
        model.setCurrentDungeonLevel(floor);
        DungeonGenerator dungeon = new DungeonGenerator(MainModel.LEVEL_SIZE,
                MainModel.LEVEL_SIZE, model, new Random(seed * 977L + floor),
                Biome.forFloor(floor));
        Field field = MainModel.class.getDeclaredField("dungeon");
        field.setAccessible(true);
        field.set(model, dungeon);
        model.map = dungeon.getMap();
        model.getEntities().clear();
        dungeon.addEntities();
        model.getEntities().addAll(dungeon.getEntitiesinLevel());
        return model;
    }

    @Test(timeout = 600000)
    public void heroProgressesSteadily() throws Exception {
        double[] levels = new double[FLOORS + 1];
        double[] coins = new double[FLOORS + 1];
        double[] floorXp = new double[FLOORS + 1];
        double[] floorCoins = new double[FLOORS + 1];
        for (int run = 0; run < RUNS; run++) {
            Player hero = new MainModel().getPlayer();
            Player thorough = new MainModel().getPlayer();
            double purse = 0;
            for (int floor = 1; floor <= FLOORS; floor++) {
                MainModel model = level(run, floor);
                double drops = 0;
                int seen = 0;
                for (NPC e : model.getEntities()) {
                    if (!(e instanceof Monster)) {
                        continue;
                    }
                    Monster m = (Monster) e;
                    boolean boss = m instanceof Boss;
                    floorXp[floor] += m.getXp();
                    thorough.setXp(thorough.getXp() + m.getXp());
                    drops += boss ? 5 : m.getTrait() != null ? 3 : 0.88 * 0.14;
                    // Vier von fünf Monstern, Boss und Zwischenboss immer.
                    if (boss || m.getTrait() != null || seen++ % 5 != 0) {
                        hero.setXp(hero.getXp() + m.getXp());
                    }
                }
                floorCoins[floor] += drops * model.getCoinValue();
                purse += CLEARED * drops * model.getCoinValue();
                levels[floor] += hero.getLvl();
                coins[floor] += purse;
                if (floor == 13) {
                    assertTrue("full clear maxed early", thorough.getLvl() < 14);
                }
            }
        }
        System.out.println("floor  level  coins  floorXp  floorCoins");
        for (int floor = 1; floor <= FLOORS; floor++) {
            levels[floor] /= RUNS;
            floorXp[floor] /= RUNS;
            floorCoins[floor] /= RUNS;
            System.out.println(String.format("%5d  %5.1f  %5.0f  %7.0f  %10.0f", floor,
                    levels[floor], coins[floor] / RUNS, floorXp[floor], floorCoins[floor]));
        }
        assertTrue(levels[2] >= 3);
        assertTrue(levels[5] >= 6 && levels[5] < 8);
        assertTrue(levels[8] >= 9 && levels[8] < 11);
        assertTrue(levels[13] < 14);
        double[] before = {0, 33, 90, 156, 296};
        for (int floor = 1; floor <= 4; floor++) {
            assertTrue("coins " + floor, Math.abs(floorCoins[floor] / before[floor] - 1) < 0.1);
        }
        for (int floor = 3; floor <= FLOORS; floor++) {
            if (!Boss.isBossFloor(floor) && !Boss.isBossFloor(floor - 1)) {
                double step = floorXp[floor] / floorXp[floor - 1];
                assertTrue("xp step " + floor, step >= 1 && step < 1.15);
            }
            if (floor > 4) {
                double step = floorCoins[floor] / floorCoins[floor - 1];
                assertTrue("coin step " + floor, step > 1 && step < 1.2);
            }
        }
    }
}
