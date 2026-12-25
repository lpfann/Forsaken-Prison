package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Ork;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;

import static org.junit.Assert.assertTrue;

public class MonsterHpTest {

    private static MainModel openModel(int level) {
        MainModel model = new MainModel();
        model.getEntities().clear();
        model.getEffects().clear();
        model.getTempEntities().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        model.setCurrentDungeonLevel(level);
        return model;
    }

    private static void assertInRange(String name, int hp, int min, int max) {
        assertTrue(name + " HP " + hp + " muss in [" + min + ", " + max + "] liegen",
                hp >= min && hp <= max);
    }

    @Test
    public void levelOneMonsterHpUsesLoweredBaseValues() {
        MainModel model = openModel(1);
        Ork ork = new Ork(2, 2, 1, 1, model);
        Troll troll = new Troll(3, 2, 1, 1, model);
        Skelett skelett = new Skelett(4, 2, 1, 1, model);
        EvilMonk monk = new EvilMonk(5, 2, 1, 1, model);
        Knight knight = new Knight(6, 2, 1, 1, model);

        assertInRange("Ork", ork.getHp(), 14, 17);
        assertInRange("Troll", troll.getHp(), 8, 10);
        assertInRange("Skelett", skelett.getHp(), 6, 8);
        assertInRange("EvilMonk", monk.getHp(), 22, 27);
        assertInRange("Knight", knight.getHp(), 22, 27);
    }

    @Test
    public void levelScalingStillIncreasesMonsterHp() {
        MainModel levelOne = openModel(1);
        MainModel levelThree = openModel(3);

        Ork ork1 = new Ork(2, 2, 1, 1, levelOne);
        Ork ork3 = new Ork(2, 2, 1, 1, levelThree);
        assertTrue("Ork levelt mit", ork3.getHp() > ork1.getHp());

        Troll troll1 = new Troll(3, 2, 1, 1, levelOne);
        Troll troll3 = new Troll(3, 2, 1, 1, levelThree);
        assertTrue("Troll levelt mit", troll3.getHp() > troll1.getHp());

        Skelett skelett1 = new Skelett(4, 2, 1, 1, levelOne);
        Skelett skelett3 = new Skelett(4, 2, 1, 1, levelThree);
        assertTrue("Skelett levelt mit", skelett3.getHp() > skelett1.getHp());

        EvilMonk monk1 = new EvilMonk(5, 2, 1, 1, levelOne);
        EvilMonk monk3 = new EvilMonk(5, 2, 1, 1, levelThree);
        assertTrue("EvilMonk levelt mit", monk3.getHp() > monk1.getHp());

        Knight knight1 = new Knight(6, 2, 1, 1, levelOne);
        Knight knight3 = new Knight(6, 2, 1, 1, levelThree);
        assertTrue("Knight levelt mit", knight3.getHp() > knight1.getHp());
    }
}
