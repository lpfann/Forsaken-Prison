package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TargetFpsTest {

    @Test
    public void sixtyHertzAndBelowChoose60() {
        assertEquals(60, TargetFps.choose(59f));
        assertEquals(60, TargetFps.choose(60f));
        assertEquals(60, TargetFps.choose(89.4f));
        assertEquals(60, TargetFps.choose(0f));
        assertEquals(60, TargetFps.choose(-60f));
        assertEquals(60, TargetFps.choose(Float.NaN));
        assertEquals(60, TargetFps.choose(Float.POSITIVE_INFINITY));
        assertEquals(60, TargetFps.choose(Float.NEGATIVE_INFINITY));
    }

    @Test
    public void ninetyHertzRangeChooses90() {
        assertEquals(90, TargetFps.choose(89.5f));
        assertEquals(90, TargetFps.choose(89.9f));
        assertEquals(90, TargetFps.choose(90f));
        assertEquals(90, TargetFps.choose(119.4f));
    }

    @Test
    public void highRefreshChooses120() {
        assertEquals(120, TargetFps.choose(119.5f));
        assertEquals(120, TargetFps.choose(119.9f));
        assertEquals(120, TargetFps.choose(120f));
        assertEquals(120, TargetFps.choose(144f));
    }

    @Test
    public void clampKeepsTargetInSupportedWindow() {
        assertEquals(30, TargetFps.clamp(0));
        assertEquals(30, TargetFps.clamp(29));
        assertEquals(60, TargetFps.clamp(60));
        assertEquals(90, TargetFps.clamp(90));
        assertEquals(120, TargetFps.clamp(120));
        assertEquals(120, TargetFps.clamp(240));
    }
}
