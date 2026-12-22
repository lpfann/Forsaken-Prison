package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InventoryLayoutTest {

    private static int panelWidth(float contentWidthDp) {
        return Math.round(contentWidthDp * InventoryLayout.PANEL_SIZE_FRACTION);
    }

    private static int panelHeight(float contentHeightDp) {
        return Math.round(contentHeightDp * InventoryLayout.PANEL_SIZE_FRACTION);
    }

    @Test
    public void wide2400x1080KeepsStandardLayout() {
        InventoryLayout layout = InventoryLayout.forContent(914f, 355f);
        assertFalse(layout.compact);
        assertEquals(0.42f, layout.leftWeight, 0.0001f);
        assertEquals(114, layout.armorLabelWidth);
        assertEquals(100, layout.itemButtonWidth);
        int panelH = panelHeight(355f);
        assertTrue(layout.leftContentHeightDp(1) <= layout.bodyHeightDp(panelH));
    }

    @Test
    public void smallerViewportsSelectCompactLayout() {
        assertTrue(InventoryLayout.forContent(731f, 411f).compact);
        assertTrue(InventoryLayout.forContent(640f, 360f).compact);
        assertTrue(InventoryLayout.forContent(600f, 340f).compact);
    }

    @Test
    public void compactBudgetFits1920x1080AtDensity420() {
        InventoryLayout m = InventoryLayout.forContent(731f, 411f);
        int panelW = panelWidth(731f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertEquals(314, left);
        assertEquals(340, right);
        // "Lederrüstung 4 Def" (19 chars, 12sp bold serif) needs ~120-132dp.
        assertTrue(m.armorValueWidthDp(left) >= 180);
        assertEquals(189, m.armorValueWidthDp(left));
        // "Flammenschwert +3" (17 chars) needs ~105-120dp; wraps if needed.
        assertTrue(m.itemLabelWidthDp(right) >= 160);
        int bodyH = m.bodyHeightDp(panelHeight(411f));
        assertEquals(341, bodyH);
        assertTrue(m.leftContentHeightDp(2) <= bodyH);
    }

    @Test
    public void compactBudgetFits1280x720AtDensity320() {
        InventoryLayout m = InventoryLayout.forContent(640f, 360f);
        int panelW = panelWidth(640f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertEquals(273, left);
        assertEquals(296, right);
        // "Körperrüstung:" 14 chars at 12sp fits the verified 104dp label column;
        // "Lederrüstung 4 Def" gets 148dp (>= the 144dp verified single-line in Round 5).
        assertEquals(104, m.armorLabelWidth);
        assertEquals(148, m.armorValueWidthDp(left));
        assertTrue(m.armorValueWidthDp(left) >= 144);
        // "Flammenschwert +3" gets 120dp; 2-line wrap allowed in 44dp row.
        assertEquals(120, m.itemLabelWidthDp(right));
        assertTrue(m.itemLabelWidthDp(right) >= 115);
        // Single-line buttons: "Verkaufen" 9 chars at 12sp + 4dp padding < 68dp.
        assertTrue(m.itemButtonWidth >= 68);
        int bodyH = m.bodyHeightDp(panelHeight(360f));
        assertEquals(293, bodyH);
        // Left stack with wrapped 2-line Werte text stays within the real
        // ~238dp body height measured on the 640x360dp device viewport.
        // Compact weapon/bow armor values are single-line (autosized for long
        // names), so only Werte can take two lines; stack height is 232dp
        // including the additional Bogen row under the shared "Waffen" header.
        assertEquals(232, m.leftContentHeightDp(2));
        assertTrue(m.leftContentHeightDp(2) <= 238);
        assertTrue(m.leftContentHeightDp(2) <= bodyH);
        // "Meisterbogen 8 Schaden, Rw 8" passt (kompakt ggf. autosized).
        int bowTextWidth = left - m.weaponIconDp - m.weaponTextGap;
        assertTrue(bowTextWidth >= 200);
    }

    @Test
    public void wideLayoutFitsBowRowWithinBody() {
        InventoryLayout m = InventoryLayout.forContent(914f, 355f);
        int panelH = panelHeight(355f);
        assertEquals(272, m.leftContentHeightDp(1));
        assertTrue(m.leftContentHeightDp(1) <= m.bodyHeightDp(panelH));
        int bowTextWidth = m.leftPaneWidthDp(panelWidth(914f)) - m.weaponIconDp - m.weaponTextGap;
        assertTrue(bowTextWidth >= 240);
    }

    @Test
    public void compactBudgetHasMarginDownTo600x340() {
        InventoryLayout m = InventoryLayout.forContent(600f, 340f);
        int panelW = panelWidth(600f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertEquals(255, left);
        assertEquals(276, right);
        assertEquals(130, m.armorValueWidthDp(left));
        assertEquals(100, m.itemLabelWidthDp(right));
        int bodyH = m.bodyHeightDp(panelHeight(340f));
        assertTrue(m.leftContentHeightDp(2) <= bodyH);
    }
}
