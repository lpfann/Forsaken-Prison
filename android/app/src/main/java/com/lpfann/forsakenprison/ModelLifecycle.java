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
     */
    public static void prepareForDisplay(MainModel model) {
        if (model == null) {
            return;
        }
        model.updateFogofWar();
        MainModel.dungeonrepaint = true;
        MainModel.fogofwarrepaint = true;
    }
}
