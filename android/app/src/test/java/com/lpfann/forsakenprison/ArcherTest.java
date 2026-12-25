package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import Spiel.model.MainModel;
import Spiel.model.Skill;
import Spiel.model.Entities.Items.Kurzbogen;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.PlayerArrow;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArcherTest {

    private static final class Dummy extends Monster {
        Dummy(int x, int y, MainModel main) {
            super(x, y, 1000, 0, "Puppe", 'T', main);
            setHp(1000);
            setDefence(0);
        }
    }

    /** Offene Karte, Held auf (5,5) mit Kurzbogen. */
    private static MainModel model(MainModel.Richtung dir, Skill... skills) {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        Player p = model.getPlayer();
        p.setX(200);
        p.setY(200);
        p.setOrientierung(dir);
        model.map[5][5] = 'P';
        p.setDelay(1000);
        Kurzbogen bow = new Kurzbogen();
        bow.setPlayer(p);
        p.getInventar().add(bow);
        p.useItem(bow);
        p.setLvl(9);
        p.setMana(p.getMaxMana());
        for (Skill s : skills) {
            assertTrue(s.name(), p.learn(s));
        }
        return model;
    }

    private static Dummy dummy(MainModel model, int x, int y) {
        Dummy d = new Dummy(x, y, model);
        model.map[y][x] = 'T';
        model.getEntities().add(d);
        return d;
    }

    private static List<PlayerArrow> arrows(MainModel model) {
        List<PlayerArrow> result = new ArrayList<>();
        for (NPC e : model.getTempEntities()) {
            if (e instanceof PlayerArrow) {
                result.add((PlayerArrow) e);
            }
        }
        return result;
    }

    private static void fly(List<PlayerArrow> arrows, long stepMs) {
        for (int i = 0; i < 4000 / stepMs; i++) {
            for (PlayerArrow a : arrows) {
                a.doLogic(stepMs * 1_000_000L);
            }
        }
        for (PlayerArrow a : arrows) {
            assertTrue(a.isRemovethis());
        }
    }

    private static void shoot(MainModel model, long stepMs) {
        model.getPlayer().shootBow();
        fly(arrows(model), stepMs);
    }

    private static int lost(Monster m) {
        return 1000 - m.getHp();
    }

    @Test
    public void arrowNeedsTimeToReachTheTarget() {
        MainModel m = model(MainModel.Richtung.RIGHT);
        Dummy d = dummy(m, 9, 5);
        m.getPlayer().shootBow();
        assertEquals(0, lost(d));
        fly(arrows(m), 16);
        assertTrue(lost(d) > 0);
    }

    @Test
    public void flightIsFrameRateIndependent() {
        long[] steps = {4, 250};
        for (long step : steps) {
            MainModel m = model(MainModel.Richtung.RIGHT);
            Dummy beyondRange = dummy(m, 11, 5);
            shoot(m, step);
            assertEquals(0, lost(beyondRange));
            m = model(MainModel.Richtung.RIGHT);
            Dummy atRange = dummy(m, 10, 5);
            shoot(m, step);
            assertTrue(lost(atRange) > 0);
        }
    }

    @Test
    public void withoutPierceTheFirstEnemyStopsTheArrow() {
        MainModel m = model(MainModel.Richtung.RIGHT);
        Dummy a = dummy(m, 6, 5);
        Dummy b = dummy(m, 8, 5);
        shoot(m, 16);
        assertTrue(lost(a) > 0);
        assertEquals(0, lost(b));
    }

    @Test
    public void pierceHitsEveryEnemyOnceWithFalloff() {
        MainModel m = model(MainModel.Richtung.RIGHT, Skill.SCHARFSCHUETZE, Skill.DURCHSCHLAG);
        Dummy a = dummy(m, 6, 5);
        Dummy b = dummy(m, 7, 5);
        Dummy c = dummy(m, 8, 5);
        shoot(m, 16);
        // (2 + 3) * 1,2 = 6; danach je 85 % (Nachkommaanteil kann aufrunden)
        assertEquals(6, lost(a));
        assertTrue(lost(b) >= 5 && lost(b) <= 6);
        assertTrue(lost(c) >= 4 && lost(c) <= 5);
    }

    @Test
    public void wallStopsArrowWithoutRicochet() {
        MainModel m = model(MainModel.Richtung.RIGHT);
        Dummy behind = dummy(m, 3, 5);
        m.map[5][7] = '*';
        shoot(m, 16);
        assertEquals(0, lost(behind));
    }

    @Test
    public void ricochetReflectsAndShowsASpark() {
        MainModel m = model(MainModel.Richtung.RIGHT, Skill.SCHARFSCHUETZE,
                Skill.DURCHSCHLAG, Skill.ABPRALLER);
        m.map[5][7] = '*';
        Dummy behindHero = dummy(m, 4, 5);
        shoot(m, 16);
        assertTrue("zurückgeprallt", lost(behindHero) > 0);
        assertFalse(m.getEffects().isEmpty());
    }

    @Test
    public void ricochetHappensOnlyOnce() {
        MainModel m = model(MainModel.Richtung.RIGHT, Skill.SCHARFSCHUETZE,
                Skill.DURCHSCHLAG, Skill.ABPRALLER);
        m.map[5][6] = '*';
        m.map[5][4] = '*';
        Dummy behindSecondWall = dummy(m, 7, 5);
        shoot(m, 16);
        assertEquals(0, lost(behindSecondWall));
        assertEquals(1, m.getEffects().size());
    }

    @Test
    public void ricochetKeepsTheOtherAxis() {
        MainModel m = model(MainModel.Richtung.RIGHT, Skill.SCHARFSCHUETZE,
                Skill.DURCHSCHLAG, Skill.ABPRALLER, Skill.FAECHERSCHUSS);
        for (int y = 0; y < m.map.length; y++) {
            m.map[y][7] = '*';
        }
        assertTrue(m.getPlayer().useSkill(Skill.FAECHERSCHUSS));
        for (PlayerArrow a : arrows(m)) {
            double dx = a.getDirX();
            double dy = a.getDirY();
            for (int i = 0; i < 30; i++) {
                a.doLogic(10_000_000L);
            }
            assertEquals(-dx, a.getDirX(), 1e-9);
            assertEquals(dy, a.getDirY(), 1e-9);
        }
    }

    @Test
    public void fanFiresSevenArrowsAtRealAnglesAndCostsMana() {
        MainModel m = model(MainModel.Richtung.DOWN, Skill.SCHARFSCHUETZE, Skill.FAECHERSCHUSS);
        Player p = m.getPlayer();
        int mana = p.getMana();
        assertTrue(p.useSkill(Skill.FAECHERSCHUSS));
        assertEquals(mana - Skill.FAECHERSCHUSS.mana, p.getMana());
        assertFalse("Abklingzeit", p.useSkill(Skill.FAECHERSCHUSS));
        List<PlayerArrow> a = arrows(m);
        assertEquals(7, a.size());
        assertEquals(1.0, a.get(3).getDirY(), 1e-9);
        assertTrue(a.get(0).getDirX() * a.get(6).getDirX() < 0);
    }

    @Test
    public void fanHasFiveArrowsAtLowLevel() {
        MainModel m = model(MainModel.Richtung.DOWN, Skill.SCHARFSCHUETZE, Skill.FAECHERSCHUSS);
        m.getPlayer().setLvl(3);
        assertTrue(m.getPlayer().useSkill(Skill.FAECHERSCHUSS));
        assertEquals(5, arrows(m).size());
    }

    @Test
    public void oneVolleyHitsAnEnemyOnlyOnce() {
        MainModel m = model(MainModel.Richtung.RIGHT, Skill.SCHARFSCHUETZE,
                Skill.DURCHSCHLAG, Skill.FAECHERSCHUSS);
        Dummy d = dummy(m, 6, 5);
        m.getPlayer().useSkill(Skill.FAECHERSCHUSS);
        fly(arrows(m), 16);
        // (2 + 3) * 1,5 * 1,2 = 9
        assertTrue(lost(d) >= 8 && lost(d) <= 10);
    }

    @Test
    public void rainWithRicochetSplintersButNeverHitsTwice() {
        MainModel m = model(MainModel.Richtung.RIGHT, Skill.SCHARFSCHUETZE,
                Skill.DURCHSCHLAG, Skill.ABPRALLER, Skill.FAECHERSCHUSS, Skill.PFEILHAGEL);
        Dummy rained = dummy(m, 7, 5);
        Dummy diagonal = dummy(m, 9, 7);
        assertTrue(m.getPlayer().useSkill(Skill.PFEILHAGEL));
        int rain = lost(rained);
        List<PlayerArrow> a = arrows(m);
        assertEquals(4, a.size());
        fly(a, 16);
        assertEquals(rain, lost(rained));
        assertTrue(lost(diagonal) > 0);
    }

    @Test
    public void newSkillsRequireTheirBranch() {
        MainModel m = model(MainModel.Richtung.DOWN);
        Player p = m.getPlayer();
        assertFalse(p.learn(Skill.DURCHSCHLAG));
        assertFalse(p.learn(Skill.FAECHERSCHUSS));
        assertTrue(p.learn(Skill.SCHARFSCHUETZE));
        assertFalse("braucht Durchschlag", p.learn(Skill.ABPRALLER));
    }
}
