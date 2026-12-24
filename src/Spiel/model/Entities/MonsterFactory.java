/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.model.Biome;
import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Ork;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;
import Spiel.model.MainModel;
import Spiel.model.Room;
import java.util.Random;

/**
 * Klasse zur Generierung von Monstern für den Dungeon
 * @author Lukas
 */
public class MonsterFactory {
      private MainModel main;

      /**
    *
    * @param main
    */
   public MonsterFactory(MainModel main) {
           this.main=main;




      }

   /**
    * Erzeugt ein zufälliges Monster auf der angegebenen Kachel.
    * @param room Raum des Monsters
    * @param x freie Kachel
    * @param y freie Kachel
    * @param random Zufallsquelle
    * @return das Monster
    */
   public Monster createMonster(Room room, int x, int y, Random random) {
      int level = main.getCurrentDungeonLevel();
      Monster monster = null;
      Biome biome = main.getBiome();
      // Jedes zweite Monster stammt aus den Bewohnern des Gebiets.
      if (biome != Biome.KERKER && random.nextBoolean()) {
         monster = resident(biome, x, y, random);
      }
      // Begrenzt: ohne Treffer (ungünstige Spawnraten) wird es ein Troll.
      for (int i = 0; i < 100 && monster == null; i++) {
         double roll = (double) (random.nextInt(100) + 1) / 100;
         if (roll < EvilMonk.spawnrate * level) {
            monster = new EvilMonk(x, y, 1, 1, main);
         } else if (roll < Knight.spawnrate * level) {
            monster = new Knight(x, y, 1, 1, main);
         } else if (roll < Ork.spawnrate * level) {
            monster = new Ork(x, y, 1, 1, main);
         } else if (roll < Skelett.spawnrate * level) {
            monster = new Skelett(x, y, 1, 1, main);
         } else if (roll < Troll.spawnrate * level) {
            monster = new Troll(x, y, 1, 1, main);
         }
      }
      if (monster == null) {
         monster = new Troll(x, y, 1, 1, main);
      }
      room.getEntities().add(monster);
      monster.setRoom(room);
      return monster;
   }

   private Monster resident(Biome biome, int x, int y, Random random) {
      boolean first = random.nextBoolean();
      switch (biome) {
         case HOEHLEN:
            return first ? new Troll(x, y, 1, 1, main) : new Ork(x, y, 1, 1, main);
         case KATAKOMBEN:
            return new Skelett(x, y, 1, 1, main);
         case HALLEN:
            return first ? new EvilMonk(x, y, 1, 1, main) : new Troll(x, y, 1, 1, main);
         case GARTEN:
            return first ? new Ork(x, y, 1, 1, main) : new Skelett(x, y, 1, 1, main);
         case SCHMIEDE:
            return first ? new Ork(x, y, 1, 1, main) : new Knight(x, y, 1, 1, main);
         default:
            return first ? new Knight(x, y, 1, 1, main) : new Skelett(x, y, 1, 1, main);
      }
   }

}
