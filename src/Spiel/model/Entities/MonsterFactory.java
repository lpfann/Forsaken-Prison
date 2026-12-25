/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Ork;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;
import Spiel.model.FloorCurve;
import Spiel.model.MainModel;
import Spiel.model.Room;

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
    * Erzeugt ein Monster der gewünschten Art auf der angegebenen Kachel.
    * @param room Raum des Monsters
    * @param x freie Kachel
    * @param y freie Kachel
    * @param kind Art laut {@link FloorCurve}
    * @return das Monster
    */
   public Monster createMonster(Room room, int x, int y, FloorCurve.Kind kind) {
      Monster monster;
      switch (kind) {
         case MONK:
            monster = new EvilMonk(x, y, 1, 1, main);
            break;
         case KNIGHT:
            monster = new Knight(x, y, 1, 1, main);
            break;
         case ORK:
            monster = new Ork(x, y, 1, 1, main);
            break;
         case SKELETT:
            monster = new Skelett(x, y, 1, 1, main);
            break;
         default:
            monster = new Troll(x, y, 1, 1, main);
            break;
      }
      room.getEntities().add(monster);
      monster.setRoom(room);
      return monster;
   }

}
