package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HudLayoutTest {

    private static final float EPS = 0.01f;

    private static TouchControlsState controls(int w, int h, float density) {
        TouchControlsState state = new TouchControlsState();
        state.configure(w, h, 0f, 0f, 0f, 0f, density);
        return state;
    }

    private static HudLayout layout(int w, int h, float density) {
        TouchControlsState controls = controls(w, h, density);
        return HudLayout.compute(w, h, density, 0f, 0f, 0f,
                controls.getTopRightLeft());
    }

    private static void assertInternalGeometry(HudLayout L, float density) {
        assertTrue(L.width > 0f && L.height > 0f);
        assertTrue(L.heartLeft >= L.left + L.padding - EPS);
        assertTrue(L.heartLeft + L.heartSize <= L.left + L.width + EPS);
        assertTrue(L.hpTextLeft > L.heartLeft + L.heartSize);
        assertTrue(L.barLeft >= L.left + L.padding - EPS);
        assertTrue(L.barRight() <= L.left + L.width - L.padding + EPS);
        assertTrue(L.barBottom() <= L.secondaryTop + EPS);
        assertTrue(L.secondaryCenterY > L.secondaryTop);
        assertTrue(L.secondaryTop + L.secondaryHeight <= L.bottom() + EPS);
        assertEquals(L.top + L.height, L.bottom(), EPS);
        assertTrue("key slot in heart row", L.keyLeft > L.hpTextLeft
                && L.keyLeft + L.keySize <= L.left + L.width - L.padding + EPS
                && L.keyTop >= L.heartTop - EPS
                && L.keyTop + L.keySize <= L.barTop + EPS);
        assertTrue("heart size dp", L.heartSize / density >= 27.9f
                && L.heartSize / density <= 32.1f);
        assertTrue("hp text dp", L.hpTextSize / density >= 19.9f
                && L.hpTextSize / density <= 24.1f);
        assertTrue("bar height dp", L.barHeight / density >= 11.9f
                && L.barHeight / density <= 14.1f);
        assertTrue("bar width dp", L.barWidth / density >= 180f
                && L.barWidth / density <= 240.1f);
        assertTrue("secondary text dp", L.secondaryTextSize / density >= 10f
                && L.secondaryTextSize / density <= 13f);
    }

    @Test
    public void fullHdPhoneLayoutIsReadableAndClearOfButtons() {
        int w = 2400;
        int h = 1080;
        float density = 420f / 160f;
        TouchControlsState controls = controls(w, h, density);
        HudLayout L = HudLayout.compute(w, h, density, 0f, 0f, 0f,
                controls.getTopRightLeft());
        assertFalse(L.compact);
        assertEquals(32f * density, L.heartSize, EPS);
        assertEquals(23f * density, L.hpTextSize, EPS);
        assertEquals(240f * density, L.barWidth, EPS);
        assertEquals(13f * density, L.barHeight, EPS);
        assertTrue(L.right() <= controls.getTopRightLeft()
                - HudLayout.GAP_TO_BUTTONS_DP * density + EPS);
        assertTrue(L.bottom() <= h);
        assertInternalGeometry(L, density);
    }

    @Test
    public void compact720pLayoutAdaptsWithoutOverlap() {
        int w = 1280;
        int h = 720;
        float density = 2f; // 640x360dp
        TouchControlsState controls = controls(w, h, density);
        HudLayout L = HudLayout.compute(w, h, density, 0f, 0f, 0f,
                controls.getTopRightLeft());
        assertTrue(L.compact);
        assertEquals(28f * density, L.heartSize, EPS);
        assertEquals(20f * density, L.hpTextSize, EPS);
        assertTrue(L.barWidth / density >= 180f && L.barWidth / density <= 240f);
        assertTrue(L.right() <= controls.getTopRightLeft()
                - HudLayout.GAP_TO_BUTTONS_DP * density + EPS);
        assertTrue(L.left + L.width <= w);
        assertTrue(L.bottom() <= h);
        assertInternalGeometry(L, density);
    }

    @Test
    public void fullHdLandscapeTabletLayoutFits() {
        int w = 1920;
        int h = 1080;
        float density = 420f / 160f;
        TouchControlsState controls = controls(w, h, density);
        HudLayout L = HudLayout.compute(w, h, density, 0f, 0f, 0f,
                controls.getTopRightLeft());
        assertFalse(L.compact);
        assertTrue(L.right() <= controls.getTopRightLeft()
                - HudLayout.GAP_TO_BUTTONS_DP * density + EPS);
        assertTrue(L.bottom() <= h);
        assertInternalGeometry(L, density);
    }

    @Test
    public void safeInsetsShiftPanelAndKeepItInsideView() {
        int w = 1920;
        int h = 1080;
        float density = 2.5f;
        float safeLeft = 55f;
        float safeTop = 30f;
        float safeRight = 20f;
        TouchControlsState controls = new TouchControlsState();
        controls.configure(w, h, safeLeft, safeRight, safeTop, 0f, density);
        HudLayout L = HudLayout.compute(w, h, density, safeLeft, safeTop,
                safeRight, controls.getTopRightLeft());
        assertEquals(safeLeft + 8f * density, L.left, EPS);
        assertEquals(safeTop + 8f * density, L.top, EPS);
        assertTrue(L.right() <= controls.getTopRightLeft()
                - HudLayout.GAP_TO_BUTTONS_DP * density + EPS);
        assertTrue(L.bottom() <= h);
        assertInternalGeometry(L, density);
    }
}
