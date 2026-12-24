package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Entities.Heart;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayerLimitsTest {

    @Test
    public void xpBeyondTheLevelTableStopsAtMaxLevel() {
        Player p = new MainModel().getPlayer();
        for (int i = 0; i < 40; i++) {
            p.setXp(p.getXp() + 1000);
        }
        assertEquals(14, p.getLvl());
        assertEquals(-1, p.getLevelThreshold(p.getLvl()));
        assertEquals("MAX", XpProgress.of(p.getXp(), 5500, -1).label);
    }

    @Test
    public void deadHeroCannotCollectAHeart() {
        MainModel m = new MainModel();
        Player p = m.getPlayer();
        p.setHp(0);
        assertTrue(m.isGameover());
        int f = m.getFIELDSIZE();
        Heart heart = new Heart(p.getX() / f, p.getY() / f, m);
        heart.setX(p.getX());
        heart.setY(p.getY());
        heart.doLogic(0);
        assertEquals(0, p.getHp());
        assertFalse(heart.isRemovethis());
        p.setHp(50);
        assertEquals(0, p.getHp());
    }
}
