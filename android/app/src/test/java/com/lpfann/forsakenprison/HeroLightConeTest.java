package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class HeroLightConeTest {

    @Test
    public void directionVectorsMatchAllFourOrientationsAndNullFallsBackToDown() {
        assertEquals(-1f, HeroLightCone.dirX(MainModel.Richtung.LEFT), 0f);
        assertEquals(0f, HeroLightCone.dirY(MainModel.Richtung.LEFT), 0f);
        assertEquals(1f, HeroLightCone.dirX(MainModel.Richtung.RIGHT), 0f);
        assertEquals(0f, HeroLightCone.dirY(MainModel.Richtung.RIGHT), 0f);
        assertEquals(0f, HeroLightCone.dirX(MainModel.Richtung.UP), 0f);
        assertEquals(-1f, HeroLightCone.dirY(MainModel.Richtung.UP), 0f);
        assertEquals(0f, HeroLightCone.dirX(MainModel.Richtung.DOWN), 0f);
        assertEquals(1f, HeroLightCone.dirY(MainModel.Richtung.DOWN), 0f);

        assertEquals(0f, HeroLightCone.dirX(null), 0f);
        assertEquals(1f, HeroLightCone.dirY(null), 0f);
        assertTrue(HeroLightCone.alphaFactor(0, 3, null) > 0.45);
        assertEquals(0.0, HeroLightCone.alphaFactor(3.5, 0, null), 0.0);
    }

    @Test
    public void coneDefaultsDescribeTeardropProfile() {
        assertEquals(7.0f, HeroLightCone.DEFAULT_RADIUS_TILES, 0f);
        assertEquals(1.8f, HeroLightCone.FOCUS_OFFSET_TILES, 0f);
        assertEquals(2.0f, HeroLightCone.DISTANCE_SCALE_TILES, 0f);
        assertEquals(33f, HeroLightCone.DEFAULT_HALF_ANGLE_DEG, 0f);
        assertEquals(1.0f, HeroLightCone.DEFAULT_STRENGTH, 0f);
    }

    @Test
    public void teardropMatchesMeasuredCombinedProfileAlongFacing() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double base = 5.0;
        double[] expected = {1.00, 0.97, 0.90, 0.51, 0.27, 0.12, 0.04, 0.00};
        for (int f = 0; f <= 7; f++) {
            double actual = HeroLightCone.combinedAlpha(f, 0.0, dir, base,
                    HeroLightCone.DEFAULT_RADIUS_TILES,
                    HeroLightCone.DEFAULT_HALF_ANGLE_DEG);
            assertEquals("Profil bei f=" + f + ": " + actual,
                    expected[f], actual, 0.02);
        }
        assertEquals(0.0, HeroLightCone.combinedAlpha(7.0, 0.0, dir, base,
                HeroLightCone.DEFAULT_RADIUS_TILES,
                HeroLightCone.DEFAULT_HALF_ANGLE_DEG), 0.0);
    }

    @Test
    public void distanceAttenuationMakesFarAxisLightMuchDimmerThanNearLight() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double near = HeroLightCone.alphaFactor(2.0, 0.0, dir);
        double middle = HeroLightCone.alphaFactor(4.0, 0.0, dir);
        double far = HeroLightCone.alphaFactor(6.0, 0.0, dir);

        assertTrue("Near light remains strong: " + near, near > 0.90);
        assertTrue("Four tiles use normalized quadratic attenuation: " + middle,
                middle > 0.20 && middle < 0.35);
        assertTrue("Six tiles are much dimmer than four tiles: far=" + far
                + " middle=" + middle, far < middle * 0.20);
        assertTrue("Far wall cannot remain a bright cone cutout: " + far, far < 0.05);

        double previous = Double.MAX_VALUE;
        for (double d = HeroLightCone.FOCUS_OFFSET_TILES; d <= 7.0; d += 0.1) {
            double combined = HeroLightCone.combinedAlpha(d, 0.0, dir, 5.0, 7.0, 33.0);
            assertTrue("Combined hero light is monotonic after the focus at " + d,
                    combined <= previous + 1e-12);
            previous = combined;
        }
    }

    @Test
    public void baseHaloUsesTheSameDistanceAttenuationAsTheCone() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double nearBehind = HeroLightCone.combinedAlpha(-2.0, 0.0, dir,
                5.0, 7.0, 33.0);
        double farBehind = HeroLightCone.combinedAlpha(-4.0, 0.0, dir,
                5.0, 7.0, 33.0);

        assertTrue("Near base halo remains strong: " + nearBehind, nearBehind > 0.65);
        assertTrue("Base halo cannot keep far walls uniformly bright: " + farBehind,
                farBehind > 0.0 && farBehind < 0.10);
        assertTrue("Base and cone share quadratic falloff: near=" + nearBehind
                + " far=" + farBehind, farBehind < nearBehind * 0.15);
    }

    @Test
    public void teardropPeaksAtFocusAndFadesSmoothlyToZero() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double rx = (double) HeroLightCone.DEFAULT_RADIUS_TILES
                - (double) HeroLightCone.FOCUS_OFFSET_TILES;
        double ry = rx * Math.tan(Math.toRadians(
                (double) HeroLightCone.DEFAULT_HALF_ANGLE_DEG));
        double focus = HeroLightCone.FOCUS_OFFSET_TILES;
        assertEquals(1.0, HeroLightCone.alphaFactor(focus, 0.0, dir), 1e-12);
        assertTrue(HeroLightCone.alphaFactor(focus, ry, dir) < 1e-9);
        assertTrue(HeroLightCone.alphaFactor(focus, -ry, dir) < 1e-9);

        double nearEdge = HeroLightCone.alphaFactor(
                HeroLightCone.FOCUS_OFFSET_TILES, ry * 0.99, dir);
        assertTrue("Rand weich Richtung 0: " + nearEdge, nearEdge > 0.0);
        assertTrue("Rand deutlich schwaecher als Fokus: " + nearEdge, nearEdge < 0.06);

        // Keine harten Spruenge entlang der Achse (smooth ueber den Fokus hinweg).
        double prev = -1.0;
        double maxStep = 0.0;
        for (double f = 0.0; f <= 7.0; f += 0.05) {
            double a = HeroLightCone.alphaFactor(f, 0.0, dir);
            if (prev >= 0.0) {
                maxStep = Math.max(maxStep, Math.abs(a - prev));
            }
            prev = a;
        }
        assertTrue("Achsenprofil ohne harten Sprung: maxStep=" + maxStep, maxStep < 0.03);
    }

    @Test
    public void teardropIsSymmetricAndMonotonicAfterFocusAndCutOffAtRadius() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        for (double f : new double[]{0.0, 1.8, 3.0, 5.0, 6.0}) {
            double plus = HeroLightCone.alphaFactor(f, 1.0, dir);
            double minus = HeroLightCone.alphaFactor(f, -1.0, dir);
            assertEquals("Symmetrie zur Mittelachse bei f=" + f, plus, minus, 1e-12);
        }

        double prev = Double.MAX_VALUE;
        for (double f = HeroLightCone.FOCUS_OFFSET_TILES;
             f < HeroLightCone.DEFAULT_RADIUS_TILES; f += 0.1) {
            double a = HeroLightCone.alphaFactor(f, 0.0, dir);
            assertTrue("Ab Fokus monoton fallend bei f=" + f + ": a=" + a + " prev=" + prev,
                    a <= prev + 1e-12);
            assertTrue("Innerhalb des Radius sichtbar bei f=" + f, a > 0.0);
            prev = a;
        }
        assertEquals(0.0, HeroLightCone.alphaFactor(7.0, 0.0, dir), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(7.0, 1.0, dir), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(7.5, 0.0, dir), 0.0);
    }

    @Test
    public void teardropWidthPeaksNearFocusAndTapersOutward() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double peakWidth = extentAt(dir, HeroLightCone.FOCUS_OFFSET_TILES);
        assertTrue("Maximale Halbbreite ~3,4 Tiles: " + peakWidth,
                peakWidth > 3.2 && peakWidth < 3.5);
        double nearWidth = extentAt(dir, 0.0);
        double width3 = extentAt(dir, 3.0);
        double width5 = extentAt(dir, 5.0);
        double width6 = extentAt(dir, 6.0);
        double width65 = extentAt(dir, 6.5);
        assertTrue("Nahe dem Spieler schmaler: " + nearWidth + " < " + peakWidth,
                nearWidth < peakWidth);
        assertTrue("Ab Fokus schmaler: " + width3 + " < " + peakWidth,
                width3 < peakWidth);
        assertTrue("F=5 schmaler als f=3: " + width5 + " < " + width3, width5 < width3);
        assertTrue("F=6 schmaler als f=5: " + width6 + " < " + width5, width6 < width5);
        assertTrue("F=6.5 weiter schmaler: " + width65 + " < " + width6, width65 < width6);
        assertTrue("F=6 klar getapert (~2,0): " + width6, width6 < 2.1);
        assertTrue("F=6.5 stark getapert: " + width65, width65 < 1.5);

        // Ab Fokus wird die Breite nie wieder groesser (kein Aufweiten nach aussen).
        double prevWidth = peakWidth;
        for (double f = 2.0; f <= 6.5; f += 0.25) {
            double w = extentAt(dir, f);
            assertTrue("Breite nicht wieder aufweitend bei f=" + f + ": "
                    + w + " > " + prevWidth, w <= prevWidth + 0.01);
            prevWidth = w;
        }
    }

    @Test
    public void teardropIsZeroBeyondLateralAndForwardBounds() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        for (double f = 0.0; f <= 6.0; f += 0.5) {
            assertEquals("Lateral +3,5 bei f=" + f, 0.0,
                    HeroLightCone.alphaFactor(f, 3.5, dir), 0.0);
            assertEquals("Lateral -3,5 bei f=" + f, 0.0,
                    HeroLightCone.alphaFactor(f, -3.5, dir), 0.0);
            assertEquals("Lateral 4,0 bei f=" + f, 0.0,
                    HeroLightCone.alphaFactor(f, 4.0, dir), 0.0);
        }
        for (double l = -3.0; l <= 3.0; l += 0.5) {
            assertEquals("Vorwaerts >= 7 bei l=" + l, 0.0,
                    HeroLightCone.alphaFactor(7.0, l, dir), 0.0);
            assertEquals("Weit voraus bei l=" + l, 0.0,
                    HeroLightCone.alphaFactor(8.0, l, dir), 0.0);
        }
        assertEquals(0.0, HeroLightCone.alphaFactor(-4.0, 0.0, dir), 0.0);
    }

    @Test
    public void teardropFollowsEachCardinalDirection() {
        assertTrue(HeroLightCone.alphaFactor(4, 0, MainModel.Richtung.RIGHT) > 0.2);
        assertEquals(0.0, HeroLightCone.alphaFactor(-4, 0, MainModel.Richtung.RIGHT), 0.0);
        assertTrue(HeroLightCone.alphaFactor(-4, 0, MainModel.Richtung.LEFT) > 0.2);
        assertEquals(0.0, HeroLightCone.alphaFactor(4, 0, MainModel.Richtung.LEFT), 0.0);
        assertTrue(HeroLightCone.alphaFactor(0, -4, MainModel.Richtung.UP) > 0.2);
        assertEquals(0.0, HeroLightCone.alphaFactor(0, 4, MainModel.Richtung.UP), 0.0);
        assertTrue(HeroLightCone.alphaFactor(0, 4, MainModel.Richtung.DOWN) > 0.2);
        assertEquals(0.0, HeroLightCone.alphaFactor(0, -4, MainModel.Richtung.DOWN), 0.0);
    }

    @Test
    public void diagonalAndInvalidDirectionsAreNormalizedOrFallBack() {
        // Diagonale Richtung (1,1): Mittelachse entlang (3,3) heller als 45° daneben.
        double half = 60.0;
        double along = HeroLightCone.alphaFactor(3, 3, 1f, 1f, 7.0, half);
        double off = HeroLightCone.alphaFactor(2.5, 3.5, 1f, 1f, 7.0, half);
        assertTrue("Diagonale Achse sichtbar: " + along, along > 0.0);
        assertTrue("Diagonale weicht seitlich ab: " + along + " > " + off,
                along > off && off > 0.0);

        // Nullvektor/NaN/Infinity-Richtung faellt auf DOWN (0,1) zurueck.
        for (float bad : new float[]{0f, Float.NaN, Float.POSITIVE_INFINITY}) {
            assertTrue(HeroLightCone.alphaFactor(0, 3, bad, bad, 7.0, 33.0) > 0.45);
            assertEquals(0.0, HeroLightCone.alphaFactor(3.5, 0, bad, bad, 7.0, 33.0), 0.0);
        }

        // Ungueltige Eingaben bleiben sicher.
        assertEquals(0.0, HeroLightCone.alphaFactor(Double.NaN, 0, MainModel.Richtung.RIGHT), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(0, Double.NaN, MainModel.Richtung.RIGHT), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(Double.POSITIVE_INFINITY, 0,
                MainModel.Richtung.RIGHT), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(0, Double.NEGATIVE_INFINITY,
                MainModel.Richtung.RIGHT), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 0.0, 33.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, -1.0, 33.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, Double.NaN, 33.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, Double.POSITIVE_INFINITY, 33.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, HeroLightCone.FOCUS_OFFSET_TILES, 33.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 7.0, 0.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 7.0, -5.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 7.0, Double.NaN), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 7.0, Double.POSITIVE_INFINITY), 0.0);

        assertEquals(1.0, HeroLightCone.distanceAttenuation(0.0), 1e-12);
        assertEquals(1.0, HeroLightCone.distanceAttenuation(
                HeroLightCone.FOCUS_OFFSET_TILES), 1e-12);
        assertEquals(0.905, HeroLightCone.distanceAttenuation(2.0), 1e-7);
        assertEquals(0.362, HeroLightCone.distanceAttenuation(4.0), 1e-7);
        assertEquals(0.181, HeroLightCone.distanceAttenuation(6.0), 1e-7);
        assertEquals(0.0, HeroLightCone.distanceAttenuation(-1.0), 0.0);
        assertEquals(0.0, HeroLightCone.distanceAttenuation(Double.NaN), 0.0);
        assertEquals(0.0, HeroLightCone.distanceAttenuation(Double.POSITIVE_INFINITY), 0.0);
    }

    @Test
    public void combinedProfileKeepsBaseCircleAndAddsForwardTeardrop() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double baseR = 5.0;
        double coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        double half = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        double center = HeroLightCone.combinedAlpha(0, 0, dir, baseR, coneR, half);
        double behindNear = HeroLightCone.combinedAlpha(-4.0, 0, dir, baseR, coneR, half);
        double behindFar = HeroLightCone.combinedAlpha(-7.0, 0, dir, baseR, coneR, half);
        double sideNear = HeroLightCone.combinedAlpha(0, 4.0, dir, baseR, coneR, half);
        double sideFar = HeroLightCone.combinedAlpha(0, 7.0, dir, baseR, coneR, half);
        double coneFar = HeroLightCone.combinedAlpha(6.0, 0, dir, baseR, coneR, half);
        double coneBeyond = HeroLightCone.combinedAlpha(7.0, 0, dir, baseR, coneR, half);
        assertEquals(1.0, center, 0.0);
        assertTrue("Basislicht bleibt hinter dem Spieler: " + behindNear, behindNear > 0.0);
        assertEquals("Ausserhalb Basis und Tropfen hinter dem Spieler dunkel",
                0.0, behindFar, 0.0);
        assertTrue("Basislicht bleibt seitlich: " + sideNear, sideNear > 0.0);
        assertEquals("Seitlich ausserhalb Basis/Tropfen dunkel", 0.0, sideFar, 0.0);
        assertTrue("Tropfen reicht ueber Basisradius hinaus: " + coneFar, coneFar > 0.0);
        assertEquals("Tropfen endet bei 7 Tiles", 0.0, coneBeyond, 0.0);
        assertTrue("Tropfen ist auf Standardstaerke begrenzt",
                coneFar <= HeroLightCone.DEFAULT_STRENGTH);
        assertEquals("Seitlich ausserhalb der Tropfenform dunkel", 0.0,
                HeroLightCone.combinedAlpha(5.0, 3.5, dir, baseR, coneR, half), 0.0);
        // Basis + Tropfen verschmelzen nach gemeinsamer Distanzdaempfung per Maximum.
        for (double f = 0.0; f <= 6.5; f += 0.5) {
            double attenuatedBase = LightOcclusion.radialFalloff(f, baseR)
                    * HeroLightCone.distanceAttenuation(f);
            double maxIdeal = Math.max(attenuatedBase,
                    HeroLightCone.alphaFactor(f, 0, dir) * HeroLightCone.DEFAULT_STRENGTH);
            assertEquals("Kombination max bei f=" + f, maxIdeal,
                    HeroLightCone.combinedAlpha(f, 0, dir, baseR, coneR, half), 1e-12);
        }
        // Hinter dem Spieler dominiert allein das gedämpfte Basislicht.
        for (double f : new double[]{0.5, 1.0, 2.0, 3.0, 4.0}) {
            double attenuatedBase = LightOcclusion.radialFalloff(f, baseR)
                    * HeroLightCone.distanceAttenuation(f);
            assertEquals("Hinter dem Spieler nur Basis bei f=" + f,
                    attenuatedBase,
                    HeroLightCone.combinedAlpha(-f, 0, dir, baseR, coneR, half), 1e-12);
        }
        // Staerke wird geklemmt (0..1), ungueltige Staerke faellt auf 0.
        assertEquals(LightOcclusion.radialFalloff(6.0, baseR),
                HeroLightCone.combinedAlpha(6.0, 0, dir, baseR, coneR, half, 0.0), 1e-12);
        assertEquals(HeroLightCone.alphaFactor(6.0, 0, dir) * 0.5,
                HeroLightCone.combinedAlpha(6.0, 0, dir, baseR, coneR, half, 0.5), 1e-12);
        assertEquals(HeroLightCone.alphaFactor(6.0, 0, dir),
                HeroLightCone.combinedAlpha(6.0, 0, dir, baseR, coneR, half, 2.0), 1e-12);
        assertEquals(LightOcclusion.radialFalloff(6.0, baseR),
                HeroLightCone.combinedAlpha(6.0, 0, dir, baseR, coneR, half, Double.NaN), 1e-12);
        // Ungueltige Koordinaten/Radien bleiben endlich (0 statt NaN).
        assertEquals(0.0, HeroLightCone.combinedAlpha(Double.NaN, 0, dir,
                baseR, coneR, half), 0.0);
        assertEquals(0.0, HeroLightCone.combinedAlpha(0, Double.POSITIVE_INFINITY, dir,
                baseR, coneR, half), 0.0);
        assertEquals(HeroLightCone.alphaFactor(2.0, 0, dir),
                HeroLightCone.combinedAlpha(2.0, 0, dir, Double.NaN, coneR, half), 1e-12);
    }

    private static double extentAt(MainModel.Richtung dir, double forward) {
        double extent = 0.0;
        for (double l = 0.0; l <= 4.0; l += 0.005) {
            if (HeroLightCone.alphaFactor(forward, l, dir) > 0.0) {
                extent = l;
            }
        }
        return extent;
    }

    private static int maskAt(byte[] mask, int size, double radiusTiles,
                              double dx, double dy) {
        double half = size / 2.0;
        int x = (int) Math.round((dx / radiusTiles) * half + half - 0.5);
        int y = (int) Math.round((dy / radiusTiles) * half + half - 0.5);
        if (x < 0 || y < 0 || x >= size || y >= size) {
            return 0;
        }
        return mask[y * size + x] & 0xFF;
    }

    @Test
    public void unoccludedMaskIsDirectionalSoftBoundedAndCoversBaseCircle() {
        int size = 192;
        double baseR = 5.0;
        double coneR = HeroLightCone.DEFAULT_RADIUS_TILES;
        double halfAngle = HeroLightCone.DEFAULT_HALF_ANGLE_DEG;
        double strength = HeroLightCone.DEFAULT_STRENGTH;
        for (MainModel.Richtung dir : MainModel.Richtung.values()) {
            byte[] mask = HeroLightCone.unoccludedMask(size, dir,
                    baseR, coneR, halfAngle, strength);
            assertEquals(size * size, mask.length);
            float dx = HeroLightCone.dirX(dir);
            float dy = HeroLightCone.dirY(dir);

            int center = maskAt(mask, size, coneR, 0, 0);
            int ahead = maskAt(mask, size, coneR, 4.0 * dx, 4.0 * dy);
            int behind = maskAt(mask, size, coneR, -4.0 * dx, -4.0 * dy);
            int farAhead = maskAt(mask, size, coneR, 6.0 * dx, 6.0 * dy);
            int beyondCone = maskAt(mask, size, coneR, 7.2 * dx, 7.2 * dy);
            int outsideLateral = maskAt(mask, size, coneR, 5.0 * dx + 3.5 * dy,
                    5.0 * dy - 3.5 * dx);

            assertTrue("Zentrum hell: " + center, center > 240);
            assertTrue("Basislicht hinten noch vorhanden: behind=" + behind, behind > 0);
            assertTrue("Tropfen vorne deutlich heller als hinten: ahead=" + ahead
                    + " behind=" + behind, ahead > behind + 20);
            assertTrue("Tropfen reicht ueber Basisradius hinaus: " + farAhead,
                    farAhead > 0);
            assertEquals("Ausserhalb des Radius dunkel", 0, beyondCone);
            assertEquals("Seitlich ausserhalb der Tropfenform dunkel", 0, outsideLateral);
            assertTrue("Tropfen bei f~4 physikalisch gedaempft: ahead=" + ahead,
                    ahead >= 60 && ahead <= 80);
            assertTrue("Tropfen bei f~6 nur noch schwach sichtbar: " + farAhead,
                    farAhead >= 5 && farAhead <= 15);

            // Profil entspricht combinedAlpha exakt an der Pixelmitte.
            double halfPx = size / 2.0;
            int ax = (int) Math.round(((4.5 * dx) / coneR) * halfPx + halfPx - 0.5);
            int ay = (int) Math.round(((4.5 * dy) / coneR) * halfPx + halfPx - 0.5);
            double sampleDx = ((ax + 0.5) - halfPx) / halfPx * coneR;
            double sampleDy = ((ay + 0.5) - halfPx) / halfPx * coneR;
            int expected = (int) Math.round(255.0 * HeroLightCone.combinedAlpha(
                    sampleDx, sampleDy, dir, baseR, coneR, halfAngle, strength));
            assertEquals(expected, mask[ay * size + ax] & 0xFF);

            // Weiche Kante: seitlich am Tropfenrand deutlich schwaecher als auf Achse.
            double along = 5.0;
            double side = 1.8;
            double wx = along * dx - side * dy;
            double wy = along * dy + side * dx;
            int nearEdge = maskAt(mask, size, coneR, wx, wy);
            int axisAt5 = maskAt(mask, size, coneR, along * dx, along * dy);
            assertTrue("Tropfenrand weich unter Achse: achse=" + axisAt5
                    + " rand=" + nearEdge, nearEdge > 0 && nearEdge < axisAt5);
        }
    }

    @Test
    public void unoccludedMaskNullDirectionMatchesDownAndInvalidInputsAreSafe() {
        int size = 96;
        byte[] down = HeroLightCone.unoccludedMask(size, MainModel.Richtung.DOWN,
                5.0, 7.0, 33.0, 0.95);
        byte[] none = HeroLightCone.unoccludedMask(size, null,
                5.0, 7.0, 33.0, 0.95);
        assertArrayEquals(down, none);

        assertEquals(0, HeroLightCone.unoccludedMask(0, MainModel.Richtung.RIGHT,
                5.0, 7.0, 33.0, 0.95).length);
        byte[] zero = HeroLightCone.unoccludedMask(size, MainModel.Richtung.RIGHT,
                0.0, 0.0, 33.0, 0.95);
        assertEquals(size * size, zero.length);
        for (byte b : zero) {
            assertEquals(0, b);
        }
        byte[] nan = HeroLightCone.unoccludedMask(size, MainModel.Richtung.RIGHT,
                Double.NaN, Double.NaN, 33.0, 0.95);
        assertEquals(size * size, nan.length);
        for (byte b : nan) {
            assertEquals(0, b);
        }
    }
}
