package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ViewportMathTest {

    private static final float EPS = 0.001f;

    @Test
    public void phone20x9FillsWidthWithTenRowsAndSquareTiles() {
        int w = 2400;
        int h = 1080;
        float scale = ViewportMath.scale(w, h);
        float worldW = ViewportMath.worldWidth(w, h);
        float worldH = ViewportMath.worldHeight(w, h);
        float cols = ViewportMath.visibleCols(w, h);
        float rows = ViewportMath.visibleRows(w, h);
        assertEquals(2.7f, scale, EPS);
        assertEquals(10f, rows, EPS);
        assertEquals(400f, worldH, EPS);
        assertTrue("cols=" + cols, cols >= 22f && cols <= 23f);
        assertEquals(w, worldW * scale, 0.01f);
        assertEquals(h, worldH * scale, 0.01f);
        assertEquals(scale * ViewportMath.FIELDSIZE,
                ViewportMath.worldHeight(w, h) * scale / ViewportMath.VISIBLE_ROWS, 0.001f);
    }

    @Test
    public void hd720pUsesHeightBasedSquareTiles() {
        int w = 1280;
        int h = 720;
        float scale = ViewportMath.scale(w, h);
        float worldW = ViewportMath.worldWidth(w, h);
        float worldH = ViewportMath.worldHeight(w, h);
        assertEquals(1.8f, scale, EPS);
        assertEquals(10f, ViewportMath.visibleRows(w, h), EPS);
        assertEquals(1280f / 72f, ViewportMath.visibleCols(w, h), 0.01f);
        assertEquals(72f, scale * ViewportMath.FIELDSIZE, EPS);
        assertEquals(w, worldW * scale, 0.01f);
        assertEquals(h, worldH * scale, 0.01f);
    }

    @Test
    public void fullHd16x9Matches720pAspect() {
        int w = 1920;
        int h = 1080;
        float scale = ViewportMath.scale(w, h);
        assertEquals(2.7f, scale, EPS);
        assertEquals(10f, ViewportMath.visibleRows(w, h), EPS);
        assertEquals(ViewportMath.visibleCols(1280, 720),
                ViewportMath.visibleCols(1920, 1080), 0.001f);
        assertEquals(w, ViewportMath.worldWidth(w, h) * scale, 0.01f);
        assertEquals(h, ViewportMath.worldHeight(w, h) * scale, 0.01f);
    }

    @Test
    public void tablet16x10ShowsSixteenByTenTiles() {
        int w = 1280;
        int h = 800;
        assertEquals(2f, ViewportMath.scale(w, h), EPS);
        assertEquals(16f, ViewportMath.visibleCols(w, h), EPS);
        assertEquals(10f, ViewportMath.visibleRows(w, h), EPS);
        assertEquals(640f, ViewportMath.worldWidth(w, h), EPS);
        assertEquals(400f, ViewportMath.worldHeight(w, h), EPS);
    }

    @Test
    public void cameraKeepsPlayerCenteredAtAllEdgesWithoutClamping() {
        int[][] viewports = {{2400, 1080}, {1280, 720}};
        for (int[] vp : viewports) {
            float worldW = ViewportMath.worldWidth(vp[0], vp[1]);
            float worldH = ViewportMath.worldHeight(vp[0], vp[1]);
            float field = ViewportMath.FIELDSIZE;
            // Spieler in der linken oberen Ecke (Tile 0,0, Mitte 20,20).
            float cornerX = field / 2f;
            float cornerY = field / 2f;
            float vx = ViewportMath.viewportX(cornerX, worldW);
            float vy = ViewportMath.viewportY(cornerY, worldH);
            assertEquals("corner player viewport x " + vp[0],
                    cornerX - worldW / 2f, vx, EPS);
            assertEquals("corner player viewport y " + vp[0],
                    cornerY - worldH / 2f, vy, EPS);
            // Sichtbare Welt ragt negativ über die Karte hinaus.
            assertTrue(vx < 0f);
            assertTrue(vy < 0f);
            // Spielermitte bleibt exakt in der Viewport-Mitte.
            assertEquals(worldW / 2f, cornerX - vx, EPS);
            assertEquals(worldH / 2f, cornerY - vy, EPS);
            // Rechte untere Ecke einer 40x40-Karte (letztes Tile bei 1560..1600).
            float farX = 39 * field + field / 2f;
            float farY = 39 * field + field / 2f;
            float mapW = 40 * field;
            float mapH = 40 * field;
            float vx2 = ViewportMath.viewportX(farX, worldW);
            float vy2 = ViewportMath.viewportY(farY, worldH);
            assertEquals(farX - worldW / 2f, vx2, EPS);
            assertEquals(farY - worldH / 2f, vy2, EPS);
            assertTrue(vx2 + worldW > mapW);
            assertTrue(vy2 + worldH > mapH);
            assertEquals(worldW / 2f, farX - vx2, EPS);
            assertEquals(worldH / 2f, farY - vy2, EPS);
        }
    }

    @Test
    public void cameraCentersEvenWhenMapIsSmallerThanViewport() {
        float worldW = 800f;
        float worldH = 400f;
        assertEquals(-350f, ViewportMath.viewportX(50f, worldW), EPS);
        assertEquals(-50f, ViewportMath.viewportX(350f, worldW), EPS);
        assertEquals(-170f, ViewportMath.viewportY(30f, worldH), EPS);
        assertEquals(-120f, ViewportMath.viewportY(80f, worldH), EPS);
        // Ungültige Welten liefern neutrale Offsets statt NaN/Infinity.
        assertEquals(0f, ViewportMath.viewportX(100f, 0f), EPS);
        assertEquals(0f, ViewportMath.viewportY(100f, -1f), EPS);
        assertEquals(0f, ViewportMath.viewportX(Float.NaN, worldW), EPS);
    }

    @Test
    public void tinyAndOddSizesNeverProduceNegativeOrNonFiniteWorld() {
        int[][] sizes = {{1, 1}, {0, 0}, {101, 37}, {1366, 768}, {999, 1},
                {1, 999}, {-10, -5}, {1, 0}};
        for (int[] s : sizes) {
            int w = s[0];
            int h = s[1];
            float scale = ViewportMath.scale(w, h);
            float worldW = ViewportMath.worldWidth(w, h);
            float worldH = ViewportMath.worldHeight(w, h);
            assertTrue("scale " + w + "x" + h, scale > 0f && !Float.isNaN(scale)
                    && !Float.isInfinite(scale));
            assertTrue("worldW " + w + "x" + h, worldW >= 0f && !Float.isNaN(worldW));
            assertTrue("worldH " + w + "x" + h, worldH >= 0f && !Float.isNaN(worldH));
            assertTrue(ViewportMath.visibleCols(w, h) >= 0f);
            assertTrue(ViewportMath.visibleRows(w, h) >= 0f);
        }
    }

    @Test
    public void lightmapWidthMatchesWorldAspectAtUniformScale() {
        float worldW = ViewportMath.worldWidth(2400, 1080);
        float worldH = ViewportMath.worldHeight(2400, 1080);
        int lmW = ViewportMath.lightmapWidth(worldW, worldH, 200);
        float scale = 200f / worldH;
        assertTrue(lmW >= (int) Math.ceil(worldW * scale));
        assertEquals(445, lmW);
        // 16:10 bleibt exakt 320x200
        assertEquals(320, ViewportMath.lightmapWidth(640f, 400f, 200));
        // Kleine/ungültige Welten bleiben positiv
        assertTrue(ViewportMath.lightmapWidth(0f, 400f, 200) >= 1);
        assertTrue(ViewportMath.lightmapWidth(640f, 0f, 200) >= 1);
    }
}
