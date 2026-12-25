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

    @Test
    public void frameNanosIsSixtyFpsCadence() {
        assertEquals(16_666_666L, LoopTiming.frameNanos(60));
        assertEquals(0L, LoopTiming.frameNanos(0));
        assertEquals(0L, LoopTiming.frameNanos(-1));
    }

    @Test
    public void fixedDeadlineHoldsCadenceWithoutDrift() {
        long frame = LoopTiming.frameNanos(60);
        long now = 10_000_000L;
        long deadline = LoopTiming.nextDeadline(LoopTiming.RESET_DEADLINE, now, frame);
        long initialDeadline = now + frame;
        assertEquals(initialDeadline, deadline);
        // Tick-Arbeit dauert 1 ms; Deadline bleibt fest, kein Delta-Feedback.
        long prev = deadline;
        for (int i = 0; i < 120; i++) {
            now += 1_000_000L;
            assertEquals(prev, deadline);
            assertEquals(frame - 1_000_000L, LoopTiming.sleepNanos(now, deadline));
            now += LoopTiming.sleepNanos(now, deadline);
            assertEquals(deadline, now);
            deadline = LoopTiming.nextDeadline(deadline, now, frame);
            assertEquals(prev + frame, deadline);
            prev = deadline;
        }
        assertEquals(initialDeadline + 120 * frame, deadline);
    }

    @Test
    public void resetAfterPauseStartsFreshInterval() {
        long frame = LoopTiming.frameNanos(60);
        long now = 500_000_000L;
        long deadline = LoopTiming.nextDeadline(LoopTiming.RESET_DEADLINE, now, frame);
        assertEquals(now + frame, deadline);
        // Pause: Deadline zurücksetzen, nach langer Pause wieder frisch starten.
        long afterPause = now + 10_000_000_000L;
        long reset = LoopTiming.nextDeadline(LoopTiming.RESET_DEADLINE, afterPause, frame);
        assertEquals(afterPause + frame, reset);
        assertEquals(frame, LoopTiming.sleepNanos(afterPause, reset));
    }

    @Test
    public void hugeLagClampsInsteadOfSpiral() {
        long frame = LoopTiming.frameNanos(60);
        long now = 1_000_000_000L;
        long previous = 100_000_000L; // 900 ms zurück > ein Frame
        long clamped = LoopTiming.nextDeadline(previous, now, frame);
        assertEquals(now, clamped);
        assertEquals(0L, LoopTiming.sleepNanos(now, clamped));
        // Danach wieder normale Kadenz.
        long next = LoopTiming.nextDeadline(clamped, now + 1_000_000L, frame);
        assertEquals(now + frame, next);

        // Weniger als ein Frame Verspätung: kein Schlaf, aber kein Reset.
        long slightlyLate = LoopTiming.nextDeadline(now, now + frame / 2, frame);
        assertEquals(now + frame, slightlyLate);
    }

    @Test
    public void sleepNanosNeverNegative() {
        assertEquals(0L, LoopTiming.sleepNanos(100L, 100L));
        assertEquals(0L, LoopTiming.sleepNanos(100L, 50L));
        assertEquals(40L, LoopTiming.sleepNanos(100L, 140L));
    }
}
