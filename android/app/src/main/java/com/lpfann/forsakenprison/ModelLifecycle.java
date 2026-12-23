package com.lpfann.forsakenprison;

import Spiel.model.MainModel;

/**
 * Reine Java-Lebenszyklus-Helfer für das Spielmodell (ohne Android-Abhängigkeiten).
 */
public final class ModelLifecycle {

    private ModelLifecycle() {
    }

    /**
     * Arbeitet ausstehende Fog-of-War-Berechnungen (visitedRooms) ab und markiert
     * Dungeon- und Fog-Caches zur Neuzeichnung. Muss vor dem Benachrichtigen der
     * Observer aufgerufen werden, damit ein frisch konstruiertes oder geladenes
     * Modell nicht mit vollständig schwarzem Fog angezeigt wird.
     *
     * Setzt zudem {@code last} auf die aktuelle {@code nanoTime()}, damit ein
     * geladener Spielstand mit einem Zeitstempel aus einer anderen nanoTime-Epoche
     * (z. B. vor einem Geräteneustart) keinen negativen Delta erzeugt.
     */
    public static void prepareForDisplay(MainModel model) {
        if (model == null) {
            return;
        }
        model.setLast(System.nanoTime());
        model.updateFogofWar();
        MainModel.dungeonrepaint = true;
        MainModel.fogofwarrepaint = true;
    }
}
