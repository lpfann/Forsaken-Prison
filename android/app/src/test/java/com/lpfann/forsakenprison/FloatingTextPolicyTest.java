package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FloatingTextPolicyTest {

    private static final int T = 40;

    private static boolean[][] fogWithVisible(int x, int y) {
        boolean[][] fog = new boolean[5][5];
        for (boolean[] row : fog) {
            Arrays.fill(row, true);
        }
        fog[y][x] = false;
        return fog;
    }

    @Test
    public void damageNeedsVisibleOriginTileEvenAfterRising() {
        boolean[][] fog = fogWithVisible(2, 2);
        assertTrue(FogRenderPolicy.shouldDrawText(fog, "7", 2 * T, 2 * T - 20, T));
        assertFalse(FogRenderPolicy.shouldDrawText(fog, "7", 3 * T, 2 * T, T));
        assertFalse(FogRenderPolicy.shouldDrawText(fog, "0", 2 * T, 3 * T - 5, T));
    }

    @Test
    public void rewardsThePlayerCausedAlwaysShow() {
        boolean[][] fog = fogWithVisible(0, 0);
        assertTrue(FogRenderPolicy.shouldDrawText(fog, "+30 XP", 3 * T, 3 * T, T));
        assertTrue(FogRenderPolicy.shouldDrawText(fog, "Schwert gefunden", 3 * T, 4 * T, T));
        assertTrue(FogRenderPolicy.shouldDrawText(fog, "LEVEL UP!", 3 * T, 3 * T, T));
        assertFalse(FogRenderPolicy.shouldDrawText(fog, null, 0, 0, T));
    }
}
