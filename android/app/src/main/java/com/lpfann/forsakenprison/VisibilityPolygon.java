package com.lpfann.forsakenprison;

import Spiel.model.Vision;

/**
 * Android-freies Sichtpolygon in Kachelkoordinaten (1.0 = eine Kachel).
 *
 * <p>Vom Ursprung (Mitte des Heldensprites) gehen Strahlen knapp links und
 * rechts an jeder Ecke blockierender Zellen ({@link Vision#blocksSight})
 * vorbei sowie in festen Winkelschritten für den Sichtkreis. Jeder Strahl
 * läuft per DDA durch das Gitter bis zum ersten Blocker; exakte Zellecken
 * werden wie in {@link Vision} behandelt. Die Trefferpunkte bilden nach
 * Winkel sortiert das Polygon (im Uhrzeigersinn bei nach unten weisender
 * y-Achse), kollineare Punkte werden verschmolzen.
 *
 * <p>Alle Puffer haben feste Größe; {@link #compute} alloziert nicht.
 */
public final class VisibilityPolygon {

    /** Zuschlag zum Radius, damit auch Kachelmitten genau am Rand dazugehören. */
    private static final float RADIUS_MARGIN = 0.03f;
    /** Größter unterstützter Radius in Kacheln (bestimmt die Puffergröße). */
    private static final int MAX_RADIUS = Vision.RADIUS;
    private static final int CIRCLE_RAYS = 96;
    private static final int MAX_CORNERS = (2 * MAX_RADIUS + 4) * (2 * MAX_RADIUS + 4);
    private static final int MAX_RAYS = 2 * MAX_CORNERS + CIRCLE_RAYS;
    /** Winkelversatz (Bogenmaß) der beiden Strahlen neben einer Ecke. */
    private static final double ANGLE_EPS = 1e-5;
    private static final double MERGE_DISTANCE = 1e-3;
    private static final float EDGE_EPS = 1e-3f;

    private static final double[] CIRCLE_X = new double[CIRCLE_RAYS];
    private static final double[] CIRCLE_Y = new double[CIRCLE_RAYS];

    static {
        for (int i = 0; i < CIRCLE_RAYS; i++) {
            double a = i * 2.0 * Math.PI / CIRCLE_RAYS;
            CIRCLE_X[i] = Math.cos(a);
            CIRCLE_Y[i] = Math.sin(a);
        }
    }

    private final double[] key = new double[MAX_RAYS];
    private final double[] dirX = new double[MAX_RAYS];
    private final double[] dirY = new double[MAX_RAYS];
    private int rays;

    private final float[] vx = new float[MAX_RAYS + 1];
    private final float[] vy = new float[MAX_RAYS + 1];
    private int size;

    private double originX;
    private double originY;
    private float hitX;
    private float hitY;

    /** Berechnet das Polygon neu; außerhalb der Karte gilt als blockiert. */
    public void compute(char[][] map, float ox, float oy, float radius) {
        size = 0;
        rays = 0;
        if (map == null || map.length == 0 || map[0] == null) {
            return;
        }
        double r = Math.min(radius, MAX_RADIUS) + RADIUS_MARGIN;
        originX = ox;
        originY = oy;
        // Ursprung auf dem Rand einer Wandzelle: in die offene Nachbarzelle rücken.
        if (blocked(map, (int) Math.floor(originX), (int) Math.floor(originY))) {
            if (originX == Math.floor(originX)) {
                originX -= 1e-6;
            }
            if (originY == Math.floor(originY)) {
                originY -= 1e-6;
            }
        }
        collectRays(map, r);
        sortRays();
        double previous = Double.NaN;
        for (int i = 0; i < rays; i++) {
            if (key[i] - previous < 1e-12) {
                continue;
            }
            previous = key[i];
            cast(map, dirX[i], dirY[i], r);
            addVertex(hitX, hitY);
        }
        // Ringschluss: kollineare Punkte an der Naht entfernen.
        if (size > 3 && redundant(size - 2, size - 1, vx[0], vy[0])) {
            size--;
        }
        if (size > 3 && redundant(size - 1, 0, vx[1], vy[1])) {
            size--;
            System.arraycopy(vx, 1, vx, 0, size);
            System.arraycopy(vy, 1, vy, 0, size);
        }
    }

    public int size() {
        return size;
    }

    public float x(int i) {
        return vx[i];
    }

    public float y(int i) {
        return vy[i];
    }

    /** Punkt-in-Polygon (Gerade-Ungerade-Regel). */
    public boolean contains(float x, float y) {
        boolean inside = false;
        for (int i = 0, j = size - 1; i < size; j = i++) {
            if ((vy[i] > y) != (vy[j] > y)
                    && x < vx[i] + (vx[j] - vx[i]) * (y - vy[i]) / (vy[j] - vy[i])) {
                inside = !inside;
            }
        }
        return inside;
    }

