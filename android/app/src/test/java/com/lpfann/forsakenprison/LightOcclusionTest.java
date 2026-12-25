package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LightOcclusionTest {

    private static final int SIZE = 128;
    private static final float RADIUS = 4f;
    /** Weiche Schattenstärke wie Spieler/Fackel in GameView. */
    private static final double PLAYER = 0.91;
    private static final double TORCH = 0.95;
    private static final double SOFT = PLAYER;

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
    public void onlyWallsAndClosedDoorsAreOccluders() {
        assertTrue(LightOcclusion.isOccluder('*'));
        assertTrue(LightOcclusion.isOccluder('D'));
        assertTrue(!LightOcclusion.isOccluder(' '));
        assertTrue(!LightOcclusion.isOccluder('P'));
        assertTrue(!LightOcclusion.isOccluder('M'));
        assertTrue(!LightOcclusion.isOccluder('C'));
        assertTrue(!LightOcclusion.isOccluder('K'));
        assertTrue(!LightOcclusion.isOccluder('H'));
        assertTrue(!LightOcclusion.isOccluder('c'));
        assertTrue(!LightOcclusion.isOccluder('$'));
    }

    @Test
    public void entityIconsBetweenLightAndTargetDoNotBlock() {
        char[][] openMap = openMap(15, 15);
        byte[] open = LightOcclusion.computeMask(openMap, 7.5f, 7.5f, RADIUS, SIZE, TORCH);
        char[][] withEntities = openMap(15, 15);
        withEntities[7][8] = 'P';
        withEntities[7][9] = 'M';
        withEntities[7][10] = 'C';
        withEntities[7][11] = 'K';
        withEntities[7][12] = 'H';
        byte[] entity = LightOcclusion.computeMask(withEntities, 7.5f, 7.5f, RADIUS, SIZE, TORCH);
        assertArrayEquals("Entity-Icons dürfen Licht nicht blockieren", open, entity);
        assertTrue(alphaAt(entity, SIZE, RADIUS, 3.0f, 0f) > 0);
    }

    @Test
    public void closedDoorBlocksLikeWallAndOpenDoorPasses() {
        char[][] openMap = openMap(15, 15);
        byte[] open = LightOcclusion.computeMask(openMap, 7.5f, 7.5f, RADIUS, SIZE, TORCH);
        char[][] wallMap = openMap(15, 15);
        wallMap[7][9] = '*';
        char[][] doorMap = openMap(15, 15);
        doorMap[7][9] = 'D';
        byte[] wall = LightOcclusion.computeMask(wallMap, 7.5f, 7.5f, RADIUS, SIZE, TORCH);
        byte[] door = LightOcclusion.computeMask(doorMap, 7.5f, 7.5f, RADIUS, SIZE, TORCH);
        assertArrayEquals("Geschlossene Tür blockiert wie Wand", wall, door);
        int openBehind = alphaAt(open, SIZE, RADIUS, 3.0f, 0f);
        int doorBehind = alphaAt(door, SIZE, RADIUS, 3.0f, 0f);
        assertTrue("Tür muss Licht blockieren: door=" + doorBehind + " open=" + openBehind,
                doorBehind < openBehind * 0.2);

        doorMap[7][9] = ' ';
        byte[] opened = LightOcclusion.computeMask(doorMap, 7.5f, 7.5f, RADIUS, SIZE, TORCH);
        assertArrayEquals("Offene Tür lässt Licht wieder voll durch", open, opened);
        assertEquals(openBehind, alphaAt(opened, SIZE, RADIUS, 3.0f, 0f));
    }

    @Test
    public void nearBlockingStrengthsLeaveOnlyTinyResidualBehindWall() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        double[] strengths = {PLAYER, TORCH, 1.0};
        for (double strength : strengths) {
            byte[] open = LightOcclusion.computeMask(null, 7.5f, 7.5f, RADIUS, SIZE, strength);
            byte[] mask = LightOcclusion.computeMask(map, 7.5f, 7.5f, RADIUS, SIZE, strength);
            int behind = alphaAt(mask, SIZE, RADIUS, 3.0f, 0f);
            int openAt = alphaAt(open, SIZE, RADIUS, 3.0f, 0f);
            assertTrue("Rest hinter Wand nahe null: strength=" + strength
                            + " behind=" + behind + " open=" + openAt,
                    behind >= 0 && behind < openAt * 0.2);
        }
    }

    @Test
    public void occluderSignatureTracksWallsAndDoorsButIgnoresEntityIcons() {
        char[][] a = openMap(15, 15);
        a[7][9] = '*';
        a[7][10] = 'D';
        char[][] b = openMap(15, 15);
        b[7][9] = '*';
        b[7][10] = 'D';
        long sig = LightOcclusion.occluderSignature(a);
        assertEquals(sig, LightOcclusion.occluderSignature(b));

        // Entity-Icons und Boden ändern die Signatur nicht.
        b[7][8] = 'P';
        b[7][11] = 'M';
        b[8][9] = 'C';
        b[6][9] = 'H';
        assertEquals(sig, LightOcclusion.occluderSignature(b));

        // Tür öffnen/schließen und Wandänderungen ändern die Signatur.
        char[][] doorClosed = openMap(15, 15);
        doorClosed[7][9] = 'D';
        char[][] doorOpen = openMap(15, 15);
        doorOpen[7][9] = ' ';
        assertTrue(LightOcclusion.occluderSignature(doorClosed)
                != LightOcclusion.occluderSignature(doorOpen));
        char[][] wall = openMap(15, 15);
        wall[7][9] = '*';
        assertTrue(LightOcclusion.occluderSignature(wall)
                != LightOcclusion.occluderSignature(doorOpen));
        assertTrue(LightOcclusion.occluderSignature(wall)
                != LightOcclusion.occluderSignature(doorClosed));

        // Dimensionen gehen ein.
        char[][] bigger = openMap(16, 15);
        assertTrue(LightOcclusion.occluderSignature(bigger)
                != LightOcclusion.occluderSignature(openMap(15, 15)));
    }

    @Test
    public void heroConeCombinesBaseCircleAndExtendsAhead() {
        char[][] map = openMap(15, 15);
        float base = 5.0f;
        float coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        float halfAngle = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        byte[] right = LightOcclusion.computeHeroMask(map, 7.5f, 7.5f,
                base, coneR, halfAngle, 1f, 0f, 0.9f, SIZE, 0.91);
        byte[] left = LightOcclusion.computeHeroMask(map, 7.5f, 7.5f,
                base, coneR, halfAngle, -1f, 0f, 0.9f, SIZE, 0.91);
        int center = alphaAt(right, SIZE, coneR, 0f, 0f);
        int behindBase = alphaAt(right, SIZE, coneR, -4f, 0f);
        int behindFar = alphaAt(right, SIZE, coneR, -7f, 0f);
        int sideFar = alphaAt(right, SIZE, coneR, 0f, 7f);
        int coneFar = alphaAt(right, SIZE, coneR, 5.8f, 0f);
        int coneNear = alphaAt(right, SIZE, coneR, 3f, 0f);
        int coneAtCutoff = alphaAt(right, SIZE, coneR, 7f, 0f);
        int outsideLateral = alphaAt(right, SIZE, coneR, 3f, 4.5f);
        assertTrue("Zentrum hell: " + center, center >= 220);
        assertTrue("Gedaempftes Basislicht bleibt hinter dem Spieler: " + behindBase,
                behindBase > 10);
        assertEquals("Hinter/ausserhalb Basis+Kegel dunkel", 0, behindFar);
        assertEquals("Seitlich ausserhalb Basis/Kegel dunkel", 0, sideFar);
        assertEquals("Seitlich ausserhalb der Tropfenform dunkel", 0, outsideLateral);
        assertTrue("Kegel reicht ueber Basisradius 5,0 hinaus: " + coneFar, coneFar > 8);
        assertTrue("Kegel faellt mit Entfernung ab: near=" + coneNear + " far=" + coneFar,
                coneNear > coneFar && coneFar > 0);
        assertTrue("Kegel endet vor 7 Tiles: " + coneAtCutoff, coneAtCutoff == 0);

        // Blickrichtung drehen: linke Maske beleuchtet links, nicht rechts.
        int leftAhead = alphaAt(left, SIZE, coneR, -5.8f, 0f);
        int leftBehind = alphaAt(left, SIZE, coneR, 5.8f, 0f);
        assertTrue("Gedrehter Kegel leuchtet nach links: " + leftAhead, leftAhead > 8);
        assertEquals(0, leftBehind);
    }

    @Test
    public void heroConeStopsAtWallAndClosedDoor() {
        float base = 5.0f;
        float coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        float halfAngle = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        byte[] open = LightOcclusion.computeHeroMask(openMap(15, 15), 7.5f, 7.5f,
                base, coneR, halfAngle, 1f, 0f, 0.9f, SIZE, 1.0);
        int openAhead = alphaAt(open, SIZE, coneR, 5.8f, 0f);
        assertTrue("Offener Kegel vorne hell (ausserhalb Basisradius): " + openAhead,
                openAhead > 8);

        // Drei-Tile-Barriere vor dem Spieler (Blur-Unterstuetzung abgedeckt).
        char[][] wallMap = openMap(15, 15);
        wallMap[6][9] = '*';
        wallMap[7][9] = '*';
        wallMap[8][9] = '*';
        byte[] wall = LightOcclusion.computeHeroMask(wallMap, 7.5f, 7.5f,
                base, coneR, halfAngle, 1f, 0f, 0.9f, SIZE, 1.0);
        assertEquals("Wand blockiert den Kegel vollstaendig",
                0, alphaAt(wall, SIZE, coneR, 5.8f, 0f));

        char[][] doorMap = openMap(15, 15);
        doorMap[6][9] = '*';
        doorMap[7][9] = 'D';
        doorMap[8][9] = '*';
        byte[] closed = LightOcclusion.computeHeroMask(doorMap, 7.5f, 7.5f,
                base, coneR, halfAngle, 1f, 0f, 0.9f, SIZE, 1.0);
        assertEquals("Geschlossene Tuer blockiert den Kegel vollstaendig",
                0, alphaAt(closed, SIZE, coneR, 5.8f, 0f));

        doorMap[7][9] = ' ';
        byte[] opened = LightOcclusion.computeHeroMask(doorMap, 7.5f, 7.5f,
                base, coneR, halfAngle, 1f, 0f, 0.9f, SIZE, 1.0);
        assertTrue("Offene Tuer laesst den Kegel durch: "
                        + alphaAt(opened, SIZE, coneR, 5.8f, 0f),
                alphaAt(opened, SIZE, coneR, 5.8f, 0f) > 8);
    }

    @Test
    public void heroConeBehindWallHasOnlySoftResidualAtGameplayStrength() {
        char[][] wallMap = openMap(15, 15);
        wallMap[6][9] = '*';
        wallMap[7][9] = '*';
        wallMap[8][9] = '*';
        float coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        float halfAngle = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        byte[] open = LightOcclusion.computeHeroMask(openMap(15, 15), 7.5f, 7.5f,
                5.0f, coneR, halfAngle, 1f, 0f, 0.9f, SIZE, 0.91);
        byte[] blocked = LightOcclusion.computeHeroMask(wallMap, 7.5f, 7.5f,
                5.0f, coneR, halfAngle, 1f, 0f, 0.9f, SIZE, 0.91);
        int openAhead = alphaAt(open, SIZE, coneR, 5.8f, 0f);
        int behind = alphaAt(blocked, SIZE, coneR, 5.8f, 0f);
        assertTrue("Hinter der Wand bleibt ein weicher Rest statt hartem Schwarz: "
                + behind, behind >= 0);
        assertTrue("Rest deutlich unter offenem Kegel: behind=" + behind
                + " open=" + openAhead, behind < openAhead * 0.25);
    }

    @Test
    public void heroMaskDimsFarWallMuchMoreThanNearWall() {
        char[][] map = openMap(20, 15);
        map[6][12] = '*';
        map[7][12] = '*';
        map[8][12] = '*';
        float coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        float halfAngle = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        byte[] near = LightOcclusion.computeHeroMask(map, 10.5f, 7.5f,
                5.0f, coneR, halfAngle, 1f, 0f, 1f, 192, 0.91);
        byte[] far = LightOcclusion.computeHeroMask(map, 6.5f, 7.5f,
                5.0f, coneR, halfAngle, 1f, 0f, 1f, 192, 0.91);
        int nearWall = alphaAt(near, 192, coneR, 2.0f, 0f);
        int farWall = alphaAt(far, 192, coneR, 6.0f, 0f);

        assertTrue("Near wall is visibly lit: " + nearWall, nearWall > 150);
        assertTrue("Far wall is much dimmer: near=" + nearWall + " far=" + farWall,
                farWall < nearWall * 0.20);
        assertTrue("Far wall is not a bright uniform cutout: " + farWall, farWall < 40);
    }

    @Test
    public void heroMaskDimsGrazingWallAtTheSameDistance() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        map[6][9] = '*';
        map[8][9] = '*';
        map[7][10] = '*';
        double tx = 9.1;
        double ty = 7.1;
        float coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        float halfAngle = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        double dirX = 0.5;
        double dirY = -Math.sqrt(3.0) / 2.0;
        byte[] head = LightOcclusion.computeHeroMask(map, (float) (tx - 2.0), (float) ty,
                5.0f, coneR, halfAngle, 1f, 0f, 1f, 192, 1.0);
        byte[] grazing = LightOcclusion.computeHeroMask(map,
                (float) (tx - 1.0), (float) (ty + Math.sqrt(3.0)),
                5.0f, coneR, halfAngle, (float) dirX, (float) dirY,
                1f, 192, 1.0);
        int headAlpha = alphaAt(head, 192, coneR, 2.0f, 0f);
        int grazingAlpha = alphaAt(grazing, 192, coneR, 1.0f,
                (float) -Math.sqrt(3.0));

        assertTrue("Face-on wall is lit: " + headAlpha, headAlpha > 150);
        assertTrue("Grazing wall remains softly visible: " + grazingAlpha, grazingAlpha > 0);
        assertTrue("Same-distance grazing wall is dimmer: head=" + headAlpha
                + " grazing=" + grazingAlpha, grazingAlpha < headAlpha * 0.9);
    }

    @Test
    public void wallLightResponseUsesWrappedCosineAndLeavesFloorUnchanged() {
        char[][] map = openMap(15, 15);
        map[7][9] = '*';
        map[6][9] = '*';
        map[8][9] = '*';
        map[7][10] = '*';
        double tx = 9.1;
        double ty = 7.1;
        double headOn = LightOcclusion.wallLightResponse(map,
                tx - 2.0, ty, tx, ty);
        double grazing = LightOcclusion.wallLightResponse(map,
                tx - 1.0, ty + Math.sqrt(3.0), tx, ty);
        double backFace = LightOcclusion.wallLightResponse(map,
                tx + 2.0, ty, tx, ty);

        assertEquals("Face-on wall receives full direct response", 1.0, headOn, 1e-12);
        // Winkel am auf die Fläche (x = 9) projizierten Punkt, Wrap 0.5 + 0.5 cos.
        double cos = 0.9 / Math.hypot(0.9, Math.sqrt(3.0));
        assertEquals("Grazing incidence follows the wrapped cosine",
                0.5 + 0.5 * cos, grazing, 1e-12);
        assertEquals("Unexposed/back face receives no direct light", 0.0, backFace, 1e-12);
        assertEquals("Floor keeps the radial/cone response", 1.0,
                LightOcclusion.wallLightResponse(map, 7.1, 7.1, 8.1, 7.1), 1e-12);
    }

    // ------------------------------------------------ Wandflächen (Kontinuität)

    private static final int HERO_SIZE = 192;

    /** Wandreihen y 3..5 auf sonst offener Karte. */
    private static char[][] longWall() {
        char[][] map = openMap(31, 20);
        for (int y = 3; y <= 5; y++) {
            Arrays.fill(map[y], '*');
        }
        return map;
    }

    private static byte[] hero(float ox, float oy, float dirX, float dirY) {
        return LightOcclusion.computeHeroMask(longWall(), ox, oy, 5.0f,
                HeroLightCone.DEFAULT_RADIUS_TILES, HeroLightCone.DEFAULT_HALF_ANGLE_DEG,
                dirX, dirY, HeroLightCone.DEFAULT_STRENGTH, HERO_SIZE, PLAYER);
    }

    /** Läuft pixelweise entlang der Zeile {@code dy} von dx=0 weg. */
    private static void assertSmoothAndFalling(byte[] mask, float radius, float toDx,
                                               float dy, String label) {
        float step = Math.signum(toDx) * 2f * radius / HERO_SIZE;
        int prev = -1;
        for (float d = step / 2f; Math.abs(d) <= Math.abs(toDx); d += step) {
            int a = alphaAt(mask, HERO_SIZE, radius, d, dy);
            if (prev >= 0) {
                assertTrue(label + " steigt bei dx=" + d + ": " + prev + " -> " + a,
                        a <= prev + 1);
                assertTrue(label + " Sprung bei dx=" + d + ": " + prev + " -> " + a,
                        prev - a <= 9);
            }
            prev = a;
        }
    }

    @Test
    public void heroWallBrightnessIsContinuousAndFallsAwayFromHero() {
        float r = HeroLightCone.DEFAULT_RADIUS_TILES;
        float[][] dirs = {{0f, -1f}, {0f, 1f}};
        for (int h = 1; h <= 4; h++) {
            for (float[] dir : dirs) {
                byte[] mask = hero(15.5f, 5.5f + h, dir[0], dir[1]);
                String label = "h=" + h + " dirY=" + dir[1];
                assertSmoothAndFalling(mask, r, 6f, -h + 0.25f, label);
                assertSmoothAndFalling(mask, r, -6f, -h + 0.25f, label);
            }
            // Blick entlang der Wand: hinter dem Helden fällt das Licht ab.
            assertSmoothAndFalling(hero(15.5f, 5.5f + h, 1f, 0f), r, -6f, -h + 0.25f,
                    "h=" + h + " rueckwaerts");
        }
    }

    @Test
    public void heroAdjacentToWallLightsNeighbourWallTiles() {
        float r = HeroLightCone.DEFAULT_RADIUS_TILES;
        byte[] mask = hero(15.5f, 6.5f, 0f, -1f);
        int front = alphaAt(mask, HERO_SIZE, r, 0f, -0.75f);
        for (int dx = -2; dx <= 2; dx++) {
            int a = alphaAt(mask, HERO_SIZE, r, dx, -0.75f);
            assertTrue("dx=" + dx + " klar beleuchtet: " + a + " front=" + front,
                    a > 90 && a > front * 0.4);
        }
    }

    @Test
    public void wallInFrontNeverGetsBrighterWhenSteppingBack() {
        float r = HeroLightCone.DEFAULT_RADIUS_TILES;
        for (float depth : new float[]{0.25f, 0.5f}) {
            int prev = 255;
            // Schritte in ganzen Maskenpixeln: Wandkanten und Messpunkt behalten
            // dieselbe Subpixel-Phase, sonst misst der Test das Resampling.
            float step = 2f * (2f * r / HERO_SIZE);
            for (float back = 1f; back <= 4f; back += step) {
                byte[] mask = hero(15.5f, 5.5f + back, 0f, -1f);
                int a = alphaAt(mask, HERO_SIZE, r, 0f, -back + 0.5f - depth);
                assertTrue("back=" + back + " depth=" + depth + ": " + prev + " -> " + a,
                        a <= prev + 1);
                prev = a;
            }
        }
    }

    @Test
    public void backSideOfThickWallStaysDark() {
        float r = HeroLightCone.DEFAULT_RADIUS_TILES;
        byte[] mask = hero(15.5f, 6.5f, 0f, -1f);
        for (int dx = -2; dx <= 2; dx++) {
            assertEquals(0, alphaAt(mask, HERO_SIZE, r, dx, -3.0f));
        }
    }

    @Test
    public void torchLightsNeighbourWallTilesContinuously() {
        byte[] mask = LightOcclusion.computeMask(longWall(), 15.5f, 5.3f, RADIUS,
                HERO_SIZE, TORCH);
        assertSmoothAndFalling(mask, RADIUS, 3.5f, 0.45f, "Fackel rechts");
        assertSmoothAndFalling(mask, RADIUS, -3.5f, 0.45f, "Fackel links");
        for (int dx = -2; dx <= 2; dx++) {
            int wall = alphaAt(mask, HERO_SIZE, RADIUS, dx, 0.45f);
            int floor = alphaAt(mask, HERO_SIZE, RADIUS, dx, 1.2f);
            assertTrue("Wandkachel dx=" + dx + " beleuchtet: " + wall + " Boden=" + floor,
                    wall > floor * 0.7);
        }
    }

    @Test
    public void heroMaskIsDeterministicAndSafeForDegenerateInputs() {
        char[][] map = openMap(15, 15);
        float coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        float halfAngle = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        byte[] a = LightOcclusion.computeHeroMask(map, 7.5f, 7.5f,
                5.0f, coneR, halfAngle, 0f, 1f, 0.9f, SIZE, 0.91);
        byte[] b = LightOcclusion.computeHeroMask(map, 7.5f, 7.5f,
                5.0f, coneR, halfAngle, 0f, 1f, 0.9f, SIZE, 0.91);
        assertArrayEquals(a, b);
        assertEquals(0, LightOcclusion.computeHeroMask(map, 0f, 0f,
                5.0f, coneR, halfAngle, 1f, 0f, 0.9f, 0, 0.91).length);
        assertEquals(0, LightOcclusion.computeHeroMask(map, 0f, 0f,
                5.0f, coneR, halfAngle, 1f, 0f, 0.9f, 16, 0.91)[0] & 0xFF);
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
