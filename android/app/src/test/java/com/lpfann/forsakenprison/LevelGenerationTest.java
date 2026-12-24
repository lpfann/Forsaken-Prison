package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import Spiel.model.DungeonGenerator;
import Spiel.model.MainModel;
import Spiel.model.Room;
import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Door;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Stairs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Eigenschaften des Level-Generators über viele Seeds und Dungeonlevel. */
public class LevelGenerationTest {

    private static final int SEEDS = 500;
    private static final int N = MainModel.LEVEL_SIZE;

    /** Baut ein Level wie {@code MainModel.changeLevel}, aber mit festem Seed. */
    private static DungeonGenerator build(MainModel model, long seed, int level) {
        model.setCurrentDungeonLevel(level);
        DungeonGenerator dungeon = new DungeonGenerator(N, N, model, new Random(seed),
                Spiel.model.Biome.KERKER);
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

    private static boolean passage(char[][] map, int x, int y) {
        return DungeonDecor.isPassage(map, x, y);
    }

    private static void check(MainModel model, DungeonGenerator dungeon, String id) {
        char[][] map = model.map;
        for (int i = 0; i < N; i++) {
            assertTrue(id, map[0][i] == '*' && map[N - 1][i] == '*' && map[i][0] == '*' && map[i][N - 1] == '*');
        }
        int doors = 0;
        for (int y = 1; y < N - 1; y++) {
            for (int x = 1; x < N - 1; x++) {
                if (map[y][x] != 'D') {
                    continue;
                }
                doors++;
                boolean horizontal = map[y - 1][x] == '*' && map[y + 1][x] == '*'
                        && map[y][x - 1] != '*' && map[y][x + 1] != '*';
                boolean vertical = map[y][x - 1] == '*' && map[y][x + 1] == '*'
                        && map[y - 1][x] != '*' && map[y + 1][x] != '*';
                assertTrue(id + " Tür " + x + "," + y, horizontal || vertical);
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        assertTrue(id + " Türhaufen", (dx == 0 && dy == 0) || map[y + dy][x + dx] != 'D');
                    }
                }
            }
        }
        assertEquals(id, doors, dungeon.getDoors().size());
        for (Object o : dungeon.getDoors()) {
            Door door = (Door) o;
            assertEquals(id, 'D', map[ty(door)][tx(door)]);
        }

        boolean[][] blocked = new boolean[N][N];
        int stairs = 0;
        int keys = 0;
        for (NPC e : model.getEntities()) {
            if (e instanceof Door) {
                continue;
            }
            assertTrue(id + " auf Wand", map[ty(e)][tx(e)] != '*' && map[ty(e)][tx(e)] != 'D');
            if (e instanceof Stairs || e instanceof Chest) {
                assertFalse(id + " doppelt belegt", blocked[ty(e)][tx(e)]);
                blocked[ty(e)][tx(e)] = true;
            }
            if (e instanceof Stairs) {
                stairs++;
            }
            if (e instanceof Key) {
                keys++;
            }
            if (e instanceof Stairs || e instanceof Chest || e instanceof Key) {
                int x = tx(e);
                int y = ty(e);
                assertFalse(id + " im Durchgang", passage(map, x, y));
                for (int[] d : LevelMetrics.DIRS) {
                    assertTrue(id + " vor Tür", map[y + d[1]][x + d[0]] != 'D');
                }
            }
        }
        assertEquals(id, 1, stairs);
        assertEquals(id, 1, keys);

