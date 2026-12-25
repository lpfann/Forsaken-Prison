package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Skill;
import Spiel.model.Entities.Effect;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.monsterpack.Knight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Schild des Ritters: wann er offen ist und wie man ihn bricht. */
public class KnightGuardTest {

    private MainModel model;
    private Player hero;
    private Knight knight;

    private void setUp() {
        model = new MainModel();
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        for (Spiel.model.Room room : model.getDungeon().getTree()) {
            room.getEntities().clear();
        }
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        hero = put(model.getPlayer(), 5, 5);
        hero.setOrientierung(MainModel.Richtung.RIGHT);
        knight = put(new Knight(6, 5, 1, 1, model), 6, 5);
        knight.setOrientierung(MainModel.Richtung.LEFT);
        knight.seedAi(1);
    }

    private <T extends NPC> T put(T e, int x, int y) {
        e.setX(x * 40);
        e.setY(y * 40);
        e.setTargetx(x * 40);
        e.setTargety(y * 40);
        model.map[y][x] = e.getIcon();
        model.getEntities().add(e);
        return e;
    }

    private void tick() {
        model.setLast(System.nanoTime() - 20_000_000L);
        model.computeDelta();
        model.runTick();
    }

    private boolean hitLands() {
        int hp = knight.getHp();
        hero.setDelay(1000);
        hero.attackmonster();
        return knight.getHp() < hp;
    }

    private boolean said(String text) {
        for (Effect e : model.getEffects()) {
            if (text.equals(e.getContent())) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void shieldIsDownDuringWindupAndAboutASecondAfterTheSwing() {
        setUp();
        assertFalse(knight.isGuardOpen());
        assertFalse(hitLands());
        for (int i = 0; i < 200 && knight.getWindupProgress() == 0; i++) {
            tick();
        }
        assertTrue(knight.getWindupProgress() > 0);
        assertTrue(knight.isGuardOpen());
        assertTrue(hitLands());
        for (int i = 0; i < 100 && knight.getWindupProgress() > 0; i++) {
            tick();
        }
        for (int i = 0; i < 40; i++) {
            tick();
        }
        assertTrue("0,8 s nach dem Hieb", knight.isGuardOpen());
        for (int i = 0; i < 15; i++) {
            tick();
        }
        assertFalse("1,1 s nach dem Hieb", knight.isGuardOpen());
        assertFalse(hitLands());
    }

    @Test
    public void thirdBlockedHitBreaksTheGuard() {
        setUp();
        assertFalse(hitLands());
        assertTrue(said("Geblockt \u2013 warte auf seinen Angriff"));
        assertFalse(hitLands());
        assertFalse(knight.isStaggered());
        assertFalse(hitLands());
        assertTrue(knight.isStaggered());
        assertTrue(said("Deckung gebrochen!"));
        assertTrue(hitLands());
    }

    @Test
    public void whirlStrikeBreaksTheGuard() {
        setUp();
        while (hero.getLvl() < 6) {
            hero.increaseLevel();
        }
        assertTrue(hero.learn(Skill.KRAFT));
        assertTrue(hero.learn(Skill.WIRBELSCHLAG));
        int hp = knight.getHp();
        assertTrue(hero.useSkill(Skill.WIRBELSCHLAG));
        assertTrue(knight.getHp() < hp);
        assertTrue(knight.isGuardOpen());
    }
}
