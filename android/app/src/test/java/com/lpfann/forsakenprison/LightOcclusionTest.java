package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LightOcclusionTest {

    private static final int SIZE = 128;
    private static final float RADIUS = 4f;
    /** Weiche Schattenstärke wie Fackel/Spieler in GameView. */
    private static final double SOFT = 0.65;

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
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > 150);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 2.0f, 0f) > 90);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 3.0f, 0f) > 20);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > alphaAt(mask, SIZE, RADIUS, 2.0f, 0f));
    }

    @Test
    public void solidWallSoftensBehindIntoFaintResidualNotBlack() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        byte[] open = LightOcclusion.computeMask(null, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        // Vor der Wand (Tile x=8) noch hell
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > 170);
        int openAt3 = alphaAt(open, SIZE, RADIUS, 3.0f, 0f);
        int behind = alphaAt(mask, SIZE, RADIUS, 3.0f, 0f);
        assertTrue("Hinter der Wand bleibt ein schwacher Rest, war " + behind, behind > 0);
        assertTrue("Rest muss deutlich unter offenem Licht liegen: behind=" + behind
                + " open=" + openAt3, behind < openAt3 * 0.55);
    }

    @Test
    public void wallBlocksAlsoDiagonallyBehind() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        byte[] open = LightOcclusion.computeMask(null, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        // (3.2, 0.8) liegt deutlich hinter der Wand (Strahl kreuzt Tile x=9)
        int behind = alphaAt(mask, SIZE, RADIUS, 3.2f, 0.8f);
        int openAt = alphaAt(open, SIZE, RADIUS, 3.2f, 0.8f);
        assertTrue("Diagonaler Rest muss vorhanden sein, war " + behind, behind > 0);
        assertTrue("Diagonal deutlich dunkler als offen: behind=" + behind
                + " open=" + openAt, behind < openAt * 0.55);
    }

    @Test
    public void diagonalWallCornerDoesNotLeak() {
        char[][] map = openMap(15, 15);
        // Zwei diagonal aneinanderstoßende Wände; der Strahl nach (3,1) läuft
        // exakt durch die gemeinsame Ecke (Weltpunkt (9, 8) bei Ursprung 7.5,7.5).
        map[7][9] = '*';
        map[8][8] = '*';
        byte[] open = LightOcclusion.computeMask(null, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        int corner = alphaAt(mask, SIZE, RADIUS, 3.0f, 1.0f);
        int openAt = alphaAt(open, SIZE, RADIUS, 3.0f, 1.0f);
        assertTrue("Kein Leck durch die Ecke: corner=" + corner + " open=" + openAt,
                corner < openAt * 0.55);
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
        byte[] open = LightOcclusion.computeMask(null, 8.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] mask = LightOcclusion.computeMask(map, 8.5f, 7.5f, RADIUS, SIZE, SOFT);
        // Angrenzender Boden direkt rechts wird hell
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.0f, 0f) > 170);
        assertTrue(alphaAt(mask, SIZE, RADIUS, 1.3f, 0f) > 100);
        // In der Ursprungszelle selbst sichtbar
        assertTrue(alphaAt(mask, SIZE, RADIUS, 0f, 0f) > 200);
        // Auf der anderen Seite der Wand nur schwacher Rest, kein volles Licht.
        int behind = alphaAt(mask, SIZE, RADIUS, 3.0f, 0f);
        int openAt = alphaAt(open, SIZE, RADIUS, 3.0f, 0f);
        assertTrue("Hinter der Wand nur Rest, war " + behind, behind > 0 && behind < openAt * 0.55);
    }

    @Test
    public void wallMountedOriginDoesNotLeakIntoNeighborWall() {
        char[][] map = openMap(15, 15);
        map[7][8] = '*';   // Ursprungswand
        map[7][9] = '*';   // angrenzende Wand
        map[7][10] = '*';  // dahinter
        map[7][11] = ' ';  // dahinter Boden
        byte[] open = LightOcclusion.computeMask(null, 8.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] mask = LightOcclusion.computeMask(map, 8.5f, 7.5f, RADIUS, SIZE, SOFT);
        int behind = alphaAt(mask, SIZE, RADIUS, 3.0f, 0f);
        int openAt = alphaAt(open, SIZE, RADIUS, 3.0f, 0f);
        assertTrue("Hinter zwei Wänden nur Rest: behind=" + behind + " open=" + openAt,
                behind > 0 && behind < openAt * 0.55);
    }

    @Test
    public void outsideRadiusIsZeroAndCenterIsBright() {
        char[][] map = openMap(15, 15);
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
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
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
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
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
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
        // Hinter der Wand weicher Rest, deutlich dunkler als davor.
        int behind = alphaAt(mask, SIZE, RADIUS, 3.0f, 0f);
        assertTrue("Rest hinter Wand erwartet, war " + behind, behind > 0);
        assertTrue("Hinter Wand muss dunkler als davor sein", behind < litBefore * 0.55);
    }

    @Test
    public void thickWallBlocksMuchStrongerThanSoftSingleWall() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        map[7][10] = '*';
        byte[] open = LightOcclusion.computeMask(null, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        int behind = alphaAt(mask, SIZE, RADIUS, 3.5f, 0f);
        int openAt = alphaAt(open, SIZE, RADIUS, 3.5f, 0f);
        assertTrue("Rest hinter dicker Wand, war " + behind, behind > 0);
        assertTrue("Dicke Wand deutlich dunkler: behind=" + behind + " open=" + openAt,
                behind < openAt * 0.55);
        // Die angestrahlte Wandfläche selbst darf noch Licht zeigen.
        assertTrue(alphaAt(mask, SIZE, RADIUS, 2.0f, 0f) > 0);
    }

    @Test
    public void occlusionStrengthZeroIsPureRadial() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        byte[] open = LightOcclusion.computeMask(null, 7.5f, 7.5f, RADIUS, SIZE, 0.0);
        byte[] noShadow = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, 0.0);
        assertArrayEquals("Stärke 0 entspricht reinem Radiallicht", open, noShadow);
        assertTrue(alphaAt(noShadow, SIZE, RADIUS, 3.0f, 0f) > 0);
    }

    @Test
    public void occlusionStrengthIsMonotonicBehindWall() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        int previous = Integer.MAX_VALUE;
        double[] strengths = {0.0, 0.25, 0.5, 0.75, 1.0};
        for (double strength : strengths) {
            byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, strength);
            int behind = alphaAt(mask, SIZE, RADIUS, 3.0f, 0f);
            assertTrue("Schatten darf mit Stärke nicht heller werden: strength=" + strength
                    + " a=" + behind + " prev=" + previous, behind <= previous);
            previous = behind;
        }
        byte[] none = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, 0.0);
        byte[] soft = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] full = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, 1.0);
        int aNone = alphaAt(none, SIZE, RADIUS, 3.0f, 0f);
        int aSoft = alphaAt(soft, SIZE, RADIUS, 3.0f, 0f);
        int aFull = alphaAt(full, SIZE, RADIUS, 3.0f, 0f);
        assertTrue("Stärke 0 heller als weich: " + aNone + " > " + aSoft, aNone > aSoft);
        assertTrue("Volle Stärke dunkler als weich: " + aSoft + " > " + aFull, aSoft > aFull);
    }

    @Test
    public void occlusionStrengthIsClamped() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        byte[] full = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, 1.0);
        byte[] over = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, 5.0);
        assertArrayEquals(full, over);
        byte[] none = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, 0.0);
        byte[] under = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, -2.0);
        assertArrayEquals(none, under);
    }

    @Test
    public void deterministicOutput() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        map[8][9] = '*';
        byte[] a = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
        byte[] b = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, SOFT);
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
