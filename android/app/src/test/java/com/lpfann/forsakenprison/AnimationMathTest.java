package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AnimationMathTest {

    @Test
    public void flagTransitionTriggersOnlyOnFalseToTrue() {
        assertTrue(AnimationMath.flagTurnedTrue(false, true));
        assertFalse(AnimationMath.flagTurnedTrue(true, true));
        assertFalse(AnimationMath.flagTurnedTrue(true, false));
        assertFalse(AnimationMath.flagTurnedTrue(false, false));
    }

    @Test
    public void hpIncreaseIgnoresInitialAndLowerValues() {
        assertFalse(AnimationMath.hpIncreased(-1, 50));
        assertFalse(AnimationMath.hpIncreased(50, 50));
        assertFalse(AnimationMath.hpIncreased(50, 40));
        assertTrue(AnimationMath.hpIncreased(40, 50));
    }

    @Test
    public void progressClampsAndReachesOneAtDuration() {
        assertEquals(0f, AnimationMath.progress(0L, 500L), 0.0001f);
        assertEquals(0f, AnimationMath.progress(-20L, 500L), 0.0001f);
        assertEquals(0.5f, AnimationMath.progress(250L, 500L), 0.0001f);
        assertEquals(1f, AnimationMath.progress(500L, 500L), 0.0001f);
        assertEquals(1f, AnimationMath.progress(900L, 500L), 0.0001f);
        assertEquals(1f, AnimationMath.progress(100L, 0L), 0.0001f);
    }

    @Test
    public void fadeAndParticleAlphaCurves() {
        assertEquals(1f, AnimationMath.fadeOut(0f), 0.0001f);
        assertEquals(0.5f, AnimationMath.fadeOut(0.5f), 0.0001f);
        assertEquals(0f, AnimationMath.fadeOut(1f), 0.0001f);
        assertEquals(0f, AnimationMath.fadeOut(2f), 0.0001f);

        assertEquals(0f, AnimationMath.particleAlpha(0f), 0.0001f);
        assertEquals(1f, AnimationMath.particleAlpha(0.15f), 0.0001f);
        float mid = AnimationMath.particleAlpha(0.5f);
        assertTrue(mid > 0f && mid < 1f);
        assertEquals(0f, AnimationMath.particleAlpha(1f), 0.0001f);
    }

    @Test
    public void easingAndRiseAreMonotonic() {
        assertEquals(0f, AnimationMath.easeOutCubic(0f), 0.0001f);
        assertEquals(1f, AnimationMath.easeOutCubic(1f), 0.0001f);
        float last = -1f;
        for (int i = 0; i <= 10; i++) {
            float p = i / 10f;
            float v = AnimationMath.easeOutCubic(p);
            assertTrue(v >= last);
            last = v;
            float rise = AnimationMath.floatRise(p, 100f);
            if (i > 0) {
                assertTrue(rise > 0f);
            }
        }
        assertEquals(0f, AnimationMath.floatRise(0f, 100f), 0.0001f);
        assertEquals(100f, AnimationMath.floatRise(1f, 100f), 0.0001f);
        assertEquals(100f, AnimationMath.riseOffset(1f, 100f), 0.0001f);
    }

    @Test
    public void hash01IsDeterministicAndInUnitRange() {
        for (int seed = -5; seed < 5; seed++) {
            for (int salt = 0; salt < 40; salt++) {
                float v = AnimationMath.hash01(seed, salt);
                assertTrue(v >= 0f && v < 1f);
                assertEquals(v, AnimationMath.hash01(seed, salt), 0f);
            }
        }
        assertTrue(AnimationMath.hash01(1, 1) != AnimationMath.hash01(1, 2));
    }

    @Test
    public void walkingMonsterDoesNotTriggerDeathPuff() {
        Map<Integer, int[]> prev = new HashMap<>();
        prev.put(1, new int[]{100, 100});
        prev.put(2, new int[]{200, 200});
        Map<Integer, int[]> current = new HashMap<>();
        // Monster 1 läuft weiter (gleiche ID, neue Koordinaten)
        current.put(1, new int[]{140, 100});
        // Monster 2 verschwindet (Tod)
        List<int[]> vanished = AnimationMath.vanishedPositions(prev, current);
        assertEquals(1, vanished.size());
        assertEquals(200, vanished.get(0)[0]);
        assertEquals(200, vanished.get(0)[1]);
    }

    @Test
    public void newMonsterDoesNotTriggerDeathPuff() {
        Map<Integer, int[]> prev = new HashMap<>();
        prev.put(1, new int[]{100, 100});
        Map<Integer, int[]> current = new HashMap<>();
        current.put(1, new int[]{100, 100});
        current.put(9, new int[]{300, 300});
        assertTrue(AnimationMath.vanishedPositions(prev, current).isEmpty());
    }

    @Test
    public void idleBobIsDeterministicBoundedAndTimeVarying() {
        long t0 = 1234567L;
        float a = AnimationMath.idleBob(3, 4, t0);
        float b = AnimationMath.idleBob(3, 4, t0);
        assertEquals(a, b, 0f);
        assertTrue(Math.abs(a) <= AnimationMath.IDLE_BOB_AMPLITUDE);
        boolean varies = false;
        for (long dt = 100L; dt <= AnimationMath.IDLE_BOB_CYCLE_MS; dt += 200L) {
            float v = AnimationMath.idleBob(3, 4, t0 + dt);
            assertTrue(Math.abs(v) <= AnimationMath.IDLE_BOB_AMPLITUDE);
            if (Math.abs(v - a) > 0.01f) {
                varies = true;
            }
        }
        assertTrue(varies);
        assertEquals(a, AnimationMath.idleBob(3, 4, t0 + AnimationMath.IDLE_BOB_CYCLE_MS), 1e-4f);
    }
}
