package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class LightMaskKeyTest {

    @Test
    public void dirIndexCoversAllFourCardinalDirectionsAndNullIsDown() {
        assertEquals(0, LightMaskKey.dirIndex(MainModel.Richtung.UP));
        assertEquals(1, LightMaskKey.dirIndex(MainModel.Richtung.LEFT));
        assertEquals(2, LightMaskKey.dirIndex(MainModel.Richtung.DOWN));
        assertEquals(3, LightMaskKey.dirIndex(MainModel.Richtung.RIGHT));
        assertEquals(LightMaskKey.DIR_DOWN, LightMaskKey.dirIndex(null));
        assertEquals(LightMaskKey.dirIndex(MainModel.Richtung.DOWN),
                LightMaskKey.dirIndex(null));
    }

    @Test
    public void dirIndexMatchesHeroLightConeDirectionVectors() {
        MainModel.Richtung[] dirs = MainModel.Richtung.values();
        float[] expectX = {0f, -1f, 0f, 1f};
        float[] expectY = {-1f, 0f, 1f, 0f};
        for (int i = 0; i < dirs.length; i++) {
            int idx = LightMaskKey.dirIndex(dirs[i]);
            assertEquals(HeroLightCone.dirX(dirs[i]), expectX[idx], 0f);
            assertEquals(HeroLightCone.dirY(dirs[i]), expectY[idx], 0f);
        }
        int nullIdx = LightMaskKey.dirIndex(null);
        assertEquals(HeroLightCone.dirX(null), expectX[nullIdx], 0f);
        assertEquals(HeroLightCone.dirY(null), expectY[nullIdx], 0f);
    }

    @Test
    public void subStepRoundsHeroCentreToEighthTiles() {
        assertEquals(8, LightMaskKey.SUB_STEPS);
        assertEquals(3 * 8 + 4, LightMaskKey.subStep(3 * 40, 40));
        assertEquals(3.5f, LightMaskKey.subOrigin(LightMaskKey.subStep(3 * 40, 40)), 0f);
        assertEquals(3 * 8 + 4, LightMaskKey.subStep(3 * 40 + 2, 40));
        assertEquals(3 * 8 + 5, LightMaskKey.subStep(3 * 40 + 3, 40));
        assertEquals(3 * 8 + 3, LightMaskKey.subStep(3 * 40 - 3, 40));
    }

    @Test
    public void crossingTileBoundaryMovesOriginByOneSubStepOnly() {
        for (int px = -80; px < 400; px++) {
            int delta = LightMaskKey.subStep(px + 1, 40) - LightMaskKey.subStep(px, 40);
            assertTrue("px=" + px + " delta=" + delta, delta == 0 || delta == 1);
        }
    }

    @Test
    public void distinctSubStepsGiveDistinctPlayerKeys() {
        java.util.HashSet<Long> keys = new java.util.HashSet<>();
        int count = 0;
        for (int y = -9; y <= 17; y++) {
            for (int x = -9; x <= 17; x++) {
                for (MainModel.Richtung r : MainModel.Richtung.values()) {
                    keys.add(LightMaskKey.playerKey(x, y, r));
                    count++;
                }
            }
        }
        assertEquals(count, keys.size());
    }

    @Test
    public void staleMaskIsReusableOnlyWithinOneTile() {
        assertTrue(LightMaskKey.isReusable(100, 100, 100, 100));
        assertTrue(LightMaskKey.isReusable(100, 100, 108, 92));
        assertTrue(!LightMaskKey.isReusable(100, 100, 109, 100));
        assertTrue(!LightMaskKey.isReusable(100, 100, 100, 91));
    }

    @Test
    public void torchKeysAreDistinctPerTile() {
        assertNotEquals(LightMaskKey.torchKey(0, 0), LightMaskKey.torchKey(1, 0));
        assertNotEquals(LightMaskKey.torchKey(0, 0), LightMaskKey.torchKey(0, 1));
        assertNotEquals(LightMaskKey.torchKey(20, 20), LightMaskKey.torchKey(21, 20));
        assertEquals(LightMaskKey.torchKey(20, 20), LightMaskKey.torchKey(20, 20));
    }

    @Test
    public void playerKeyChangesWithOrientationAndMatchesNullWithDown() {
        long right = LightMaskKey.playerKey(20, 20, MainModel.Richtung.RIGHT);
        long left = LightMaskKey.playerKey(20, 20, MainModel.Richtung.LEFT);
        long up = LightMaskKey.playerKey(20, 20, MainModel.Richtung.UP);
        long down = LightMaskKey.playerKey(20, 20, MainModel.Richtung.DOWN);
        long none = LightMaskKey.playerKey(20, 20, null);
        assertNotEquals(right, left);
        assertNotEquals(right, up);
        assertNotEquals(right, down);
        assertNotEquals(left, up);
        assertNotEquals(left, down);
        assertNotEquals(up, down);
        assertEquals(down, none);
    }

    @Test
    public void playerKeysDoNotCollideAcrossAdjacentTilesAndDirections() {
        long[] keys = new long[4 * 4];
        int n = 0;
        for (int y = 19; y <= 20; y++) {
            for (int x = 19; x <= 20; x++) {
                for (MainModel.Richtung r : MainModel.Richtung.values()) {
                    keys[n++] = LightMaskKey.playerKey(x, y, r);
                }
            }
        }
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                assertTrue("Kollision zwischen Keys " + i + " und " + j,
                        keys[i] != keys[j]);
            }
        }
    }
}
