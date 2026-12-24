package com.lpfann.forsakenprison;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.Entities.Arrow;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class WorldEventOrderingTest {

    private static final int TILE = 40;

    private static final class ArrowSpawner extends NPC {
        ArrowSpawner(int x, int y, MainModel main) {
            super(x, y, ' ', main);
        }

        @Override
        public void doLogic(long delta) {
            Player player = getMain().getPlayer();
            getMain().getTempEntities().add(new Arrow(
                    3, 2, player.getX() / TILE, player.getY() / TILE,
                    3, 1, getMain()));
        }

        @Override
        public void move() {
        }

        @Override
        public int getLevel() {
            return 1;
        }
    }

    private static final class SnapshotRecorder implements Observer {
        int entityPlayerX = -1;
        int statsPlayerX = -1;
        final List<char[][]> maps = new ArrayList<>();

        @Override
        public void update(transEnum enu, MainModel mm) {
            if (enu == transEnum.entities) {
                for (NPC entity : mm.getEntities()) {
                    if (entity instanceof Player) {
                        entityPlayerX = entity.getX();
                    }
                }
            } else if (enu == transEnum.playerstats) {
                statsPlayerX = mm.getPlayer().getX();
            }
        }

        @Override
        public void update(char[][] map) {
            char[][] copy = new char[map.length][];
            for (int y = 0; y < map.length; y++) {
                copy[y] = map[y].clone();
            }
            maps.add(copy);
        }

        @Override
        public void update(sounds sound, long delta) {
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

    private static void place(NPC entity, int tileX, int tileY) {
        entity.setX(tileX * TILE);
        entity.setY(tileY * TILE);
        entity.setTargetx(tileX * TILE);
        entity.setTargety(tileY * TILE);
    }

    private static void setDelta(MainModel model, long nanos) {
        try {
            Field delta = MainModel.class.getDeclaredField("delta");
            delta.setAccessible(true);
            delta.setLong(model, nanos);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("MainModel.delta nicht setzbar", e);
        }
    }

    @Test
    public void projectileSpawnedDuringLogicHitsAndIsRemovedInTheSameTick() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 4, 2);
        player.setHp(100);
        model.map[2][4] = 'P';
        model.getEntities().add(new ArrowSpawner(2, 2, model));
        model.getEntities().add(player);
        setDelta(model, 200_000_000L);

        model.doSpiellogik();
        model.moveNPCs();

        assertEquals("Der neue Pfeil muss ohne Zusatz-Tick treffen", 97, player.getHp());
        for (NPC entity : model.getEntities()) {
            assertFalse("Aufgelöster Pfeil bleibt im Entity-Snapshot",
                    entity instanceof Arrow);
        }
    }

    @Test
    public void tickPublishesMapEntitiesAndPlayerStatsAfterMovement() {
        MainModel model = openModel();
        Player player = model.getPlayer();
        place(player, 2, 2);
        player.setOrientierung(MainModel.Richtung.RIGHT);
        player.setRight(true);
        model.map[2][2] = 'P';
        model.getEntities().add(player);
        SnapshotRecorder recorder = new SnapshotRecorder();
        model.addObserver(recorder);
        setDelta(model, 100_000_000L);

        model.runTick();

        assertEquals("Die Bewegung muss vor der Publikation abgeschlossen sein",
                2 * TILE + 20, player.getX());
        assertEquals("Entity-Snapshot ist einen Tick alt", player.getX(), recorder.entityPlayerX);
        assertEquals("Stats-Snapshot ist einen Tick alt", player.getX(), recorder.statsPlayerX);
        assertEquals(1, recorder.maps.size());
        assertEquals('P', recorder.maps.get(0)[2][3]);
        assertEquals(' ', recorder.maps.get(0)[2][2]);
    }
}

