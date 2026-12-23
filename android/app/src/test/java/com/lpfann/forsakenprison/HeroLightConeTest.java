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
        assertTrue(HeroLightCone.alphaFactor(0, 3, null) > 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(3, 0, null), 0.0);
    }

    @Test
    public void coneDefaultsAreShortNarrowAndBounded() {
        assertEquals(7.0f, HeroLightCone.DEFAULT_RADIUS_TILES, 0f);
        assertEquals(20f, HeroLightCone.DEFAULT_HALF_ANGLE_DEG, 0f);
        assertEquals(1.8f, HeroLightCone.DEFAULT_MAX_HALF_WIDTH_TILES, 0f);
        assertEquals(1.0f, HeroLightCone.DEFAULT_STRENGTH, 0f);
    }

    @Test
    public void coneProfileUsesNewRadialFalloffAndStaysClearlyDirectional() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        // radialer Falloff (1 - (f/7)^2)^1.5 * Standardstärke 1,0
        assertEquals(0.737, HeroLightCone.alphaFactor(3.0, 0.0, dir) * HeroLightCone.DEFAULT_STRENGTH, 0.01);
        assertEquals(0.553, HeroLightCone.alphaFactor(4.0, 0.0, dir) * HeroLightCone.DEFAULT_STRENGTH, 0.01);
        assertEquals(0.343, HeroLightCone.alphaFactor(5.0, 0.0, dir) * HeroLightCone.DEFAULT_STRENGTH, 0.01);
        assertEquals(0.137, HeroLightCone.alphaFactor(6.0, 0.0, dir) * HeroLightCone.DEFAULT_STRENGTH, 0.01);
        assertEquals(0.0, HeroLightCone.alphaFactor(7.0, 0.0, dir), 0.0);
        // Strahl ist ab 2 Tiles vor dem Spieler mindestens so hell wie das
        // 5,5-Tile-Basislicht und im 3-5-Tile-Bereich deutlich heller.
        double base = 5.5;
        for (double f : new double[]{2.0, 3.0, 4.0, 5.0}) {
            double cone = HeroLightCone.combinedAlpha(f, 0.0, dir, base,
                    HeroLightCone.DEFAULT_RADIUS_TILES, HeroLightCone.DEFAULT_HALF_ANGLE_DEG);
            double radial = LightOcclusion.radialFalloff(f, base);
            assertTrue("Kegel nicht dunkler als Basis bei f=" + f + ": " + cone + " vs " + radial,
                    cone >= radial);
            if (f >= 3.0) {
                assertTrue("Kegel klar heller als Basis bei f=" + f + ": " + cone + " vs " + radial,
                        cone > radial + 0.1);
            }
        }
    }

    @Test
    public void conePeaksInFrontAndIsSoftAtEdges() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double center = HeroLightCone.alphaFactor(3.0, 0.0, dir);
        double hw = Math.min(HeroLightCone.DEFAULT_MAX_HALF_WIDTH_TILES,
                0.65 + 3.0 * Math.tan(Math.toRadians(HeroLightCone.DEFAULT_HALF_ANGLE_DEG)));
        double nearEdge = HeroLightCone.alphaFactor(3.0, hw * 0.7, dir);
        double edge = HeroLightCone.alphaFactor(3.0, hw, dir);
        double behind = HeroLightCone.alphaFactor(-3.0, 0.0, dir);
        double side = HeroLightCone.alphaFactor(0.0, 3.0, dir);
        assertTrue("Mittelachse vorne am hellsten: " + center, center > 0.6);
        assertTrue("Lateralabfall weich: " + center + " > " + nearEdge, center > nearEdge);
        assertTrue("Rand deutlich schwächer als Achse: " + nearEdge, nearEdge > 0.0 && nearEdge < center);
        assertEquals("Kegelrand faellt auf 0", 0.0, edge, 0.0);
        assertEquals(0.0, behind, 0.0);
        assertEquals(0.0, side, 0.0);
    }

    @Test
    public void coneIsSymmetricAndMonotonicAlongAxisAndCutOffAtRadius() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double plus = HeroLightCone.alphaFactor(4.0, 1.0, dir);
        double minus = HeroLightCone.alphaFactor(4.0, -1.0, dir);
        assertEquals("Symmetrie zur Mittelachse", plus, minus, 1e-12);

        double prev = Double.MAX_VALUE;
        for (double d = 0.5; d < HeroLightCone.DEFAULT_RADIUS_TILES; d += 0.5) {
            double a = HeroLightCone.alphaFactor(d, 0.0, dir);
            assertTrue("Radial monoton fallend bei d=" + d + ": a=" + a + " prev=" + prev,
                    a <= prev);
            assertTrue("Innerhalb des Radius sichtbar bei d=" + d, a > 0.0);
            prev = a;
        }
        assertEquals(0.0, HeroLightCone.alphaFactor(HeroLightCone.DEFAULT_RADIUS_TILES, 0.0, dir), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(HeroLightCone.DEFAULT_RADIUS_TILES + 0.5, 0.0, dir), 0.0);
    }

    @Test
    public void coneIsForwardOnlyAndBrightNearHero() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        for (double f = 1.0; f <= 3.0; f += 0.5) {
            double a = HeroLightCone.alphaFactor(f, 0.0, dir);
            assertTrue("Nahe der Achse gut sichtbar bei f=" + f + ": " + a, a > 0.6);
        }
        assertEquals(0.0, HeroLightCone.alphaFactor(0.0, 0.0, dir), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(-0.5, 0.0, dir), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(-3.0, 0.0, dir), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(0.0, 1.0, dir), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(0.0, -1.0, dir), 0.0);
    }

    @Test
    public void coneLateralExtentIsHardCappedAndDoesNotWidenWithDistance() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double cap = HeroLightCone.DEFAULT_MAX_HALF_WIDTH_TILES;
        for (double f = 2.0; f <= 6.0; f += 0.5) {
            for (double l : new double[]{cap, cap + 0.1, 1.9, 2.5}) {
                double a = HeroLightCone.alphaFactor(f, l, dir);
                assertEquals("Seitlich ausserhalb der Kappe: f=" + f + " l=" + l,
                        0.0, a, 0.0);
                assertEquals("Negative Seite ebenfalls 0", 0.0,
                        HeroLightCone.alphaFactor(f, -l, dir), 0.0);
            }
        }
        // Weit vorne bleibt der Strahl auf die Kappe begrenzt statt zu breitem
        // Wandlicht aufzuweiten.
        double farExtent = 0.0;
        for (double l = 0.0; l <= 5.0; l += 0.02) {
            if (HeroLightCone.alphaFactor(6.0, l, dir) > 0.0) {
                farExtent = l;
            }
        }
        assertTrue("Strahl bei f=6 sichtbar aber begrenzt: " + farExtent,
                farExtent > cap - 0.1 && farExtent <= cap);
        double nearExtent = 0.0;
        for (double l = 0.0; l <= 5.0; l += 0.02) {
            if (HeroLightCone.alphaFactor(1.0, l, dir) > 0.0) {
                nearExtent = l;
            }
        }
        assertTrue("Nahe dem Spieler schmaler als die Kappe: " + nearExtent,
                nearExtent > 0.0 && nearExtent < cap);
        assertTrue("Breite waechst nicht unbegrenzt mit der Entfernung: "
                        + nearExtent + " -> " + farExtent,
                farExtent <= cap + 1e-9);
    }

    @Test
    public void coneFollowsEachCardinalDirection() {
        assertTrue(HeroLightCone.alphaFactor(3, 0, MainModel.Richtung.RIGHT) > 0.5);
        assertEquals(0.0, HeroLightCone.alphaFactor(-3, 0, MainModel.Richtung.RIGHT), 0.0);
        assertTrue(HeroLightCone.alphaFactor(-3, 0, MainModel.Richtung.LEFT) > 0.5);
        assertEquals(0.0, HeroLightCone.alphaFactor(3, 0, MainModel.Richtung.LEFT), 0.0);
        assertTrue(HeroLightCone.alphaFactor(0, -3, MainModel.Richtung.UP) > 0.5);
        assertEquals(0.0, HeroLightCone.alphaFactor(0, 3, MainModel.Richtung.UP), 0.0);
        assertTrue(HeroLightCone.alphaFactor(0, 3, MainModel.Richtung.DOWN) > 0.5);
        assertEquals(0.0, HeroLightCone.alphaFactor(0, -3, MainModel.Richtung.DOWN), 0.0);
    }

    @Test
    public void diagonalAndInvalidDirectionsAreNormalizedOrFallBack() {
        // Diagonale Richtung (1,1): Mittelachse entlang (3,3) heller als 45° daneben.
        double half = 60.0;
        double along = HeroLightCone.alphaFactor(3, 3, 1f, 1f, 7.0, half);
        double off = HeroLightCone.alphaFactor(3, 0, 1f, 1f, 7.0, half);
        assertTrue("Diagonale Achse sichtbar: " + along, along > 0.0);
        assertTrue("Diagonale weicht seitlich ab: " + along + " > " + off, along >= off);

        // Nullvektor/NaN-Richtung faellt auf DOWN (0,1) zurueck.
        assertTrue(HeroLightCone.alphaFactor(0, 3, 0f, 0f, 7.0, 20.0) > 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(3, 0, 0f, 0f, 7.0, 20.0), 0.0);
        assertTrue(HeroLightCone.alphaFactor(0, 3, Float.NaN, Float.NaN, 7.0, 20.0) > 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(3, 0, Float.NaN, Float.NaN, 7.0, 20.0), 0.0);

        // Ungueltige Eingaben bleiben sicher.
        assertEquals(0.0, HeroLightCone.alphaFactor(Double.NaN, 0, MainModel.Richtung.RIGHT), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 0.0, 20.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 7.0, 0.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 7.0, 20.0, 0.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 7.0, 20.0, Double.NaN), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(0, 0, MainModel.Richtung.RIGHT), 0.0);
    }

    @Test
    public void combinedProfileKeepsBaseCircleAndAddsForwardCone() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double baseR = 5.5;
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
        assertEquals("Ausserhalb Basis und Kegel hinter dem Spieler dunkel", 0.0, behindFar, 0.0);
        assertTrue("Basislicht bleibt seitlich: " + sideNear, sideNear > 0.0);
        assertEquals("Seitlich ausserhalb Basis/Kegel dunkel", 0.0, sideFar, 0.0);
        assertTrue("Kegel reicht ueber Basisradius hinaus: " + coneFar, coneFar > 0.0);
        assertEquals("Kegel endet bei 7 Tiles", 0.0, coneBeyond, 0.0);
        assertTrue("Kegel ist auf Standardstaerke begrenzt", coneFar <= HeroLightCone.DEFAULT_STRENGTH);
        assertEquals("Seitliche Kappe gilt auch kombiniert", 0.0,
                HeroLightCone.combinedAlpha(6.0, 2.0, dir, baseR, coneR, half), 0.0);
        // Basis + Kegel verschmelzen per Maximum, nicht Addition.
        double maxIdeal = Math.max(LightOcclusion.radialFalloff(3.0, baseR),
                HeroLightCone.alphaFactor(3.0, 0, dir) * HeroLightCone.DEFAULT_STRENGTH);
        assertEquals(maxIdeal, HeroLightCone.combinedAlpha(3.0, 0, dir, baseR, coneR, half), 1e-12);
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
        double baseR = 5.5;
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
            int cappedSide = maskAt(mask, size, coneR, 6.0 * dx + 2.0 * dy,
                    6.0 * dy - 2.0 * dx);

            assertTrue("Zentrum hell: " + center, center > 240);
            assertTrue("Basislicht hinten noch vorhanden: behind=" + behind, behind > 0);
            assertTrue("Kegel vorne deutlich heller als hinten: ahead=" + ahead
                    + " behind=" + behind, ahead > behind + 20);
            assertTrue("Kegel reicht ueber Basisradius hinaus: " + farAhead,
                    farAhead > 0);
            assertEquals("Ausserhalb des Kegelradius dunkel", 0, beyondCone);
            assertEquals("Seitlich ausserhalb der Kappe kein Strahl", 0, cappedSide);
            // Neues Profil: Strahl bei f~4 klar ueber Basisrest.
            assertTrue("Kegel bei f~4 deutlich ueber Basis: ahead=" + ahead
                    + " behind=" + behind, ahead >= 138 && ahead <= 145);
            assertTrue("Kegel bei f~6 noch weich sichtbar: " + farAhead, farAhead >= 30 && farAhead <= 40);

            // Profil entspricht combinedAlpha exakt an der Pixelmitte (inkl. weicher Kante).
            double halfPx = size / 2.0;
            int ax = (int) Math.round(((5.5 * dx) / coneR) * halfPx + halfPx - 0.5);
            int ay = (int) Math.round(((5.5 * dy) / coneR) * halfPx + halfPx - 0.5);
            double sampleDx = ((ax + 0.5) - halfPx) / halfPx * coneR;
            double sampleDy = ((ay + 0.5) - halfPx) / halfPx * coneR;
            int expected = (int) Math.round(255.0 * HeroLightCone.combinedAlpha(
                    sampleDx, sampleDy, dir, baseR, coneR, halfAngle, strength));
            assertEquals(expected, mask[ay * size + ax] & 0xFF);

            // Weiche Kante: seitlich am Strahlrand deutlich schwaecher als auf Achse.
            double along = 5.0;
            double side = 1.2;
            double wx = along * dx - side * dy;
            double wy = along * dy + side * dx;
            int nearEdge = maskAt(mask, size, coneR, wx, wy);
            int axisAt5 = maskAt(mask, size, coneR, along * dx, along * dy);
            assertTrue("Strahlrand weich unter Achse: achse=" + axisAt5
                    + " rand=" + nearEdge, nearEdge > 0 && nearEdge < axisAt5);
            // Ausserhalb der Kappe kein Strahlbeitrag.
            double outAlong = 5.0;
            double outSide = 2.5;
            double ox = outAlong * dx - outSide * dy;
            double oy = outAlong * dy + outSide * dx;
            assertEquals("Seitlich ausserhalb der Kappe dunkel", 0,
                    maskAt(mask, size, coneR, ox, oy));
        }
    }

    @Test
    public void unoccludedMaskNullDirectionMatchesDownAndInvalidInputsAreSafe() {
        int size = 96;
        byte[] down = HeroLightCone.unoccludedMask(size, MainModel.Richtung.DOWN,
                5.5, 7.0, 20.0, 0.95);
        byte[] none = HeroLightCone.unoccludedMask(size, null,
                5.5, 7.0, 20.0, 0.95);
        assertArrayEquals(down, none);

        assertEquals(0, HeroLightCone.unoccludedMask(0, MainModel.Richtung.RIGHT,
                5.5, 7.0, 20.0, 0.95).length);
        byte[] zero = HeroLightCone.unoccludedMask(size, MainModel.Richtung.RIGHT,
                0.0, 0.0, 20.0, 0.95);
        assertEquals(size * size, zero.length);
        for (byte b : zero) {
            assertEquals(0, b);
        }
        byte[] nan = HeroLightCone.unoccludedMask(size, MainModel.Richtung.RIGHT,
                Double.NaN, Double.NaN, 20.0, 0.95);
        assertEquals(size * size, nan.length);
        for (byte b : nan) {
            assertEquals(0, b);
        }
    }
}
