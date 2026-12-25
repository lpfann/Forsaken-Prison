package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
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
        model.map = new char[40][40];
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = fill;
            }
        }
        // Erkundungsgedächtnis des zufälligen Start-Dungeons verwerfen.
        boolean[][] memory = model.getUnseenFogofwar();
        if (memory != null) {
            for (boolean[] row : memory) {
                Arrays.fill(row, true);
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
    public void closingDoorKeepsSeenRoomExploredButNotCurrentlyVisible() {
        MainModel model = openModel('*');
        carveCorridor(model);
        model.map[5][8] = 'D';
        placePlayer(model, 4, 5);
        model.getPlayer().setOrientierung(MainModel.Richtung.RIGHT);
        Door door = new Door(8, 5, model);
        model.updateFogofWar();

        assertTrue("Ungesehener Raum ist weder sichtbar noch erkundet",
                model.getUnseenFogofwar()[5][9]);
        door.use(model.getPlayer());
        assertFalse("Offene Tür macht den Raum aktuell sichtbar",
                model.getFogofwar()[5][9]);
        assertFalse("Gesehener Raum wird dauerhaft erkundet",
                model.getUnseenFogofwar()[5][9]);
        assertFalse(model.getUnseenFogofwar()[5][12]);
        assertTrue("Monster ist in geoeffnetem Raum sichtbar",
                FogRenderPolicy.shouldDrawEntity(model.getFogofwar(), "Ork", 9, 5));
        assertTrue(FogRenderPolicy.shouldDrawEntity(model.getFogofwar(), "Corpse", 9, 5));
        assertTrue(FogRenderPolicy.shouldDrawEffect(model.getFogofwar(), 9, 5));

        MainModel.fogofwarrepaint = false;
        door.opencloseDoorSwitch();

        assertTrue("Schließen verdeckt den Raum sofort ohne Loop-Tick",
                model.getFogofwar()[5][9]);
        assertTrue(model.getFogofwar()[5][12]);
        assertFalse("Architektur des gesehenen Raums bleibt erkundet",
                model.getUnseenFogofwar()[5][9]);
        assertFalse(model.getUnseenFogofwar()[5][12]);
        assertFalse("Monster verschwindet im erinnerten Raum",
                FogRenderPolicy.shouldDrawEntity(model.getFogofwar(), "Ork", 9, 5));
        assertFalse("Leichen bleiben nicht als aktive Information stehen",
                FogRenderPolicy.shouldDrawEntity(model.getFogofwar(), "Corpse", 9, 5));
        assertFalse("Items verschwinden ebenfalls",
                FogRenderPolicy.shouldDrawEntity(model.getFogofwar(), "Coin", 9, 5));
        assertFalse("Effekte verschwinden im erinnerten Raum",
                FogRenderPolicy.shouldDrawEffect(model.getFogofwar(), 9, 5));
        assertTrue("Held bleibt immer sichtbar",
                FogRenderPolicy.shouldDrawEntity(model.getFogofwar(), "Player", 9, 5));
        assertTrue("Unbekannte Kacheln bleiben UNSEEN",
                model.getUnseenFogofwar()[5][35]);
        assertTrue(MainModel.fogofwarrepaint);

        door.opencloseDoorSwitch();
        assertFalse("Erneutes Öffnen stellt aktuelle Sicht sofort wieder her",
                model.getFogofwar()[5][9]);
        assertFalse(model.getUnseenFogofwar()[5][9]);
        assertTrue("Monster wird beim erneuten Beobachten wieder sichtbar",
                FogRenderPolicy.shouldDrawEntity(model.getFogofwar(), "Ork", 9, 5));
        assertTrue(FogRenderPolicy.shouldDrawEffect(model.getFogofwar(), 9, 5));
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
    public void rememberedFogSurvivesSaveLoad() throws Exception {
        MainModel model = openModel(' ');
        placePlayer(model, 5, 5);
        model.updateFogofWar();
        assertFalse(model.getUnseenFogofwar()[5][6]);

        model.map[5][5] = ' ';
        placePlayer(model, 35, 5);
        model.updateFogofWar();
        assertTrue("Alter Bereich ist nach dem Weitergehen nicht mehr sichtbar",
                model.getFogofwar()[5][6]);
        assertFalse("Alter Bereich bleibt erkundet", model.getUnseenFogofwar()[5][6]);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(model);
        }
        MainModel loaded;
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            loaded = (MainModel) in.readObject();
        }
        loaded.setObserver(new ArrayList<Observer>());
        ModelLifecycle.prepareForDisplay(loaded);

        assertTrue("Geladener alter Bereich ist nur erinnert, nicht aktuell sichtbar",
                loaded.getFogofwar()[5][6]);
        assertFalse("Erkundungsstatus überlebt Speichern/Laden",
                loaded.getUnseenFogofwar()[5][6]);
        assertFalse("Aktuelle Position ist nach dem Laden sichtbar",
                loaded.getFogofwar()[5][35]);
        assertFalse(loaded.getUnseenFogofwar()[5][35]);
        assertTrue("Nie gesehene Kacheln bleiben nach dem Laden unbekannt",
                loaded.getUnseenFogofwar()[39][39]);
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
