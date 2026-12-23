package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.InputStream;
import java.io.ObjectInputStream;
import java.util.ArrayList;
import java.util.Arrays;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.Vision;
import Spiel.model.Entities.Door;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class FogOfWarTest {

    private static final int TILE = 40;

    private static MainModel openModel(char fill) {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = fill;
            }
        }
        return model;
    }

    private static void placePlayer(MainModel model, int tileX, int tileY) {
        Player player = model.getPlayer();
        player.setX(tileX * TILE);
        player.setY(tileY * TILE);
        player.setTargetx(tileX * TILE);
        player.setTargety(tileY * TILE);
        model.map[tileY][tileX] = 'P';
    }

    private static void carveCorridor(MainModel model) {
        for (int y = 4; y <= 6; y++) {
            for (int x = 2; x <= 12; x++) {
                model.map[y][x] = ' ';
            }
        }
    }

    @Test
    public void closedDoorHidesRoomBehindAndOpenDoorRevealsItAgain() {
        MainModel model = openModel('*');
        carveCorridor(model);
        model.map[5][8] = 'D';
        placePlayer(model, 4, 5);
        model.getPlayer().setOrientierung(MainModel.Richtung.RIGHT);
        Door door = new Door(8, 5, model);
        model.updateFogofWar();

        assertFalse("Spielerposition ist sichtbar", model.getFogofwar()[5][4]);
        assertFalse("Geschlossene Tür selbst ist als Zielkachel sichtbar",
                model.getFogofwar()[5][8]);
        assertTrue("Raum hinter geschlossener Tür bleibt verborgen",
                model.getFogofwar()[5][9]);
        assertTrue(model.getFogofwar()[5][12]);

        door.use(model.getPlayer());
        assertFalse("Offene Tür gibt Sicht in den Raum dahinter frei",
                model.getFogofwar()[5][9]);
        assertFalse(model.getFogofwar()[5][12]);

        MainModel.fogofwarrepaint = false;
        door.opencloseDoorSwitch();
        assertTrue("Türwechsel markiert Fog-Repaint", MainModel.fogofwarrepaint);
        assertEquals("Direkter Türwechsel schreibt die Karte", 'D', model.map[5][8]);
        model.doSpiellogik();

        assertTrue("Geschlossene Tür verdeckt den Raum wieder",
                model.getFogofwar()[5][9]);
        assertTrue(model.getFogofwar()[5][12]);
        assertFalse("Eigener Raum bleibt sichtbar", model.getFogofwar()[5][4]);
        assertFalse("Türfläche bleibt sichtbar", model.getFogofwar()[5][8]);

        door.use(model.getPlayer());
        assertFalse("Erneutes Öffnen zeigt den Raum wieder",
                model.getFogofwar()[5][9]);
    }

    @Test
    public void wallBlocksSightBehindItButWallFaceIsVisible() {
        MainModel model = openModel(' ');
        placePlayer(model, 5, 5);
        model.map[4][8] = '*';
        model.map[5][8] = '*';
        model.map[6][8] = '*';
        model.updateFogofWar();

        assertFalse("Wandfläche wird gesehen", model.getFogofwar()[5][8]);
        assertFalse(model.getFogofwar()[5][6]);
        assertTrue("Kachel hinter der Wand bleibt verborgen",
                model.getFogofwar()[5][9]);
        assertTrue(model.getFogofwar()[5][12]);
        assertFalse("Freie Fläche neben der Wand bleibt sichtbar",
                model.getFogofwar()[5][4]);
    }

    @Test
    public void diagonalWallCornerDoesNotLeakSight() {
        MainModel model = openModel(' ');
        placePlayer(model, 5, 5);
        model.map[5][6] = '*';
        model.map[6][5] = '*';
        model.updateFogofWar();

        assertFalse("Angrenzende Wandflächen sind sichtbar", model.getFogofwar()[5][6]);
        assertFalse(model.getFogofwar()[6][5]);
        assertTrue("Sicht darf nicht durch die Wanddiagonale lecken",
                model.getFogofwar()[6][6]);
        assertTrue("Kachel hinter der Ecke bleibt verborgen",
                model.getFogofwar()[7][7]);
        assertFalse(Vision.hasLineOfSight(model.map, 5, 5, 7, 7));
        assertFalse("Offene Diagonale bleibt sichtbar",
                model.getFogofwar()[4][4]);
    }

    @Test
    public void entityIconsDoNotBlockSightButClosedDoorsDo() {
        MainModel model = openModel(' ');
        placePlayer(model, 5, 5);
        model.map[5][6] = 'C';
        model.map[5][7] = 'M';
        model.map[5][8] = 'O';
        model.map[5][9] = 'T';
        model.updateFogofWar();

        assertFalse("Truhen/Monster/Items blockieren die Sicht nicht",
                model.getFogofwar()[5][10]);
        assertTrue(Vision.hasLineOfSight(model.map, 5, 5, 10, 5));

        model.map[5][8] = 'D';
        model.updateFogofWar();
        assertFalse("Geschlossene Tür selbst sichtbar", model.getFogofwar()[5][8]);
        assertTrue("Geschlossene Tür blockiert Sicht dahinter",
                model.getFogofwar()[5][10]);
    }

    @Test
    public void movingPlayerRevealsNewAreaAndHidesOldArea() {
        MainModel model = openModel(' ');
        placePlayer(model, 5, 5);
        model.updateFogofWar();

        assertFalse(model.getFogofwar()[5][6]);
        assertTrue("Weit entfernte Kachel ist unsichtbar", model.getFogofwar()[5][35]);

        model.map[5][5] = ' ';
        placePlayer(model, 35, 5);
        MainModel.fogofwarrepaint = false;
        model.doSpiellogik();

        assertFalse("Neue Position sichtbar", model.getFogofwar()[5][35]);
        assertFalse("Nahe Kachel sichtbar", model.getFogofwar()[5][20]);
        assertTrue("Alte Position liegt außerhalb des Sichtradius",
                model.getFogofwar()[5][6]);
        assertTrue(model.getFogofwar()[5][18]);

        MainModel.fogofwarrepaint = false;
        model.doSpiellogik();
        assertFalse("Unveränderte Sicht löst kein Repaint aus",
                MainModel.fogofwarrepaint);
    }

    @Test
    public void visionRadiusIsBounded() {
        MainModel model = openModel(' ');
        placePlayer(model, 5, 5);
        model.updateFogofWar();

        int r = Vision.RADIUS;
        assertFalse(model.getFogofwar()[5][5 + r]);
        assertTrue(model.getFogofwar()[5][5 + r + 1]);
        assertFalse(model.getFogofwar()[5 + 11][5 + 11]);
        assertTrue(model.getFogofwar()[5 + 12][5 + 12]);
    }

    @Test
    public void oldSaveLoadRecomputesVisibilityFromPlayerPosition() throws Exception {
        MainModel loaded;
        try (InputStream in = getClass().getResourceAsStream("/v131-save.ser")) {
            assertNotNull("Fixture v131-save.ser fehlt", in);
            try (ObjectInputStream ois = new ObjectInputStream(in)) {
                loaded = (MainModel) ois.readObject();
            }
        }
        assertNotNull(loaded);
        loaded.setObserver(new ArrayList<Observer>());
        boolean[][] fog = loaded.getFogofwar();
        for (int y = 0; y < fog.length; y++) {
            Arrays.fill(fog[y], true);
        }

        ModelLifecycle.prepareForDisplay(loaded);
        Player player = loaded.getPlayer();
        int tx = player.getX() / loaded.getFIELDSIZE();
        int ty = player.getY() / loaded.getFIELDSIZE();
        assertFalse("Geladener Spieler sieht seine eigene Kachel",
                loaded.getFogofwar()[ty][tx]);
        assertTrue(loaded.getVisitedRooms().isEmpty());
    }
}
