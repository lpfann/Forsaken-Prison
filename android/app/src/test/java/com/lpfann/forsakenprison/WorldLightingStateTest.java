package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WorldLightingStateTest {

    @Test
    public void publishConvertsDarkPremultipliedAndCarriesDimensions() {
        WorldLightingState state = new WorldLightingState();
        WorldLightingState.Buffer buf = new WorldLightingState.Buffer();
        WorldLightingState.Snapshot out = new WorldLightingState.Snapshot();
        assertFalse(state.read(out));

        // DARK_OVERLAY_COLOR = 0xA6070A14
        assertTrue(state.publish(true, 0xA6070A14, 482, 200, 964, 400, buf));
        assertTrue(state.read(out));
        assertTrue(out.valid);
        assertTrue(out.enabled);
        assertEquals(1L, out.sequence);
        assertEquals(482, out.lightmapW);
        assertEquals(200, out.lightmapH);
        assertEquals(964, out.sceneW);
        assertEquals(400, out.sceneH);
        float a = 0xA6 / 255f;
        assertEquals(a, out.darkA, 0.0001f);
        assertEquals((0x07 / 255f) * a, out.darkR, 0.0001f);
        assertEquals((0x0A / 255f) * a, out.darkG, 0.0001f);
        assertEquals((0x14 / 255f) * a, out.darkB, 0.0001f);
    }

    @Test
    public void capacityTruncatesCutoutsAndAdditivesSafely() {
        WorldLightingState state = new WorldLightingState();
        WorldLightingState.Buffer buf = new WorldLightingState.Buffer();
        for (int i = 0; i < WorldLightingState.MAX_CUTOUTS + 5; i++) {
            boolean added = buf.addCutout(null, i, i * 2f, 10f, 255f);
            assertEquals(i < WorldLightingState.MAX_CUTOUTS, added);
        }
        for (int i = 0; i < WorldLightingState.MAX_ADDITIVE + 7; i++) {
            boolean added = buf.addAdditive(null, i, i * 3f, 4f, 60f);
            assertEquals(i < WorldLightingState.MAX_ADDITIVE, added);
        }
        assertTrue(state.publish(true, 0xA6070A14, 10, 200, 100, 400, buf));
        WorldLightingState.Snapshot out = new WorldLightingState.Snapshot();
        assertTrue(state.read(out));
        assertEquals(WorldLightingState.MAX_CUTOUTS, out.cutoutCount);
        assertEquals(WorldLightingState.MAX_ADDITIVE, out.additiveCount);
        assertEquals(WorldLightingState.MAX_CUTOUTS - 1f,
                out.cutoutCx[WorldLightingState.MAX_CUTOUTS - 1], 0.0001f);
        assertEquals(WorldLightingState.MAX_ADDITIVE - 1f,
                out.additiveCx[WorldLightingState.MAX_ADDITIVE - 1], 0.0001f);
    }

    @Test
    public void alphaClampsAndRoundsLikeCanvas() {
        WorldLightingState.Buffer buf = new WorldLightingState.Buffer();
        buf.addCutout(null, 0f, 0f, 1f, -12f);
        buf.addCutout(null, 0f, 0f, 1f, 0f);
        buf.addCutout(null, 0f, 0f, 1f, 127.6f);
        buf.addCutout(null, 0f, 0f, 1f, 254.7f);
        buf.addCutout(null, 0f, 0f, 1f, 300f);
        buf.addCutout(null, 0f, 0f, 1f, Float.NaN);
        buf.addCutout(null, 0f, 0f, 1f, Float.POSITIVE_INFINITY);

        buf.addAdditive(null, 0f, 0f, 1f, 60f);
        buf.addAdditive(null, 0f, 0f, 1f, 44f);
        buf.addAdditive(null, 0f, 0f, 1f, 68f);
        buf.addAdditive(null, 0f, 0f, 1f, 4f);

        assertEquals(0f, buf.cutoutAlpha[0], 0.0001f);
        assertEquals(0f, buf.cutoutAlpha[1], 0.0001f);
        assertEquals(128f / 255f, buf.cutoutAlpha[2], 0.0001f);
        assertEquals(1f, buf.cutoutAlpha[3], 0.0001f);
        assertEquals(1f, buf.cutoutAlpha[4], 0.0001f);
        assertEquals(0f, buf.cutoutAlpha[5], 0.0001f);
        assertEquals(1f, buf.cutoutAlpha[6], 0.0001f);
        assertEquals(60f / 255f, buf.additiveAlpha[0], 0.0001f);
        assertEquals(44f / 255f, buf.additiveAlpha[1], 0.0001f);
        assertEquals(68f / 255f, buf.additiveAlpha[2], 0.0001f);
        assertEquals(4f / 255f, buf.additiveAlpha[3], 0.0001f);
    }

    @Test
    public void lightmapScalingMatchesClassicScale() {
        assertEquals(0.5f, WorldLightingState.lightmapScale(200, 400f), 0.0001f);
        assertEquals(0f, WorldLightingState.lightmapScale(200, 0f), 0.0001f);
        assertEquals(0f, WorldLightingState.lightmapScale(0, 400f), 0.0001f);
        assertEquals(0f, WorldLightingState.lightmapScale(200, Float.NaN), 0.0001f);

        WorldLightingState.Buffer buf = new WorldLightingState.Buffer();
        float scale = WorldLightingState.lightmapScale(200, 400f);
        assertTrue(buf.addScaledCutout(null, 100f, 200f, 50f, 255f, scale));
        assertFalse(buf.addScaledCutout(null, 100f, 200f, 50f, 255f, 0f));
        assertEquals(50f, buf.cutoutCx[0], 0.0001f);
        assertEquals(100f, buf.cutoutCy[0], 0.0001f);
        assertEquals(25f, buf.cutoutHalf[0], 0.0001f);
    }

    @Test
    public void disabledPublishDropsAllSources() {
        WorldLightingState state = new WorldLightingState();
        WorldLightingState.Buffer buf = new WorldLightingState.Buffer();
        buf.addCutout(null, 1f, 2f, 3f, 255f);
        buf.addAdditive(null, 4f, 5f, 6f, 60f);
        WorldLightingState.Snapshot out = new WorldLightingState.Snapshot();
        assertTrue(state.publish(true, 0xA6070A14, 482, 200, 964, 400, buf));
        assertTrue(state.read(out));
        assertEquals(1, out.cutoutCount);
        assertEquals(1, out.additiveCount);

        assertTrue(state.publish(false, 0xA6070A14, 482, 200, 964, 400, buf));
        assertTrue(state.read(out));
        assertFalse(out.enabled);
        assertEquals(0, out.cutoutCount);
        assertEquals(0, out.additiveCount);
        assertEquals(2L, out.sequence);
        // Alte Quellen werden beim Verkleinern freigegeben (keine Alt-Referenzen).
        assertEquals(null, out.cutoutBitmap[0]);
        assertEquals(null, out.additiveBitmap[0]);
    }

    @Test
    public void invalidDimensionsAreRejectedWithoutAdvancingSequence() {
        WorldLightingState state = new WorldLightingState();
        WorldLightingState.Buffer buf = new WorldLightingState.Buffer();
        buf.addCutout(null, 3f, 4f, 5f, 100f);
        buf.addAdditive(null, 6f, 7f, 8f, 60f);
        assertTrue(state.publish(true, 0xA6070A14, 482, 200, 964, 400, buf));
        long seq = state.sequence();

        assertFalse(state.publish(false, 0, 0, 200, 964, 400, buf));
        assertFalse(state.publish(false, 0, 482, 0, 964, 400, buf));
        assertFalse(state.publish(false, 0, 482, 200, 0, 400, buf));
        assertFalse(state.publish(false, 0, 482, 200, 964, -1, buf));
        assertFalse(state.publish(false, 0, WorldLightingState.MAX_DIMENSION + 1,
                200, 964, 400, buf));
        assertEquals(seq, state.sequence());

        WorldLightingState.Snapshot out = new WorldLightingState.Snapshot();
        assertTrue(state.read(out));
        assertTrue(out.enabled);
        assertEquals(1, out.cutoutCount);
        assertEquals(3f, out.cutoutCx[0], 0.0001f);
        assertEquals(60f / 255f, out.additiveAlpha[0], 0.0001f);
    }

    @Test
    public void latestPublishWinsAndDiscardInvalidates() {
        WorldLightingState state = new WorldLightingState();
        WorldLightingState.Buffer buf = new WorldLightingState.Buffer();
        WorldLightingState.Snapshot out = new WorldLightingState.Snapshot();
        buf.addCutout(null, 1f, 1f, 1f, 255f);
        assertTrue(state.publish(true, 0xA6070A14, 100, 50, 200, 100, buf));
        buf.clear();
        buf.addAdditive(null, 9f, 8f, 7f, 60f);
        assertTrue(state.publish(true, 0xA6070A14, 120, 60, 240, 120, buf));
        assertTrue(state.read(out));
        assertEquals(2L, out.sequence);
        assertEquals(120, out.lightmapW);
        assertEquals(240, out.sceneW);
        assertEquals(0, out.cutoutCount);
        assertEquals(1, out.additiveCount);
        assertEquals(9f, out.additiveCx[0], 0.0001f);

        state.discard();
        assertFalse(state.isValid());
        assertFalse(state.read(out));
        assertFalse(out.valid);
        assertEquals(0, out.cutoutCount);
        assertEquals(0, out.additiveCount);
        assertEquals(2L, state.sequence());
    }
}
