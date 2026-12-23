package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ShaderPipelineMathTest {

    @Test
    public void frameSize2400x996MatchesWorldPixels() {
        float ww = ViewportMath.worldWidth(2400, 996);
        float wh = ViewportMath.worldHeight(2400, 996);
        assertEquals(400f, wh, 0.0001f);
        assertEquals(964, ShaderPipelineMath.frameWidth(ww));
        assertEquals(400, ShaderPipelineMath.frameHeight(wh));
    }

    @Test
    public void frameSize1280x720MatchesWorldPixels() {
        float ww = ViewportMath.worldWidth(1280, 720);
        assertEquals(712, ShaderPipelineMath.frameWidth(ww));
        assertEquals(400, ShaderPipelineMath.frameHeight(
                ViewportMath.worldHeight(1280, 720)));
    }

    @Test
    public void frameSizeOtherAspects() {
        assertEquals(889, ShaderPipelineMath.frameWidth(
                ViewportMath.worldWidth(2400, 1080)));
        assertEquals(712, ShaderPipelineMath.frameWidth(
                ViewportMath.worldWidth(1920, 1080)));
        assertEquals(800, ShaderPipelineMath.frameWidth(
                ViewportMath.worldWidth(1280, 640)));
        assertEquals(400, ShaderPipelineMath.frameHeight(
                ViewportMath.worldHeight(1280, 640)));
    }

    @Test
    public void frameSizeGuardsInvalidInput() {
        assertEquals(1, ShaderPipelineMath.frameWidth(0f));
        assertEquals(1, ShaderPipelineMath.frameWidth(-5f));
        assertEquals(1, ShaderPipelineMath.frameWidth(Float.NaN));
        assertEquals(1, ShaderPipelineMath.frameHeight(Float.POSITIVE_INFINITY));
    }

    @Test
    public void halfResRoundsDownWithMinimumOne() {
        assertEquals(1, ShaderPipelineMath.halfRes(0));
        assertEquals(1, ShaderPipelineMath.halfRes(1));
        assertEquals(1, ShaderPipelineMath.halfRes(3));
        assertEquals(2, ShaderPipelineMath.halfRes(4));
        assertEquals(482, ShaderPipelineMath.halfRes(964));
        assertEquals(200, ShaderPipelineMath.halfRes(400));
    }

    @Test
    public void lowHpAmountIsZeroAboveThresholdOrDead() {
        assertEquals(0f, ShaderPipelineMath.lowHpAmount(36f, 100f, 1234L), 0.0001f);
        assertEquals(0f, ShaderPipelineMath.lowHpAmount(100f, 100f, 1234L), 0.0001f);
        assertEquals(0f, ShaderPipelineMath.lowHpAmount(0f, 100f, 1234L), 0.0001f);
        assertEquals(0f, ShaderPipelineMath.lowHpAmount(-5f, 100f, 1234L), 0.0001f);
        assertEquals(0f, ShaderPipelineMath.lowHpAmount(10f, 0f, 1234L), 0.0001f);
    }

    @Test
    public void lowHpAmountMatchesClassicAlphaRangeAndPulse() {
        float atThreshold = ShaderPipelineMath.lowHpAmount(35f, 100f, 0L);
        assertTrue(atThreshold >= ShaderPipelineMath.LOW_HP_ALPHA_MIN);
        assertTrue(atThreshold <= ShaderPipelineMath.LOW_HP_ALPHA_MAX);

        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (long t = 0; t < 2000L; t += 10L) {
            float amount = ShaderPipelineMath.lowHpAmount(20f, 100f, t);
            assertTrue(amount >= ShaderPipelineMath.LOW_HP_ALPHA_MIN - 0.0001f);
            assertTrue(amount <= ShaderPipelineMath.LOW_HP_ALPHA_MAX + 0.0001f);
            min = Math.min(min, amount);
            max = Math.max(max, amount);
        }
        assertTrue("Puls muss den Wertebereich sichtbar durchlaufen", max - min > 0.1f);
    }
}
