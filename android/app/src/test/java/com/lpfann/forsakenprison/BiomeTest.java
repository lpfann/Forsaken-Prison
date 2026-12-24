package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Random;

import Spiel.model.Biome;
import Spiel.model.DungeonGenerator;
import Spiel.model.MainModel;
import Spiel.model.Terrain;
import Spiel.model.Vision;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.BossChest;
import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Door;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Stairs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** Gebiete: Größe, Erreichbarkeit ohne Gefahren, Wirkung auf den Helden. */
public class BiomeTest {

    private static final int N = MainModel.LEVEL_SIZE;

    private static DungeonGenerator build(MainModel model, long seed, int level, Biome biome) {
        model.setCurrentDungeonLevel(level);
        DungeonGenerator dungeon = new DungeonGenerator(N, N, model, new Random(seed), biome);
        model.map = dungeon.getMap();
        model.getEntities().clear();
        dungeon.addEntities();
        model.getEntities().addAll(dungeon.getEntitiesinLevel());
        dungeon.placePlayer(model.getPlayer());
        model.getEntities().add(model.getPlayer());
        return dungeon;
    }

    private static int tx(NPC e) {
        return e.getX() / 40;
    }

    private static int ty(NPC e) {
        return e.getY() / 40;
    }

    @Test
    public void biomesNeverRepeatOnConsecutiveFloors() {
        assertTrue(Biome.values().length >= 6);
        for (int floor = 1; floor < 100; floor++) {
            assertNotEquals(Biome.forFloor(floor), Biome.forFloor(floor + 1));
        }
        assertEquals(Biome.KERKER, Biome.forFloor(1));
    }

    @Test(timeout = 240000)
    public void everyBiomeIsPlayableWithoutTouchingAHazard() {
        MainModel model = new MainModel();
        for (Biome biome : Biome.values()) {
            long floorSum = 0;
            long hazardSum = 0;
            for (int seed = 0; seed < 300; seed++) {
                for (int level : new int[]{2, 5}) {
                    String id = biome + " seed " + seed + " level " + level;
                    DungeonGenerator d = build(model, seed, level, biome);
                    char[][] map = model.map;
                    assertEquals(id, N, map.length);
                    assertEquals(id, N, map[0].length);
                    boolean[][] blocked = new boolean[N][N];
                    for (int i = 0; i < N; i++) {
                        assertTrue(id, map[0][i] == '*' && map[N - 1][i] == '*'
                                && map[i][0] == '*' && map[i][N - 1] == '*');
                    }
                    for (int y = 0; y < N; y++) {
                        for (int x = 0; x < N; x++) {
                            floorSum += map[y][x] != '*' ? 1 : 0;
                            if (d.terrainAt(x, y) != Terrain.NONE) {
                                assertEquals(id, biome.getHazard(), d.terrainAt(x, y));
                                blocked[y][x] = true;
                                hazardSum++;
                            }
                        }
                    }
                    int stairs = 0;
                    int keys = 0;
                    int merchants = 0;
                    int elites = 0;
                    int bosses = 0;
                    int bossChests = 0;
                    for (NPC e : model.getEntities()) {
                        if (e instanceof Door) {
                            continue;
                        }
                        assertTrue(id + " auf Wand", map[ty(e)][tx(e)] != '*');
                        assertEquals(id + " auf Gefahr " + e.getClass().getSimpleName(),
                                Terrain.NONE, d.terrainAt(tx(e), ty(e)));
                        stairs += e instanceof Stairs ? 1 : 0;
                        keys += e instanceof Key ? 1 : 0;
                        merchants += e instanceof Merchant ? 1 : 0;
                        bosses += e instanceof Boss ? 1 : 0;
                        bossChests += e instanceof BossChest ? 1 : 0;
                        elites += e instanceof Monster && !(e instanceof Boss)
                                && ((Monster) e).isElite() ? 1 : 0;
                        if (e instanceof Stairs || e instanceof Chest || e instanceof Merchant) {
                            blocked[ty(e)][tx(e)] = true;
                        }
                    }
                    assertEquals(id, 1, stairs);
                    assertEquals(id, 1, keys);
                    assertEquals(id, 1, merchants);
                    assertEquals(id, 1, elites);
                    assertEquals(id, level % 5 == 0 ? 1 : 0, bosses);
                    assertEquals(id, level % 5 == 0 ? 1 : 0, bossChests);

                    int[][] dist = LevelMetrics.distances(map, tx(model.getPlayer()),
                            ty(model.getPlayer()), blocked);
                    for (int y = 1; y < N - 1; y++) {
                        for (int x = 1; x < N - 1; x++) {
                            if (map[y][x] == '*') {
                                continue;
                            }
                            if (!blocked[y][x]) {
                                assertTrue(id + " abgeschnitten " + x + "," + y, dist[y][x] >= 0);
                            } else if (d.terrainAt(x, y) == Terrain.NONE) {
                                boolean reachable = false;
                                for (int[] s : LevelMetrics.DIRS) {
                                    reachable |= dist[y + s[1]][x + s[0]] >= 0;
                                }
                                assertTrue(id + " Objekt unerreichbar", reachable);
                            }
                        }
                    }
                }
            }
            System.out.println(biome + " Boden " + floorSum / 600 + " Gefahr " + hazardSum / 600);
            assertTrue(biome + " Boden " + floorSum / 600,
                    floorSum / 600 > 500 && floorSum / 600 < 950);
            if (biome.getHazard() != Terrain.NONE) {
                assertTrue(biome + " Gefahr " + hazardSum / 600, hazardSum / 600 >= 8);
            }
        }
    }

