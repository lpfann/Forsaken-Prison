package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.Room;
import Spiel.model.Entities.Arrow;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.monsterpack.Skelett;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class SkeletonArcherTest {

    private static final class TestMonster extends Monster {
        TestMonster(int x, int y, MainModel main) {
            super(x, y, 50, 4, "Testmonster", 'T', main);
        }
    }

    private static final class SoundRecorder implements Observer {
        final List<sounds> recorded = new ArrayList<>();

        @Override
        public void update(transEnum enu, MainModel mm) {
        }

        @Override
        public void update(char[][] map) {
        }

        @Override
        public void update(sounds s, long delta) {
            recorded.add(s);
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

    private static void placePlayer(MainModel model, int tileX, int tileY) {
        Player player = model.getPlayer();
        place(player, tileX, tileY);
        model.map[tileY][tileX] = 'P';
    }

    @Test
    public void skeletonIsLowHpArcherAtLevelOne() {
        MainModel model = openModel();
        Skelett skeleton = new Skelett(3, 2, 1, 1, model);
        assertTrue("Skelett muss deutlich schwächer sein", skeleton.getHp() <= 8);
        assertTrue(skeleton.getHp() >= 6);
        assertTrue(skeleton.getDmg() <= 4);
        assertEquals(10, skeleton.getXp());
    }

    @Test
    public void skeletonSeesPlayerPastEntityIcons() {
        MainModel model = openModel();
        placePlayer(model, 7, 2);
        model.map[2][5] = 'C';
        model.map[2][4] = 'M';
        Skelett skeleton = new Skelett(3, 2, 1, 1, model);
        model.getEntities().add(skeleton);
        model.getEntities().add(model.getPlayer());

        skeleton.doLogic(1_900_000_000L);
        skeleton.doLogic(500_000_000L);

        assertTrue(skeleton.isAttacking());
        assertEquals(1, model.getTempEntities().size());
    }

    @Test
    public void skeletonShootsArrowInRangeWithLineOfSightOnCooldown() {
        MainModel model = openModel();
        placePlayer(model, 7, 2);
        Skelett skeleton = new Skelett(3, 2, 1, 1, model);
        model.getEntities().add(skeleton);
        model.getEntities().add(model.getPlayer());

        skeleton.doLogic(1_900_000_000L);
        skeleton.doLogic(500_000_000L);

        assertTrue(skeleton.isAttacking());
        assertEquals(1, model.getTempEntities().size());
        assertTrue(model.getTempEntities().getFirst() instanceof Arrow);

        skeleton.doLogic(100_000_000L);
        assertEquals("Cooldown darf keinen zweiten Pfeil erzeugen",
                1, model.getTempEntities().size());

        skeleton.doLogic(1_800_000_000L);
        skeleton.doLogic(500_000_000L);
        assertEquals(2, model.getTempEntities().size());
    }

    @Test
    public void skeletonDoesNotShootWithoutLineOfSightOrOutOfRange() {
        MainModel model = openModel();
        placePlayer(model, 7, 2);
        model.map[2][5] = '*';
        Skelett skeleton = new Skelett(3, 2, 1, 1, model);
        model.getEntities().add(skeleton);
        model.getEntities().add(model.getPlayer());

        skeleton.doLogic(1_900_000_000L);
        assertEquals(0, model.getTempEntities().size());

        // Geschlossene Tür blockiert ebenfalls.
        MainModel doorModel = openModel();
        placePlayer(doorModel, 7, 2);
        doorModel.map[2][5] = 'D';
        Skelett doorSkeleton = new Skelett(3, 2, 1, 1, doorModel);
        doorModel.getEntities().add(doorSkeleton);
        doorModel.getEntities().add(doorModel.getPlayer());
        doorSkeleton.doLogic(1_900_000_000L);
        assertEquals(0, doorModel.getTempEntities().size());

        // Außerhalb der Reichweite (7 Kacheln).
        MainModel farModel = openModel();
        placePlayer(farModel, 10, 2);
        Skelett farSkeleton = new Skelett(3, 2, 1, 1, farModel);
        farModel.getEntities().add(farSkeleton);
        farModel.getEntities().add(farModel.getPlayer());
        farSkeleton.doLogic(1_900_000_000L);
        assertEquals(0, farModel.getTempEntities().size());
    }

    @Test
    public void arrowTravelsAndDamagesStationaryPlayer() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 7, 2);
        model.map[2][7] = 'P';
        player.setHp(100);
        SoundRecorder recorder = new SoundRecorder();
        model.addObserver(recorder);

        Arrow arrow = new Arrow(3, 2, 7, 2, 3, 1, model);
        for (int i = 0; i < 20 && !arrow.isRemovethis(); i++) {
            arrow.doLogic(100_000_000L);
        }

        assertTrue(arrow.isRemovethis());
        assertEquals(97, player.getHp());
        assertTrue(player.isHit());
        assertTrue(recorder.recorded.contains(Observer.sounds.playerhit));
    }

    @Test
    public void arrowMissesIfPlayerMovesAway() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 7, 2);
        model.map[2][7] = 'P';
        player.setHp(100);

        Arrow arrow = new Arrow(3, 2, 7, 2, 3, 1, model);
        arrow.doLogic(300_000_000L);
        place(player, 8, 2);
        model.map[2][7] = ' ';
        model.map[2][8] = 'P';

        for (int i = 0; i < 20 && !arrow.isRemovethis(); i++) {
            arrow.doLogic(100_000_000L);
        }

        assertTrue(arrow.isRemovethis());
        assertEquals(100, player.getHp());
    }

    @Test
    public void arrowStopsAtWallOrClosedDoor() {
        char[] blockers = {'*', 'D'};
        for (char blocker : blockers) {
            MainModel model = openModel();
            Player player = model.getPlayer();
            place(player, 7, 2);
            model.map[2][7] = 'P';
            player.setHp(100);
            model.map[2][5] = blocker;

            Arrow arrow = new Arrow(3, 2, 7, 2, 3, 1, model);
            for (int i = 0; i < 20 && !arrow.isRemovethis(); i++) {
                arrow.doLogic(100_000_000L);
            }

            assertTrue("Pfeil muss am Hindernis " + blocker + " stoppen",
                    arrow.isRemovethis());
            assertEquals(100, player.getHp());
        }
    }

    @Test
    public void objectInFrontSkipsArrowsAndCorpses() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 4, 4);
        player.setOrientierung(MainModel.Richtung.RIGHT);
        Arrow arrow = new Arrow(5, 4, 8, 4, 3, 1, model);
        place(arrow, 5, 4);
        model.getEntities().add(arrow);
        model.getEntities().add(player);

        assertTrue(player.objectinFront() == null);
    }

    @Test
    public void otherMonstersKeepMeleeAttack() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 4, 2);
        model.map[2][4] = 'P';
        player.setHp(100);
        TestMonster monster = new TestMonster(3, 2, model);
        place(monster, 3, 2);
        model.map[2][3] = 'T';
        monster.setOrientierung(MainModel.Richtung.RIGHT);
        Room room = (Room) model.getDungeon().getRooms().getFirst();
        room.getEntities().clear();
        monster.setRoom(room);
        model.getEntities().add(monster);
        model.getEntities().add(player);

        // Erst ausholen, dann trifft der Schlag.
        monster.doLogic(500_000_000L);
        assertEquals(100, player.getHp());
        monster.doLogic(500_000_000L);

        assertTrue(monster.isAttacking());
        assertEquals(96, player.getHp());
    }

    @Test
    public void arrowConstructorInitializesDirection() {
        MainModel model = openModel();
        Arrow arrow = new Arrow(2, 2, 6, 2, 3, 1, model);
        assertNotNull(arrow);
        assertEquals(1.0, arrow.getDirX(), 0.0001);
        assertEquals(0.0, arrow.getDirY(), 0.0001);
        assertEquals(' ', arrow.getIcon());
        assertFalse(arrow.isRemovethis());
    }
}
