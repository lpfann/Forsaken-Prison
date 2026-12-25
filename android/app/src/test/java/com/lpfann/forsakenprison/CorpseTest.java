package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Room;
import Spiel.model.Entities.Coin;
import Spiel.model.Entities.Corpse;
import Spiel.model.Entities.Heart;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CorpseTest {

    private static final class TestMonster extends Monster {
        TestMonster(int x, int y, MainModel main) {
            super(x, y, 30, 0, "Testmonster", 'T', main);
        }
    }

    private static MainModel openModel() {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        return model;
    }

    private static void place(NPC e, int tileX, int tileY) {
        e.setX(tileX * 40);
        e.setY(tileY * 40);
        e.setTargetx(tileX * 40);
        e.setTargety(tileY * 40);
    }

    private static int countCorpses(MainModel model) {
        int n = 0;
        for (NPC e : model.getEntities()) {
            if (e instanceof Corpse) {
                n++;
            }
        }
        return n;
    }

    @Test
    public void deadMonsterLeavesOnePersistentCorpseWithoutCorruptingMap() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 2, 2);
        model.map[2][2] = 'P';
        TestMonster monster = new TestMonster(4, 4, model);
        place(monster, 4, 4);
        model.map[4][4] = 'T';
        Room room = (Room) model.getDungeon().getRooms().getFirst();
        room.getEntities().clear();
        monster.setRoom(room);
        model.getEntities().add(player);
        model.getEntities().add(monster);

        monster.setHp(0);
        assertTrue(monster.isRemovethis());
        model.doSpiellogik();

        assertFalse(model.getEntities().contains(monster));
        assertEquals(1, countCorpses(model));
        Corpse corpse = null;
        for (NPC e : model.getEntities()) {
            if (e instanceof Corpse) {
                corpse = (Corpse) e;
            }
        }
        assertNotNull(corpse);
        assertEquals(4, corpse.getX() / 40);
        assertEquals(4, corpse.getY() / 40);
        assertEquals("Kartenkachel des Monsters muss geleert sein",
                ' ', model.map[4][4]);
        assertTrue(corpse.getVariant() == 0 || corpse.getVariant() == 1);

        for (int i = 0; i < 5; i++) {
            model.doSpiellogik();
            model.moveNPCs();
        }
        assertEquals(1, countCorpses(model));
        assertTrue(model.getEntities().contains(corpse));
        assertEquals(' ', model.map[4][4]);
    }

    @Test
    public void corpseIsIgnoredByTargetingAndActions() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 3, 4);
        player.setOrientierung(MainModel.Richtung.RIGHT);
        model.map[4][3] = 'P';
        Corpse corpse = new Corpse(4, 4, "Skelett", model);
        place(corpse, 4, 4);
        model.getEntities().add(corpse);
        model.getEntities().add(player);

        assertNull(player.objectinFront());
        player.action();
        assertTrue(player.getHp() > 0);
        assertEquals(' ', model.map[4][4]);
    }

    @Test
    public void undeadDropPickupDoesNotConfuseCorpseTargeting() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 3, 4);
        player.setOrientierung(MainModel.Richtung.RIGHT);
        model.map[4][3] = 'P';
        TestMonster monster = new TestMonster(4, 4, model);
        place(monster, 4, 4);
        model.map[4][4] = 'T';
        Room room = (Room) model.getDungeon().getRooms().getFirst();
        room.getEntities().clear();
        monster.setRoom(room);
        model.getEntities().add(player);
        model.getEntities().add(monster);
        monster.setHp(0);
        model.doSpiellogik();

        // Zufällige Drops entfernen, damit nur die Leiche übrig bleibt.
        for (int i = model.getEntities().size() - 1; i >= 0; i--) {
            NPC e = model.getEntities().get(i);
            if (e instanceof Coin || e instanceof Heart) {
                model.getEntities().remove(i);
            }
        }
        assertEquals(1, countCorpses(model));
        assertNull(player.objectinFront());
        assertEquals(' ', model.map[4][4]);
    }
}
