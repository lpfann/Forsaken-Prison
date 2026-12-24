package com.lpfann.forsakenprison;

/** Meldet einmal, wenn die HP knapp werden; erst nach Erholung wieder. */
final class LowHealthCue {
    private boolean fired;

    boolean update(int hp, int maxHp) {
        if (maxHp <= 0 || hp <= 0) {
            fired = false;
            return false;
        }
        if (hp * 100 > maxHp * 35) {
            fired = false;
        } else if (!fired && hp * 4 <= maxHp) {
            fired = true;
            return true;
        }
        return false;
    }
}
