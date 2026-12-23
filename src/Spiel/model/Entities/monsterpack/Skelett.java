/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities.monsterpack;

import Spiel.model.Entities.Arrow;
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

   private static final long FIRE_COOLDOWN_MS = 1800L;
   private static final int MIN_RANGE_TILES = 2;
   private static final int MAX_RANGE_TILES = 6;

   public Skelett(int x1, int y1, int w, int h, MainModel main) {
      super(0, 0, 8, 3, "Skelett", 'S', main);
      this.setstartposition(x1, y1, w, h);
      setXp(10);
   }

   @Override
   public void doLogic(long delta) {
      long elapsed = Math.max(0L, delta / 1_000_000L);
      long nextDelay = getDelay() + elapsed;
      super.doLogic(delta);
      setDelay(nextDelay);

      Player pl = getMain().getPlayer();
      if (pl == null || pl.getHp() < 1) {
         return;
      }
      if (getDelay() < FIRE_COOLDOWN_MS) {
         return;
      }
      int dist = UtilFunctions.distance(this, pl);
      if (dist < MIN_RANGE_TILES || dist > MAX_RANGE_TILES) {
         return;
      }
      int sx = getX() / getFIELDSIZE();
      int sy = getY() / getFIELDSIZE();
      int px = pl.getX() / pl.getFIELDSIZE();
      int py = pl.getY() / pl.getFIELDSIZE();
      if (!PathFinder.hasLineOfSight(getMain().map, sx, sy, px, py)) {
         return;
      }
      setWalking(false);
      setAttacking(true);
      setDelay(0);
      getMain().getTempEntities().add(
              new Arrow(sx, sy, px, py, getDmg(), getLevel(), getMain()));
   }
}
