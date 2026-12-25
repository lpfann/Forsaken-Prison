package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class DungeonPropsTest {

    /**
     * Synthetische 40x40-Karte mit vier 19x19-Räumen, Trennwänden,
     * Außenwänden und vier Türen in den Trennwänden.
     */
    private static char[][] syntheticMap() {
        int w = 40;
        int h = 40;
        char[][] map = new char[h][w];
        for (char[] row : map) {
            Arrays.fill(row, ' ');
        }
        for (int x = 0; x < w; x++) {
            map[0][x] = '*';
            map[h - 1][x] = '*';
        }
        for (int y = 0; y < h; y++) {
            map[y][0] = '*';
            map[y][w - 1] = '*';
        }
        for (int x = 1; x < w - 1; x++) {
            map[20][x] = '*';
        }
        for (int y = 1; y < h - 1; y++) {
            map[y][20] = '*';
        }
        map[20][10] = 'D';
        map[20][30] = 'D';
        map[10][20] = 'D';
        map[30][20] = 'D';
        return map;
    }

    private static boolean nearDoor(char[][] map, int x, int y) {
        return tile(map, x, y) == 'D'
                || tile(map, x, y - 1) == 'D' || tile(map, x, y + 1) == 'D'
                || tile(map, x - 1, y) == 'D' || tile(map, x + 1, y) == 'D';
    }

    private static boolean adjacentWall(char[][] map, int x, int y) {
        return tile(map, x, y - 1) == '*' || tile(map, x, y + 1) == '*'
                || tile(map, x - 1, y) == '*' || tile(map, x + 1, y) == '*';
    }

    private static boolean adjacentFloor(char[][] map, int x, int y) {
        return tile(map, x, y - 1) == ' ' || tile(map, x, y + 1) == ' '
                || tile(map, x - 1, y) == ' ' || tile(map, x + 1, y) == ' ';
    }

    private static char tile(char[][] map, int x, int y) {
        if (map == null || y < 0 || y >= map.length || map[y] == null
                || x < 0 || x >= map[y].length) {
            return '\0';
        }
        return map[y][x];
    }

    private static long key(int x, int y) {
        return ((long) y << 32) ^ (x & 0xFFFFFFFFL);
    }

    @Test
    public void floorPropsAreDeterministicAndValid() {
        char[][] map = syntheticMap();
        List<DungeonProps.Prop> first = DungeonProps.floorProps(map);
        List<DungeonProps.Prop> second = DungeonProps.floorProps(map);
        assertEquals(first.size(), second.size());
        assertTrue("Es sollten reichlich Boden-Props platziert werden",
                first.size() >= 15);
        Set<Long> seen = new HashSet<>();
        Set<Integer> frames = new HashSet<>();
        for (int i = 0; i < first.size(); i++) {
            DungeonProps.Prop a = first.get(i);
            DungeonProps.Prop b = second.get(i);
            assertEquals(a.x, b.x);
            assertEquals(a.y, b.y);
            assertEquals(a.frame, b.frame);
            assertEquals("Nur Boden-Tiles", ' ', map[a.y][a.x]);
            assertTrue("Muss an eine Wand grenzen", adjacentWall(map, a.x, a.y));
            assertFalse("Nicht neben Türen", nearDoor(map, a.x, a.y));
            assertTrue("Gueltiger Boden-Frame",
                    a.frame >= DungeonProps.FLOOR_FIRST && a.frame <= DungeonProps.FLOOR_LAST);
            assertFalse(a.isWallProp());
            assertTrue("Keine doppelten Koordinaten", seen.add(key(a.x, a.y)));
            frames.add(a.frame);
            for (int j = i + 1; j < first.size(); j++) {
                DungeonProps.Prop c = first.get(j);
                int dist = Math.max(Math.abs(a.x - c.x), Math.abs(a.y - c.y));
                assertTrue("Boden-Props muessen Abstand >= "
                                + DungeonProps.FLOOR_MIN_SPACING + " haben",
                        dist >= DungeonProps.FLOOR_MIN_SPACING);
            }
        }
        assertTrue("Mehrere Prop-Arten fuer Abwechslung", frames.size() >= 3);
    }

    @Test
    public void wallPropsAreDeterministicAndValid() {
        char[][] map = syntheticMap();
        List<int[]> torches = LightingLayout.torchTiles(map);
        List<DungeonProps.Prop> first = DungeonProps.wallProps(map);
        List<DungeonProps.Prop> second = DungeonProps.wallProps(map, torches);
        assertEquals(first.size(), second.size());
        assertTrue("Es sollten sichtbare Wand-Props geben", first.size() >= 8);
        Set<Long> torchKeys = new HashSet<>();
        for (int[] t : torches) {
            torchKeys.add(key(t[0], t[1]));
        }
        Set<Long> seen = new HashSet<>();
        Set<Integer> frames = new HashSet<>();
        for (int i = 0; i < first.size(); i++) {
            DungeonProps.Prop a = first.get(i);
            DungeonProps.Prop b = second.get(i);
            assertEquals(a.x, b.x);
            assertEquals(a.y, b.y);
            assertEquals(a.frame, b.frame);
            assertEquals("Nur Wand-Tiles", '*', map[a.y][a.x]);
            assertTrue("Muss an Boden grenzen", adjacentFloor(map, a.x, a.y));
            assertFalse("Nicht neben Türen", nearDoor(map, a.x, a.y));
            assertFalse("Fackel-Tile bleibt frei", torchKeys.contains(key(a.x, a.y)));
            assertTrue("Gueltiger Wand-Frame",
                    a.frame >= DungeonProps.WALL_FIRST && a.frame <= DungeonProps.WALL_LAST);
            assertTrue(a.isWallProp());
            assertTrue("Keine doppelten Koordinaten", seen.add(key(a.x, a.y)));
            frames.add(a.frame);
        }
        assertTrue("Mehrere Wand-Prop-Arten", frames.size() >= 3);
    }

    @Test
    public void densityStaysWithinBoundsOnSyntheticRooms() {
        char[][] map = syntheticMap();
        int eligibleFloor = 0;
        int eligibleWall = 0;
        for (int y = 0; y < map.length; y++) {
            for (int x = 0; x < map[y].length; x++) {
                if (map[y][x] == ' ' && adjacentWall(map, x, y) && !nearDoor(map, x, y)) {
                    eligibleFloor++;
                } else if (map[y][x] == '*' && adjacentFloor(map, x, y)
                        && !nearDoor(map, x, y)) {
                    eligibleWall++;
                }
            }
        }
        List<int[]> torches = LightingLayout.torchTiles(map);
        int wallCandidates = 0;
        for (int y = 0; y < map.length; y++) {
            for (int x = 0; x < map[y].length; x++) {
                if (map[y][x] != '*' || !adjacentFloor(map, x, y) || nearDoor(map, x, y)) {
                    continue;
                }
                boolean isTorch = false;
                for (int[] t : torches) {
                    if (t[0] == x && t[1] == y) {
                        isTorch = true;
                        break;
                    }
                }
                if (!isTorch) {
                    wallCandidates++;
                }
            }
        }
        int floorCount = DungeonProps.floorProps(map).size();
        int wallCount = DungeonProps.wallProps(map).size();
        assertTrue("Genug Boden-Kandidaten", eligibleFloor > 150);
        assertTrue("Genug Wand-Kandidaten", wallCandidates > 80);
        double floorRatio = floorCount / (double) eligibleFloor;
        double wallRatio = wallCount / (double) wallCandidates;
        assertTrue("Boden-Prop-Dichte zu niedrig: " + floorRatio,
                floorRatio >= 0.10d);
        assertTrue("Boden-Prop-Dichte zu hoch: " + floorRatio,
                floorRatio <= 0.22d);
        assertTrue("Wand-Prop-Dichte zu niedrig: " + wallRatio,
                wallRatio >= 0.08d);
        assertTrue("Wand-Prop-Dichte zu hoch: " + wallRatio,
                wallRatio <= 0.20d);
        assertTrue("Plenty Boden-Props: " + floorCount, floorCount >= 20);
        assertTrue("Plenty Wand-Props: " + wallCount, wallCount >= 8);
    }

    @Test
    public void occupiedEntityTilesAndDoorNeighboursStayClear() {
        char[][] map = syntheticMap();
        // Entity-Icons auf wandnahen Boden-Tiles platzieren.
        char[] icons = {'P', 'M', 'O', 'S', 'T', 'C', 'K', 'Z', 'H'};
        int index = 0;
        int placed = 0;
        for (int y = 1; y < map.length - 1 && placed < icons.length; y++) {
            for (int x = 1; x < map[y].length - 1 && placed < icons.length; x++) {
                if (map[y][x] == ' ' && adjacentWall(map, x, y) && !nearDoor(map, x, y)) {
                    map[y][x] = icons[index++ % icons.length];
                    placed++;
                }
            }
        }
        List<DungeonProps.Prop> props = DungeonProps.floorProps(map);
        for (DungeonProps.Prop p : props) {
            assertEquals("Kein Prop auf Entity-Icon", ' ', map[p.y][p.x]);
            assertFalse("Kein Prop auf Tür-Nachbar", nearDoor(map, p.x, p.y));
        }
        // Direkt neben der Tür (Boden bei 20,11 neben Tür 20,10) bleibt frei.
        for (DungeonProps.Prop p : props) {
            assertFalse(p.x == 11 && p.y == 20);
        }
    }

    @Test
    public void suppliedTorchTilesAreExcludedFromWallProps() {
        char[][] map = syntheticMap();
        List<DungeonProps.Prop> baseline = DungeonProps.wallProps(map);
        assertFalse(baseline.isEmpty());
        DungeonProps.Prop chosen = baseline.get(0);
        List<int[]> torches = new ArrayList<>();
        for (int[] t : LightingLayout.torchTiles(map)) {
            torches.add(t);
        }
        torches.add(new int[]{chosen.x, chosen.y});
        List<DungeonProps.Prop> without = DungeonProps.wallProps(map, torches);
        for (DungeonProps.Prop p : without) {
            assertFalse("Gelieferte Fackel muss Wand-Prop ausschliessen",
                    p.x == chosen.x && p.y == chosen.y);
        }
        assertEquals(baseline.size() - 1, without.size());
    }

    @Test
    public void nullAndEmptyMapsReturnEmptyLists() {
        assertNotNull(DungeonProps.floorProps(null));
        assertTrue(DungeonProps.floorProps(null).isEmpty());
        assertTrue(DungeonProps.wallProps(null).isEmpty());
        assertTrue(DungeonProps.wallProps(null, null).isEmpty());
        assertTrue(DungeonProps.floorProps(new char[0][0]).isEmpty());
        char[][] allWalls = new char[6][6];
        for (char[] row : allWalls) {
            Arrays.fill(row, '*');
        }
        assertTrue(DungeonProps.floorProps(allWalls).isEmpty());
        assertTrue(DungeonProps.wallProps(allWalls).isEmpty());
    }

    @Test
    public void crateFrameIsNeverUsedInFloorPoolsOrPlaced() {
        assertTrue("CRATE bleibt als Sheet-Frame definiert", DungeonProps.CRATE >= 0);
        assertTrue("Strohmatratze bleibt im Pool", DungeonProps.isFloorFrameUsed(DungeonProps.STRAW_BED));
        assertTrue(DungeonProps.isFloorFrameUsed(DungeonProps.BARREL));
        assertTrue(DungeonProps.isFloorFrameUsed(DungeonProps.SACK));
        assertFalse("CRATE darf in keinem Boden-Pool mehr vorkommen",
                DungeonProps.isFloorFrameUsed(DungeonProps.CRATE));
        char[][] map = syntheticMap();
        for (DungeonProps.Prop p : DungeonProps.floorProps(map)) {
            assertFalse("CRATE-Frame (Kisten-Optik) darf nicht platziert werden",
                    p.frame == DungeonProps.CRATE);
        }
        for (DungeonProps.Prop p : DungeonProps.wallProps(map)) {
            assertFalse(p.frame == DungeonProps.CRATE);
        }
    }

    @Test
    public void hashValuesAreStableAndInRange() {
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 10; x++) {
                long h1 = DungeonProps.tileHash(x, y, 7);
                long h2 = DungeonProps.tileHash(x, y, 7);
                assertEquals(h1, h2);
                float v = DungeonProps.hash01(x, y, 7);
                assertEquals(v, DungeonProps.hash01(x, y, 7), 0f);
                assertTrue(v >= 0f && v < 1f);
                if (x != 0 || y != 0) {
                    assertTrue("Hash soll Koordinaten unterscheiden",
                            DungeonProps.tileHash(x, y, 7) != DungeonProps.tileHash(0, 0, 7));
                }
            }
        }
    }
}
