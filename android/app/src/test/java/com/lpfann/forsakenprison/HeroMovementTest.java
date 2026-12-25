package com.lpfann.forsakenprison;

import org.junit.Before;
import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HeroMovementTest {

    private MainModel model;
    private Player player;

    @Before
    public void openField() {
        model = new MainModel();
        model.getEntities().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        player = model.getPlayer();
        player.setRight(false);
        player.setX(2 * 40);
        player.setY(5 * 40);
        player.setTargetx(2 * 40);
        player.setTargety(5 * 40);
        model.map[5][2] = 'P';
    }

    private void tick(long nanos) {
        try {
            java.lang.reflect.Field f = MainModel.class.getDeclaredField("delta");
            f.setAccessible(true);
            f.set(model, nanos);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        player.doLogic(nanos);
        player.move();
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            tick(10_000_000L);
        }
    }

    @Test
    public void speedIsSixTilesPerSecondAtAnyFrameRate() {
        for (int hz : new int[]{60, 90, 120}) {
            openField();
            player.setRight(true);
            for (int i = 0; i < hz; i++) {
                tick(1_000_000_000L / hz);
            }
            assertEquals(hz + " Hz", 2 * 40 + 240, player.getX(), 1);
        }
    }

    @Test
    public void walkingStaysTrueUntilArrival() {
        player.setRight(true);
        ticks(1);
        player.setRight(false);
        while (player.getX() < 3 * 40) {
            assertTrue(player.isWalking());
            ticks(1);
        }
        assertFalse(player.isWalking());
        assertEquals(3 * 40, player.getX());
    }

    @Test
    public void facingChangesOnlyWhenTheNewStepStarts() {
        player.setRight(true);
        ticks(1);
        player.setRight(false);
        player.setDown(true);
        while (player.getX() < 3 * 40) {
            assertEquals(MainModel.Richtung.RIGHT, player.getOrientierung());
            ticks(1);
        }
        assertEquals(MainModel.Richtung.DOWN, player.getOrientierung());
        assertEquals(3 * 40, player.getX());
    }

    @Test
    public void heroTurnsTowardsAWallWithoutMoving() {
        model.map[5][3] = '*';
        player.setRight(true);
        ticks(1);
        assertEquals(MainModel.Richtung.RIGHT, player.getOrientierung());
        assertEquals(2 * 40, player.getX());
    }

    @Test
    public void reversalMidTileTurnsBackAtOnce() {
        player.setRight(true);
        ticks(8);
        int x = player.getX();
        player.setLeft(true);
        ticks(1);
        assertTrue(player.getX() < x);
        assertEquals(MainModel.Richtung.LEFT, player.getOrientierung());
        assertEquals('P', model.map[5][2]);
        assertEquals(' ', model.map[5][3]);
    }

    @Test
    public void quickTapBetweenTicksMovesOneTile() {
        player.setRight(true);
        player.setRight(false);
        ticks(40);
        assertEquals(3 * 40, player.getX());
    }

    @Test
    public void tapShortlyBeforeTheStepEndsIsBuffered() {
        player.setRight(true);
        ticks(1);
        player.setRight(false);
        ticks(8);
        player.setDown(true);
        player.setDown(false);
        ticks(40);
        assertEquals(3 * 40, player.getX());
        assertEquals(6 * 40, player.getY());
    }

    @Test
    public void walkFrameFollowsDistanceAndRestartsAfterStanding() {
        assertEquals(0, player.getWalkFrame(8));
        player.setRight(true);
        ticks(13);
        assertEquals((player.getX() - 2 * 40) * 8 / 60 % 8, player.getWalkFrame(8));
        player.setRight(false);
        ticks(40);
        assertEquals(0, player.getWalkFrame(8));
    }
}
