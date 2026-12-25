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
        InventoryLayout layout = InventoryLayout.forContent(914f, 411f);
        assertFalse(layout.compact);
        assertEquals(0.48f, layout.leftWeight, 0.0001f);
        assertEquals(16f, layout.itemTextSp, 0.0001f);
        assertEquals(15f, layout.itemButtonTextSp, 0.0001f);
        assertEquals(14.5f, layout.statsTextSp, 0.0001f);
        assertEquals(26f, layout.headerTitleSp, 0.0001f);
        assertEquals(94, layout.itemButtonWidth);
        assertEquals(50, layout.itemButtonHeight);
        assertEquals(66, layout.itemRowHeight);
        assertEquals(14f, layout.itemDetailTextSp, 0.0001f);
        assertTrue(layout.itemListBottomPadding >= 10);
        assertEquals(7f, layout.dollMinTextSp, 0.0001f);
        assertEquals(19, layout.dollNameHeight);
        assertTrue(layout.itemLabelHeight + 18 <= layout.itemRowHeight - 4);
        assertTrue(layout.closeHeight >= 48);
        int panelH = panelHeight(411f);
        // Full 2400x1080 content height: doll + sockets + stats fit without scroll.
        assertEquals(337, layout.leftContentHeightDp(1));
        assertTrue(layout.leftContentHeightDp(1) <= layout.bodyHeightDp(panelH));
        assertTrue(layout.rightListHeightDp(panelH) > 0);
    }

    @Test
    public void leftColumnFitsLargePhonesEvenWithSystemInsets() {
        // 3168x1440@510 (994x452) und 2400x1080@420 (914x411), jeweils voll und
        // abzüglich Kamera-Loch (Breite) und Gestenbereichen (Höhe).
        float[][] sizes = {{994f, 452f}, {954f, 392f}, {954f, 372f},
                {914f, 411f}, {874f, 363f}, {874f, 340f}};
        for (float[] s : sizes) {
            InventoryLayout m = InventoryLayout.forContent(s[0], s[1]);
            String at = " at " + s[0] + "x" + s[1];
            int left = m.leftPaneWidthDp(panelWidth(s[0])) - m.scrollbarInsetDp;
            InventoryDollLayout geo = InventoryDollLayout.compute(m, left);
            // 1dp Reserve für px-Rundung.
            assertTrue("fits" + at,
                    geo.contentHeightDp + 1 <= m.bodyHeightDp(panelHeight(s[1])));
            assertTrue("touch target" + at, m.dollSocketHeight >= 48);
            assertTrue("doll" + at, m.dollCharacterHeight >= 64);
            // Icon + Name + Stat + Padding passen in den Sockel.
            assertTrue("socket content" + at, m.dollIconDp + m.dollNameHeight
                    + Math.ceil(m.dollStatSp * 1.15f) + 2 * m.socketPaddingV
                    <= m.dollSocketHeight);
        }
    }

    @Test
    public void smallerViewportsSelectCompactLayout() {
        assertFalse(InventoryLayout.forContent(850f, 380f).compact);
        assertTrue(InventoryLayout.forContent(731f, 411f).compact);
        assertTrue(InventoryLayout.forContent(640f, 360f).compact);
        assertTrue(InventoryLayout.forContent(600f, 340f).compact);
        assertTrue(InventoryLayout.forContent(400f, 300f).compact);
    }

    @Test
    public void compactBudgetFits1920x1080AtDensity420() {
        InventoryLayout m = InventoryLayout.forContent(731f, 411f);
        assertTrue(m.compact);
        assertEquals(14f, m.itemTextSp, 0.0001f);
        assertEquals(14f, m.itemButtonTextSp, 0.0001f);
        assertEquals(13f, m.statsTextSp, 0.0001f);
        assertEquals(56, m.itemRowHeight);
        assertEquals(48, m.itemButtonHeight);
        assertEquals(12.5f, m.itemDetailTextSp, 0.0001f);
        assertEquals(7f, m.dollMinTextSp, 0.0001f);
        assertEquals(17, m.dollNameHeight);
        assertTrue(m.itemListBottomPadding >= 10);
        assertTrue(m.itemLabelHeight + 15 <= m.itemRowHeight - 4);
        assertTrue(m.closeHeight >= 48);
        int panelW = panelWidth(731f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertEquals(314, left);
        assertEquals(355, right);
        // Scrollleisten-Inset (7dp) wird vom Zeileninhalt abgezogen.
        assertEquals(7, m.scrollbarInsetDp);
        // "Magisches Schwert +7" (20 chars, 14sp) gets ~142dp; wraps at most 2 lines.
        assertEquals(142, m.itemLabelWidthDp(right));
        assertTrue(m.itemLabelWidthDp(right) >= 140);
        int bodyH = m.bodyHeightDp(panelHeight(411f));
        assertEquals(342, bodyH);
        assertEquals(291, m.leftContentHeightDp(1));
        assertTrue(m.leftContentHeightDp(1) <= bodyH);
        assertEquals(313, m.rightListHeightDp(panelHeight(411f)));
        assertTrue(m.rightListHeightDp(panelHeight(411f)) > m.itemRowHeight * 4);
    }

    @Test
    public void compactBudgetFits1280x720AtDensity320() {
        InventoryLayout m = InventoryLayout.forContent(640f, 360f);
        assertTrue(m.compact);
        int panelW = panelWidth(640f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertEquals(273, left);
        assertEquals(308, right);
        assertEquals(95, m.itemLabelWidthDp(right));
        assertTrue(m.itemLabelWidthDp(right) >= 95);
        assertEquals(76, m.itemButtonWidth);
        assertEquals(48, m.itemButtonHeight);
        assertEquals(56, m.itemRowHeight);
        assertEquals(32, m.itemIconDp);
        int bodyH = m.bodyHeightDp(panelHeight(360f));
        assertEquals(293, bodyH);
        assertEquals(291, m.leftContentHeightDp(1));
        assertTrue(m.leftContentHeightDp(1) <= bodyH);
        assertEquals(264, m.rightListHeightDp(panelHeight(360f)));
        // Row: padding + icon + gaps + buttons + label fits the right pane exactly.
        int fixed = 2 * m.itemRowPadH + m.itemIconDp + m.itemLabelGapLeft
                + m.itemLabelGapRight + 2 * m.itemButtonWidth + m.itemButtonGap;
        assertEquals(right - m.scrollbarInsetDp, fixed + m.itemLabelWidthDp(right));
    }

    @Test
    public void wideInsetBudgetStillFitsSocketsWithScrollFallback() {
        InventoryLayout m = InventoryLayout.forContent(850f, 380f);
        assertFalse(m.compact);
        int panelW = panelWidth(850f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertEquals(371, left);
        assertEquals(402, right);
        assertEquals(135, m.itemLabelWidthDp(right));
        assertTrue(m.itemLabelWidthDp(right) >= 130);
        int bodyH = m.bodyHeightDp(panelHeight(380f));
        assertEquals(308, bodyH);
        assertTrue(m.rightListHeightDp(panelHeight(380f)) > 0);
        // Short height: the left column shrinks instead of scrolling.
        assertTrue(m.leftContentHeightDp(1) <= bodyH);
        int fixed = 2 * m.itemRowPadH + m.itemIconDp + m.itemLabelGapLeft
                + m.itemLabelGapRight + 2 * m.itemButtonWidth + m.itemButtonGap;
        assertEquals(right - m.scrollbarInsetDp, fixed + m.itemLabelWidthDp(right));
    }

    @Test
    public void compactBudgetHasMarginDownTo600x340() {
        InventoryLayout m = InventoryLayout.forContent(600f, 340f);
        assertTrue(m.compact);
        int panelW = panelWidth(600f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertEquals(255, left);
        assertEquals(288, right);
        assertEquals(75, m.itemLabelWidthDp(right));
        assertTrue(m.itemLabelWidthDp(right) >= 72);
        int bodyH = m.bodyHeightDp(panelHeight(340f));
        assertEquals(273, bodyH);
        assertEquals(244, m.rightListHeightDp(panelHeight(340f)));
        assertTrue(m.rightListHeightDp(panelHeight(340f)) > m.itemRowHeight * 4);
        assertTrue(m.leftContentHeightDp(1) <= bodyH);
    }

    @Test
    public void tinyViewportStillHasPositiveAreas() {
        InventoryLayout m = InventoryLayout.forContent(400f, 300f);
        assertTrue(m.compact);
        int panelW = panelWidth(400f);
        int left = m.leftPaneWidthDp(panelW);
        int right = m.rightPaneWidthDp(panelW);
        assertTrue(left > 0);
        assertTrue(right > 0);
        assertEquals(0, m.itemLabelWidthDp(right));
        assertTrue(m.bodyHeightDp(panelHeight(300f)) > 0);
        assertTrue(m.rightListHeightDp(panelHeight(300f)) > 0);
    }

    @Test
    public void typographyAndTouchTargetsAreLarger() {
        InventoryLayout wide = InventoryLayout.forContent(914f, 411f);
        InventoryLayout compact = InventoryLayout.forContent(640f, 360f);
        assertTrue(wide.itemTextSp >= 16f);
        assertTrue(wide.itemButtonTextSp >= 15f);
        assertTrue(wide.statsTextSp >= 14f);
        assertTrue(wide.emptyTextSp >= 16f);
        assertTrue(wide.itemIconDp >= 36);
        assertTrue(wide.itemButtonHeight >= 48);
        assertTrue(compact.itemTextSp >= 14f);
        assertTrue(compact.itemButtonTextSp >= 14f);
        assertTrue(compact.statsTextSp >= 13f);
        assertTrue(compact.itemIconDp >= 30);
        assertTrue(compact.itemButtonHeight >= 40);
        assertTrue(compact.closeHeight >= 40);
        assertTrue(compact.closeWidth >= 90);
    }
}
