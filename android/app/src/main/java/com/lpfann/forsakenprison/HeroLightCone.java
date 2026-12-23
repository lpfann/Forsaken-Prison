package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

/**
 * Reine Java-Helfer fuer den gerichteten Lichtkegel des Spielers: bestimmt
 * Blickrichtungsvektoren aus {@link MainModel.Richtung} und ein weiches,
 * deterministisches Winkel-/Radialprofil (1 auf der Mittelachse vor dem
 * Spieler, 0 hinter ihm bzw. ausserhalb von Radius/Winkel). Android-frei und
 * unit-testbar.
 */
public final class HeroLightCone {

    /** Standard-Reichweite des Kegels in Tiles (vor dem Spieler). */
    public static final float DEFAULT_RADIUS_TILES = 9.0f;
    /** Standard-Halbwinkel des Kegels in Grad. */
    public static final float DEFAULT_HALF_ANGLE_DEG = 34f;
    /** Standard-Stärke des Kegels relativ zur vollen Lichtmaske (0..1). */
    public static final float DEFAULT_STRENGTH = 1.0f;

    private HeroLightCone() {
    }

    /** X-Komponente der Blickrichtung; {@code null} faellt auf DOWN zurueck. */
    public static float dirX(MainModel.Richtung dir) {
        if (dir == null) {
            return 0f;
        }
        switch (dir) {
            case LEFT:
                return -1f;
            case RIGHT:
                return 1f;
            default:
                return 0f;
        }
    }

    /** Y-Komponente der Blickrichtung; {@code null} faellt auf DOWN zurueck. */
    public static float dirY(MainModel.Richtung dir) {
        if (dir == null) {
            return 1f;
        }
        switch (dir) {
            case UP:
                return -1f;
            case DOWN:
                return 1f;
            default:
                return 0f;
        }
    }

    /**
     * Kegelprofil fuer einen Versatz {@code (dx, dy)} in Tiles relativ zum
     * Spieler mit Standardradius/-winkel. 0 hinter dem Spieler oder ausserhalb
     * des Kegels, nahe 1 auf der Mittelachse vor dem Spieler; weicher Abfall
     * zum Rand und mit der Entfernung.
     */
    public static double alphaFactor(double dx, double dy, MainModel.Richtung dir) {
        return alphaFactor(dx, dy, dirX(dir), dirY(dir),
                DEFAULT_RADIUS_TILES, DEFAULT_HALF_ANGLE_DEG);
    }

