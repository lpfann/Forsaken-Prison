package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Entities.Coin;
import Spiel.model.Entities.Heart;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class PickupTest {

    private static final class TestMonster extends Monster {
        TestMonster(int x, int y, MainModel main) {
            super(x, y, 50, 0, "Testmonster", 'T', main);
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

    private static void tick(MainModel model) {
        model.setLast(System.nanoTime() - 100_000_000L);
        model.computeDelta();
        model.doSpiellogik();
        model.moveNPCs();
    }

    @Test
    public void playerWalksOntoCoinTileCollectsOnceAndKeepsPlayerIcon() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 2, 2);
        model.map[2][2] = 'P';
        Coin coin = new Coin(3, 2, model);
        place(coin, 3, 2);
        model.map[2][3] = 'Z';
        model.getEntities().add(coin);
        model.getEntities().add(player);
        player.setCoins(0);
        player.setRight(true);
        player.setRight(false);

        for (int i = 0; i < 20 && player.getX() < 3 * 40; i++) {
            tick(model);
        }
        player.setRight(false);
        tick(model);

        assertEquals(3, player.getX() / 40);
        assertEquals(2, player.getY() / 40);
        assertTrue("Münzen müssen eingesammelt sein", player.getCoins() > 0);
        assertTrue(coin.isRemovethis());
        assertFalse(model.getEntities().contains(coin));
        assertEquals("Spieler-Icon darf nicht von der Kachel gelöscht werden",
                'P', model.map[2][3]);
        int coins = player.getCoins();
        tick(model);
        assertEquals("Pickup darf nicht doppelt zählen", coins, player.getCoins());
    }

    @Test
    public void playerPicksUpHeartOnOverlappingTileNotOnlyExactPixel() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 4, 3);
        player.setX(4 * 40 + 27);
        player.setY(3 * 40 + 11);
        player.setHp(50);
        model.map[3][4] = 'P';
        Heart heart = new Heart(4, 3, model);
        place(heart, 4, 3);
        model.getEntities().add(heart);
        model.getEntities().add(player);

        model.doSpiellogik();

        assertEquals(60, player.getHp());
        assertTrue(heart.isRemovethis());
        assertFalse(model.getEntities().contains(heart));
        assertEquals('P', model.map[3][4]);

        heart.use(player);
        assertEquals("Doppelte Nutzung muss ignoriert werden", 60, player.getHp());
    }

    @Test
    public void playerWalksOntoOldKeyIconUnlocksStairsAndKeepsPlayerIcon() {
        MainModel model = openModel();
        model.getDungeon().getStairs().setLocked(true);
        Key key = new Key(3, 2, 1, 1, model);
        key.setIcon('S');
        model.map[2][3] = 'S';
        Player player = model.getPlayer();
        place(player, 2, 2);
        model.map[2][2] = 'P';
        model.getEntities().add(key);
        model.getEntities().add(player);

        player.setRight(true);
        player.setRight(false);
        for (int i = 0; i < 20 && player.getX() < 3 * 40; i++) {
            tick(model);
        }
        player.setRight(false);
        tick(model);

        assertEquals(3, player.getX() / 40);
        assertFalse("Treppe muss entsperrt sein", model.getDungeon().getStairs().isLocked());
        assertTrue(key.isRemovethis());
        assertFalse(model.getEntities().contains(key));
        assertEquals('P', model.map[2][3]);
    }

    @Test
    public void monsterIsStillBlockedByPickupTile() {
        MainModel model = openModel();
        TestMonster monster = new TestMonster(2, 2, model);
        place(monster, 2, 2);
        model.map[2][2] = 'T';
        Coin coin = new Coin(3, 2, model);
        place(coin, 3, 2);
        model.map[2][3] = 'Z';
        model.getEntities().add(coin);
        model.getEntities().add(monster);
        monster.setOrientierung(MainModel.Richtung.RIGHT);
        monster.setWalking(true);

        monster.move();

        assertEquals(2 * 40, monster.getX());
        assertEquals('T', model.map[2][2]);

        // Auch ein Pickup auf leerer Kartenkachel blockiert Monster.
        model.map[2][3] = ' ';
        monster.move();
        assertEquals(2 * 40, monster.getX());
    }

    @Test
    public void directPickupUseIsGuardedAgainstDoubleCollection() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 5, 5);
        Coin coin = new Coin(5, 5, model);
        place(coin, 5, 5);
        model.getEntities().add(coin);
        model.getEntities().add(player);

        coin.use(player);
        int afterFirst = player.getCoins();
        assertTrue(afterFirst > 0);
        coin.use(player);
        assertEquals(afterFirst, player.getCoins());
        assertNotNull(player);
    }
}
