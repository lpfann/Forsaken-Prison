/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities.monsterpack;

import Spiel.model.Entities.Monster;
import Spiel.model.Entities.Player;
import Spiel.model.MainModel;
import Spiel.model.PathFinder;
import Spiel.model.UtilFunctions;

/**
 *
 * @author Lukas
 */
public class Skelett extends Monster {
   private static final long serialVersionUID = -5961141668761259203L;
   public static double spawnrate=0.15;

   private static final int MIN_RANGE_TILES = 2;
   private static final int MAX_RANGE_TILES = 6;

   public Skelett(int x1, int y1, int w, int h, MainModel main) {
      super(0, 0, 6, 3, "Skelett", 'S', main);
      this.setstartposition(x1, y1, w, h);
      setXp(10);
   }

   @Override
   protected boolean tryRangedAttack(Player pl, int sx, int sy, int px, int py) {
      int dist = UtilFunctions.distance(this, pl);
      if (dist < MIN_RANGE_TILES || dist > MAX_RANGE_TILES
              || !PathFinder.hasSightLine(getMain().map, sx, sy, px, py)) {
         return false;
      }
      shootWhenReady(px, py);
      return true;
   }
}
