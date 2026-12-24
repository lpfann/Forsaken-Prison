package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class XpProgressTest {

    private static final float EPS = 0.001f;

    @Test
    public void firstLevelStartsAtZero() {
        XpProgress p = XpProgress.of(25, 0, 100);
        assertEquals(0.25f, p.fraction, EPS);
        assertEquals("XP 25 / 100", p.label);
    }

    @Test
    public void laterLevelFillsFromPreviousThreshold() {
        assertEquals(0.5f, XpProgress.of(175, 100, 250).fraction, EPS);
    }

    @Test
    public void overshootAndUnderflowAreClamped() {
        assertEquals(1f, XpProgress.of(900, 100, 250).fraction, EPS);
        assertEquals(0f, XpProgress.of(10, 100, 250).fraction, EPS);
    }

    @Test
    public void maxLevelIsFull() {
        XpProgress p = XpProgress.of(6000, 5500, -1);
        assertEquals(1f, p.fraction, EPS);
        assertEquals("XP 6000 (max)", p.label);
    }

    @Test
    public void gainIsAnimatedTowardsTarget() {
        XpBarAnimator a = new XpBarAnimator();
        a.update(1, 0, 0f, 1000L);
        a.update(1, 50, 0.5f, 1016L);
        assertEquals(0f, a.shownFraction(1016L), EPS);
        float mid = a.shownFraction(1016L + XpBarAnimator.FILL_MS / 2);
        assertTrue(mid > 0f && mid < 0.5f);
        assertEquals(0.5f, a.shownFraction(1016L + XpBarAnimator.FILL_MS), EPS);
        assertTrue(a.gainGlow(1020L) > 0f);
        assertEquals(0f, a.levelFlash(1020L), EPS);
    }

    @Test
    public void levelUpFlashesAndRefillsFromZero() {
        XpBarAnimator a = new XpBarAnimator();
        a.update(1, 90, 0.9f, 0L);
        a.update(2, 110, 0.1f, 5000L);
        assertEquals(1f, a.levelFlash(5000L), EPS);
        assertEquals(0f, a.shownFraction(5000L), EPS);
        assertEquals(0f, a.levelFlash(5000L + XpBarAnimator.FLASH_MS), EPS);
    }

    @Test
    public void firstSnapshotAndLoadedSaveDoNotFlash() {
        XpBarAnimator a = new XpBarAnimator();
        a.update(5, 800, 0.2f, 0L);
        assertEquals(0f, a.levelFlash(0L), EPS);
        assertEquals(0.2f, a.shownFraction(0L), EPS);
        a.update(2, 120, 0.1f, 100L);
        assertEquals(0f, a.levelFlash(100L), EPS);
        assertEquals(0.1f, a.shownFraction(100L), EPS);
    }
}
