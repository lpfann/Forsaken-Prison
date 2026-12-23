package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InventoryDollLayoutTest {

    private static final float[][] VIEWPORTS = {
            {914f, 411f}, // 2400x1080@420 voll
            {914f, 355f}, // 2400x1080@420 inkl. Insets
            {865f, 355f}, // 2400x1080@420 inkl. Cutout
            {850f, 380f}, // 2400x1080@420 mit reduzierten Insets
            {731f, 411f}, // 1920x1080@420
            {682f, 355f}, // 1920x1080@420 inkl. Insets
            {640f, 360f}, // 1280x720@320
            {600f, 340f}  // sehr kleine Fläche
    };

    private static InventoryDollLayout compute(float contentWidthDp, float contentHeightDp,
                                               InventoryLayout layout) {
        int panelWidthDp = Math.round(contentWidthDp * InventoryLayout.PANEL_SIZE_FRACTION);
        int leftPaneWidthDp = layout.leftPaneWidthDp(panelWidthDp);
        return InventoryDollLayout.compute(layout, leftPaneWidthDp);
    }

    @Test
    public void allSevenSocketsAndDollStayInsideAndNeverOverlap() {
        for (float[] vp : VIEWPORTS) {
            InventoryLayout layout = InventoryLayout.forContent(vp[0], vp[1]);
            InventoryDollLayout geo = compute(vp[0], vp[1], layout);
            int panelWidthDp = Math.round(vp[0] * InventoryLayout.PANEL_SIZE_FRACTION);
            int paneWidth = layout.leftPaneWidthDp(panelWidthDp);
            assertEquals("pane width", paneWidth, geo.paneWidthDp);
            assertEquals("content height", layout.leftContentHeightDp(1),
                    geo.contentHeightDp);

            InventoryDollLayout.Rect[] all = geo.allRects();
            assertEquals(9, all.length);
            assertEquals(7, geo.socketRects().length);
            for (InventoryDollLayout.Rect r : all) {
                assertTrue("positive width " + vp[0] + "x" + vp[1], r.width() > 0);
                assertTrue("positive height " + vp[0] + "x" + vp[1], r.height() > 0);
                assertTrue("inside pane " + vp[0] + "x" + vp[1],
                        r.inside(paneWidth, geo.contentHeightDp));
            }
            for (int i = 0; i < all.length; i++) {
                for (int j = i + 1; j < all.length; j++) {
                    assertFalse("overlap " + i + "/" + j + " at " + vp[0] + "x" + vp[1],
                            all[i].intersects(all[j]));
                }
            }
            // Character explicitly non-overlapping with every socket.
            for (InventoryDollLayout.Slot slot : InventoryDollLayout.Slot.values()) {
                assertFalse("doll overlaps " + slot + " at " + vp[0] + "x" + vp[1],
                        geo.doll.intersects(geo.socket(slot)));
            }
        }
    }

    @Test
    public void socketsFollowTheDiabloPaperDollArrangement() {
        for (float[] vp : VIEWPORTS) {
            InventoryLayout layout = InventoryLayout.forContent(vp[0], vp[1]);
            InventoryDollLayout geo = compute(vp[0], vp[1], layout);
            String at = " at " + vp[0] + "x" + vp[1];

            // Helm above the doll, centered over it.
            assertTrue(geo.helm.bottom <= geo.doll.top);
            assertTrue(geo.helm.left >= geo.doll.left);
            assertTrue(geo.helm.right <= geo.doll.right);

            // Weapon left of the doll, bow right of it.
            assertTrue(geo.weapon.right <= geo.doll.left);
            assertTrue(geo.bow.left >= geo.doll.right);
            assertTrue(geo.weapon.top >= geo.doll.top);
            assertTrue(geo.weapon.bottom <= geo.doll.bottom);
            assertTrue(geo.bow.top >= geo.doll.top);
            assertTrue(geo.bow.bottom <= geo.doll.bottom);

            // Gloves lower left, shield lower right, armor center below the doll.
            assertTrue(geo.gloves.top >= geo.doll.bottom);
            assertTrue(geo.shield.top >= geo.doll.bottom);
            assertTrue(geo.armor.top >= geo.doll.bottom);
            assertTrue(geo.gloves.right <= geo.doll.left);
            assertTrue(geo.shield.left >= geo.doll.right);
            assertTrue(geo.armor.left >= geo.doll.left);
            assertTrue(geo.armor.right <= geo.doll.right);
            assertEquals(geo.gloves.top, geo.armor.top);
            assertEquals(geo.armor.top, geo.shield.top);

            // Boots at the bottom center; stats strip below the grid.
            assertTrue(geo.boots.top >= geo.armor.bottom);
            assertTrue(geo.boots.left >= geo.doll.left);
            assertTrue(geo.boots.right <= geo.doll.right);
            assertTrue(geo.stats.top > geo.boots.bottom);
            assertEquals(geo.contentHeightDp, geo.stats.bottom
                    + layout.leftPanePaddingV);
            assertTrue(at, geo.stats.width() > 0);
        }
    }

    @Test
    public void socketTextWidthStaysReadableOnSupportedViewports() {
        for (float[] vp : VIEWPORTS) {
            InventoryLayout layout = InventoryLayout.forContent(vp[0], vp[1]);
            InventoryDollLayout geo = compute(vp[0], vp[1], layout);
            assertTrue("socket width " + vp[0] + "x" + vp[1], geo.socketWidthDp >= 79);
            assertTrue("center width " + vp[0] + "x" + vp[1],
                    geo.centerWidthDp >= geo.socketWidthDp);
            assertTrue("text width " + vp[0] + "x" + vp[1],
                    geo.socketTextWidthDp() >= 70);
            assertEquals(geo.socketWidthDp - 2 * layout.socketPaddingH,
                    geo.socketTextWidthDp());
        }
    }

    @Test
    public void heroStaysProminentAndGridFitsTallScreens() {
        InventoryLayout wide = InventoryLayout.forContent(914f, 411f);
        InventoryDollLayout wideGeo = compute(914f, 411f, wide);
        assertEquals(104, wideGeo.doll.height());
        assertTrue(wideGeo.doll.height() >= 100);
        int panelH = Math.round(411f * InventoryLayout.PANEL_SIZE_FRACTION);
        assertTrue(wideGeo.contentHeightDp <= wide.bodyHeightDp(panelH));

        InventoryLayout compact = InventoryLayout.forContent(640f, 360f);
        InventoryDollLayout compactGeo = compute(640f, 360f, compact);
        assertTrue(compactGeo.doll.height() >= 82);
        int cPanelH = Math.round(360f * InventoryLayout.PANEL_SIZE_FRACTION);
        assertTrue(compactGeo.contentHeightDp <= compact.bodyHeightDp(cPanelH));

        // On a short 355dp content surface the left pane scrolls instead of clipping.
        InventoryLayout shortWide = InventoryLayout.forContent(914f, 355f);
        InventoryDollLayout shortGeo = compute(914f, 355f, shortWide);
        int sPanelH = Math.round(355f * InventoryLayout.PANEL_SIZE_FRACTION);
        assertTrue(shortGeo.contentHeightDp > shortWide.bodyHeightDp(sPanelH));
        assertTrue(shortWide.rightListHeightDp(sPanelH) > 0);
    }

    @Test
    public void tinyViewportStillComputesNonOverlappingGeometry() {
        InventoryLayout layout = InventoryLayout.forContent(400f, 300f);
        InventoryDollLayout geo = compute(400f, 300f, layout);
        for (InventoryDollLayout.Rect r : geo.allRects()) {
            assertTrue(r.inside(geo.paneWidthDp, geo.contentHeightDp));
        }
        InventoryDollLayout.Rect[] all = geo.allRects();
        for (int i = 0; i < all.length; i++) {
            for (int j = i + 1; j < all.length; j++) {
                assertFalse(all[i].intersects(all[j]));
            }
        }
    }
}
