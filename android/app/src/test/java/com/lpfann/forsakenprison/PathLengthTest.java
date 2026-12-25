package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Locale;
import java.util.Random;

import Spiel.model.Biome;
import Spiel.model.DungeonGenerator;
import Spiel.model.MainModel;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Stairs;

import static org.junit.Assert.assertTrue;

/** Laufweg Start - Schlüssel - Treppe: kein Gebiet ist kürzer als der Kerker. */
public class PathLengthTest {

    private static final int SEEDS = 200;
    private static final int[] FLOORS = {2, 4, 7, 13};
    private static final int[] BOSS_FLOORS = {5, 10, 15};

    private static int path(Biome biome, int floor, int seed) {
        MainModel model = new MainModel();
        model.setCurrentDungeonLevel(floor);
        DungeonGenerator d = new DungeonGenerator(MainModel.LEVEL_SIZE, MainModel.LEVEL_SIZE,
                model, new Random(seed * 977L + floor), biome);
        model.map = d.getMap();
        model.getEntities().clear();
        d.addEntities();
        d.placePlayer(model.getPlayer());
        Player p = model.getPlayer();
        NPC key = null;
        NPC stairs = null;
        for (Object o : d.getEntitiesinLevel()) {
            NPC e = (NPC) o;
            key = e instanceof Key ? e : key;
            stairs = e instanceof Stairs ? e : stairs;
        }
        int a = LevelMetrics.distances(model.map, p.getX() / 40, p.getY() / 40, null)
                [key.getY() / 40][key.getX() / 40];
        int b = LevelMetrics.distances(model.map, key.getX() / 40, key.getY() / 40, null)
                [stairs.getY() / 40][stairs.getX() / 40];
        assertTrue(biome + " " + floor + " " + seed, a >= 0 && b >= 0);
        return a + b;
    }

    private static double average(Biome biome, int[] floors) {
        double sum = 0;
        for (int floor : floors) {
            for (int seed = 0; seed < SEEDS; seed++) {
                sum += path(biome, floor, seed);
            }
        }
        return sum / (SEEDS * floors.length);
    }

    @Test(timeout = 600000)
    public void noBiomeIsShorterThanTheKerker() {
        StringBuilder report = new StringBuilder();
        boolean ok = true;
        for (int[] floors : new int[][]{FLOORS, BOSS_FLOORS}) {
            double base = average(Biome.KERKER, floors);
            for (Biome biome : Biome.values()) {
                double now = average(biome, floors);
                report.append(String.format(Locale.ROOT, "%s%s=%.1f ",
                        floors == BOSS_FLOORS ? "boss:" : "", biome, now));
                ok &= now >= base;
            }
        }
        System.out.println("PATH " + report);
        assertTrue(report.toString(), ok);
    }
}
