package com.lpfann.forsakenprison;

import Spiel.View.Observer;

/**
 * Reine Java-Nachbildung der Soundlogik aus {@code Spiel.View.Sounds}
 * (ohne Android-Abhängigkeiten, dadurch unit-testbar).
 */
public final class SoundRule {

    private long delay;
    private int counter = 1;

    /**
     * Verarbeitet ein Sound-Ereignis inklusive Delta-Akkumulation für die
     * Schrittschritt-Kadenz und liefert den abzuspielenden Sound-Schlüssel
     * oder {@code null}.
     */
    public String onSound(Observer.sounds s, long deltaNs) {
        delay += deltaNs / 1e6;
        if (s == null) {
            return null;
        }
        switch (s) {
            case enemyhit:
                return "enemyhit";
            case playerhit:
                return "playerhit";
            case enemydead:
                return "enemydead";
            case levelup:
                return "levelup";
            case dooropen:
                return "dooropen";
            case chestopen:
                return "chestopen";
            case bowshot:
                return "bowshot";
            case walkingon:
                if (delay > 250) {
                    delay = 0;
                    if (counter > 4) {
                        counter = 1;
                    }
                    String key = "walking" + counter;
                    counter++;
                    return key;
                }
                return null;
            case walkingoff:
            default:
                return null;
        }
    }
}
