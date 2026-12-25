package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GameModePolicyTest {

    @Test
    public void performanceUsesDisplayTarget() {
        assertEquals(120, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_PERFORMANCE, 120));
        assertEquals(90, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_PERFORMANCE, 90));
        assertEquals(60, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_PERFORMANCE, 60));
    }

    @Test
    public void batteryCapsAt60() {
        assertEquals(60, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_BATTERY, 120));
        assertEquals(60, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_BATTERY, 90));
        assertEquals(60, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_BATTERY, 60));
        // Display mit < 60 Hz behält sein Ziel (nur geklemmt).
        assertEquals(45, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_BATTERY, 45));
    }

    @Test
    public void standardUnsupportedCustomAndUnknownUseDisplayTarget() {
        int[] modes = {
                GameModePolicy.GAME_MODE_STANDARD,
                GameModePolicy.GAME_MODE_UNSUPPORTED,
                GameModePolicy.GAME_MODE_CUSTOM,
                99,
                -1
        };
        for (int mode : modes) {
            assertEquals(120, GameModePolicy.targetFps(mode, 120));
            assertEquals(90, GameModePolicy.targetFps(mode, 90));
            assertEquals(60, GameModePolicy.targetFps(mode, 60));
        }
    }

    @Test
    public void targetIsClampedToSupportedWindow() {
        assertEquals(120, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_PERFORMANCE, 240));
        assertEquals(30, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_PERFORMANCE, 10));
        assertEquals(30, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_BATTERY, 0));
        assertEquals(120, GameModePolicy.targetFps(GameModePolicy.GAME_MODE_STANDARD, 200));
    }

    @Test
    public void labelsAreReadable() {
        assertEquals("Performance", GameModePolicy.label(GameModePolicy.GAME_MODE_PERFORMANCE));
        assertEquals("Standard", GameModePolicy.label(GameModePolicy.GAME_MODE_STANDARD));
        assertEquals("Akku", GameModePolicy.label(GameModePolicy.GAME_MODE_BATTERY));
        assertEquals("Benutzerdefiniert", GameModePolicy.label(GameModePolicy.GAME_MODE_CUSTOM));
        assertEquals("Nicht unterstützt", GameModePolicy.label(GameModePolicy.GAME_MODE_UNSUPPORTED));
        assertEquals("Unbekannt", GameModePolicy.label(42));
    }
}
