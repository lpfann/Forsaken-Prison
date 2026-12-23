package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LightOcclusionTest {

    private static final int SIZE = 128;
    private static final float RADIUS = 4f;

    private static char[][] openMap(int w, int h) {
        char[][] map = new char[h][w];
        for (int y = 0; y < h; y++) {
            Arrays.fill(map[y], ' ');
        }
        return map;
    }

    /** Samplet die Maske an einem Tile-Offset relativ zum Ursprung (Welt-Tiles). */
    private static int alphaAt(byte[] mask, int size, float radius, float ox, float oy) {
        double half = size / 2.0;
        int px = (int) Math.round((ox / radius) * half + half - 0.5);
        int py = (int) Math.round((oy / radius) * half + half - 0.5);
        if (px < 0 || py < 0 || px >= size || py >= size) {
            return 0;
        }
        return mask[py * size + px] & 0xFF;
    }

    @Test
    public void openCorridorLitInOpenDirections() {
        char[][] map = openMap(15, 15);
        // Umlaufende Wand, Korridor nach Osten offen
        for (int i = 0; i < 15; i++) {
            map[1][i] = '*';
            map[13][i] = '*';
            map[i][1] = '*';
        }
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > 150);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 2.0f, 0f) > 90);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 3.0f, 0f) > 20);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > alphaAt(mask, SIZE, RADIUS, 2.0f, 0f));
    }

    @Test
    public void solidWallBlocksSampleBehindIt() {
        char[][] map = openMap(15, 15);
        // Einzelne 1-Tile-Wand östlich des Ursprungs
        map[7][9] = '*';
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        // Vor der Wand (Tile x=8) noch sichtbar
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > 180);
        // Hinter der Wand (Tile x=10) vollständig blockiert
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.0f, 0f));
    }

    @Test
    public void wallBlocksAlsoDiagonallyBehind() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        // (3.2, 0.8) liegt deutlich hinter der Wand (Strahl kreuzt Tile x=9)
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.2f, 0.8f));
    }

    @Test
    public void diagonalWallCornerDoesNotLeak() {
        char[][] map = openMap(15, 15);
        // Zwei diagonal aneinanderstoßende Wände; der Strahl nach (3,1) läuft
        // exakt durch die gemeinsame Ecke (Weltpunkt (9, 8) bei Ursprung 7.5,7.5).
        map[7][9] = '*';
        map[8][8] = '*';
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.0f, 1.0f));
    }

    @Test
    public void wallMountedOriginLightsAdjacentFloorButNotThroughFarSide() {
        char[][] map = openMap(15, 15);
        // Fackel-Ursprung sitzt auf einer Wandzelle (8,7); rechts Boden (9,7),
        // weiter rechts wieder Wand (10,7) und dahinter Boden (11,7).
        map[7][8] = '*';
        map[7][10] = '*';
        // Nur der Korridor rechts vom Ursprung ist frei.
        for (int y = 0; y < 15; y++) {
            if (y != 7) {
                map[y][8] = '*';
            }
        }
        map[5][8] = '*';
        byte[] mask = LightOcclusion.computeMask(map, 8.5f, 7.5f, RADIUS, SIZE);
        // Angrenzender Boden direkt rechts wird hell
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > 170);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.3f, 0f) > 100);
        // In der Ursprungszelle selbst sichtbar
        assertTrue(alphaAt(mask, SIZE, RADIUS, 0f, 0f) > 200);
        // Nicht durch die Wand auf die andere Seite (11,7)
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.0f, 0f));
    }

    @Test
    public void wallMountedOriginDoesNotLeakIntoNeighborWall() {
        char[][] map = openMap(15, 15);
        map[7][8] = '*';   // Ursprungswand
        map[7][9] = '*';   // angrenzende Wand
        map[7][10] = '*';  // dahinter
        map[7][11] = ' ';  // dahinter Boden
        byte[] mask = LightOcclusion.computeMask(map, 8.5f, 7.5f, RADIUS, SIZE);
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.0f, 0f));
    }

    @Test
    public void outsideRadiusIsZeroAndCenterIsBright() {
        char[][] map = openMap(15, 15);
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        assertEquals(0, mask[0] & 0xFF);
        assertEquals(0, mask[SIZE - 1] & 0xFF);
        assertEquals(0, mask[(SIZE - 1) * SIZE] & 0xFF);
        assertEquals(0, mask[(SIZE - 1) * SIZE + SIZE - 1] & 0xFF);
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 4.6f, 0f));
        int center = alphaAt(mask, SIZE, RADIUS, 0f, 0f);
        assertTrue("Zentrum soll nahe 255 sein, war " + center, center >= 240);
    }

    @Test
    public void radialFalloffIsMonotonic() {
        char[][] map = openMap(15, 15);
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        int prev = Integer.MAX_VALUE;
        for (float d = 0.25f; d < RADIUS; d += 0.5f) {
            int a = alphaAt(mask, SIZE, RADIUS, d, 0f);
            assertTrue("Falloff muss fallen: d=" + d + " a=" + a + " prev=" + prev, a <= prev);
            prev = a;
        }
        assertTrue(prev > 0);
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, RADIUS + 0.5f, 0f));
        assertTrue(LightOcclusion.radialFalloff(0.5, 4.0) > LightOcclusion.radialFalloff(2.0, 4.0));
        assertEquals(0.0, LightOcclusion.radialFalloff(4.0, 4.0), 0.0);
        assertEquals(0.0, LightOcclusion.radialFalloff(5.0, 4.0), 0.0);
    }

    @Test
    public void shadowEdgeHasIntermediatePenumbraAlpha() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        int litBefore = alphaAt(mask, SIZE, RADIUS, 1.5f, 0f);
        int intermediate = 0;
        // Horizontal über die Schattenkante hinter der Wand scannen.
        double half = SIZE / 2.0;
        int py = (int) Math.round(half - 0.5);
        for (int px = (int) Math.round(2.45 / RADIUS * half + half);
             px <= (int) Math.round(3.0 / RADIUS * half + half); px++) {
            int a = mask[py * SIZE + px] & 0xFF;
            if (a > 0 && a < litBefore) {
                intermediate++;
            }
        }
        assertTrue("Schattenkante braucht Zwischenwerte (Penumbra)", intermediate >= 3);
        assertTrue("Vor der Wand muss hell sein", litBefore > 150);
        // Deutlich hinter der Penumbra wieder 0.
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.0f, 0f));
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.4f, 0f));
    }

    @Test
    public void thickWallBlocksCompletelyBeyondPenumbra() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        map[7][10] = '*';
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.0f, 0f));
        assertEquals(0, alphaAt(mask, SIZE, RADIUS, 3.5f, 0f));
        // Die angestrahlte Wandfläche selbst darf noch Licht zeigen.
        assertTrue(alphaAt(mask, SIZE, RADIUS, 2.0f, 0f) > 0);
    }

    @Test
    public void deterministicOutput() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        map[8][9] = '*';
        byte[] a = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        byte[] b = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE);
        assertArrayEquals(a, b);
    }

    @Test
    public void nullEmptyAndDegenerateInputsAreSafe() {
        byte[] fromNull = LightOcclusion.computeMask(null, 3.5f, 3.5f, RADIUS, 32);
        assertEquals(32 * 32, fromNull.length);
        assertTrue((fromNull[16 * 32 + 15] & 0xFF) > 200);
        byte[] fromEmpty = LightOcclusion.computeMask(new char[0][], 3.5f, 3.5f, RADIUS, 32);
        assertArrayEquals(fromNull, fromEmpty);
        byte[] fromNullRows = LightOcclusion.computeMask(new char[][]{null, null}, 3.5f, 3.5f, 2f, 32);
        assertEquals(32 * 32, fromNullRows.length);
        assertTrue((fromNullRows[16 * 32 + 15] & 0xFF) > 0);

        assertEquals(0, LightOcclusion.computeMask(null, 0f, 0f, RADIUS, 0).length);
        assertEquals(0, LightOcclusion.computeMask(null, 0f, 0f, 0f, 16)[0] & 0xFF);
        assertEquals(0, LightOcclusion.computeMask(null, 0f, 0f, -1f, 16)[0] & 0xFF);
        assertEquals(0, LightOcclusion.computeMask(null, Float.NaN, 0f, RADIUS, 16)[0] & 0xFF);
    }
}