    /** Held neben einer Gefahr in einem freien 3er-Stück: Boden, Gefahr, Boden. */
    private static MainModel corridor(Biome biome) {
        MainModel model = new MainModel();
        for (long seed = 0; seed < 300; seed++) {
            model.setCurrentDungeonLevel(8);
            DungeonGenerator d = new DungeonGenerator(N, N, model, new Random(seed), biome);
            model.map = d.getMap();
            model.getEntities().clear();
            d.addEntities();
            set(model, "dungeon", d);
            model.getEntities().add(model.getPlayer());
            for (int y = 1; y < N - 1; y++) {
                for (int x = 1; x < N - 3; x++) {
                    if (model.map[y][x] == ' ' && model.map[y][x + 1] == ' '
                            && model.map[y][x + 2] == ' ' && d.terrainAt(x, y) == Terrain.NONE
                            && d.terrainAt(x + 1, y) == biome.getHazard()
                            && d.terrainAt(x + 2, y) == Terrain.NONE
                            && DevTools.teleport(model, x, y)) {
                        model.getPlayer().setOrientierung(MainModel.Richtung.RIGHT);
                        return model;
                    }
                }
            }
        }
        throw new AssertionError("keine Teststelle " + biome);
    }

    private static void set(Object target, String field, Object value) {
        try {
            java.lang.reflect.Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void ticks(MainModel model, int count) {
        for (int i = 0; i < count; i++) {
            set(model, "delta", 16_000_000L);
            model.getPlayer().doLogic(16_000_000L);
            model.getPlayer().move();
        }
    }

    private static int step(MainModel model) {
        set(model, "delta", 16_000_000L);
        model.getPlayer().setWalking(true);
        model.getPlayer().move();
        model.getPlayer().setWalking(false);
        int ticks = 0;
        while (model.getPlayer().getMovex() != 0) {
            model.getPlayer().move();
            ticks++;
        }
        return ticks;
    }

    @Test
    public void waterSlowsTheHero() {
        int wet = step(corridor(Biome.HALLEN));
        int dry = step(corridor(Biome.KATAKOMBEN));
        assertTrue(wet + " / " + dry, wet >= dry * 1.5);
    }

    @Test
    public void iceCarriesTheHeroOn() {
        MainModel model = corridor(Biome.EISGRUFT);
        int from = tx(model.getPlayer());
        step(model);
        assertEquals(from + 2, tx(model.getPlayer()));
    }

    @Test
    public void lavaHurtsAndRootsHold() {
        MainModel model = corridor(Biome.SCHMIEDE);
        int hp = model.getPlayer().getHp();
        step(model);
        ticks(model, 2);
        assertTrue(model.getPlayer().getHp() < hp);

        model = corridor(Biome.GARTEN);
        step(model);
        ticks(model, 1);
        int x = tx(model.getPlayer());
        step(model);
        assertEquals("festgehalten", x, tx(model.getPlayer()));
        ticks(model, 60);
        step(model);
        assertEquals(x + 1, tx(model.getPlayer()));
    }

    @Test
    public void spikesWarnBeforeTheyHurt() {
        assertEquals(Terrain.Spikes.IDLE, Terrain.spikes(0));
        assertEquals(Terrain.Spikes.WARN, Terrain.spikes(Terrain.SPIKE_IDLE));
        assertEquals(Terrain.Spikes.UP, Terrain.spikes(Terrain.SPIKE_IDLE + Terrain.SPIKE_WARN));
        MainModel model = corridor(Biome.KERKER);
        int hp = model.getPlayer().getHp();
        step(model);
        ticks(model, 100);
        assertEquals("Ruhe", hp, model.getPlayer().getHp());
        ticks(model, 140);
        assertTrue(model.getPlayer().getHp() < hp);
    }

    @Test
    public void cavesAreDark() {
        assertTrue(Biome.HOEHLEN.sightRadius() < Vision.RADIUS);
        assertEquals(Vision.RADIUS, Biome.KERKER.sightRadius());
    }
}
