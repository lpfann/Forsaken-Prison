package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Persistentes HUD liegt am Rand; nur was mit Kameraloch/Ecke kollidiert, rückt ein. */
public class HudAnchorTest {

    private static final int W = 3168;
    private static final int H = 1440;
    private static final float D = 3.5f;
    private static final float EDGE = 12f * D;
    private static final float HUD_EDGE = HudLayout.MARGIN_DP * D;
    private static final float[] SQUARE = {0f, 0f, 0f, 0f};

    /** Kameraloch mittig an der linken bzw. rechten Kante (beide Querlagen). */
    private static final float[] HOLE_LEFT = {0f, 660f, 130f, 780f};
    private static final float[] HOLE_RIGHT = {W - 130f, 660f, W, 780f};

    private static ScreenShape shape(float[] corners, float[]... cutouts) {
        return new ScreenShape(W, H, cutouts, corners);
    }

    private static TouchControlsState controls(ScreenShape s) {
        TouchControlsState c = new TouchControlsState();
        c.configure(s, D);
        return c;
    }

    private static HudLayout hud(ScreenShape s) {
        return HudLayout.compute(s, D, controls(s).getTopRightLeft());
    }

    private static void assertAtEdges(TouchControlsState c) {
        assertEquals(EDGE, c.getDpadCx() - c.getDpadRadius(), 0.01f);
        assertEquals(W - EDGE, c.getAttackCx() + c.getAttackRadius(), 0.01f);
        assertEquals(W - EDGE, c.getMenuRight(), 0.01f);
        assertEquals(EDGE, c.getMenuTop(), 0.01f);
    }

    @Test
    public void withoutCutoutEverythingSitsAtTheEdges() {
        ScreenShape s = shape(SQUARE);
        assertAtEdges(controls(s));
        assertEquals(HUD_EDGE, hud(s).left, 0.01f);
        assertEquals(HUD_EDGE, hud(s).top, 0.01f);
    }

    @Test
    public void holeOnTheLeftDoesNotPushTheHealthPanelInwards() {
        ScreenShape s = shape(SQUARE, HOLE_LEFT);
        assertEquals(HUD_EDGE, hud(s).left, 0.01f);
        assertAtEdges(controls(s));
    }

    @Test
    public void holeOnTheRightMovesOnlyTheCollidingRow() {
        TouchControlsState c = controls(shape(SQUARE, HOLE_RIGHT));
        assertAtEdges(c);
        assertTrue(c.getSkillCx(2) + c.getExtraRadius() <= HOLE_RIGHT[0]);
    }

    @Test
    public void holeInThePanelCornerMovesThePanelPastIt() {
        float[] hole = {0f, 40f, 120f, 150f};
        HudLayout L = hud(shape(SQUARE, hole));
        assertTrue(L.left >= 120f);
        assertTrue(L.left < 120f + 8f * D);
        assertEquals(HUD_EDGE, L.top, 0.01f);
    }

    @Test
    public void roundedCornersStayClear() {
        float r = 240f;
        ScreenShape s = shape(new float[]{r, r, r, r});
        TouchControlsState c = controls(s);
        HudLayout L = hud(s);
        assertTrue(L.left > HUD_EDGE);
        float rr = UiStyle.RADIUS_DP * D;
        assertTrue(Math.hypot(r - (L.left + rr), r - (L.top + rr)) <= r - rr + 0.5f);
        assertTrue(Math.hypot(r - (W - c.getMenuRight() + rr), r - (c.getMenuTop() + rr))
                <= r - rr + 0.5f);
    }

    @Test
    public void nothingOverlapsInEitherRotation() {
        float[] corners = {130f, 130f, 130f, 130f};
        for (float[] hole : new float[][]{HOLE_LEFT, HOLE_RIGHT}) {
            ScreenShape s = shape(corners, hole);
            TouchControlsState c = controls(s);
            HudLayout L = hud(s);
            float[][] boxes = {
                    {L.left, L.top, L.right(), L.bottom()},
                    circle(c.getDpadCx(), c.getDpadCy(), c.getDpadRadius()),
                    circle(c.getAttackCx(), c.getAttackCy(), c.getAttackRadius()),
                    circle(c.getActionCx(), c.getActionCy(), c.getActionRadius()),
                    circle(c.getPotionCx(), c.getPotionCy(), c.getPotionRadius()),
                    circle(c.getShootCx(), c.getShootCy(), c.getShootRadius()),
                    circle(c.getSlashCx(), c.getSlashCy(), c.getSlashRadius()),
                    circle(c.getDodgeCx(), c.getDodgeCy(), c.getExtraRadius()),
                    circle(c.getSkillCx(0), c.getSkillCy(), c.getExtraRadius()),
                    circle(c.getSkillCx(1), c.getSkillCy(), c.getExtraRadius()),
                    circle(c.getSkillCx(2), c.getSkillCy(), c.getExtraRadius()),
                    circle(c.getSkillCx(3), c.getSkillCy(), c.getExtraRadius()),
                    {c.getSkillsLeft(), c.getMenuTop(), c.getMenuRight(), c.getMenuBottom()},
            };
            for (int i = 0; i < boxes.length; i++) {
                float[] a = boxes[i];
                assertTrue("box " + i + " hits hole", disjoint(a, hole));
                for (int j = i + 1; j < boxes.length; j++) {
                    assertTrue("overlap " + i + "/" + j, disjoint(a, boxes[j]));
                }
            }
        }
    }

    private static boolean disjoint(float[] a, float[] b) {
        return a[2] <= b[0] || b[2] <= a[0] || a[3] <= b[1] || b[3] <= a[1];
    }

    private static float[] circle(float x, float y, float r) {
        return new float[]{x - r, y - r, x + r, y + r};
    }
}
