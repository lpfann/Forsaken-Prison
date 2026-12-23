package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

/**
 * Reine Java-Helfer fuer Lichtmasken-Keys und Richtungsindizes: Cache-Keys
 * fuer Fackeln (Tile) und den Spieler (Tile + Blickrichtung) sowie die
 * kanonische 0..3-Indizierung der vier Blickrichtungen (UP, LEFT, DOWN,
 * RIGHT; {@code null} faellt wie in {@link HeroLightCone} auf DOWN zurueck).
 * Android-frei, unit-testbar.
 */
public final class LightMaskKey {

    /** Index fuer DOWN; zugleich Fallback fuer {@code null}. */
    public static final int DIR_DOWN = 2;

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
     * Key aus Tile + Blickrichtung: der gerichtete Kegel muss beim Drehen
     * sofort eine neue Maske anfordern, nicht erst beim Tile-Wechsel. Die
     * unteren zwei Bits tragen die Richtung, sodass keine Kollision mit dem
     * reinen Tile-Key oder anderen Richtungen entsteht.
     */
    public static long playerKey(int tileX, int tileY, MainModel.Richtung orient) {
        long dirBits = dirIndex(orient) & 3L;
        return (torchKey(tileX, tileY) << 2) ^ dirBits;
    }
}