    /** Ob das Rechteck das Polygon schneidet oder darin liegt. */
    public boolean intersectsBox(float left, float top, float right, float bottom) {
        if (size < 3) {
            return false;
        }
        if (contains((left + right) / 2f, (top + bottom) / 2f)) {
            return true;
        }
        for (int i = 0, j = size - 1; i < size; j = i++) {
            if (segmentCrossesBox(vx[j], vy[j], vx[i], vy[i], left, top, right, bottom)) {
                return true;
            }
        }
        return false;
    }

    /** Ob die Kante {@code i -> i+1} auf einer Wandfläche liegt (sonst Schattenkante). */
    public boolean isWallEdge(int i) {
        int j = i + 1 == size ? 0 : i + 1;
        return onGridLine(vx[i], vx[j], originX) || onGridLine(vy[i], vy[j], originY);
    }

    /**
     * Setzt in {@code out} (Index {@code y * Breite + x}) alle blockierenden
     * Zellen, deren dem Ursprung zugewandte Fläche das Polygon begrenzt.
     * Vorhandene Einträge bleiben stehen.
     */
    public void markBoundingWalls(char[][] map, boolean[] out) {
        if (size < 3) {
            return;
        }
        int width = map[0].length;
        for (int i = 0, j = size - 1; i < size; j = i++) {
            if (onGridLine(vy[j], vy[i], originY)) {
                int line = Math.round(vy[i]);
                int row = originY > line ? line - 1 : line;
                int from = (int) Math.floor(Math.min(vx[j], vx[i]) + 0.02f);
                int to = (int) Math.floor(Math.max(vx[j], vx[i]) - 0.02f);
                for (int x = from; x <= to; x++) {
                    markCell(map, out, width, x, row);
                }
            } else if (onGridLine(vx[j], vx[i], originX)) {
                int line = Math.round(vx[i]);
                int column = originX > line ? line - 1 : line;
                int from = (int) Math.floor(Math.min(vy[j], vy[i]) + 0.02f);
                int to = (int) Math.floor(Math.max(vy[j], vy[i]) - 0.02f);
                for (int y = from; y <= to; y++) {
                    markCell(map, out, width, column, y);
                }
            }
        }
    }

    private static void markCell(char[][] map, boolean[] out, int width, int x, int y) {
        if (y >= 0 && y < map.length && x >= 0 && x < width && x < map[y].length
                && Vision.blocksSight(map[y][x]) && y * width + x < out.length) {
            out[y * width + x] = true;
        }
    }

    /**
     * Beide Endpunkte auf derselben ganzzahligen Gitterlinie. Eine Schattenkante
     * kann nur dann achsparallel sein, wenn der Ursprung auf derselben Linie liegt.
     */
    private static boolean onGridLine(float a, float b, double origin) {
        float line = Math.round(a);
        return Math.abs(a - line) < EDGE_EPS && Math.abs(b - line) < EDGE_EPS
                && Math.abs(origin - line) >= EDGE_EPS;
    }

    private static boolean blocked(char[][] map, int x, int y) {
        return y < 0 || y >= map.length || map[y] == null || x < 0 || x >= map[y].length
                || Vision.blocksSight(map[y][x]);
    }

