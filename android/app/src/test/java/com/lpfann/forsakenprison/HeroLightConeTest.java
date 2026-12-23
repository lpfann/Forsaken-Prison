package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

import org.junit.Test;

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
    public void conePeaksInFrontAndIsSoftAtEdges() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double center = HeroLightCone.alphaFactor(3.0, 0.0, dir);
        double nearEdge = HeroLightCone.alphaFactor(3.0 * Math.cos(Math.toRadians(28)),
                3.0 * Math.sin(Math.toRadians(28)), dir);
        double edge = HeroLightCone.alphaFactor(3.0 * Math.cos(Math.toRadians(34)),
                3.0 * Math.sin(Math.toRadians(34)), dir);
        double behind = HeroLightCone.alphaFactor(-3.0, 0.0, dir);
        double side = HeroLightCone.alphaFactor(0.0, 3.0, dir);
        assertTrue("Mittelachse vorne am hellsten: " + center, center > 0.5);
        assertTrue("Winkelabfall weich: " + center + " > " + nearEdge, center > nearEdge);
        assertTrue("Rand deutlich schwächer als Achse: " + nearEdge, nearEdge > 0.0 && nearEdge < center);
        assertTrue("Kegelrand faellt auf 0: " + edge, edge < nearEdge && edge >= 0.0);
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
        for (double d = 1.0; d < HeroLightCone.DEFAULT_RADIUS_TILES; d += 0.5) {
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
        double along = HeroLightCone.alphaFactor(3, 3, 1f, 1f, 9.0, half);
        double off = HeroLightCone.alphaFactor(3, 0, 1f, 1f, 9.0, half);
        assertTrue("Diagonale Achse sichtbar: " + along, along > 0.0);
        assertTrue("Diagonale weicht seitlich ab: " + along + " > " + off, along >= off);

        // Nullvektor/NaN-Richtung faellt auf DOWN (0,1) zurueck.
        assertTrue(HeroLightCone.alphaFactor(0, 3, 0f, 0f, 9.0, 34.0) > 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(3, 0, 0f, 0f, 9.0, 34.0), 0.0);
        assertTrue(HeroLightCone.alphaFactor(0, 3, Float.NaN, Float.NaN, 9.0, 34.0) > 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(3, 0, Float.NaN, Float.NaN, 9.0, 34.0), 0.0);

        // Ungueltige Eingaben bleiben sicher.
        assertEquals(0.0, HeroLightCone.alphaFactor(Double.NaN, 0, MainModel.Richtung.RIGHT), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 0.0, 34.0), 0.0);
        assertEquals(0.0, HeroLightCone.alphaFactor(1, 0, 1f, 0f, 9.0, 0.0), 0.0);
        assertEquals(1.0, HeroLightCone.alphaFactor(0, 0, MainModel.Richtung.RIGHT), 0.0);
    }

    @Test
    public void combinedProfileKeepsBaseCircleAndAddsForwardCone() {
        MainModel.Richtung dir = MainModel.Richtung.RIGHT;
        double baseR = 5.5;
        double coneR = 9.0;
        double half = 34.0;
        double center = HeroLightCone.combinedAlpha(0, 0, dir, baseR, coneR, half);
        double behindNear = HeroLightCone.combinedAlpha(-4.0, 0, dir, baseR, coneR, half);
        double behindFar = HeroLightCone.combinedAlpha(-7.0, 0, dir, baseR, coneR, half);
        double sideNear = HeroLightCone.combinedAlpha(0, 4.0, dir, baseR, coneR, half);
        double sideFar = HeroLightCone.combinedAlpha(0, 7.0, dir, baseR, coneR, half);
        double coneFar = HeroLightCone.combinedAlpha(7.0, 0, dir, baseR, coneR, half);
        assertEquals(1.0, center, 0.0);
        assertTrue("Basislicht bleibt hinter dem Spieler: " + behindNear, behindNear > 0.0);
        assertEquals("Ausserhalb Basis und Kegel hinter dem Spieler dunkel", 0.0, behindFar, 0.0);
        assertTrue("Basislicht bleibt seitlich: " + sideNear, sideNear > 0.0);
        assertEquals("Seitlich ausserhalb Basis/Kegel dunkel", 0.0, sideFar, 0.0);
        assertTrue("Kegel reicht ueber Basisradius hinaus: " + coneFar, coneFar > 0.0);
        assertTrue("Kegel ist auf Standardstaerke begrenzt", coneFar <= HeroLightCone.DEFAULT_STRENGTH);
        // Basis + Kegel verschmelzen per Maximum, nicht Addition.
        double maxIdeal = Math.max(LightOcclusion.radialFalloff(3.0, baseR),
                HeroLightCone.alphaFactor(3.0, 0, dir) * HeroLightCone.DEFAULT_STRENGTH);
        assertEquals(maxIdeal, HeroLightCone.combinedAlpha(3.0, 0, dir, baseR, coneR, half), 1e-12);
    }
}
