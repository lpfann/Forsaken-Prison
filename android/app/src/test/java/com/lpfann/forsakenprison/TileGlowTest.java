package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TileGlowTest {
    @Test
    public void onlyVisibleTilesPulse() {
        assertEquals(TileGlow.Mode.PULSE, TileGlow.mode("Key", true, true));
        assertEquals(TileGlow.Mode.PULSE, TileGlow.mode("Stairs", true, true));
        assertEquals(TileGlow.Mode.STATIC, TileGlow.mode("Stairs", false, true));
        assertEquals(TileGlow.Mode.NONE, TileGlow.mode("Stairs", false, false));
        assertEquals(TileGlow.Mode.NONE, TileGlow.mode("Key", false, true));
        assertEquals(TileGlow.Mode.NONE, TileGlow.mode("Coin", true, true));
    }

    @Test
    public void colorsShowKindAndLock() {
        assertEquals(TileGlow.GOLD, TileGlow.color("Key", false));
        assertEquals(TileGlow.RED, TileGlow.color("Stairs", true));
        assertEquals(TileGlow.GREEN, TileGlow.color("Stairs", false));
    }

    @Test
    public void pulseIsGentleAndPeriodic() {
        float min = 1f;
        float max = 0f;
        for (long t = 0; t <= TileGlow.PERIOD_MILLIS; t += 20) {
            float s = TileGlow.strength(t);
            min = Math.min(min, s);
            max = Math.max(max, s);
        }
        assertTrue(min >= 0.6f && min < 0.75f);
        assertTrue(max <= 1f && max > 0.95f);
        assertEquals(TileGlow.strength(100), TileGlow.strength(100 + TileGlow.PERIOD_MILLIS),
                0.001f);
    }
}
