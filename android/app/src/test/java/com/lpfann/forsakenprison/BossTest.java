package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

import Spiel.model.MainModel;
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.BossChest;
import Spiel.model.Entities.Coin;
import Spiel.model.Entities.Explosion;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Trank;
import Spiel.model.Entities.monsterpack.Ork;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class BossTest {

    private static MainModel floor(int level) {
        MainModel model = new MainModel();
        model.setCurrentDungeonLevel(level - 1);
        model.changeLevel();
        return model;
    }

    private static <T> List<T> all(MainModel model, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (NPC e : model.getEntities()) {
            if (type.isInstance(e)) {
                found.add(type.cast(e));
            }
        }
        return found;
    }

    private static int miniBosses(MainModel model) {
        int n = 0;
        for (Monster m : all(model, Monster.class)) {
            if (m.isElite()) {
                n++;
            }
        }
        return n;
    }

    private static void run(MainModel model, int ms) {
        for (int t = 0; t < ms; t += 20) {
            model.setLast(System.nanoTime() - 20_000_000L);
            model.computeDelta();
            model.runTick();
        }
    }

    private static void place(NPC e, int x, int y) {
        e.setX(x * 40);
        e.setY(y * 40);
        e.setTargetx(x * 40);
        e.setTargety(y * 40);
    }

    @Test
    public void everyFifthFloorHasItsBossAndALockedChest() {
        for (int i = 0; i < 20; i++) {
            for (int level : new int[]{5, 10, 15, 20}) {
                MainModel model = floor(level);
                List<Boss> bosses = all(model, Boss.class);
                assertEquals(1, bosses.size());
                Boss boss = bosses.get(0);
                assertEquals(Boss.kindFor(level), boss.getKind());
                assertTrue(boss.inArena(boss.getX() / 40, boss.getY() / 40));
                assertEquals(1, all(model, BossChest.class).size());
                BossChest chest = all(model, BossChest.class).get(0);
                assertTrue(boss.inArena(chest.getX() / 40, chest.getY() / 40));
                Player p = model.getPlayer();
                assertFalse(boss.inArena(p.getX() / 40, p.getY() / 40));
                assertEquals(1, miniBosses(model));
            }
        }
        assertEquals(Boss.Kind.KERKERMEISTER, Boss.kindFor(20));
        assertEquals(1, Boss.tierFor(20));
    }

    @Test
    public void everyFloorHasOneMiniBoss() {
        for (int level = 2; level <= 9; level++) {
            MainModel model = floor(level);
            assertEquals(level == 5 ? 1 : 0, all(model, Boss.class).size());
            assertEquals(1, miniBosses(model));
        }
    }

    @Test
    public void stairsAndChestStayShutWhileTheBossLives() {
        MainModel model = floor(5);
        Boss boss = all(model, Boss.class).get(0);
        BossChest chest = all(model, BossChest.class).get(0);
        Player p = model.getPlayer();
        model.getDungeon().getStairs().setLocked(false);
        model.getDungeon().getStairs().use(p);
        assertEquals(5, model.getCurrentDungeonLevel());
        chest.use(p);
        assertFalse(chest.isOpened());

        boss.setHp(0);
        assertFalse(model.isBossAlive());
        int before = p.getInventar().size();
        chest.use(p);
        assertTrue(chest.isOpened());
        assertEquals(before + 2, p.getInventar().size());
        model.getDungeon().getStairs().use(p);
        assertEquals(6, model.getCurrentDungeonLevel());
    }

    @Test
    public void bossChestAlwaysHoldsRareGear() {
        for (int i = 0; i < 30; i++) {
            for (int level : new int[]{5, 10, 15}) {
                int gear = 0;
                for (Object o : all(floor(level), BossChest.class).get(0).getItems()) {
                    if (!(o instanceof Trank)) {
                        gear++;
                        assertTrue(((Item) o).getDroprate() <= 200);
                    }
                }
                assertEquals(2, gear);
            }
        }
    }

    @Test
    public void victoryOnlyOnFloorFifteen() {
        MainModel ten = floor(10);
        all(ten, Boss.class).get(0).setHp(0);
        assertFalse(ten.isVictoryPending());
        MainModel fifteen = floor(15);
        all(fifteen, Boss.class).get(0).setHp(0);
        assertTrue(fifteen.isVictoryPending());
    }

    @Test
    public void everyBossTelegraphsAndEntersPhaseTwo() {
        for (int level : new int[]{5, 10, 15}) {
            MainModel model = floor(level);
            Boss boss = all(model, Boss.class).get(0);
            // Nur Boss und Held, damit der Kampf ungestört abläuft.
            for (NPC e : new ArrayList<>(model.getEntities())) {
                if (e != boss && e instanceof Monster) {
                    model.map[e.getY() / 40][e.getX() / 40] = ' ';
                    model.getEntities().remove(e);
                }
            }
            Player p = model.getPlayer();
            place(p, boss.getX() / 40 + 3, boss.getY() / 40 + 1);
            java.util.Set<Boss.Attack> seen = new java.util.HashSet<>();
            boolean telegraphed = false;
            for (int i = 0; i < 1500; i++) {
                p.setHp(p.getMaxhp());
                if (i == 700) {
                    boss.setHp(boss.getMaxHp() / 2);
                }
                run(model, 20);
                telegraphed |= !boss.getTelegraphTiles().isEmpty();
                seen.add(boss.getAttack());
                assertTrue(boss.inArena(boss.getX() / 40, boss.getY() / 40));
            }
            assertTrue(telegraphed);
            assertTrue(boss.isAwake());
            assertTrue(boss.isEnraged());
            assertTrue(level + ": " + seen, seen.size() >= 3);
        }
    }

    @Test
    public void miniBossStrongerAndDropsCoins() {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getTempEntities().clear();
        Ork plain = new Ork(1, 1, 1, 1, model);
        Ork elite = new Ork(2, 2, 1, 1, model);
        elite.makeElite(Monster.Trait.EXPLOSIV);
        assertEquals(plain.getHp() * 3, elite.getMaxHp());
        assertTrue(elite.getDmg() > plain.getDmg());
        assertTrue(elite.getName().contains("explosiv"));
        elite.setHp(0);
        int coins = 0;
        int blasts = 0;
        for (NPC e : model.getTempEntities()) {
            coins += e instanceof Coin ? 1 : 0;
            blasts += e instanceof Explosion ? 1 : 0;
        }
        assertEquals(3, coins);
        assertEquals(1, blasts);
    }

    @Test
    public void bossFightSurvivesSaving() throws Exception {
        MainModel model = floor(5);
        Boss boss = all(model, Boss.class).get(0);
        place(model.getPlayer(), boss.getX() / 40 + 2, boss.getY() / 40);
        run(model, 1200);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(model);
        }
        MainModel loaded;
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            loaded = (MainModel) in.readObject();
        }
        loaded.setObserver(new ArrayList<Spiel.View.Observer>());
        assertTrue(loaded.isBossAlive());
        assertNotNull(all(loaded, BossChest.class).get(0));
        run(loaded, 500);
    }
}
