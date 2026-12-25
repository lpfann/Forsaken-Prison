package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import Spiel.model.MainModel;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DevToolsTest {

    private static MainModel floor(int level) {
        MainModel model = new MainModel();
        if (level > 1) {
            assertTrue(DevTools.jumpToFloor(model, level));
        }
        return model;
    }

    private static int tx(NPC e) {
        return e.getX() / 40;
    }

    private static int ty(NPC e) {
        return e.getY() / 40;
    }

    private static void run(MainModel model, int ms) {
        for (int t = 0; t < ms; t += 20) {
            model.setLast(System.nanoTime() - 20_000_000L);
            model.computeDelta();
            model.runTick();
        }
    }

    private static MainModel copy(MainModel model) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(model);
        }
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            return (MainModel) in.readObject();
        }
    }

    @Test
    public void jumpSetsFloorClampedAndMarksRun() {
        MainModel model = new MainModel();
        assertFalse(model.isCheated());
        assertTrue(DevTools.jumpToFloor(model, 10));
        assertEquals(10, model.getCurrentDungeonLevel());
        assertTrue(model.isCheated());
        assertTrue(DevTools.has(model, DevTools.Target.BOSS));
        assertTrue(DevTools.has(model, DevTools.Target.BOSS_CHEST));
        DevTools.jumpToFloor(model, 99);
        assertEquals(30, model.getCurrentDungeonLevel());
        DevTools.jumpToFloor(model, -4);
        assertEquals(1, model.getCurrentDungeonLevel());
        assertFalse(DevTools.has(model, DevTools.Target.BOSS));
        assertFalse(DevTools.teleportNear(model, DevTools.Target.BOSS));
    }

    @Test
    public void teleportNeverEntersWallsOrOccupiedTiles() {
        MainModel model = floor(1);
        Player p = model.getPlayer();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                if (model.map[y][x] == ' ') {
                    continue;
                }
                int oldX = p.getX();
                int oldY = p.getY();
                assertFalse(DevTools.teleport(model, x, y));
                assertEquals(oldX, p.getX());
                assertEquals(oldY, p.getY());
            }
        }
        assertFalse(DevTools.teleport(model, -1, 0));
        assertFalse(DevTools.teleport(model, 0, 999));
        assertFalse(model.isCheated());
    }

    @Test
    public void teleportMovesHeroAndKeepsMapAndFogConsistent() {
        MainModel model = floor(1);
        Player p = model.getPlayer();
        int oldX = tx(p);
        int oldY = ty(p);
        for (int y = model.map.length - 1; y > 0; y--) {
            for (int x = model.map[y].length - 1; x > 0; x--) {
                if (DevTools.teleport(model, x, y)) {
                    assertEquals(x, tx(p));
                    assertEquals(y, ty(p));
                    assertEquals(x * 40, p.getTargetx());
                    assertEquals(y * 40, p.getTargety());
                    assertEquals('P', model.map[y][x]);
                    assertEquals(' ', model.map[oldY][oldX]);
                    assertFalse(model.getFogofwar()[y][x]);
                    assertFalse(model.getUnseenFogofwar()[y][x]);
                    assertTrue(model.isCheated());
                    return;
                }
            }
        }
        throw new AssertionError("no free tile");
    }

    @Test
    public void teleportNextToEveryPresentTarget() {
        for (int i = 0; i < 10; i++) {
            MainModel model = floor(5);
            for (DevTools.Target target : DevTools.Target.values()) {
                if (!DevTools.has(model, target)) {
                    continue;
                }
                assertTrue(target.name(), DevTools.teleportNear(model, target));
                Player p = model.getPlayer();
                assertTrue(model.map[ty(p)][tx(p)] == 'P');
            }
        }
    }

    @Test
    public void godModeBlocksDamageAndIsNotSaved() throws Exception {
        MainModel model = floor(1);
        DevTools.setGod(model, true);
        Player p = model.getPlayer();
        p.setHp(1);
        assertEquals(p.getMaxhp(), p.getHp());
        assertFalse(model.isGameover());
        MainModel loaded = copy(model);
        assertFalse(loaded.isGodMode());
        assertTrue(loaded.isCheated());
        DevTools.setGod(model, false);
        p.setHp(1);
        assertEquals(1, p.getHp());
    }

    @Test
    public void statCheats() {
        MainModel model = floor(1);
        Player p = model.getPlayer();
        DevTools.levelUp(model);
        DevTools.levelUp(model);
        assertEquals(3, p.getLvl());
        int coins = p.getCoins();
        DevTools.addCoins(model, 100);
        assertEquals(coins + 100, p.getCoins());
        p.setMana(0);
        p.setHp(5);
        DevTools.fill(model);
        assertEquals(p.getMaxhp(), p.getHp());
        assertEquals(p.getMaxMana(), p.getMana());
        DevTools.giveKey(model);
        assertFalse(model.getDungeon().getStairs().isLocked());
        run(model, 40);
        assertFalse(DevTools.has(model, DevTools.Target.KEY));
        DevTools.revealMap(model);
        for (boolean[] row : model.getUnseenFogofwar()) {
            for (boolean unseen : row) {
                assertFalse(unseen);
            }
        }
    }

    @Test
    public void killNearbyRemovesOnlyCloseMonsters() {
        MainModel model = floor(5);
        assertTrue(DevTools.teleportNear(model, DevTools.Target.BOSS));
        assertTrue(DevTools.killNearby(model) > 0);
        run(model, 100);
        Player p = model.getPlayer();
        for (NPC e : model.getEntities()) {
            if (e instanceof Monster) {
                assertTrue(Math.abs(tx(e) - tx(p)) > 4 || Math.abs(ty(e) - ty(p)) > 4);
            }
        }
    }

    @Test
    public void cheatsAreInertAfterGameOver() {
        MainModel model = floor(1);
        model.setGameover(true);
        assertFalse(DevTools.jumpToFloor(model, 3));
        DevTools.addCoins(model, 100);
        assertEquals(1, model.getCurrentDungeonLevel());
        assertFalse(model.isCheated());
    }

    @Test
    public void cheatedRunAwardsNothingButStonesCheatDoes() {
        final String[] data = new String[1];
        LegacyBank bank = new LegacyBank(new LegacyBank.Store() {
            public String read() {
                return data[0];
            }

            public void write(String value) {
                data[0] = value;
            }
        });
        MainModel model = floor(8);
        LegacyBank.Award award = bank.settle(LegacyBank.resultOf(model));
        assertEquals(0, award.stones);
        assertTrue(award.cheated);
        assertEquals(0, bank.profile().stones);
        assertEquals(0, bank.profile().bestDepth);
        bank.addStones(50);
        assertEquals(50, bank.profile().stones);
    }

    @Test
    public void parsesTargetNames() {
        assertEquals(DevTools.Target.BOSS_CHEST, DevTools.Target.parse("bosschest"));
        assertEquals(DevTools.Target.MINI_BOSS, DevTools.Target.parse("MiniBoss"));
        assertEquals(DevTools.Target.STAIRS, DevTools.Target.parse("stairs"));
        assertEquals(null, DevTools.Target.parse("nope"));
        assertEquals(null, DevTools.Target.parse(null));
    }
}
