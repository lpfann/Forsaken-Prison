package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

import Spiel.model.Vision;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Geometrie des pixelgenauen Sichtpolygons. */
public class VisibilityPolygonTest {

    private static final float R = Vision.RADIUS;

    private static char[][] rock(int w, int h) {
        char[][] map = new char[h][w];
        for (char[] row : map) {
            Arrays.fill(row, '*');
        }
        return map;
    }

    private static void carve(char[][] map, int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                map[y][x] = ' ';
            }
        }
    }

    /** Oberer Raum (y 1..7), Wand in Zeile 8 mit Tür bei x=10, unterer Raum y 9..14. */
    private static char[][] doorMap(char door) {
        char[][] map = rock(21, 16);
        carve(map, 1, 1, 19, 7);
        carve(map, 1, 9, 19, 14);
        map[8][10] = door;
        return map;
    }

    private static VisibilityPolygon poly(char[][] map, float ox, float oy) {
        VisibilityPolygon p = new VisibilityPolygon();
        p.compute(map, ox, oy, R);
        return p;
    }

    /** Ausdehnung des Polygons auf der Zeile y: {min, max}. */
    private static double[] span(VisibilityPolygon p, double y) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0, n = p.size(); i < n; i++) {
            int j = (i + 1) % n;
            double ay = p.y(i);
            double by = p.y(j);
            if ((ay > y) != (by > y)) {
                double x = p.x(i) + (p.x(j) - p.x(i)) * (y - ay) / (by - ay);
                min = Math.min(min, x);
                max = Math.max(max, x);
            }
        }
        return new double[]{min, max};
    }

    @Test
    public void openRoomIsCovered() {
        char[][] map = rock(20, 14);
        carve(map, 2, 2, 17, 11);
        VisibilityPolygon p = poly(map, 5.3f, 6.7f);
        for (float y = 2.02f; y < 12f; y += 0.245f) {
            for (float x = 2.02f; x < 18f; x += 0.245f) {
                assertTrue(x + "," + y, p.contains(x, y));
            }
        }
        assertFalse(p.contains(1.9f, 6f));
        assertFalse(p.contains(10f, 12.1f));
        assertTrue("Raum ist ein Rechteck: " + p.size(), p.size() <= 8);
    }

    @Test
    public void doorGapWidthMatchesSimilarTriangles() {
        char[][] map = doorMap(' ');
        float[][] origins = {{10.5f, 11.5f}, {10.03125f, 11.25f}, {10.96875f, 12.5f},
                {10.25f, 10.0f}, {9.2f, 12.0f}, {10.5f, 13.71875f}};
        for (float[] o : origins) {
            VisibilityPolygon p = poly(map, o[0], o[1]);
            for (double t = 7.5; t > 2.0; t -= 1.25) {
                double left = Math.max(project(o, 10, 9, t), project(o, 10, 8, t));
                double right = Math.min(project(o, 11, 9, t), project(o, 11, 8, t));
                left = Math.max(left, 1);
                right = Math.min(right, 20);
                double[] s = span(p, t);
                assertEquals("links " + o[0] + "," + o[1] + " y=" + t, left, s[0], 0.005);
                assertEquals("rechts " + o[0] + "," + o[1] + " y=" + t, right, s[1], 0.005);
            }
        }
    }

    /** x des Strahls Ursprung -> (edgeX, edgeY), verlängert bis zur Zeile t. */
    private static double project(float[] o, double edgeX, double edgeY, double t) {
        return o[0] + (edgeX - o[0]) * (o[1] - t) / (o[1] - edgeY);
    }

    @Test
    public void walkingByOnePixelMovesBoundaryOnlySlightly() {
        char[][] map = doorMap(' ');
        VisibilityPolygon p = new VisibilityPolygon();
        double[] prev = null;
        for (int px = 9 * 32 + 16; px <= 11 * 32 + 16; px++) {
            p.compute(map, px / 32f, 12.5f, R);
            double[] s = span(p, 4.0);
            if (prev != null) {
                // Hebelverhältnis höchstens (12.5-4)/(12.5-9) = 2.43 px je Pixel.
                assertTrue(Math.abs(s[0] - prev[0]) <= 2.5 / 32);
                assertTrue(Math.abs(s[1] - prev[1]) <= 2.5 / 32);
            }
            prev = s;
        }
    }

    @Test
    public void noLeakThroughDiagonalWallCorner() {
        char[][] map = rock(12, 12);
        carve(map, 1, 1, 10, 10);
        // Diagonale Wandkette von links unten nach rechts oben.
        for (int i = 1; i <= 10; i++) {
            map[11 - i][i] = '*';
        }
        for (float[] o : new float[][]{{2.5f, 2.5f}, {3f, 3f}, {4.5f, 4.5f}, {1.03125f, 8f}}) {
            VisibilityPolygon p = poly(map, o[0], o[1]);
            for (int y = 1; y <= 10; y++) {
                for (int x = 1; x <= 10; x++) {
                    if (x + y > 11) {
                        assertFalse(o[0] + "," + o[1] + " -> " + x + "," + y,
                                p.contains(x + 0.5f, y + 0.5f));
                    }
                }
            }
        }
    }

    @Test
    public void closedDoorBlocksAndOpenDoorDoesNot() {
        assertFalse(poly(doorMap('D'), 10.5f, 11.5f).contains(10.5f, 4.5f));
        assertTrue(poly(doorMap(' '), 10.5f, 11.5f).contains(10.5f, 4.5f));
    }

    @Test
    public void originOnTileBordersAndCorners() {
        char[][] map = doorMap(' ');
        float[][] origins = {{10f, 12f}, {11f, 9f}, {10f, 8.5f}, {10.5f, 9f}, {1f, 9f},
                {20f, 15f}, {10f, 8f}};
        for (float[] o : origins) {
            VisibilityPolygon p = poly(map, o[0], o[1]);
            assertTrue(o[0] + "," + o[1], p.size() >= 3);
            for (int i = 0; i < p.size(); i++) {
                assertTrue(p.x(i) >= 1f && p.x(i) <= 20f && p.y(i) >= 1f && p.y(i) <= 15f);
            }
        }
        assertTrue(poly(map, 10f, 12f).contains(3.5f, 13.5f));
        assertFalse(poly(map, 10f, 12f).contains(3.5f, 3.5f));
    }

    @Test
    public void radiusBoundsThePolygon() {
        char[][] map = rock(60, 60);
        carve(map, 1, 1, 58, 58);
        VisibilityPolygon p = poly(map, 30.5f, 30.5f);
        for (int i = 0; i < p.size(); i++) {
            double d = Math.hypot(p.x(i) - 30.5, p.y(i) - 30.5);
            assertTrue("" + d, d <= R + 0.1 && d >= R - 0.1);
        }
        assertTrue(p.contains(30.5f + R, 30.5f));
    }

    private static char[][] randomDungeon(long seed) {
        Random rnd = new Random(seed);
        char[][] map = rock(40, 40);
        for (int y = 1; y < 39; y++) {
            for (int x = 1; x < 39; x++) {
                map[y][x] = rnd.nextInt(100) < 22 ? '*' : ' ';
            }
        }
        return map;
    }

    @Test
    public void agreesWithVisionFromTileCentres() {
        Random rnd = new Random(7);
        for (int seed = 0; seed < 40; seed++) {
            char[][] map = randomDungeon(seed);
            int hx = 1 + rnd.nextInt(38);
            int hy = 1 + rnd.nextInt(38);
            map[hy][hx] = ' ';
            boolean[][] fog = new boolean[40][40];
            Vision.computeFog(map, hx, hy, fog);
            VisibilityPolygon p = poly(map, hx + 0.5f, hy + 0.5f);
            for (int y = 0; y < 40; y++) {
                for (int x = 0; x < 40; x++) {
                    if (map[y][x] != ' ') {
                        continue;
                    }
                    String at = "seed " + seed + " " + hx + "," + hy + " -> " + x + "," + y;
                    if (!fog[y][x]) {
                        assertTrue(at, p.contains(x + 0.5f, y + 0.5f));
                    } else if (clearlyHidden(map, hx, hy, x, y)) {
                        assertFalse(at, p.contains(x + 0.5f, y + 0.5f));
                    }
                }
            }
        }
    }

    /** Auch leicht versetzte Zielpunkte sind verdeckt (kein bloßer Streiffall). */
    private static boolean clearlyHidden(char[][] map, int hx, int hy, int x, int y) {
        if (Math.abs(Math.hypot(x - hx, y - hy) - R) < 0.2) {
            return false;
        }
        for (int k = 0; k < 4; k++) {
            double tx = x + 0.5 + ((k & 1) == 0 ? -0.01 : 0.01);
            double ty = y + 0.5 + ((k & 2) == 0 ? -0.01 : 0.01);
            if (!sampledBlocked(map, hx + 0.5, hy + 0.5, tx, ty)) {
                return false;
            }
        }
        return true;
    }

    private static boolean sampledBlocked(char[][] map, double ax, double ay,
                                          double bx, double by) {
        if (Math.hypot(bx - ax, by - ay) > R) {
            return true;
        }
        for (int i = 1; i < 4000; i++) {
            double t = i / 4000.0;
            if (map[(int) (ay + (by - ay) * t)][(int) (ax + (bx - ax) * t)] == '*') {
                return true;
            }
        }
        return false;
    }

    @Test
    public void wallsFacingTheHeroAreMarked() {
        char[][] map = doorMap('D');
        boolean[] walls = new boolean[21 * 16];
        poly(map, 10.5f, 11.5f).markBoundingWalls(map, walls);
        for (int x = 1; x <= 19; x++) {
            assertTrue("Wand/Tür x=" + x, walls[8 * 21 + x]);
        }
        assertFalse("Rückwand des Nachbarraums", walls[10]);
    }

    @Test
    public void wallEdgesAreDistinguishedFromShadowEdges() {
        VisibilityPolygon p = poly(doorMap(' '), 10.5f, 11.5f);
        int shadow = 0;
        for (int i = 0; i < p.size(); i++) {
            if (!p.isWallEdge(i)) {
                shadow++;
            }
        }
        assertTrue("Schattenkanten: " + shadow, shadow >= 2 && shadow <= 4);
    }

    @Test
    public void boxIntersection() {
        VisibilityPolygon p = poly(doorMap(' '), 10.5f, 11.5f);
        assertTrue(p.intersectsBox(10f, 4f, 11f, 5f));
        // Box nur angeschnitten: Mitte verdeckt, Ecke sichtbar.
        assertFalse(p.contains(8.975f, 3.5f));
        assertTrue(p.intersectsBox(8.6f, 3f, 9.35f, 4f));
        assertFalse(p.intersectsBox(3f, 3f, 4f, 4f));
    }

    @Test
    public void fullDungeonIsBoundedFastAndAllocationFree() throws Exception {
        char[][][] maps = new char[8][][];
        for (int i = 0; i < maps.length; i++) {
            maps[i] = randomDungeon(100 + i);
            carve(maps[i], 18, 18, 21, 21);
        }
        VisibilityPolygon p = new VisibilityPolygon();
        boolean[] walls = new boolean[1600];
        long[] ns = new long[4000];
        int maxVertices = 0;
        for (int i = 0; i < 8000; i++) {
            long start = System.nanoTime();
            p.compute(maps[i & 7], 18.5f + (i % 96) / 32f, 19.5f, R);
            p.markBoundingWalls(maps[i & 7], walls);
            ns[i % ns.length] = System.nanoTime() - start;
            maxVertices = Math.max(maxVertices, p.size());
        }
        Arrays.sort(ns);
        System.out.println("VisibilityPolygon random median=" + ns[2000] / 1000 + "us p95="
                + ns[3800] / 1000 + "us maxVertices=" + maxVertices);
        assertTrue("Ecken: " + maxVertices, maxVertices > 3 && maxVertices < 600);
        assertTrue("Median " + ns[2000], ns[2000] < 4_000_000L);

        // Host-JVM: ThreadMXBean reflektiv, android.jar kennt java.lang.management nicht.
        Object bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean").invoke(null);
        java.lang.reflect.Method allocated = Class.forName("com.sun.management.ThreadMXBean")
                .getMethod("getThreadAllocatedBytes", long.class);
        Long id = Thread.currentThread().getId();
        long before = (Long) allocated.invoke(bean, id);
        for (int i = 0; i < 2000; i++) {
            p.compute(maps[i & 7], 18.5f + (i % 96) / 32f, 19.5f, R);
            p.markBoundingWalls(maps[i & 7], walls);
        }
        long bytes = (Long) allocated.invoke(bean, id) - before;
        // Spielraum nur für die Reflexion selbst, nicht pro Aufruf.
        assertTrue("Allokationen: " + bytes, bytes < 4096);
    }
}
