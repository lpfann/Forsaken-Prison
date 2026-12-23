package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DungeonDecorTest {

    private static char[][] openMap(int w, int h) {
        char[][] map = new char[h][w];
        for (int y = 0; y < h; y++) {
            Arrays.fill(map[y], ' ');
        }
        return map;
    }

    private static char[][] walledRoom(int w, int h) {
        char[][] map = openMap(w, h);
        for (int x = 0; x < w; x++) {
            map[0][x] = '*';
            map[h - 1][x] = '*';
        }
        for (int y = 0; y < h; y++) {
            map[y][0] = '*';
            map[y][w - 1] = '*';
        }
        return map;
    }

    @Test
    public void helpersAreDeterministic() {
        char[][] map = walledRoom(40, 40);
        for (int y = 1; y < 39; y += 3) {
            for (int x = 1; x < 39; x += 3) {
                assertEquals(DungeonDecor.floorTint(x, y), DungeonDecor.floorTint(x, y));
                assertEquals(DungeonDecor.wallTint(x, y), DungeonDecor.wallTint(x, y));
                assertEquals(DungeonDecor.wallVariantCode(x, y), DungeonDecor.wallVariantCode(x, y));
                assertEquals(DungeonDecor.hasCrack(x, y), DungeonDecor.hasCrack(x, y));
                assertEquals(DungeonDecor.hasPuddle(x, y, map), DungeonDecor.hasPuddle(x, y, map));
                assertEquals(DungeonDecor.hasMoss(x, y, map), DungeonDecor.hasMoss(x, y, map));
                assertEquals(DungeonDecor.hasDebris(x, y, map), DungeonDecor.hasDebris(x, y, map));
                assertEquals(DungeonDecor.hasWallCrack(x, y), DungeonDecor.hasWallCrack(x, y));
                assertEquals(DungeonDecor.hasWallMoss(x, y), DungeonDecor.hasWallMoss(x, y));
                float h1 = DungeonDecor.hash01(x, y, 7);
                float h2 = DungeonDecor.hash01(x, y, 7);
                assertEquals(h1, h2, 0f);
                assertTrue(h1 >= 0f && h1 < 1f);
            }
        }
    }

    @Test
    public void tintAndVariantStayWithinBounds() {
        boolean anyLight = false;
        boolean anyDark = false;
        for (int y = 0; y < 60; y++) {
            for (int x = 0; x < 60; x++) {
                int ft = DungeonDecor.floorTint(x, y);
                assertTrue(ft >= -DungeonDecor.FLOOR_TINT_MAX && ft <= DungeonDecor.FLOOR_TINT_MAX);
                if (ft > 0) anyLight = true;
                if (ft < 0) anyDark = true;
                int wt = DungeonDecor.wallTint(x, y);
                assertTrue(wt >= -DungeonDecor.WALL_TINT_MAX && wt <= DungeonDecor.WALL_TINT_MAX);
                int wc = DungeonDecor.wallVariantCode(x, y);
                assertTrue(wc >= 0 && wc <= DungeonDecor.WALL_VARIANT_CODES);
            }
        }
        assertTrue("Boden-Tönung braucht helle und dunkle Varianten", anyLight && anyDark);
    }

    @Test
    public void floorFeatureSparsityOnOpenGrid() {
        char[][] map = openMap(100, 100);
        int cracks = 0;
        int puddles = 0;
        for (int y = 0; y < 100; y++) {
            for (int x = 0; x < 100; x++) {
                if (DungeonDecor.hasCrack(x, y)) cracks++;
                if (DungeonDecor.hasPuddle(x, y, map)) puddles++;
            }
        }
        double crackFrac = cracks / 10000.0;
        double puddleFrac = puddles / 10000.0;
        assertTrue("Risse ~12 %, war " + crackFrac, crackFrac > 0.08 && crackFrac < 0.16);
        assertTrue("Pfützen ~4 %, war " + puddleFrac, puddleFrac > 0.02 && puddleFrac < 0.07);
    }

    @Test
    public void wallAdjacentSparsity() {
        char[][] map = walledRoom(80, 80);
        int nearWall = 0;
        int moss = 0;
        int debris = 0;
        for (int y = 1; y < 79; y++) {
            for (int x = 1; x < 79; x++) {
                boolean adjacent = DungeonDecor.isWall(map, x, y - 1)
                        || DungeonDecor.isWall(map, x, y + 1)
                        || DungeonDecor.isWall(map, x - 1, y)
                        || DungeonDecor.isWall(map, x + 1, y);
                if (!adjacent) {
                    assertFalse(DungeonDecor.hasMoss(x, y, map));
                    assertFalse(DungeonDecor.hasDebris(x, y, map));
                    continue;
                }
                nearWall++;
                if (DungeonDecor.hasMoss(x, y, map)) moss++;
                if (DungeonDecor.hasDebris(x, y, map)) debris++;
            }
        }
        assertTrue(nearWall > 200);
        double mossFrac = moss / (double) nearWall;
        double debrisFrac = debris / (double) nearWall;
        assertTrue("Moos ~10 %, war " + mossFrac, mossFrac > 0.04 && mossFrac < 0.18);
        assertTrue("Geröll ~8 %, war " + debrisFrac, debrisFrac > 0.03 && debrisFrac < 0.15);
    }

    @Test
    public void wallFeatureSparsity() {
        char[][] map = walledRoom(80, 80);
        int walls = 0;
        int varied = 0;
        int cracks = 0;
        int moss = 0;
        for (int y = 0; y < 80; y++) {
            for (int x = 0; x < 80; x++) {
                if (!DungeonDecor.isWall(map, x, y)) continue;
                walls++;
                if (DungeonDecor.wallVariantCode(x, y) != 0) varied++;
                if (DungeonDecor.hasWallCrack(x, y)) cracks++;
                if (DungeonDecor.hasWallMoss(x, y)) moss++;
            }
        }
        assertTrue(walls > 200);
        double variedFrac = varied / (double) walls;
        double crackFrac = cracks / (double) walls;
        double mossFrac = moss / (double) walls;
        assertTrue("Wandvarianten ~18 %, war " + variedFrac, variedFrac > 0.08 && variedFrac < 0.30);
        assertTrue("Wandrisse ~10 %, war " + crackFrac, crackFrac > 0.04 && crackFrac < 0.18);
        assertTrue("Wandmoos ~10 %, war " + mossFrac, mossFrac > 0.04 && mossFrac < 0.18);
    }

    @Test
    public void puddleNeverOnWallOrAdjacentToDoor() {
        char[][] map = walledRoom(60, 60);
        // Ein paar Türen als Lücken in der Wand und in einer Innenwand
        map[0][20] = 'D';
        map[30][30] = 'D';
        for (int y = 25; y < 36; y++) {
            if (y != 30) map[y][30] = '*';
        }
        int puddles = 0;
        for (int y = 0; y < 60; y++) {
            for (int x = 0; x < 60; x++) {
                boolean p = DungeonDecor.hasPuddle(x, y, map);
                if (!p) continue;
                puddles++;
                assertEquals("Pfütze nur auf Boden", ' ', map[y][x]);
                assertFalse("Pfütze nicht neben Tür", map[y][x] == 'D'
                        || (y > 0 && map[y - 1][x] == 'D')
                        || (y < 59 && map[y + 1][x] == 'D')
                        || (x > 0 && map[y][x - 1] == 'D')
                        || (x < 59 && map[y][x + 1] == 'D'));
            }
        }
        assertTrue("Es sollte Pfützen geben", puddles > 0);
        // Wand-Tile selbst liefert nie eine Pfütze.
        assertFalse(DungeonDecor.hasPuddle(0, 0, map));
        assertFalse(DungeonDecor.hasPuddle(30 - 1, 25, map));
    }
}
