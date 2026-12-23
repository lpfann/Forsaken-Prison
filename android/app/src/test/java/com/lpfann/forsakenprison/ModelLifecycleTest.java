package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ModelLifecycleTest {

    @Test
    public void prepareForDisplayRevealsStartingRoomAndDrainsVisitedRooms() {
        MainModel model = new MainModel();
        Player player = model.getPlayer();
        int tx = player.getX() / model.getFIELDSIZE();
        int ty = player.getY() / model.getFIELDSIZE();

        // Neues Modell: Fog ist überall schwarz, der Startraum wartet in visitedRooms.
        assertTrue(model.getFogofwar()[ty][tx]);
        assertFalse(model.getVisitedRooms().isEmpty());

        MainModel.dungeonrepaint = false;
        MainModel.fogofwarrepaint = false;
        ModelLifecycle.prepareForDisplay(model);

        assertFalse(model.getFogofwar()[ty][tx]);
        assertTrue(model.getVisitedRooms().isEmpty());
        assertTrue(MainModel.dungeonrepaint);
        assertTrue(MainModel.fogofwarrepaint);
    }

    @Test
    public void prepareForDisplayResetsStaleSavedClock() {
        MainModel model = new MainModel();
        long future = System.nanoTime() + 5L * 24 * 3600 * 1_000_000_000L;
        model.setLast(future);

        ModelLifecycle.prepareForDisplay(model);

        long now = System.nanoTime();
        assertTrue(Math.abs(model.getLast() - now) < 1_000_000_000L);
        model.computeDelta();
        assertTrue(model.getDelta() >= 0);
        assertTrue(model.getDelta() < 1_000_000_000L);
    }

    @Test
    public void prepareForDisplayPreservesAlreadyRevealedFogOnLoadedModel() {
        MainModel model = new MainModel();
        Player player = model.getPlayer();
        int tx = player.getX() / model.getFIELDSIZE();
        int ty = player.getY() / model.getFIELDSIZE();

        // Simulierter Speicherstand: Fog bereits berechnet, visitedRooms leer.
        ModelLifecycle.prepareForDisplay(model);
        assertTrue(model.getVisitedRooms().isEmpty());
        assertFalse(model.getFogofwar()[ty][tx]);

        MainModel.dungeonrepaint = false;
        MainModel.fogofwarrepaint = false;
        ModelLifecycle.prepareForDisplay(model);

        assertTrue(model.getVisitedRooms().isEmpty());
        assertFalse(model.getFogofwar()[ty][tx]);
        assertTrue(MainModel.dungeonrepaint);
        assertTrue(MainModel.fogofwarrepaint);
    }
}
