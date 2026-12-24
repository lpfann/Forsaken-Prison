package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

/**
 * Reine Java-Helfer fuer Lichtmasken-Keys und Richtungsindizes: Cache-Keys
 * fuer Fackeln (Tile) und den Spieler (Sub-Schritt + Blickrichtung) sowie die
 * kanonische 0..3-Indizierung der vier Blickrichtungen (UP, LEFT, DOWN,
 * RIGHT; {@code null} faellt wie in {@link HeroLightCone} auf DOWN zurueck).
 * Android-frei, unit-testbar.
 */
public final class LightMaskKey {

    /** Index fuer DOWN; zugleich Fallback fuer {@code null}. */
    public static final int DIR_DOWN = 2;

    /** Unterteilung eines Tiles für den Ursprung der Spielermaske. */
    public static final int SUB_STEPS = 8;

    private LightMaskKey() {
    }

    /** Kanonischer Richtungsindex 0..3 (UP, LEFT, DOWN, RIGHT). */
    public static int dirIndex(MainModel.Richtung r) {
        if (r == null) {
            return DIR_DOWN;
        }
        switch (r) {
            case UP:
                return 0;
            case LEFT:
                return 1;
            case DOWN:
                return 2;
            case RIGHT:
                return 3;
            default:
                return DIR_DOWN;
        }
    }

    /** Tile-Key einer Fackelmaske. */
    public static long torchKey(int tileX, int tileY) {
        return ((long) tileY << 32) ^ (tileX & 0xFFFFFFFFL);
    }

    /**
     * Key aus quantisiertem Ursprung (siehe {@link #subStep}) und
     * Blickrichtung: der gerichtete Kegel muss beim Drehen sofort eine neue
     * Maske anfordern. Die unteren zwei Bits tragen die Richtung, sodass
     * keine Kollision zwischen Positionen oder Richtungen entsteht.
     */
    public static long playerKey(int subX, int subY, MainModel.Richtung orient) {
        long dirBits = dirIndex(orient) & 3L;
        return (torchKey(subX, subY) << 2) ^ dirBits;
    }

    /**
     * Quantisierter Ursprung (in 1/{@link #SUB_STEPS} Tiles) der Heldenmitte
     * zur linken/oberen Spriteposition {@code worldPx}; rundet zum nächsten
     * Schritt und ist auch für negative Positionen stetig.
     */
    public static int subStep(int worldPx, int fieldSize) {
        return Math.floorDiv(worldPx * SUB_STEPS + fieldSize / 2, fieldSize)
                + SUB_STEPS / 2;
    }

    /** Ursprung in Tile-Einheiten zu einem Sub-Schritt. */
    public static float subOrigin(int subStep) {
        return subStep / (float) SUB_STEPS;
    }

    /** Ob eine alte Maske nah genug (höchstens ein Tile je Achse) ist. */
    public static boolean isReusable(int maskSubX, int maskSubY, int subX, int subY) {
        return Math.abs(maskSubX - subX) <= SUB_STEPS
                && Math.abs(maskSubY - subY) <= SUB_STEPS;
    }
}
