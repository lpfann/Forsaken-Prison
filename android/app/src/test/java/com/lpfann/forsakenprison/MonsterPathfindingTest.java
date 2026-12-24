package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.MainModel;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MonsterPathfindingTest {

    private static final class TestMonster extends Monster {
        TestMonster(int x, int y, MainModel main) {
            super(x, y, 100, 0, "Testmonster", 'T', main);
            setXp(10);
        }
    }

    @Test
    public void monsterFollowsPathAroundWallInsteadOfWalkingIntoIt() {
        MainModel model = new MainModel();
        model.getEntities().clear();
        for (int y = 0; y < model.map.length; y++) {
            for (int x = 0; x < model.map[y].length; x++) {
                model.map[y][x] = ' ';
            }
        }
        // Wandspalte zwischen Monster (3,2) und Spieler (7,2); Umweg nur unten.
        for (int y = 0; y <= 4; y++) {
            model.map[y][5] = '*';
        }
        Player player = model.getPlayer();
        player.setX(7 * 40);
        player.setY(2 * 40);
        model.map[2][7] = 'P';

        TestMonster monster = new TestMonster(3, 2, model);
        model.map[2][3] = 'T';
        model.getEntities().add(monster);
        model.getEntities().add(player);

        // Ohne Sicht keine Aggro; ein Treffer alarmiert das Monster.
        monster.setHit(true);
        // 500 ms + 500 ms: die Reaktionszeit ist sicher abgelaufen.
        monster.doLogic(500_000_000L);
        monster.doLogic(500_000_000L);

        assertTrue("Monster muss Pfadschritt starten", monster.isWalking());
        assertEquals(MainModel.Richtung.DOWN, monster.getOrientierung());
        assertEquals(' ', model.map[3][3]);
    }
}
