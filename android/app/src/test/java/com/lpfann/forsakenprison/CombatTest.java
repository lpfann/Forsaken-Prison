package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import Spiel.model.MainModel;
import Spiel.model.Skill;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Ork;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CombatTest {

    private static MainModel open() {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        // Auch die Raumlisten leeren, sonst trifft der Held übrig gebliebene Monster.
        for (Spiel.model.Room room : model.getDungeon().getTree()) {
            room.getEntities().clear();
        }
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        return model;
    }

    private static <T extends NPC> T put(MainModel model, T e, int x, int y) {
        e.setX(x * 40);
        e.setY(y * 40);
        e.setTargetx(x * 40);
        e.setTargety(y * 40);
        model.map[y][x] = e.getIcon();
        model.getEntities().add(e);
        return e;
    }

    private static Player hero(MainModel model, int x, int y) {
        Player p = put(model, model.getPlayer(), x, y);
        p.setOrientierung(MainModel.Richtung.RIGHT);
        return p;
    }

    private static void run(MainModel model, int ms) {
        for (int t = 0; t < ms; t += 20) {
            model.setLast(System.nanoTime() - 20_000_000L);
            model.computeDelta();
            model.runTick();
        }
    }

    private static void level(Player p, int level) {
        while (p.getLvl() < level) {
            p.increaseLevel();
        }
    }

    private static void hit(Player p) {
        p.setDelay(1000);
        p.attackmonster();
    }

    @Test
    public void dodgeRollsTwoTilesAndRecharges() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        assertTrue(p.dodge());
        assertTrue(p.isInvulnerable());
        run(model, 260);
        assertEquals(7 * 40, p.getX());
        assertFalse(p.dodge());
        run(model, 2500);
        assertFalse(p.isInvulnerable());
        assertTrue(p.dodge());
    }

    @Test
    public void dodgeStopsAtWallsAndDoors() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        model.map[5][7] = '*';
        assertTrue(p.dodge());
        run(model, 300);
        assertEquals(6 * 40, p.getX());
        run(model, 2600);
        assertFalse("Wand direkt voraus", p.dodge());
        model.map[5][7] = 'D';
        assertFalse(p.dodge());
    }

    @Test
    public void hitsKnockBackAndInterrupt() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        Ork ork = put(model, new Ork(6, 5, 1, 1, model), 6, 5);
        ork.setHp(500);
        for (int i = 0; i < 100 && ork.getWindupProgress() <= 0; i++) {
            run(model, 20);
        }
        assertTrue(ork.getWindupProgress() > 0);
        hit(p);
        assertEquals(0f, ork.getWindupProgress(), 0f);
        assertTrue(ork.isStaggered());
        run(model, 150);
        assertEquals(7 * 40, ork.getX());
    }

    @Test
    public void everyTenthHitIsCritical() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        Troll troll = put(model, new Troll(6, 5, 1, 1, model), 6, 5);
        troll.setHp(10000);
        int crits = 0;
        for (int i = 0; i < 20; i++) {
            model.getEffects().clear();
            hit(p);
            if (model.getEffects().getFirst().getContent().endsWith("!")) {
                crits++;
            }
        }
        assertEquals(2, crits);
    }

    @Test
    public void knightBlocksFrontButNotFlank() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        Knight knight = put(model, new Knight(6, 5, 1, 1, model), 6, 5);
        knight.setOrientierung(MainModel.Richtung.LEFT);
        int hp = knight.getHp();
        hit(p);
        assertEquals(hp, knight.getHp());
        knight.setOrientierung(MainModel.Richtung.UP);
        hit(p);
        assertTrue(knight.getHp() < hp);
    }

    @Test
    public void orkTelegraphsAndCharges() {
        MainModel model = open();
        Player p = hero(model, 9, 5);
        Ork ork = put(model, new Ork(5, 5, 1, 1, model), 5, 5);
        for (int i = 0; i < 100 && ork.getTelegraphTiles().isEmpty(); i++) {
            run(model, 20);
        }
        assertFalse(ork.getTelegraphTiles().isEmpty());
        int hp = p.getHp();
        run(model, 1000);
        assertEquals(8 * 40, ork.getX());
        assertTrue(p.getHp() < hp);
    }

    @Test
    public void skeletonKeepsDistance() {
        MainModel model = open();
        hero(model, 8, 5);
        Skelett s = put(model, new Skelett(6, 5, 1, 1, model), 6, 5);
        run(model, 700);
        assertTrue(Math.abs(s.getX() - 8 * 40) + Math.abs(s.getY() - 5 * 40) > 2 * 40);
    }

    @Test
    public void trollSlamAndMonkCastMarkAreas() {
        MainModel model = open();
        hero(model, 6, 6);
        Troll troll = put(model, new Troll(5, 5, 1, 1, model), 5, 5);
        for (int t = 0; t < 1000 && troll.getTelegraphTiles().isEmpty(); t += 20) {
            run(model, 20);
        }
        assertEquals(8, troll.getTelegraphTiles().size());

        MainModel other = open();
        Player p = hero(other, 9, 5);
        EvilMonk monk = put(other, new EvilMonk(5, 5, 1, 1, other), 5, 5);
        for (int t = 0; t < 1000 && monk.getTelegraphTiles().isEmpty(); t += 20) {
            run(other, 20);
        }
        assertEquals(5, monk.getTelegraphTiles().size());
        int hp = p.getHp();
        run(other, 900);
        assertTrue(p.getHp() < hp);
    }

    @Test
    public void skillPointsPrerequisitesAndLevels() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        assertEquals(0, p.getSkillPoints());
        level(p, 2);
        assertFalse(p.learn(Skill.PRAEZISION));
        assertTrue(p.learn(Skill.KRAFT));
        assertEquals(0, p.getSkillPoints());
        level(p, 3);
        assertTrue(p.learn(Skill.WIRBELSCHLAG));
        level(p, 5);
        assertTrue(p.learn(Skill.SCHARFSCHUETZE));
        assertFalse("erst ab Stufe 6", p.learn(Skill.PFEILHAGEL));
    }

    @Test
    public void activeSkillsCostManaAndCoolDown() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        level(p, 9);
        for (Skill s : new Skill[]{Skill.KRAFT, Skill.WIRBELSCHLAG, Skill.ZAEHIGKEIT,
                Skill.BARRIERE}) {
            assertTrue(p.learn(s));
        }
        Troll near = put(model, new Troll(4, 4, 1, 1, model), 4, 4);
        near.setHp(1000);
        int mana = p.getMana();
        assertTrue(p.useSkill(Skill.WIRBELSCHLAG));
        assertTrue(near.getHp() < 1000);
        assertEquals(mana - Skill.WIRBELSCHLAG.mana, p.getMana());
        assertFalse(p.useSkill(Skill.WIRBELSCHLAG));
        assertTrue(p.useSkill(Skill.BARRIERE));
        assertTrue(p.isInvulnerable());
        p.setMana(0);
        run(model, 6100);
        assertTrue(p.getMana() >= 11);
    }

    @Test
    public void manaPotionUsedWhenHealthIsFull() {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        p.setMana(0);
        p.setSmallpotions(1);
        p.setManapotions(1);
        p.usePotion();
        assertEquals(50, p.getMana());
        assertEquals(1, p.getSmallpotions());
    }

    @Test
    public void skillsSurviveSaving() throws Exception {
        MainModel model = open();
        Player p = hero(model, 5, 5);
        level(p, 3);
        p.learn(Skill.ZAEHIGKEIT);
        p.learn(Skill.DICKE_HAUT);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(model);
        MainModel loaded = (MainModel) new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray())).readObject();
        assertTrue(loaded.getPlayer().hasSkill(Skill.DICKE_HAUT));
        assertEquals(0, loaded.getPlayer().getSkillPoints());
        assertTrue(loaded.getPlayer().dodge());
    }
}
