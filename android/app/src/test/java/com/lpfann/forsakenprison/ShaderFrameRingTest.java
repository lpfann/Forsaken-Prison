package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ShaderFrameRingTest {

    @Test
    public void acquireReturnsDistinctSlotsAndMinusOneWhenFull() {
        ShaderFrameRing ring = new ShaderFrameRing();
        int a = ring.acquire();
        int b = ring.acquire();
        int c = ring.acquire();
        assertTrue(a >= 0 && b >= 0 && c >= 0);
        assertTrue(a != b && a != c && b != c);
        assertEquals(-1, ring.acquire());
        assertEquals(-1, ring.take());
    }

    @Test
    public void publishTakeReleaseRoundtripAndParams() {
        ShaderFrameRing ring = new ShaderFrameRing();
        int slot = ring.acquire();
        ring.publish(slot, 0.25f, true, false, 98765L, 964, 400);
        int taken = ring.take();
        assertEquals(slot, taken);
        assertEquals(0.25f, ring.readLowHp(taken), 0.0001f);
        assertTrue(ring.readPostFx(taken));
        assertFalse(ring.readPixelGrid(taken));
        assertEquals(98765L, ring.readTimeMs(taken));
        assertEquals(964, ring.readWidth(taken));
        assertEquals(400, ring.readHeight(taken));
        assertEquals(-1, ring.take());

        ring.release(taken);
        int reacquired = ring.acquire();
        assertEquals(slot, reacquired);
    }

    @Test
    public void publishWithoutAcquireThrows() {
        ShaderFrameRing ring = new ShaderFrameRing();
        try {
            ring.publish(0, 0f, false, false, 0L, 1, 1);
            fail("publish auf freiem Slot muss fehlschlagen");
        } catch (IllegalStateException expected) {
            // erwartet
        }
        int slot = ring.acquire();
        ring.publish(slot, 0f, false, false, 0L, 1, 1);
        try {
            ring.publish(slot, 0f, false, false, 0L, 1, 1);
            fail("doppeltes publish muss fehlschlagen");
        } catch (IllegalStateException expected) {
            // erwartet
        }
    }

    @Test
    public void newerPublishDropsOlderPending() {
        ShaderFrameRing ring = new ShaderFrameRing();
        int first = ring.acquire();
        ring.publish(first, 0.1f, true, true, 100L, 100, 50);
        int second = ring.acquire();
        assertTrue(second != first);
        ring.publish(second, 0.2f, false, true, 200L, 200, 100);

        int taken = ring.take();
        assertEquals(second, taken);
        assertEquals(0.2f, ring.readLowHp(taken), 0.0001f);
        assertFalse(ring.readPostFx(taken));
        assertEquals(200L, ring.readTimeMs(taken));
        // Der verworfene erste Slot ist wieder frei.
        assertEquals(-1, ring.take());
        int third = ring.acquire();
        assertTrue(third >= 0);
        assertTrue(third != taken && third != second);
    }

    @Test
    public void acquireSkipsSlotsInFlightAndReturnsFreeOne() {
        ShaderFrameRing ring = new ShaderFrameRing();
        int a = ring.acquire();
        int b = ring.acquire();
        int c = ring.acquire();
        ring.cancel(a);
        int again = ring.acquire();
        assertEquals(a, again);
        ring.publish(again, 0f, false, false, 1L, 1, 1);
        int taken = ring.take();
        assertEquals(again, taken);
        // b/c sind WRITING, again ist READING, a ist READ -> alle belegt.
        assertEquals(-1, ring.acquire());
        ring.release(taken);
        assertEquals(again, ring.acquire());
    }

    @Test
    public void releaseIgnoresNonReadingSlots() {
        ShaderFrameRing ring = new ShaderFrameRing();
        int slot = ring.acquire();
        ring.release(slot); // WRITING darf nicht freigegeben werden
        int b = ring.acquire();
        int c = ring.acquire();
        assertTrue(slot != b && slot != c && b != c);
        assertEquals(-1, ring.acquire());
        ring.release(-1);
        ring.release(99);
        ring.publish(slot, 0f, false, false, 1L, 1, 1);
        ring.release(slot); // PENDING darf nicht freigegeben werden
        assertEquals(slot, ring.take());
        ring.release(slot);
        assertEquals(slot, ring.acquire());
    }

    @Test
    public void discardPendingAndReleaseAllKeepWritingSlot() {
        ShaderFrameRing ring = new ShaderFrameRing();
        int writing = ring.acquire();
        int pending = ring.acquire();
        ring.publish(pending, 0f, false, false, 1L, 1, 1);
        ring.discardPending();
        assertEquals(-1, ring.take());

        int readingSlot = ring.acquire(); // freier Slot (pending)
        ring.publish(readingSlot, 0f, false, false, 2L, 1, 1);
        assertEquals(readingSlot, ring.take());
        ring.releaseAll();
        // WRITING-Slot bleibt geschützt, READING/PENDING werden frei.
        int a = ring.acquire();
        int b = ring.acquire();
        assertTrue(a >= 0 && b >= 0);
        assertEquals(-1, ring.acquire());
        ring.publish(writing, 0f, false, false, 3L, 1, 1); // writing weiterhin gültig
    }
}
