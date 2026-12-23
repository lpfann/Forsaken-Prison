package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

/**
 * Reine Java-Helfer fuer den gerichteten Lichtkegel des Spielers: bestimmt
 * Blickrichtungsvektoren aus {@link MainModel.Richtung} und ein weiches,
 * deterministisches, seitlich begrenztes Strahlprofil (kurzer schmaler Kegel
 * mit parallelen Seiten nach kurzem Aufweiten, radialer Falloff-Exponent 1,5,
 * 0 hinter dem Spieler bzw. ausserhalb von Radius/Breite). Android-frei und
 * unit-testbar.
 */
public final class HeroLightCone {

    /** Standard-Reichweite des Kegels in Tiles (vor dem Spieler). */
    public static final float DEFAULT_RADIUS_TILES = 7.0f;
    /** Standard-Halbwinkel fuer das initiale Aufweiten des Kegels in Grad. */
    public static final float DEFAULT_HALF_ANGLE_DEG = 20f;
    /** Maximale halbe Breite des Strahls in Tiles (harte laterale Grenze). */
    public static final float DEFAULT_MAX_HALF_WIDTH_TILES = 1.8f;
    /** Standard-Stärke des Kegels relativ zur vollen Lichtmaske (0..1). */
    public static final float DEFAULT_STRENGTH = 1.0f;

    /** Weiche Start-Halbbreite des Strahls nahe dem Spieler in Tiles. */
    private static final double START_HALF_WIDTH_TILES = 0.65;
    /** Exponent des radialen Falloffs entlang der Strahlachse. */
    private static final double RADIAL_FALLOFF_EXPONENT = 1.5;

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
     * Strahlprofil fuer einen Versatz {@code (dx, dy)} in Tiles relativ zum
     * Spieler mit Standardradius/-winkel/-breite. 0 hinter dem Spieler, am
     * Rand oder ausserhalb von Radius/Breite; nahe 1 auf der Mittelachse vor
     * dem Spieler; weicher lateraler und radialer Abfall.
     */
    public static double alphaFactor(double dx, double dy, MainModel.Richtung dir) {
        return alphaFactor(dx, dy, dirX(dir), dirY(dir),
                DEFAULT_RADIUS_TILES, DEFAULT_HALF_ANGLE_DEG,
                DEFAULT_MAX_HALF_WIDTH_TILES);
    }

    /**
     * Wie {@link #alphaFactor(double, double, MainModel.Richtung)}, aber mit
     * expliziter (nicht zwingend normierter) Richtung, Radius und Halbwinkel
     * sowie der Standard-Maximalbreite. Ungueltige Richtungen
     * (0,0/NaN/Infinity/Diagonale) werden normalisiert; ein Nullvektor
     * faellt auf DOWN (0,1) zurueck.
     */
    public static double alphaFactor(double dx, double dy, float dirX, float dirY,
                                     double radiusTiles, double halfAngleDeg) {
        return alphaFactor(dx, dy, dirX, dirY, radiusTiles, halfAngleDeg,
                DEFAULT_MAX_HALF_WIDTH_TILES);
    }

    /**
     * Wie {@link #alphaFactor(double, double, float, float, double, double)},
     * zusaetzlich mit harter lateraler Maximalbreite. Der Strahl beginnt mit
     * halber Breite {@code 0.65} Tiles und weitet sich gemaess Halbwinkel auf,
     * bis {@code maxHalfWidthTiles} erreicht ist; danach bleiben die Seiten
     * parallel. Hinter dem Spieler ({@code f <= 0}), ab {@code radiusTiles}
     * (einschliesslich) und ab der Maximalbreite (einschliesslich) ist der
     * Faktor exakt 0.
     */
    public static double alphaFactor(double dx, double dy, float dirX, float dirY,
                                     double radiusTiles, double halfAngleDeg,
                                     double maxHalfWidthTiles) {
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
        if (Double.isNaN(maxHalfWidthTiles) || maxHalfWidthTiles <= 0.0) {
            return 0.0;
        }
        double halfAngle = Math.min(90.0, halfAngleDeg);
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

        double forward = dx * ux + dy * uy;
        if (forward <= 0.0 || forward >= radiusTiles) {
            return 0.0;
        }
        double lateral = Math.abs(-dx * uy + dy * ux);
        if (lateral >= maxHalfWidthTiles) {
            return 0.0;
        }
        double halfWidth = Math.min(maxHalfWidthTiles,
                START_HALF_WIDTH_TILES + forward * Math.tan(Math.toRadians(halfAngle)));
        if (lateral >= halfWidth) {
            return 0.0;
        }
        double s = lateral / halfWidth;
        // Weicher lateraler Abfall: 1 auf der Achse, 0 am Rand mit
        // waagerechter Tangente an beiden Enden.
        double lateralFactor = 1.0 - s * s * (3.0 - 2.0 * s);
        double u = forward / radiusTiles;
        double radial = Math.pow(1.0 - u * u, RADIAL_FALLOFF_EXPONENT);
        return lateralFactor * radial;
    }

