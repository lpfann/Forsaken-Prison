package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AtmosphereTest {

    private static final long[] SAMPLES = {
            -1000L, 0L, 37L, 120L, 400L, 900L, 1600L, 2500L, 7777L, 123456L
    };

    @Test
    public void wrapKeepsValuesInRange() {
        assertEquals(0f, Atmosphere.wrap(0f, 100f), 0f);
        assertEquals(25f, Atmosphere.wrap(125f, 100f), 0f);
        assertEquals(75f, Atmosphere.wrap(-25f, 100f), 0.0001f);
        assertEquals(0f, Atmosphere.wrap(12f, 0f), 0f);
    }

    @Test
    public void dustStaysInBoundsAndWithinRanges() {
        float w = 1280f;
        float h = 800f;
        for (int i = 0; i < Atmosphere.DUST_COUNT; i++) {
            float r = Atmosphere.dustRadius(i);
            assertTrue("Staubradius " + r, r >= Atmosphere.DUST_RADIUS_MIN
                    && r <= Atmosphere.DUST_RADIUS_MAX);
            for (long t : SAMPLES) {
                float x = Atmosphere.dustX(i, t, w);
                float y = Atmosphere.dustY(i, t, h);
                assertTrue("x=" + x, x >= 0f && x < w);
                assertTrue("y=" + y, y >= 0f && y < h);
                int a = Atmosphere.dustAlpha(i, t);
                assertTrue("alpha=" + a, a >= Atmosphere.DUST_ALPHA_MIN
                        && a <= Atmosphere.DUST_ALPHA_MAX);
                assertEquals(x, Atmosphere.dustX(i, t, w), 0f);
                assertEquals(y, Atmosphere.dustY(i, t, h), 0f);
            }
        }
        // Drift ist zeitabhängig.
        assertTrue(Atmosphere.dustX(0, 0L, w) != Atmosphere.dustX(0, 2000L, w));
    }

    @Test
    public void emberCycleRiseAndFadeStayInBounds() {
        for (int tileX = 0; tileX < 4; tileX++) {
            for (int tileY = 0; tileY < 4; tileY++) {
                for (int slot = 0; slot < Atmosphere.EMBERS_PER_TORCH; slot++) {
                    long cycle = Atmosphere.emberCycleMs(tileX, tileY, slot);
                    assertTrue("Zyklus " + cycle, cycle >= Atmosphere.EMBER_CYCLE_MIN_MS
                            && cycle <= Atmosphere.EMBER_CYCLE_MAX_MS);
                    float radius = Atmosphere.emberRadius(tileX, tileY, slot);
                    assertTrue("Glut-Radius " + radius, radius >= Atmosphere.EMBER_RADIUS_MIN
                            && radius <= Atmosphere.EMBER_RADIUS_MAX);
                    float maxRise = 0f;
                    for (long t = 0; t < cycle * 2; t += 61L) {
                        float phase = Atmosphere.emberPhase(tileX, tileY, slot, t);
                        assertTrue("phase " + phase, phase >= 0f && phase < 1f);
                        float rise = Atmosphere.emberRise(tileX, tileY, slot, t);
                        assertTrue("rise " + rise, rise >= 0f
                                && rise <= Atmosphere.EMBER_RISE_MAX);
                        maxRise = Math.max(maxRise, rise);
                        float alpha = Atmosphere.emberAlpha(tileX, tileY, slot, t);
                        assertTrue("alpha " + alpha, alpha >= 0f && alpha <= 1f);
                        float drift = Atmosphere.emberDrift(tileX, tileY, slot, t);
                        assertTrue("drift " + drift, Math.abs(drift) <= 12f);
                        assertEquals(rise, Atmosphere.emberRise(tileX, tileY, slot, t), 0f);
                    }
                    assertTrue("Glut muss deutlich aufsteigen, max=" + maxRise,
                            maxRise >= Atmosphere.EMBER_RISE_MIN * 0.9f);
                }
            }
        }
        assertEquals(0f, Atmosphere.emberAlphaAt(0f), 0f);
        assertEquals(1f, Atmosphere.emberAlphaAt(0.15f), 0.0001f);
        assertEquals(0f, Atmosphere.emberAlphaAt(1f), 0f);
        assertTrue(Atmosphere.emberAlphaAt(0.5f) > 0f);
    }

    @Test
    public void smokeStaysFaintAndWithinBounds() {
        for (int tileX = 0; tileX < 3; tileX++) {
            for (int tileY = 0; tileY < 3; tileY++) {
                int maxAlpha = 0;
                for (long t = 0; t < Atmosphere.SMOKE_CYCLE_MS * 2; t += 53L) {
                    float phase = Atmosphere.smokePhase(tileX, tileY, t);
                    assertTrue(phase >= 0f && phase < 1f);
                    float rise = Atmosphere.smokeRise(tileX, tileY, t);
                    assertTrue("smoke rise " + rise, rise >= 0f
                            && rise <= Atmosphere.SMOKE_RISE_MAX);
                    assertTrue(Math.abs(Atmosphere.smokeDrift(tileX, tileY, t)) <= 8f);
                    int a = Atmosphere.smokeAlpha(tileX, tileY, t);
                    assertTrue("smoke alpha " + a, a >= 0 && a <= Atmosphere.SMOKE_ALPHA_MAX);
                    maxAlpha = Math.max(maxAlpha, a);
                }
                assertTrue("Rauch soll sichtbar pulsieren, max=" + maxAlpha, maxAlpha >= 14);
            }
        }
    }

    @Test
    public void mistInBoundsWithFaintAlpha() {
        float w = 1280f;
        float h = 800f;
        for (int i = 0; i < Atmosphere.MIST_COUNT; i++) {
            float bw = Atmosphere.mistWidth(i);
            float bh = Atmosphere.mistHeight(i);
            assertTrue("Nebelbreite " + bw, bw >= 300f && bw <= 500f);
            assertTrue("Nebelhöhe " + bh, bh >= 90f && bh <= 150f);
            for (long t : SAMPLES) {
                float x = Atmosphere.mistX(i, t, w);
                float y = Atmosphere.mistY(i, h);
                assertTrue("mist x " + x, x >= 0f && x < w);
                assertTrue("mist y " + y, y >= h * 0.55f && y <= h * 0.95f);
                int a = Atmosphere.mistAlpha(i, t);
                assertTrue("mist alpha " + a, a >= Atmosphere.MIST_ALPHA_MIN
                        && a <= Atmosphere.MIST_ALPHA_MAX);
            }
        }
    }

    @Test
    public void footstepThresholdAndFade() {
        assertFalse("Sentinel darf nicht auslösen", Atmosphere.footstepDue(-1f, -1f, 40f, 40f));
        assertFalse("Keine Bewegung", Atmosphere.footstepDue(10f, 10f, 10f, 10f));
        assertFalse("Unter Schwelle", Atmosphere.footstepDue(10f, 10f, 12f, 12f));
        assertTrue("Ab Schwelle", Atmosphere.footstepDue(10f, 10f, 14f, 10f));
        assertTrue("Tile-Sprung", Atmosphere.footstepDue(10f, 10f, 50f, 10f));

        assertEquals(1f, Atmosphere.footstepAlpha(0f), 0f);
        assertEquals(0f, Atmosphere.footstepAlpha(1f), 0f);
        assertTrue(Atmosphere.footstepAlpha(0.4f) > Atmosphere.footstepAlpha(0.7f));
        assertTrue(Atmosphere.footstepRadius(0f) < Atmosphere.footstepRadius(1f));
        assertEquals(0, Atmosphere.footstepAlphaInt(1f, 60));
    }

    @Test
    public void lootGlowPulsesBetweenBounds() {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int seed = 0; seed < 6; seed++) {
            for (long t = 0; t < 3000L; t += 25L) {
                int a = Atmosphere.lootGlowAlpha(seed, t);
                assertTrue("loot alpha " + a, a >= Atmosphere.LOOT_ALPHA_MIN
                        && a <= Atmosphere.LOOT_ALPHA_MAX);
                min = Math.min(min, a);
                max = Math.max(max, a);
            }
        }
        assertTrue("Glitzer muss pulsieren: " + min + ".." + max,
                min <= Atmosphere.LOOT_ALPHA_MIN + 4 && max >= Atmosphere.LOOT_ALPHA_MAX - 4);
        assertEquals(Atmosphere.lootPulse(3, 12345L), Atmosphere.lootPulse(3, 12345L), 0f);
    }

    @Test
    public void hitSparksAreBoundedAndDiscrete() {
        for (int seed = 0; seed < 12; seed++) {
            int count = Atmosphere.sparkCount(seed);
            assertTrue("Funkenzahl " + count, count >= 5 && count <= 7);
            for (int i = 0; i < count; i++) {
                float angle = Atmosphere.sparkAngle(seed, i);
                assertTrue(angle >= 0f && angle < (float) (Math.PI * 2.0));
                for (long t : SAMPLES) {
                    float phase = Atmosphere.sparkPhase(seed, i, t);
                    assertTrue(phase >= 0f && phase < 1f);
                    float dist = Atmosphere.sparkDistance(seed, i, t);
                    assertTrue("dist " + dist, dist >= Atmosphere.SPARK_DIST_MIN
                            && dist <= Atmosphere.SPARK_DIST_MAX);
                    int a = Atmosphere.sparkAlpha(seed, i, t);
                    assertTrue("spark alpha " + a, a >= 0 && a <= Atmosphere.SPARK_ALPHA_MAX);
                }
            }
        }
    }
}
