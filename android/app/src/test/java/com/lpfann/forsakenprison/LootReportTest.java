package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Random;

import Spiel.model.DungeonGenerator;
import Spiel.model.MainModel;
import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Coin;
import Spiel.model.Entities.Heart;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Items.Trank;

/** Messwerte der Beute je Level (Ausgabe in die Testlogs). */
public class LootReportTest {

    @Test
    public void printLootAverages() {
        MainModel model = new MainModel();
        double chests = 0, chestGear = 0, chestPotions = 0, hearts = 0, coins = 0, maxChests = 0;
        int n = 0;
        for (int seed = 0; seed < 100; seed++) {
            for (int level = 1; level <= 10; level++) {
                model.setCurrentDungeonLevel(level);
                DungeonGenerator d = new DungeonGenerator(40, 40, model, new Random(seed * 31L + level));
                model.map = d.getMap();
                model.getEntities().clear();
                d.addEntities();
                model.getEntities().addAll(d.getEntitiesinLevel());
                d.placePlayer(model.getPlayer());
                model.getEntities().add(model.getPlayer());
                model.getTempEntities().clear();
                int c = 0;
                for (NPC e : new ArrayList<>(model.getEntities())) {
                    if (e instanceof Chest && !(e instanceof Spiel.model.Entities.BossChest)) {
                        c++;
                        for (Object o : ((Chest) e).getItems()) {
                            if (o instanceof Trank) {
                                chestPotions++;
                            } else {
                                chestGear++;
                            }
                        }
                    } else if (e instanceof Monster) {
                        e.setHp(0);
                    }
                }
                chests += c;
                maxChests = Math.max(maxChests, c);
                for (NPC e : model.getTempEntities()) {
                    if (e instanceof Heart) {
                        hearts++;
                    } else if (e instanceof Coin) {
                        coins++;
                    }
                }
                n++;
            }
        }
        org.junit.Assert.assertTrue(maxChests <= 2);
        System.out.printf("LOOT chests=%.2f max=%.0f chestGear=%.2f chestPotions=%.2f hearts=%.2f coins=%.2f%n",
                chests / n, maxChests, chestGear / n, chestPotions / n, hearts / n, coins / n);
    }
}
