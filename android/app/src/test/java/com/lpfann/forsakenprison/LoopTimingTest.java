package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LoopTimingTest {

    @Test
    public void normalDeltaReturnsRemainderWithinTick() {
        long sleep = LoopTiming.sleepMillis(5_000_000L, 20);
        assertEquals(15L, sleep);
        assertTrue(sleep >= 0 && sleep <= 20);
    }

    @Test
    public void negativeDeltaNeverSleeps() {
        assertEquals(0L, LoopTiming.sleepMillis(-1L, 20));
        assertEquals(0L, LoopTiming.sleepMillis(Long.MIN_VALUE, 20));
    }

    @Test
    public void hugeOrElapsedDeltaNeverSleeps() {
        assertEquals(0L, LoopTiming.sleepMillis(20_000_000L, 20));
        assertEquals(0L, LoopTiming.sleepMillis(Long.MAX_VALUE, 20));
    }

    @Test
    public void sleepIsClampedToGameTick() {
        long sleep = LoopTiming.sleepMillis(1L, 20);
        assertTrue(sleep >= 0 && sleep <= 20);
        assertEquals(20L, LoopTiming.sleepMillis(0L, 20));
    }

    @Test
    public void nonPositiveTickNeverSleeps() {
        assertEquals(0L, LoopTiming.sleepMillis(0L, 0));
        assertEquals(0L, LoopTiming.sleepMillis(0L, -5));
    }
}
