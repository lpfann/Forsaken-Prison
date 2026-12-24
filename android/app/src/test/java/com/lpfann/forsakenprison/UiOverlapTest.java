package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

/** HUD und Steuerung duerfen sich auf den Zielgeraeten nie ueberdecken. */
public class UiOverlapTest {

    private static void check(int w, int h, float density, float safeLeft, float safeRight) {
        TouchControlsState c = new TouchControlsState();
        c.configure(w, h, safeLeft, safeRight, 0f, 0f, density);
        HudLayout hud = HudLayout.compute(w, h, density, safeLeft, 0f, safeRight,
                c.getTopRightLeft());

        float[][] boxes = {
                {hud.left, hud.top, hud.right(), hud.bottom()},
                circle(c.getDpadCx(), c.getDpadCy(), c.getDpadRadius()),
                circle(c.getAttackCx(), c.getAttackCy(), c.getAttackRadius()),
                circle(c.getActionCx(), c.getActionCy(), c.getActionRadius()),
                circle(c.getPotionCx(), c.getPotionCy(), c.getPotionRadius()),
                circle(c.getShootCx(), c.getShootCy(), c.getShootRadius()),
                circle(c.getSlashCx(), c.getSlashCy(), c.getSlashRadius()),
                {c.getInventoryLeft(), c.getInventoryTop(), c.getInventoryRight(),
                        c.getInventoryBottom()},
                {c.getMenuLeft(), c.getMenuTop(), c.getMenuRight(), c.getMenuBottom()},
                {c.getMapLeft(), c.getMapTop(), c.getMapRight(), c.getMapBottom()},
                {c.getSkillsLeft(), c.getMenuTop(), c.getSkillsRight(), c.getMenuBottom()},
                circle(c.getDodgeCx(), c.getDodgeCy(), c.getExtraRadius()),
                circle(c.getSkillCx(0), c.getSkillCy(), c.getExtraRadius()),
                circle(c.getSkillCx(1), c.getSkillCy(), c.getExtraRadius()),
                circle(c.getSkillCx(2), c.getSkillCy(), c.getExtraRadius()),
                circle(c.getSkillCx(3), c.getSkillCy(), c.getExtraRadius()),
        };
        for (int i = 0; i < boxes.length; i++) {
            float[] a = boxes[i];
            assertTrue("box " + i + " in safe area", a[0] >= safeLeft && a[2] <= w - safeRight
                    && a[1] >= 0f && a[3] <= h);
            for (int j = i + 1; j < boxes.length; j++) {
                float[] b = boxes[j];
                assertTrue("overlap " + i + "/" + j,
                        a[2] <= b[0] || b[2] <= a[0] || a[3] <= b[1] || b[3] <= a[1]);
            }
        }
        assertTrue(hud.badgeLeft + hud.badgeSize <= hud.xpLeft);
        assertTrue(hud.xpLeft + hud.xpWidth <= hud.right() - hud.padding + 0.01f);
        assertTrue(hud.manaTop >= hud.barBottom());
        assertTrue(hud.xpTop >= hud.manaTop + hud.manaHeight);
        assertTrue(hud.xpTop + hud.xpHeight <= hud.secondaryTop);
    }

    private static float[] circle(float x, float y, float r) {
        return new float[]{x - r, y - r, x + r, y + r};
    }

    @Test
    public void fullHdPlus() {
        check(2400, 1080, 2.625f, 0f, 0f);
        check(2400, 1080, 2.625f, 110f, 0f);
        check(2400, 1080, 3f, 110f, 110f);
    }

    @Test
    public void onePlus13() {
        check(3168, 1440, 3.5f, 0f, 0f);
        check(3168, 1440, 3.5f, 140f, 0f);
        check(3168, 1440, 4f, 0f, 140f);
    }
}