    /**
     * Wie {@link #alphaFactor(double, double, MainModel.Richtung)}, aber mit
     * expliziter (nicht zwingend normierter) Richtung, Radius und Halbwinkel.
     * Ungueltige Richtungen (0,0/NaN/Infinity/Diagonale) werden normalisiert;
     * ein Nullvektor faellt auf DOWN (0,1) zurueck.
     */
    public static double alphaFactor(double dx, double dy, float dirX, float dirY,
                                     double radiusTiles, double halfAngleDeg) {
        if (Double.isNaN(dx) || Double.isNaN(dy)
                || Double.isInfinite(dx) || Double.isInfinite(dy)) {
            return 0.0;
        }
        if (Double.isNaN(radiusTiles) || radiusTiles <= 0.0) {
            return 0.0;
        }
        if (Double.isNaN(halfAngleDeg) || halfAngleDeg <= 0.0) {
            return 0.0;
        }
        double halfAngle = Math.min(180.0, halfAngleDeg);
        double ux = dirX;
        double uy = dirY;
        if (Double.isNaN(ux) || Double.isNaN(uy)
                || Double.isInfinite(ux) || Double.isInfinite(uy)) {
            ux = 0.0;
            uy = 1.0;
        }
        double norm = Math.sqrt(ux * ux + uy * uy);
        if (norm < 1e-9 || Double.isNaN(norm) || Double.isInfinite(norm)) {
            ux = 0.0;
            uy = 1.0;
            norm = 1.0;
        }
        ux /= norm;
        uy /= norm;

        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist >= radiusTiles) {
            return 0.0;
        }
        if (dist < 1e-9) {
            return 1.0;
        }
        double cos = (dx * ux + dy * uy) / dist;
        if (cos > 1.0) {
            cos = 1.0;
        } else if (cos < -1.0) {
            cos = -1.0;
        }
        double angleDeg = Math.toDegrees(Math.acos(cos));
        if (angleDeg >= halfAngle) {
            return 0.0;
        }
        double t = angleDeg / halfAngle;
        // Weicher Winkelabfall: 1 auf der Mittelachse, 0 am Kegelrand mit
        // waagerechter Tangente an beiden Enden (kein harter Dreiecksrand).
        double angular = 1.0 - t * t * (3.0 - 2.0 * t);
        double u = dist / radiusTiles;
        double radial = Math.pow(1.0 - u * u, 1.5);
        return angular * radial;
    }

    /**
     * Kombinierte Helligkeit aus Basis-Radiallicht und gerichtetem Kegel:
     * {@code max(radial(base), cone * strength)}.
     */
    public static double combinedAlpha(double dx, double dy, MainModel.Richtung dir,
                                       double baseRadiusTiles, double coneRadiusTiles,
                                       double halfAngleDeg, double coneStrength) {
        double dist = Math.sqrt(dx * dx + dy * dy);
        double base = LightOcclusion.radialFalloff(dist, baseRadiusTiles);
        double strength = coneStrength;
        if (Double.isNaN(strength) || strength < 0.0) {
            strength = 0.0;
        } else if (strength > 1.0) {
            strength = 1.0;
        }
        double cone = alphaFactor(dx, dy, dirX(dir), dirY(dir),
                coneRadiusTiles, halfAngleDeg) * strength;
        return Math.max(base, cone);
    }

    /** Kombiniertes Profil mit Standardstaerke. */
    public static double combinedAlpha(double dx, double dy, MainModel.Richtung dir,
                                       double baseRadiusTiles, double coneRadiusTiles,
                                       double halfAngleDeg) {
        return combinedAlpha(dx, dy, dir, baseRadiusTiles, coneRadiusTiles,
                halfAngleDeg, DEFAULT_STRENGTH);
    }

    /**
     * Erzeugt eine unoccludierte, weiche Maske ({@code size x size}, row-major,
     * Byte-Alpha 0..255) aus Basis-Radiallicht plus gerichtetem Kegel mit
     * demselben Profil wie {@link #combinedAlpha}: 1 im Zentrum/vorne auf der
     * Achse, 0 hinter dem Spieler bzw. ausserhalb des groesseren Radius. Dient
     * als sofortiger Fallback in Blickrichtung, solange die schattenwerfende
     * Maske im Hintergrund berechnet wird. Android-frei, unit-testbar.
     */
    public static byte[] unoccludedMask(int size, MainModel.Richtung dir,
                                        double baseRadiusTiles, double coneRadiusTiles,
                                        double halfAngleDeg, double coneStrength) {
        if (size <= 0) {
            return new byte[0];
        }
        byte[] mask = new byte[size * size];
        double baseR = baseRadiusTiles;
        double coneR = coneRadiusTiles;
        if (Double.isNaN(baseR) || baseR < 0.0) {
            baseR = 0.0;
        }
        if (Double.isNaN(coneR) || coneR < 0.0) {
            coneR = 0.0;
        }
        double outerR = Math.max(baseR, coneR);
        if (outerR <= 0.0 || Double.isInfinite(outerR)) {
            return mask;
        }
        double half = size / 2.0;
        for (int y = 0; y < size; y++) {
            double dy = ((y + 0.5) - half) / half * outerR;
            int row = y * size;
            for (int x = 0; x < size; x++) {
                double dx = ((x + 0.5) - half) / half * outerR;
                if (dx * dx + dy * dy >= outerR * outerR) {
                    continue;
                }
                double alpha = combinedAlpha(dx, dy, dir, baseR, coneR,
                        halfAngleDeg, coneStrength);
                if (alpha <= 0.0) {
                    continue;
                }
                int a = (int) Math.round(255.0 * alpha);
                if (a > 255) {
                    a = 255;
                }
                if (a > 0) {
                    mask[row + x] = (byte) a;
                }
            }
        }
        return mask;
    }
}
