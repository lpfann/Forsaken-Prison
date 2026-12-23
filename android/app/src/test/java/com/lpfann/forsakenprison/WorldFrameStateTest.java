package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WorldFrameStateTest {

    @Test
    public void publishCarriesMetadataAndClamps() {
        WorldFrameState state = new WorldFrameState();
        WorldFrameState.Snapshot out = new WorldFrameState.Snapshot();
        assertFalse(state.read(out));
        assertFalse(state.isValid());

        assertTrue(state.publish(0.4f, true, false, 1234L, 964, 400));
        assertTrue(state.read(out));
        assertTrue(out.valid);
        assertEquals(1L, out.sequence);
        assertEquals(0.4f, out.lowHp, 0.0001f);
        assertTrue(out.postFx);
        assertFalse(out.pixelGrid);
        assertEquals(1234L, out.timeMs);
        assertEquals(964, out.width);
        assertEquals(400, out.height);

        // lowHp/Zeit werden geklemmt.
        assertTrue(state.publish(3f, false, true, -50L, 10, 20));
        assertTrue(state.read(out));
        assertEquals(1f, out.lowHp, 0.0001f);
        assertEquals(0L, out.timeMs);
        assertFalse(out.postFx);
        assertTrue(out.pixelGrid);

        assertTrue(state.publish(Float.NaN, true, true, 9L, 10, 20));
        assertTrue(state.read(out));
        assertEquals(0f, out.lowHp, 0.0001f);
        assertTrue(state.publish(1f, true, true, 0L, 10, 20));
    }

    @Test
    public void latestPublishWins() {
        WorldFrameState state = new WorldFrameState();
        assertTrue(state.publish(0.1f, false, false, 10L, 100, 50));
        assertTrue(state.publish(0.9f, true, true, 20L, 200, 60));
        WorldFrameState.Snapshot s = state.snapshot();
        assertTrue(s.valid);
        assertEquals(2L, s.sequence);
        assertEquals(0.9f, s.lowHp, 0.0001f);
        assertTrue(s.postFx);
        assertTrue(s.pixelGrid);
        assertEquals(20L, s.timeMs);
        assertEquals(200, s.width);
        assertEquals(60, s.height);
    }

    @Test
    public void invalidDimensionsAreRejectedWithoutAdvancingSequence() {
        WorldFrameState state = new WorldFrameState();
        assertTrue(state.publish(0.2f, true, true, 5L, 964, 400));
        long seq = state.sequence();

        assertFalse(state.publish(0.5f, false, false, 6L, 0, 400));
        assertFalse(state.publish(0.5f, false, false, 6L, 964, 0));
        assertFalse(state.publish(0.5f, false, false, 6L, -1, 400));
        assertFalse(state.publish(0.5f, false, false, 6L, 400, -5));
        assertFalse(state.publish(0.5f, false, false, 6L,
                WorldFrameState.MAX_DIMENSION + 1, 400));

        assertEquals(seq, state.sequence());
        WorldFrameState.Snapshot s = state.snapshot();
        assertTrue(s.valid);
        assertEquals(964, s.width);
        assertEquals(400, s.height);
        assertEquals(0.2f, s.lowHp, 0.0001f);
        assertEquals(5L, s.timeMs);
    }

    @Test
    public void sequenceIsMonotonicAndDiscardInvalidates() {
        WorldFrameState state = new WorldFrameState();
        long prev = 0L;
        for (int i = 0; i < 5; i++) {
            assertTrue(state.publish(0.1f * i, i % 2 == 0, i % 2 == 1,
                    100L + i, 100 + i, 50 + i));
            long seq = state.snapshot().sequence;
            assertTrue(seq > prev);
            prev = seq;
        }
        long lastSeq = state.sequence();
        state.discard();
        assertFalse(state.isValid());
        WorldFrameState.Snapshot out = new WorldFrameState.Snapshot();
        assertFalse(state.read(out));
        assertFalse(out.valid);
        // Sequenz bleibt nach discard erhalten und steigt beim nächsten Publish.
        assertEquals(lastSeq, state.sequence());
        assertTrue(state.publish(0.3f, true, false, 7L, 120, 80));
        assertTrue(state.read(out));
        assertEquals(lastSeq + 1, out.sequence);
    }
}