        // Ohne Treppe und Truhen bleibt jede übrige Bodenkachel erreichbar.
        int px = tx(model.getPlayer());
        int py = ty(model.getPlayer());
        int[][] dist = LevelMetrics.distances(map, px, py, blocked);
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                if (map[y][x] != '*' && !blocked[y][x]) {
                    assertTrue(id + " abgeschnitten " + x + "," + y, dist[y][x] >= 0);
                } else if (blocked[y][x]) {
                    boolean reachable = false;
                    for (int[] d : LevelMetrics.DIRS) {
                        reachable |= dist[y + d[1]][x + d[0]] >= 0;
                    }
                    assertTrue(id + " Objekt unerreichbar", reachable);
                }
            }
        }
    }

    @Test(timeout = 240000)
    public void everySeedAndLevelYieldsAValidPlayableDungeon() {
        MainModel model = new MainModel();
        long[] nanos = new long[SEEDS * 10];
        int n = 0;
        int withCorridors = 0;
        int startNearStairs = 0;
        double cycle = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            for (int level = 1; level <= 10; level++) {
                String id = "seed " + seed + " level " + level;
                long before = System.nanoTime();
                DungeonGenerator dungeon = build(model, seed * 31L + level, level);
                nanos[n++] = System.nanoTime() - before;
                check(model, dungeon, id);

                char[][] map = model.map;
                boolean[][] inRoom = new boolean[N][N];
                int floor = 0;
                for (Object o : dungeon.getRooms()) {
                    for (int[] t : LevelMetrics.interior(map, (Room) o)) {
                        inRoom[t[1]][t[0]] = true;
                    }
                }
                int corridor = 0;
                for (int y = 0; y < N; y++) {
                    for (int x = 0; x < N; x++) {
                        if (map[y][x] != '*' && map[y][x] != 'D') {
                            floor++;
                            if (!inRoom[y][x]) {
                                corridor++;
                            }
                        }
                    }
                }
                if (corridor >= 40) {
                    withCorridors++;
                }
                assertTrue(id + " zu wenig Boden: " + floor, floor > 560);
                assertTrue(id + " Räume", dungeon.getRooms().size() >= 8);

                int[][] fromStart = LevelMetrics.distances(map, tx(model.getPlayer()), ty(model.getPlayer()), null);
                int monsters = 0;
                for (NPC e : model.getEntities()) {
                    if (e instanceof Monster && !(e instanceof Spiel.model.Entities.Boss)) {
                        monsters++;
                        assertTrue(id + " Monster am Start", fromStart[ty(e)][tx(e)] > 7);
                    }
                    if (e instanceof Stairs && fromStart[ty(e)][tx(e)] < 12) {
                        startNearStairs++;
                    }
                }
                // Dichte wie 1.11.1: dort 38,6 (L1) bis 159 (L5) Monster auf ca. 1163 Kacheln.
                // Die Bosshalle (17x12) bleibt ohne gewöhnliche Monster.
                int hall = level % 5 == 0 ? 17 * 12 : 0;
                double expected = (floor - hall) * (0.0262 * level + 0.007);
                assertTrue(id + " Monster " + monsters + " / " + expected,
                        monsters >= 0.8 * expected && monsters <= expected + 1);

                if (level == 1) {
                    LevelMetrics.Stats stats = new LevelMetrics.Stats();
                    stats.add(model, dungeon, new Random(seed));
                    cycle += stats.onCycle;
                }
            }
        }
        Arrays.sort(nanos);
        System.out.printf("Generierung: Median %.2f ms, Max %.2f ms%n",
                nanos[n / 2] / 1e6, nanos[n - 1] / 1e6);
        assertTrue("Flure in fast allen Leveln: " + withCorridors, withCorridors >= 0.99 * n);
        assertTrue("Start nahe der Treppe: " + startNearStairs, startNearStairs <= n / 100);
        assertTrue("Räume auf Rundwegen: " + cycle / SEEDS, cycle / SEEDS > 0.6);
    }

    @Test
    public void shapesVaryBetweenAndWithinLevels() {
        MainModel model = new MainModel();
        for (int start = 0; start < 200; start += 20) {
            Set<String> shapes = new HashSet<>();
            int pillarTiles = 0;
            for (int i = 0; i < 20; i++) {
                DungeonGenerator dungeon = build(model, start + i, 1 + i % 10);
                shapes.addAll(dungeon.getRoomShapes());
                for (int y = 1; y < N - 1; y++) {
                    for (int x = 1; x < N - 1; x++) {
                        if (DungeonDecor.isPillar(model.map, x, y)) {
                            pillarTiles++;
                        }
                    }
                }
            }
            assertTrue("Formen: " + shapes, shapes.size() >= 7);
            assertTrue(shapes.contains("CELL"));
            assertTrue(pillarTiles > 0);
        }
    }

    @Test
    public void decorationFollowsTheNewLayouts() {
        char[][] map = new char[7][];
        String[] rows = {
            "*********",
            "*   *   *",
            "* * *   *",
            "*       *",
            "*   *   *",
            "*   *****",
            "*********",
        };
        for (int y = 0; y < rows.length; y++) {
            map[y] = rows[y].toCharArray();
        }
        assertTrue(DungeonDecor.isPillar(map, 2, 2));
        assertFalse(DungeonDecor.isPillar(map, 4, 1));
        assertEquals("Torbogen", 1, DungeonDecor.archway(map, 4, 3));
        assertEquals(0, DungeonDecor.archway(map, 2, 3));
        map[3][3] = 'm';
        assertEquals("Monster daneben ändert nichts", 1, DungeonDecor.archway(map, 4, 3));
        map[3][4] = 'D';
        assertEquals(0, DungeonDecor.archway(map, 4, 3));

        MainModel model = new MainModel();
        for (int seed = 0; seed < 100; seed++) {
            build(model, seed, 1 + seed % 10);
            for (DungeonProps.Prop p : DungeonProps.floorProps(model.map)) {
                assertFalse("Prop im Durchgang", passage(model.map, p.x, p.y));
            }
            for (int[] t : LightingLayout.torchTiles(model.map)) {
                assertFalse("Fackel auf Säule", DungeonDecor.isPillar(model.map, t[0], t[1]));
            }
        }
    }

    @Test
    public void sameSeedSameLevel() {
        MainModel model = new MainModel();
        String first = dumpOf(model, 4711, 4);
        assertEquals(first, dumpOf(model, 4711, 4));
        assertFalse(first.equals(dumpOf(model, 4712, 4)));
    }

    private static String dumpOf(MainModel model, long seed, int level) {
        build(model, seed, level);
        return LevelMetrics.dump(model);
    }

    @Test
    public void walkingDistancesAreFarShorterThanTheOldGenerator() {
        MainModel model = new MainModel();
        Random random = new Random(1);
        for (int level : new int[]{1, 3, 5, 10}) {
            LevelMetrics.Stats stats = new LevelMetrics.Stats();
            for (int seed = 0; seed < 300; seed++) {
                stats.add(model, build(model, seed, level), random);
            }
            System.out.println("level " + level + " " + stats);
            // 1.11.1: Raumabstand ca. 54, Treppe-Schlüssel ca. 51, 0 % auf Rundwegen.
            assertTrue(stats.roomDistance / stats.count < 40);
            // Auf Bossebenen liegt die Treppe in der Halle am Rand.
            assertTrue(stats.stairKeyDistance / stats.count < (level % 5 == 0 ? 46 : 40));
            assertTrue(stats.onCycle / stats.count > 0.6);
        }
    }

    @Test
    public void printSampleLevels() {
        MainModel model = new MainModel();
        for (int level : new int[]{1, 4, 8}) {
            build(model, 100 + level, level);
            System.out.println("--- Level " + level + " ---\n" + LevelMetrics.dump(model));
        }
    }

    @Test(timeout = 5000)
    public void placementTerminatesWithoutFreeTiles() {
        MainModel model = new MainModel();
        for (char[] row : model.map) {
            Arrays.fill(row, '*');
        }
        Probe probe = new Probe(model);
        LinkedList<NPC> none = new LinkedList<>();
        assertFalse(probe.setstartpositionWithNPCcheck(1, 1, 5, 5, none));
        assertFalse(probe.setstartpositionWithNPCcheck(1, 1, 0, -2, none));
        assertFalse(probe.setstartposition(1, 1, -1, 0));

        model.map[20][20] = ' ';
        // Bereich ohne Platz: Pflichtobjekte weichen auf freien Boden aus.
        assertFalse(probe.setstartpositionWithNPCcheck(1, 1, 5, 5, none));
        assertTrue(probe.setstartposition(1, 1, 5, 5));
        assertEquals(20, tx(probe));
        assertEquals(20, ty(probe));
    }

    @Test
    public void newSerialisedClassesKeepTheOldUids() {
        assertEquals(-4090967503601374543L,
                ObjectStreamClass.lookup(DungeonGenerator.class).getSerialVersionUID());
        assertEquals(-5673861457260237639L,
                ObjectStreamClass.lookup(Room.class).getSerialVersionUID());
        assertEquals(8341416463027212356L,
                ObjectStreamClass.lookup(Stairs.class).getSerialVersionUID());
    }

    /** Fixture, erzeugt mit den Klassen von 1.11.1 (f51609e), Level 2. */
    @Test(timeout = 20000)
    public void savesFromTheOldGeneratorLoadAndPlayOn() throws Exception {
        MainModel loaded;
        try (InputStream in = getClass().getResourceAsStream("/v1111-save.ser")) {
            assertNotNull(in);
            try (ObjectInputStream objects = new ObjectInputStream(in)) {
                loaded = (MainModel) objects.readObject();
            }
        }
        assertEquals(2, loaded.getCurrentDungeonLevel());
        assertEquals(77, loaded.getPlayer().getHp());
        assertEquals(9, loaded.getPlayer().getCoins());
        assertFalse(loaded.getDungeon().getRooms().isEmpty());
        assertTrue(loaded.getDungeon().getRoomShapes().isEmpty());

        assertEquals("alte Ebene behält ihre Größe", 40, loaded.map.length);
        loaded.setObserver(new ArrayList<Spiel.View.Observer>());
        for (int i = 0; i < 50; i++) {
            loaded.setLast(System.nanoTime() - 16_000_000L);
            loaded.computeDelta();
            loaded.runTick();
        }
        List<NPC> doors = new ArrayList<>();
        for (NPC e : loaded.getEntities()) {
            if (e instanceof Door) {
                doors.add(e);
            }
        }
        ((Door) doors.get(0)).use(loaded.getPlayer());

        loaded.changeLevel();
        assertEquals(3, loaded.getCurrentDungeonLevel());
        assertEquals("neue Ebene ist kleiner", N, loaded.map.length);
        check(loaded, loaded.getDungeon(), "nach altem Spielstand");
        loaded.runTick();
    }

    /** Minimales Objekt zum Prüfen der Platzierung. */
    private static final class Probe extends NPC {
        Probe(MainModel main) {
            super(0, 0, '?', main);
        }

        @Override
        public int getLevel() {
            return 1;
        }
    }
}
