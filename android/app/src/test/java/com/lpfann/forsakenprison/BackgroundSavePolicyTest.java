package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BackgroundSavePolicyTest {

    @Test
    public void savesWhileGameIsActive() {
        assertTrue(BackgroundSavePolicy.shouldSaveOnPause(true, false, false));
    }

    @Test
    public void skipsWhenGameOverOverlayIsVisible() {
        assertFalse(BackgroundSavePolicy.shouldSaveOnPause(true, true, false));
    }

    @Test
    public void skipsWhenModelIsGameOver() {
        assertFalse(BackgroundSavePolicy.shouldSaveOnPause(true, false, true));
    }

    @Test
    public void skipsOutsideGameScreens() {
        assertFalse(BackgroundSavePolicy.shouldSaveOnPause(false, false, false));
    }

    @Test
    public void skipsGameOverEvenOutsideGame() {
        assertFalse(BackgroundSavePolicy.shouldSaveOnPause(false, true, true));
    }
}