    /**
     * Kombinierte Helligkeit aus Basis-Radiallicht und gerichtetem Strahl:
     * {@code max(radial(base), cone * strength)} mit Standard-Maximalbreite.
     */
    public static double combinedAlpha(double dx, double dy, MainModel.Richtung dir,
                                       double baseRadiusTiles, double coneRadiusTiles,
                                       double halfAngleDeg, double coneStrength) {
        return combinedAlpha(dx, dy, dir, baseRadiusTiles, coneRadiusTiles,
                halfAngleDeg, coneStrength, DEFAULT_MAX_HALF_WIDTH_TILES);
    }

    /**
     * Wie {@link #combinedAlpha(double, double, MainModel.Richtung, double,
     * double, double, double)}, zusaetzlich mit expliziter lateraler
     * Maximalbreite fuer den Strahl.
     */
    public static double combinedAlpha(double dx, double dy, MainModel.Richtung dir,
                                       double baseRadiusTiles, double coneRadiusTiles,
                                       double halfAngleDeg, double coneStrength,
                                       double maxHalfWidthTiles) {
        double dist = Math.sqrt(dx * dx + dy * dy);
        double base = LightOcclusion.radialFalloff(dist, baseRadiusTiles);
        double strength = coneStrength;
        if (Double.isNaN(strength) || strength < 0.0) {
            strength = 0.0;
        } else if (strength > 1.0) {
            strength = 1.0;
        }
        double cone = alphaFactor(dx, dy, dirX(dir), dirY(dir),
                coneRadiusTiles, halfAngleDeg, maxHalfWidthTiles) * strength;
        return Math.max(base, cone);
    }

    /** Kombiniertes Profil mit Standardstaerke und Standard-Maximalbreite. */
    public static double combinedAlpha(double dx, double dy, MainModel.Richtung dir,
                                       double baseRadiusTiles, double coneRadiusTiles,
                                       double halfAngleDeg) {
        return combinedAlpha(dx, dy, dir, baseRadiusTiles, coneRadiusTiles,
                halfAngleDeg, DEFAULT_STRENGTH);
    }

    /**
     * Erzeugt eine unoccludierte, weiche Maske ({@code size x size}, row-major,
     * Byte-Alpha 0..255) aus Basis-Radiallicht plus gerichtetem Strahl mit
     * demselben Profil wie {@link #combinedAlpha}: 1 im Zentrum/vorne auf der
     * Achse, 0 hinter dem Spieler bzw. ausserhalb des groesseren Radius. Dient
     * als sofortiger Fallback in Blickrichtung, solange die schattenwerfende
     * Maske im Hintergrund berechnet wird. Android-frei, unit-testbar.
     */
    public static byte[] unoccludedMask(int size, MainModel.Richtung dir,
                                        double baseRadiusTiles, double coneRadiusTiles,
                                        double halfAngleDeg, double coneStrength) {
        return unoccludedMask(size, dir, baseRadiusTiles, coneRadiusTiles,
                halfAngleDeg, coneStrength, DEFAULT_MAX_HALF_WIDTH_TILES);
    }

    /** Wie {@link #unoccludedMask(int, MainModel.Richtung, double, double,
     * double, double)}, zusaetzlich mit expliziter lateraler Maximalbreite. */
    public static byte[] unoccludedMask(int size, MainModel.Richtung dir,
                                        double baseRadiusTiles, double coneRadiusTiles,
                                        double halfAngleDeg, double coneStrength,
                                        double maxHalfWidthTiles) {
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
                        halfAngleDeg, coneStrength, maxHalfWidthTiles);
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