    private void collectRays(char[][] map, double r) {
        for (int i = 0; i < CIRCLE_RAYS; i++) {
            addRay(CIRCLE_X[i], CIRCLE_Y[i]);
        }
        int minX = Math.max(0, (int) Math.floor(originX - r));
        int maxX = Math.min(map[0].length, (int) Math.ceil(originX + r));
        int minY = Math.max(0, (int) Math.floor(originY - r));
        int maxY = Math.min(map.length, (int) Math.ceil(originY + r));
        double limit = (r + 1) * (r + 1);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                boolean a = blocked(map, x - 1, y - 1);
                boolean b = blocked(map, x, y - 1);
                boolean c = blocked(map, x - 1, y);
                boolean d = blocked(map, x, y);
                // Ecke: eine/drei blockierende Zellen oder zwei diagonale.
                if (!((a ^ b ^ c ^ d) || (a == d && b == c && a != b))) {
                    continue;
                }
                double dx = x - originX;
                double dy = y - originY;
                double lengthSq = dx * dx + dy * dy;
                if (lengthSq > limit || lengthSq < 1e-12) {
                    continue;
                }
                double inverse = 1.0 / Math.sqrt(lengthSq);
                dx *= inverse;
                dy *= inverse;
                addRay(dx + ANGLE_EPS * dy, dy - ANGLE_EPS * dx);
                addRay(dx - ANGLE_EPS * dy, dy + ANGLE_EPS * dx);
            }
        }
    }

    private void addRay(double dx, double dy) {
        if (rays >= MAX_RAYS) {
            return;
        }
        // Pseudowinkel in [0, 4), monoton zu atan2.
        double p = dx / (Math.abs(dx) + Math.abs(dy));
        key[rays] = dy >= 0 ? 1 - p : 3 + p;
        dirX[rays] = dx;
        dirY[rays] = dy;
        rays++;
    }

    /** Heapsort über die drei Parallelarrays (ohne Hilfspuffer). */
    private void sortRays() {
        for (int i = rays / 2 - 1; i >= 0; i--) {
            siftDown(i, rays);
        }
        for (int end = rays - 1; end > 0; end--) {
            swap(0, end);
            siftDown(0, end);
        }
    }

    private void siftDown(int i, int end) {
        while (2 * i + 1 < end) {
            int child = 2 * i + 1;
            if (child + 1 < end && key[child + 1] > key[child]) {
                child++;
            }
            if (key[i] >= key[child]) {
                return;
            }
            swap(i, child);
            i = child;
        }
    }

    private void swap(int a, int b) {
        double k = key[a];
        double x = dirX[a];
        double y = dirY[a];
        key[a] = key[b];
        dirX[a] = dirX[b];
        dirY[a] = dirY[b];
        key[b] = k;
        dirX[b] = x;
        dirY[b] = y;
    }

    /** Läuft bis zum ersten Blocker oder Radius; Ergebnis in hitX/hitY. */
    private void cast(char[][] map, double dx, double dy, double r) {
        int cellX = (int) Math.floor(originX);
        int cellY = (int) Math.floor(originY);
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        double deltaX = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dx);
        double deltaY = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dy);
        double maxX = dx == 0 ? Double.POSITIVE_INFINITY
                : (dx > 0 ? cellX + 1 - originX : originX - cellX) * deltaX;
        double maxY = dy == 0 ? Double.POSITIVE_INFINITY
                : (dy > 0 ? cellY + 1 - originY : originY - cellY) * deltaY;
        while (true) {
            double t = Math.min(maxX, maxY);
            if (t >= r) {
                hitX = (float) (originX + dx * r);
                hitY = (float) (originY + dy * r);
                return;
            }
            boolean alongX = maxX <= maxY;
            boolean wall;
            if (Math.abs(maxX - maxY) <= 1e-12) {
                // Exakt durch eine Zellecke: beide Seitenzellen prüfen (wie Vision).
                wall = blocked(map, cellX + stepX, cellY) || blocked(map, cellX, cellY + stepY);
                cellX += stepX;
                cellY += stepY;
                wall = wall || blocked(map, cellX, cellY);
                maxX += deltaX;
                maxY += deltaY;
            } else if (alongX) {
                cellX += stepX;
                maxX += deltaX;
                wall = blocked(map, cellX, cellY);
            } else {
                cellY += stepY;
                maxY += deltaY;
                wall = blocked(map, cellX, cellY);
            }
            if (wall) {
                // Die getroffene Fläche exakt auf die Gitterlinie legen: kein Saum.
                if (alongX) {
                    hitX = (float) Math.round(originX + dx * t);
                    hitY = (float) (originY + dy * t);
                } else {
                    hitX = (float) (originX + dx * t);
                    hitY = (float) Math.round(originY + dy * t);
                }
                return;
            }
        }
    }

    private void addVertex(float x, float y) {
        if (size > 0 && Math.abs(x - vx[size - 1]) < 1e-4f && Math.abs(y - vy[size - 1]) < 1e-4f) {
            return;
        }
        if (size > 1 && redundant(size - 2, size - 1, x, y)) {
            size--;
        }
        vx[size] = x;
        vy[size] = y;
        size++;
    }

    /** Ob Punkt {@code b} auf der Strecke von {@code a} nach (cx, cy) liegt. */
    private boolean redundant(int a, int b, float cx, float cy) {
        double acx = cx - vx[a];
        double acy = cy - vy[a];
        double abx = vx[b] - vx[a];
        double aby = vy[b] - vy[a];
        double length = Math.sqrt(acx * acx + acy * acy);
        if (length < 1e-6) {
            return false;
        }
        double along = abx * acx + aby * acy;
        return Math.abs(abx * acy - aby * acx) <= MERGE_DISTANCE * length
                && along >= 0 && along <= length * length;
    }

    private static boolean segmentCrossesBox(float ax, float ay, float bx, float by,
                                             float left, float top, float right, float bottom) {
        if (Math.max(ax, bx) <= left || Math.min(ax, bx) >= right
                || Math.max(ay, by) <= top || Math.min(ay, by) >= bottom) {
            return false;
        }
        // Liegen alle vier Ecken auf derselben Seite der Geraden, kein Schnitt.
        float dx = bx - ax;
        float dy = by - ay;
        float c1 = dx * (top - ay) - dy * (left - ax);
        float c2 = dx * (top - ay) - dy * (right - ax);
        float c3 = dx * (bottom - ay) - dy * (left - ax);
        float c4 = dx * (bottom - ay) - dy * (right - ax);
        return !((c1 > 0 && c2 > 0 && c3 > 0 && c4 > 0)
                || (c1 < 0 && c2 < 0 && c3 < 0 && c4 < 0));
    }
}
