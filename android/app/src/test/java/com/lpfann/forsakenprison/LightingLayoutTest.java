package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LightingLayoutTest {

    /** 24x40 Karte: zwei Räume mit Flur und einer Tür an der Wand. */
    private static char[][] sampleMap() {
        int h = 24;
        int w = 40;
        char[][] map = new char[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                map[y][x] = '*';
            }
        }
        // Raum 1
        for (int y = 3; y <= 10; y++) {
            for (int x = 3; x <= 16; x++) {
                map[y][x] = ' ';
            }
        }
        // Raum 2
        for (int y = 13; y <= 20; y++) {
            for (int x = 22; x <= 36; x++) {
                map[y][x] = ' ';
            }
        }
        // Flur
        for (int x = 16; x <= 22; x++) {
            map[14][x] = ' ';
        }
        // Tür in der Wand zwischen Raum 1 und außen
        map[3][9] = 'D';
        return map;
    }

    @Test
    public void torchTilesAreDeterministic() {
        char[][] map = sampleMap();
        List<int[]> first = LightingLayout.torchTiles(map);
        List<int[]> second = LightingLayout.torchTiles(map);
        assertFalse("Map sollte Fackel-Kandidaten haben", first.isEmpty());
        assertEquals(first.size(), second.size());
        for (int i = 0; i < first.size(); i++) {
            assertEquals(first.get(i)[0], second.get(i)[0]);
            assertEquals(first.get(i)[1], second.get(i)[1]);
        }
    }

    @Test
    public void torchTilesAreSpacedWallTilesAdjacentToFloor() {
        char[][] map = sampleMap();
        List<int[]> torches = LightingLayout.torchTiles(map);
        assertTrue(torches.size() >= 3);
        for (int i = 0; i < torches.size(); i++) {
            int x = torches.get(i)[0];
            int y = torches.get(i)[1];
            assertEquals("Fackel muss auf Wand stehen", '*', map[y][x]);
            // 4-Nachbar Boden
            boolean floorAdjacent = (map[y - 1][x] == ' ') || (map[y + 1][x] == ' ')
                    || (map[y][x - 1] == ' ') || (map[y][x + 1] == ' ');
            assertTrue("Fackel muss an Boden grenzen", floorAdjacent);
            // Nicht auf/neben einer Tür
            assertFalse("Fackel darf nicht an Tür grenzen",
                    map[y][x] == 'D' || map[y - 1][x] == 'D' || map[y + 1][x] == 'D'
                            || map[y][x - 1] == 'D' || map[y][x + 1] == 'D');
            for (int j = i + 1; j < torches.size(); j++) {
                int dx = Math.abs(x - torches.get(j)[0]);
                int dy = Math.abs(y - torches.get(j)[1]);
                assertTrue("Fackeln zu dicht beieinander",
                        Math.max(dx, dy) >= LightingLayout.MIN_TORCH_DISTANCE);
            }
        }
    }

    @Test
    public void torchOnMapWithoutFloorIsEmpty() {
        char[][] map = new char[6][6];
        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                map[y][x] = '*';
            }
        }
        assertTrue(LightingLayout.torchTiles(map).isEmpty());
        assertTrue(LightingLayout.torchTiles(null).isEmpty());
    }

    @Test
    public void torchIsLitOnlyWhenAdjacentFloorIsExplored() {
        char[][] map = sampleMap();
        int tx = 2;
        int ty = 5; // Wand links neben Raum 1 (Boden bei 3,5)
        assertEquals('*', map[ty][tx]);
        assertEquals(' ', map[ty][tx + 1]);
        boolean[][] fog = new boolean[map.length][map[0].length];
        for (int y = 0; y < fog.length; y++) {
            for (int x = 0; x < fog[y].length; x++) {
                fog[y][x] = true;
            }
        }
        assertFalse("Unerforschte Fackel darf nicht leuchten",
                LightingLayout.isTorchLit(tx, ty, map, fog));
        fog[ty][tx + 1] = false;
        assertTrue("Erkundeter Boden neben Fackel muss sie aktivieren",
                LightingLayout.isTorchLit(tx, ty, map, fog));
    }

    @Test
    public void torchFlickerIsSubtleDeterministicAndAnimated() {
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (int t = 0; t < 2000; t += 7) {
            float v = LightingLayout.torchFlicker(4, 5, t);
            assertTrue("Flicker außerhalb ±12%: " + v, v >= 0.88f && v <= 1.12f);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        assertTrue("Fackel sollte sichtbar flackern", max - min > 0.02f);
        assertEquals(LightingLayout.torchFlicker(4, 5, 1234L),
                LightingLayout.torchFlicker(4, 5, 1234L), 0.00001f);
        // Zwei Tiles haben unterschiedliche Phase
        boolean differs = false;
        for (long t = 0; t < 1000; t += 25) {
            if (Math.abs(LightingLayout.torchFlicker(4, 5, t)
                    - LightingLayout.torchFlicker(9, 7, t)) > 0.01f) {
                differs = true;
                break;
            }
        }
        assertTrue("Fackeln sollten phasenversetzt flackern", differs);
    }

    @Test
    public void playerPulseStaysInSubtleRange() {
        for (long t = 0; t < 4000; t += 13) {
            float v = LightingLayout.playerPulse(t);
            assertTrue("Pulse außerhalb ±5%: " + v, v >= 0.95f && v <= 1.05f);
        }
    }

    @Test
    public void lowHpPulseStaysBetweenZeroAndOneAndAnimates() {
        float min = Float.MAX_VALUE;
        float max = Float.MIN_VALUE;
        for (long t = 0; t < 4000; t += 13) {
            float v = LightingLayout.lowHpPulse(t);
            assertTrue("Puls außerhalb 0..1: " + v, v >= 0f && v <= 1f);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        assertTrue(min < 0.05f);
        assertTrue(max > 0.95f);
        assertTrue(LightingLayout.lowHpPulse(0L) != LightingLayout.lowHpPulse(310L));
    }

    @Test
    public void flameFrameCyclesThroughFourFramesAtEightFps() {
        assertEquals(0, LightingLayout.flameFrame(0L, 8f));
        assertEquals(0, LightingLayout.flameFrame(120L, 8f));
        assertEquals(1, LightingLayout.flameFrame(125L, 8f));
        assertEquals(2, LightingLayout.flameFrame(250L, 8f));
        assertEquals(3, LightingLayout.flameFrame(375L, 8f));
        assertEquals(0, LightingLayout.flameFrame(500L, 8f));
        for (int i = 0; i < 4; i++) {
            int frame = LightingLayout.flameFrame(i * 125L + 1L, 8f);
            assertTrue(frame >= 0 && frame < LightingLayout.FLAME_FRAMES);
        }
    }
}
