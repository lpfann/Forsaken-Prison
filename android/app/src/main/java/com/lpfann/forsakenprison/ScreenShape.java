package com.lpfann.forsakenprison;

/**
 * Form des Bildschirms: Kameraausschnitte und runde Ecken. HUD-Elemente liegen
 * am Rand und rücken nur so weit ein, wie sie damit kollidieren.
 */
public final class ScreenShape {

    /** Mindestabstand zu einem Kameraausschnitt. */
    private static final float CUTOUT_GAP_DP = 4f;

    public final int width;
    public final int height;
    /** Ausschnitte als {@code {links, oben, rechts, unten}}. */
    private final float[][] cutouts;
    /** Eckradien: oben links, oben rechts, unten rechts, unten links. */
    private final float[] corners;

    public ScreenShape(int width, int height, float[][] cutouts, float[] corners) {
        this.width = width;
        this.height = height;
        this.cutouts = cutouts;
        this.corners = corners;
    }

    /**
     * Wie weit eine starre Gruppe zur Bildmitte rücken muss. Jedes Element ist
     * {@code {links, oben, rechts, unten, eigener Eckradius}}; ein Kreis hat als
     * Eckradius seinen Radius.
     */
    float inwardShift(boolean fromLeft, float density, float[]... boxes) {
        float gap = CUTOUT_GAP_DP * density;
        float sign = fromLeft ? 1f : -1f;
        for (int shift = 0; shift < width / 2; shift++) {
            boolean free = true;
            for (float[] box : boxes) {
                if (collides(box, sign * shift, gap)) {
                    free = false;
                    break;
                }
            }
            if (free) {
                return shift;
            }
        }
        return 0f;
    }

    private boolean collides(float[] box, float dx, float gap) {
        float radius = box[4];
        // Kern des abgerundeten Rechtecks: die Mittelpunkte seiner Eckbögen.
        float left = box[0] + dx + radius;
        float top = box[1] + radius;
        float right = box[2] + dx - radius;
        float bottom = box[3] - radius;
        for (float[] c : cutouts) {
            float ox = Math.max(0f, Math.max(c[0] - right, left - c[2]));
            float oy = Math.max(0f, Math.max(c[1] - bottom, top - c[3]));
            float reach = radius + gap;
            if (ox * ox + oy * oy < reach * reach) {
                return true;
            }
        }
        return outsideCorner(left, top, radius, corners[0])
                || outsideCorner(width - right, top, radius, corners[1])
                || outsideCorner(width - right, height - bottom, radius, corners[2])
                || outsideCorner(left, height - bottom, radius, corners[3]);
    }

    /** {@code x/y}: Abstand des Eckbogens von den beiden Kanten dieser Ecke. */
    private static boolean outsideCorner(float x, float y, float radius,
                                         float corner) {
        if (x >= corner || y >= corner || corner <= radius) {
            return false;
        }
        float ox = corner - x;
        float oy = corner - y;
        float reach = corner - radius;
        return ox * ox + oy * oy > reach * reach + 0.01f;
    }
}
