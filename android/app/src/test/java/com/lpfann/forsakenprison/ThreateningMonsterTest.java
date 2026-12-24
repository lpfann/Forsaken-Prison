package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ObjectStreamClass;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import Spiel.model.MainModel;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Skelett;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ThreateningMonsterTest {

    private static MainModel openModel() {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                boolean border = x == 0 || y == 0 || y == model.map.length - 1
                        || x == model.map[y].length - 1;
                model.map[y][x] = border ? '*' : ' ';
            }
        }
        return model;
    }

    private static void place(MainModel model, NPC e, int x, int y) {
        e.setX(x * 40);
        e.setY(y * 40);
        e.setTargetx(x * 40);
        e.setTargety(y * 40);
        model.map[y][x] = e.getIcon();
        model.getEntities().add(e);
    }

    private static Player hero(MainModel model, int x, int y) {
        place(model, model.getPlayer(), x, y);
        return model.getPlayer();
    }

    private static Knight knight(MainModel model, int x, int y, long seed) {
        Knight k = new Knight(x, y, 1, 1, model);
        // Gestreut: benachbarte kleine Seeds liefern fast gleiche erste Werte.
        k.seedAi(seed * 7_919_393L);
        place(model, k, x, y);
        return k;
    }

    /** Ein Spieltick wie im GameController, mit vorgegebener Framerate. */
    private static void tick(MainModel model, int hz) {
        try {
            Field delta = MainModel.class.getDeclaredField("delta");
            delta.setAccessible(true);
            delta.setLong(model, 1_000_000_000L / hz);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        model.runTick();
    }

    private static void run(MainModel model, int hz, int ms) {
        for (int i = 0; i < ms * hz / 1000; i++) {
            tick(model, hz);
        }
    }

    private static List<Knight> surround(MainModel model) {
        List<Knight> knights = new ArrayList<>();
        knights.add(knight(model, 9, 10, 1));
        knights.add(knight(model, 11, 10, 2));
        knights.add(knight(model, 10, 9, 3));
        knights.add(knight(model, 10, 11, 4));
        return knights;
    }

    @Test
    public void monsterSerialVersionUidStaysCompatible() {
        assertEquals(1774803525205969254L,
                ObjectStreamClass.lookup(Monster.class).getSerialVersionUID());
    }

    @Test
    public void monsterFacingAwayStillTurnsAndAttacks() {
        MainModel model = openModel();
        Player player = hero(model, 10, 10);
        Knight k = knight(model, 9, 10, 1);
        k.setOrientierung(MainModel.Richtung.UP);

        run(model, 60, 1500);

        assertEquals(MainModel.Richtung.RIGHT, k.getOrientierung());
        assertTrue(player.getHp() < 100);
    }

    @Test
    public void surroundingMonstersAttackAtTheSameTime() {
        MainModel model = openModel();
        hero(model, 10, 10);
        List<Knight> knights = surround(model);

        int simultaneous = 0;
        for (int i = 0; i < 90; i++) {
            tick(model, 60);
            int winding = 0;
            for (Knight k : knights) {
                if (k.getWindupProgress() > 0) {
                    winding++;
                }
            }
            simultaneous = Math.max(simultaneous, winding);
        }
        assertTrue("gleichzeitig: " + simultaneous, simultaneous >= 3);
    }

    @Test
    public void attackTimersAreDesynchronised() {
        MainModel model = openModel();
        hero(model, 10, 10);
        List<Knight> knights = surround(model);
        int[] start = new int[4];
        for (int i = 1; i <= 90; i++) {
            tick(model, 120);
            for (int n = 0; n < 4; n++) {
                if (start[n] == 0 && knights.get(n).getWindupProgress() > 0) {
                    start[n] = i;
                }
            }
        }
        assertTrue(java.util.Arrays.stream(start).distinct().count() >= 3);
    }

    @Test
    public void windupAllowsSteppingAway() {
        MainModel model = openModel();
        Player player = hero(model, 10, 10);
        Knight k = knight(model, 9, 10, 1);
        for (int i = 0; i < 120 && k.getWindupProgress() == 0; i++) {
            tick(model, 60);
        }
        assertTrue(k.getWindupProgress() > 0);
        assertEquals("Ausholen macht noch keinen Schaden", 100, player.getHp());

        model.map[10][10] = ' ';
        model.getEntities().remove(player);
        place(model, player, 11, 10);
        run(model, 60, 450);

        assertEquals(100, player.getHp());
    }

    @Test
    public void monstersSurroundInsteadOfQueueing() {
        MainModel model = openModel();
        hero(model, 15, 10);
        List<Knight> knights = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            knights.add(knight(model, 8, 8 + i, i + 1));
        }

        run(model, 60, 6000);

        for (Knight k : knights) {
            int dx = Math.abs(k.getX() / 40 - 15);
            int dy = Math.abs(k.getY() / 40 - 10);
            assertEquals("Ritter bei " + k.getX() / 40 + "," + k.getY() / 40, 1, dx + dy);
        }
    }

    @Test
    public void noAggroThroughWall() {
        MainModel model = openModel();
        hero(model, 10, 10);
        for (int y = 1; y < model.map.length - 1; y++) {
            model.map[y][7] = '*';
        }
        Knight k = knight(model, 5, 10, 1);
        run(model, 60, 3000);
        assertEquals(5, k.getX() / 40);
        assertEquals(10, k.getY() / 40);
    }

    @Test
    public void monsterPursuesToLastSeenPosition() {
        MainModel model = openModel();
        Player player = hero(model, 12, 10);
        Knight k = knight(model, 5, 10, 1);
        run(model, 60, 600);
        assertTrue(k.getX() > 5 * 40);

        // Held verschwindet hinter einer geschlossenen Wand.
        model.map[10][12] = ' ';
        model.getEntities().remove(player);
        for (int y = 1; y < model.map.length - 1; y++) {
            model.map[y][20] = '*';
        }
        place(model, player, 25, 10);
        run(model, 60, 4000);

        assertEquals(12, k.getX() / 40);
        assertEquals(10, k.getY() / 40);
    }

    @Test
    public void chaseSpeedDoesNotDependOnFrameRate() {
        int[] arrival = new int[2];
        int[] rates = {60, 120};
        for (int r = 0; r < 2; r++) {
            MainModel model = openModel();
            hero(model, 16, 10);
            Knight k = knight(model, 8, 10, 7);
            int ticks = 0;
            while (k.getX() < 15 * 40 && ticks < 10 * rates[r]) {
                tick(model, rates[r]);
                ticks++;
            }
            arrival[r] = ticks * 1000 / rates[r];
        }
        assertTrue("schneller als vorher: " + arrival[0], arrival[0] < 3200);
        assertEquals(arrival[0], arrival[1], 40);
    }

    private static int timeToDie(int hz, int dungeonLevel) {
        MainModel model = openModel();
        model.setCurrentDungeonLevel(dungeonLevel);
        Player player = hero(model, 10, 10);
        surround(model);
        int[][] archers = {{7, 10}, {13, 10}, {10, 7}, {10, 13}, {7, 7}, {13, 13}};
        // Freie Sicht für die Diagonalschützen reicht; die Ritter verdecken nichts.
        for (int i = 0; i < archers.length; i++) {
            Skelett s = new Skelett(archers[i][0], archers[i][1], 1, 1, model);
            s.seedAi((10 + i) * 7_919_393L);
            place(model, s, archers[i][0], archers[i][1]);
        }
        int ticks = 0;
        // Spielende statt HP: beim Tod kann ein Herz unter dem Helden landen.
        while (!model.isGameover() && ticks < 60 * hz) {
            tick(model, hz);
            ticks++;
        }
        return ticks * 1000 / hz;
    }

    @Test
    public void fullHealthHeroSurvivesAtLeastThreeSecondsWhenSwarmed() {
        for (int hz : new int[]{60, 120}) {
            for (int level : new int[]{1, 10}) {
                int ms = timeToDie(hz, level);
                assertTrue(hz + " Hz, Ebene " + level + ": " + ms, ms >= 3000);
                assertTrue("Schwarm muss gefährlich sein: " + ms, ms <= 8000);
            }
        }
    }

    @Test
    public void deadMonsterDoesNotStrike() {
        MainModel model = openModel();
        Player player = hero(model, 10, 10);
        Knight k = knight(model, 9, 10, 1);
        for (int i = 0; i < 120 && k.getWindupProgress() == 0; i++) {
            tick(model, 60);
        }
        k.setHp(0);
        run(model, 60, 800);
        assertEquals(100, player.getHp());
        assertFalse(model.getEntities().contains(k));
    }
}
