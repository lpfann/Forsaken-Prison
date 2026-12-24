package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.RGB;
import Spiel.model.Entities.Effect;
import Spiel.model.Entities.Items.Bogen;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Kriegsbogen;
import Spiel.model.Entities.Items.Kurzbogen;
import Spiel.model.Entities.Items.Langbogen;
import Spiel.model.Entities.Items.Meisterbogen;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class BogenTest {

    private static final class TestMonster extends Monster {
        TestMonster(int x, int y, MainModel main) {
            super(x, y, 100, 0, "Testmonster", 'T', main);
            setXp(15);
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

        int count(sounds s) {
            int n = 0;
            for (sounds x : recorded) {
                if (x == s) {
                    n++;
                }
            }
            return n;
        }
    }

    private static MainModel openModel() {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getTempEntities().clear();
        model.getEffects().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        return model;
    }

    private static void placePlayer(MainModel model, int tileX, int tileY,
                                    MainModel.Richtung orientation) {
        Player p = model.getPlayer();
        p.setX(tileX * 40);
        p.setY(tileY * 40);
        p.setOrientierung(orientation);
        model.map[tileY][tileX] = 'P';
        p.setDelay(1000);
    }

    private static Bogen equip(Player p, Bogen bow) {
        bow.setPlayer(p);
        p.getInventar().add(bow);
        p.useItem(bow);
        return bow;
    }

    private static void fly(MainModel model) {
        for (int i = 0; i < 200; i++) {
            for (Spiel.model.Entities.NPC e : new java.util.ArrayList<>(model.getTempEntities())) {
                e.doLogic(16_000_000L);
            }
        }
        model.getTempEntities().clear();
    }

    private static boolean hasEffect(MainModel model, String content, RGB color) {
        for (Effect e : model.getEffects()) {
            if (content.equals(e.getContent()) && color.equals(e.getColor())) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void bowStatsIconsAndPricesMatchSpec() {
        Kurzbogen k = new Kurzbogen();
        assertEquals("Kurzbogen", k.getName());
        assertEquals(2, k.getDamage());
        assertEquals(5, k.getRange());
        assertEquals(400.0, k.getDroprate(), 0.0001);
        assertEquals(1, k.getItemlvl());
        assertEquals(30, k.itemPrice());
        assertEquals(1, k.getSubimagex());
        assertEquals(4, k.getSubimagey());
        assertEquals("2 Schaden, Rw 5", k.showStat());

        Langbogen l = new Langbogen();
        assertEquals("Langbogen", l.getName());
        assertEquals(4, l.getDamage());
        assertEquals(6, l.getRange());
        assertEquals(220.0, l.getDroprate(), 0.0001);
        assertEquals(2, l.getItemlvl());
        assertEquals(60, l.itemPrice());

        Kriegsbogen kr = new Kriegsbogen();
        assertEquals("Kriegsbogen", kr.getName());
        assertEquals(6, kr.getDamage());
        assertEquals(7, kr.getRange());
        assertEquals(110.0, kr.getDroprate(), 0.0001);
        assertEquals(4, kr.getItemlvl());
        assertEquals(120, kr.itemPrice());

        Meisterbogen m = new Meisterbogen();
        assertEquals("Meisterbogen", m.getName());
        assertEquals(8, m.getDamage());
        assertEquals(8, m.getRange());
        assertEquals(60.0, m.getDroprate(), 0.0001);
        assertEquals(6, m.getItemlvl());
        assertEquals(180, m.itemPrice());
        assertEquals("8 Schaden, Rw 8", m.showStat());
    }

    @Test
    public void playerStartsWithUnequippedShortBowInInventory() {
        MainModel model = new MainModel();
        Player p = model.getPlayer();
        assertNull(p.getBogen());
        assertEquals(1, p.getInventar().size());
        Item start = p.getInventar().getFirst();
        assertTrue(start instanceof Kurzbogen);
        assertSame(p, start.getPlayer());
    }

    @Test
    public void equippingBowSwapsOldBowBackIntoInventory() {
        MainModel model = openModel();
        Player p = model.getPlayer();
        p.getInventar().clear();

        Kurzbogen k = new Kurzbogen();
        k.setPlayer(p);
        p.getInventar().add(k);
        p.useItem(k);
        assertSame(k, p.getBogen());
        assertFalse(p.getInventar().contains(k));

        Langbogen l = new Langbogen();
        l.setPlayer(p);
        p.getInventar().add(l);
        p.useItem(l);
        assertSame(l, p.getBogen());
        assertFalse(p.getInventar().contains(l));
        assertTrue(p.getInventar().contains(k));
    }

    @Test
    public void shootingHitsFirstMonsterInLineUpToRange() {
        MainModel model = openModel();
        placePlayer(model, 5, 5, MainModel.Richtung.DOWN);
        Player p = model.getPlayer();
        p.getInventar().clear();
        equip(p, new Kurzbogen());

        TestMonster first = new TestMonster(5, 8, model);
        first.setHp(100);
        first.setDefence(0);
        TestMonster second = new TestMonster(5, 10, model);
        second.setHp(100);
        second.setDefence(0);
        model.map[8][5] = 'T';
        model.map[10][5] = 'T';
        model.getEntities().add(first);
        model.getEntities().add(second);

        SoundRecorder sounds = new SoundRecorder();
        model.addObserver(sounds);
        p.shootBow();
        fly(model);

        assertEquals(95, first.getHp());
        assertEquals(100, second.getHp());
        assertTrue(first.isHit());
        assertFalse(second.isHit());
        assertEquals(0, p.getDelay());
        assertEquals(1, sounds.count(Observer.sounds.bowshot));
        assertEquals(1, sounds.count(Observer.sounds.enemyhit));
        assertTrue(hasEffect(model, "5", RGB.RED));
    }

    @Test
    public void shootingInOtherDirectionsUsesOrientation() {
        MainModel model = openModel();
        placePlayer(model, 5, 5, MainModel.Richtung.LEFT);
        Player p = model.getPlayer();
        p.getInventar().clear();
        equip(p, new Kurzbogen());
        TestMonster left = new TestMonster(2, 5, model);
        left.setHp(100);
        left.setDefence(0);
        model.map[5][2] = 'T';
        model.getEntities().add(left);
        p.shootBow();
        fly(model);
        assertEquals(95, left.getHp());
    }

    @Test
    public void killingHitAwardsXpAndEffect() {
        MainModel model = openModel();
        placePlayer(model, 5, 5, MainModel.Richtung.DOWN);
        Player p = model.getPlayer();
        p.getInventar().clear();
        p.setXp(0);
        equip(p, new Kurzbogen());

        TestMonster monster = new TestMonster(5, 7, model);
        monster.setHp(3);
        monster.setDefence(0);
        model.map[7][5] = 'T';
        model.getEntities().add(monster);

        p.shootBow();
        fly(model);

        assertTrue(monster.getHp() <= 0);
        assertTrue(monster.isRemovethis());
        assertEquals(15, p.getXp());
        assertTrue(hasEffect(model, "+15 XP", RGB.YELLOW));
    }

    @Test
    public void wallStopsArrowBeforeMonsterAndStillPlaysBowshot() {
        MainModel model = openModel();
        placePlayer(model, 5, 5, MainModel.Richtung.DOWN);
        Player p = model.getPlayer();
        p.getInventar().clear();
        equip(p, new Kurzbogen());
        model.map[6][5] = '*';
        TestMonster behindWall = new TestMonster(5, 8, model);
        behindWall.setHp(100);
        behindWall.setDefence(0);
        model.map[8][5] = 'T';
        model.getEntities().add(behindWall);

        SoundRecorder sounds = new SoundRecorder();
        model.addObserver(sounds);
        p.shootBow();
        fly(model);

        assertEquals(100, behindWall.getHp());
        assertEquals(0, p.getDelay());
        assertEquals(1, sounds.count(Observer.sounds.bowshot));
    }

    @Test
    public void monsterBeyondRangeIsNotHitButBowshotStillFires() {
        MainModel model = openModel();
        placePlayer(model, 5, 5, MainModel.Richtung.DOWN);
        Player p = model.getPlayer();
        p.getInventar().clear();
        equip(p, new Kurzbogen()); // Reichweite 5
        TestMonster far = new TestMonster(5, 11, model);
        far.setHp(100);
        far.setDefence(0);
        model.map[11][5] = 'T';
        model.getEntities().add(far);

        SoundRecorder sounds = new SoundRecorder();
        model.addObserver(sounds);
        p.shootBow();
        fly(model);

        assertEquals(100, far.getHp());
        assertEquals(1, sounds.count(Observer.sounds.bowshot));
    }

    @Test
    public void noBowPrintsHintAndDoesNothing() throws Exception {
        MainModel model = openModel();
        placePlayer(model, 5, 5, MainModel.Richtung.DOWN);
        Player p = model.getPlayer();
        p.getInventar().clear();
        assertNull(p.getBogen());
        SoundRecorder sounds = new SoundRecorder();
        model.addObserver(sounds);

        PrintStream oldOut = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(captured, true, "UTF-8"));
            p.shootBow();
        } finally {
            System.setOut(oldOut);
        }

        String output = new String(captured.toByteArray(), "UTF-8");
        assertTrue(output.contains("Du hast keinen Bogen ausgerüstet"));
        assertEquals(1000, p.getDelay());
        assertTrue(model.getEffects().isEmpty());
        assertEquals(0, sounds.count(Observer.sounds.bowshot));
    }

    @Test
    public void cooldownBlocksRapidShots() {
        MainModel model = openModel();
        placePlayer(model, 5, 5, MainModel.Richtung.DOWN);
        Player p = model.getPlayer();
        p.getInventar().clear();
        equip(p, new Kurzbogen());
        TestMonster monster = new TestMonster(5, 8, model);
        monster.setHp(100);
        monster.setDefence(0);
        model.map[8][5] = 'T';
        model.getEntities().add(monster);
        SoundRecorder sounds = new SoundRecorder();
        model.addObserver(sounds);

        p.setDelay(100);
        p.shootBow();
        fly(model);
        assertEquals(100, p.getDelay());
        assertEquals(100, monster.getHp());
        assertEquals(0, sounds.count(Observer.sounds.bowshot));

        p.setDelay(551);
        p.shootBow();
        fly(model);
        assertEquals(0, p.getDelay());
        assertEquals(95, monster.getHp());
        assertEquals(1, sounds.count(Observer.sounds.bowshot));
    }
}
