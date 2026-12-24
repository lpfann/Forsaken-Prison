package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

/**
 * Reine Java-Helfer fuer den gerichteten Lichtkegel des Spielers: bestimmt
 * Blickrichtungsvektoren aus {@link MainModel.Richtung} und ein weiches,
 * deterministisches Tropfenprofil (vor dem Spieler liegende Ellipse mit
 * Fokus 1,8 Tiles voraus, 7 Tiles Reichweite, halber Breite aus 33°
 * Halbwinkel, Falloff {@code (1 - q^2)^1.5}) und einer am Fokus normierten,
 * invers-quadratischen Entfernungsdämpfung, das mit dem radialen Basislicht
 * per Maximum verschmilzt. Android-frei und unit-testbar.
 */
public final class HeroLightCone {

    /** Standard-Vorwaertsreichweite des Lichts in Tiles (7 Tiles voraus). */
    public static final float DEFAULT_RADIUS_TILES = 7.0f;
    /** Fokuspunkt der Ellipse und Normierungsabstand der Dämpfung in Tiles. */
    public static final float FOCUS_OFFSET_TILES = 1.8f;
    /** Abstandsskala der invers-quadratischen Dämpfung in Tiles. */
    public static final float DISTANCE_SCALE_TILES = 2.0f;
    /** Standard-Halbwinkel fuer die laterale Halbachse der Ellipse in Grad. */
    public static final float DEFAULT_HALF_ANGLE_DEG = 33f;
    /** Standard-Stärke des Lichts relativ zur vollen Lichtmaske (0..1). */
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
     * Tropfenprofil fuer einen Versatz {@code (dx, dy)} in Tiles relativ zum
     * Spieler mit Standardradius/-winkel. 0 ausserhalb der Ellipse; auf der
     * Achse nahe 1 rund um den Fokus 1,8 Tiles voraus; weicher Abfall nach
     * allen Seiten und entlang der Vorwaertsachse bis 7 Tiles.
     */
    public static double alphaFactor(double dx, double dy, MainModel.Richtung dir) {
        return alphaFactor(dx, dy, dirX(dir), dirY(dir),
                DEFAULT_RADIUS_TILES, DEFAULT_HALF_ANGLE_DEG);
    }

    /**
     * Wie {@link #alphaFactor(double, double, MainModel.Richtung)}, aber mit
     * expliziter (nicht zwingend normierter) Richtung, Radius und Halbwinkel.
     * Ungueltige Richtungen (0,0/NaN/Infinity/Diagonale) werden normalisiert;
     * ein Nullvektor faellt auf DOWN (0,1) zurueck. Die Ellipse liegt um
     * {@link #FOCUS_OFFSET_TILES} vor dem Spieler mit Vorwaerts-Halbachse
     * {@code radiusTiles - FOCUS_OFFSET_TILES} und lateraler Halbachse
     * {@code rx * tan(halfAngleDeg)}. Die geometrische Weichkante wird mit
     * {@code min(1, (1 + (focus / 2)^2) / (1 + (distance / 2)^2))}
     * multipliziert: Der Fokus bleibt auf 1 normiert, ferne Flächen fallen
     * annähernd mit {@code 1 / distance^2} ab. Pixel ausserhalb
     * ({@code q^2 >= 1}) oder mit ungueltigen Eingaben liefern exakt 0.
     */
    public static double alphaFactor(double dx, double dy, float dirX, float dirY,
                                     double radiusTiles, double halfAngleDeg) {
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) {
            return 0.0;
        }
        if (!Double.isFinite(radiusTiles) || radiusTiles <= 0.0) {
            return 0.0;
        }
        if (!Double.isFinite(halfAngleDeg) || halfAngleDeg <= 0.0) {
            return 0.0;
        }
        double rx = radiusTiles - FOCUS_OFFSET_TILES;
        if (!(rx > 0.0) || !Double.isFinite(rx)) {
            return 0.0;
        }
        double halfAngle = Math.min(90.0, halfAngleDeg);
        double ry = rx * Math.tan(Math.toRadians(halfAngle));
        if (!(ry > 0.0) || !Double.isFinite(ry)) {
            return 0.0;
        }
        double ux = dirX;
        double uy = dirY;
        if (!Double.isFinite(ux) || !Double.isFinite(uy)) {
            ux = 0.0;
            uy = 1.0;
        }
        double norm = Math.sqrt(ux * ux + uy * uy);
        if (!(norm > 1e-9) || !Double.isFinite(norm)) {
            ux = 0.0;
            uy = 1.0;
            norm = 1.0;
        }
        ux /= norm;
        uy /= norm;

        double forward = dx * ux + dy * uy;
        double lateral = -dx * uy + dy * ux;
        double qf = (forward - FOCUS_OFFSET_TILES) / rx;
        double ql = lateral / ry;
        double q2 = qf * qf + ql * ql;
        if (!Double.isFinite(q2) || q2 >= 1.0) {
            return 0.0;
        }
        double shape = Math.pow(1.0 - q2, 1.5);
        double distance = Math.sqrt(dx * dx + dy * dy);
        return shape * distanceAttenuation(distance);
    }

    /**
     * Am Fokus normierte, gedaempfte inverse quadratische Attenuation.
     * {@code A(d) = min(1, (1 + (1.8 / 2)^2) / (1 + (d / 2)^2))}.
     * Dadurch bleibt das Nahfeld auf maximal 1 begrenzt, waehrend der Fernteil
     * ohne harten Radius-Sprung ungefaehr mit {@code 1 / d^2} abfaellt.
     */
    public static double distanceAttenuation(double distanceTiles) {
        if (!Double.isFinite(distanceTiles) || distanceTiles < 0.0) {
            return 0.0;
        }
        double scale = DISTANCE_SCALE_TILES;
        double reference = FOCUS_OFFSET_TILES;
        double attenuation = (1.0 + (reference * reference) / (scale * scale))
                / (1.0 + (distanceTiles * distanceTiles) / (scale * scale));
        return Math.min(1.0, attenuation);
    }

    /**
     * Kombinierte Helligkeit aus Basis-Radiallicht und gerichtetem Tropfen:
     * {@code max(A(d) * radial(base), A(d) * coneShape * strength)} mit
     * derselben {@link #distanceAttenuation(double)} fuer beide Anteile.
     */
    public static double combinedAlpha(double dx, double dy, MainModel.Richtung dir,
                                       double baseRadiusTiles, double coneRadiusTiles,
                                       double halfAngleDeg, double coneStrength) {
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) {
            return 0.0;
        }
        double dist = Math.sqrt(dx * dx + dy * dy);
        double base = Double.isFinite(baseRadiusTiles)
                && baseRadiusTiles > 0.0
                ? LightOcclusion.radialFalloff(dist, baseRadiusTiles)
                * distanceAttenuation(dist)
                : 0.0;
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
     * Byte-Alpha 0..255) aus Basis-Radiallicht plus gerichtetem Tropfen mit
     * demselben Profil wie {@link #combinedAlpha}: 1 im Zentrum/vorne auf der
     * Achse, 0 ausserhalb des groesseren Radius. Dient als sofortiger
     * Fallback in Blickrichtung, solange die schattenwerfende Maske im
     * Hintergrund berechnet wird. Android-frei, unit-testbar.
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
