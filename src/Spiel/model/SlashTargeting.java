package Spiel.model;

import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import java.util.ArrayList;
import java.util.List;

/** Deterministische Zielauswahl für den breiten Nahkampf-Feger. */
public final class SlashTargeting {

   private SlashTargeting() {
   }

   public static final int REACH_TILES = 2;
   public static final int MAX_TARGETS = 3;

   /**
    * Wählt höchstens drei lebende Monster in zwei dreifeldrigen Frontreihen.
    * Reihenfolge: erst die nahe Reihe (links/Mitte/rechts relativ zur
    * Blickrichtung), dann die zweite Reihe. Wände und geschlossene Türen
    * blockieren Zielkachel und Sichtlinie einschließlich Ecken.
    */
   public static List<Monster> selectTargets(MainModel main, Player player) {
      List<Monster> targets = new ArrayList<>();
      int px = player.getX() / player.getFIELDSIZE();
      int py = player.getY() / player.getFIELDSIZE();
      int dx = 0;
      int dy = 1;
      switch (player.getOrientierung()) {
         case UP:
            dx = 0;
            dy = -1;
            break;
         case LEFT:
            dx = -1;
            dy = 0;
            break;
         case RIGHT:
            dx = 1;
            dy = 0;
            break;
         case DOWN:
         default:
            break;
      }
      int lx = -dy;
      int ly = dx;
      for (int forward = 1; forward <= REACH_TILES; forward++) {
         for (int lateral = -1; lateral <= 1; lateral++) {
            if (targets.size() >= MAX_TARGETS) {
               return targets;
            }
            int tx = px + dx * forward + lx * lateral;
            int ty = py + dy * forward + ly * lateral;
            if (main.map == null || ty < 0 || ty >= main.map.length
                    || main.map[ty] == null || tx < 0 || tx >= main.map[ty].length) {
               continue;
            }
            if (!Vision.hasLineOfSight(main.map, px, py, tx, ty)
                    || Vision.blocksSight(main.map[ty][tx])) {
               continue;
            }
            for (NPC entity : main.getEntities()) {
               if (entity instanceof Monster && entity.getHp() > 0 && !entity.isRemovethis()
                       && entity.getX() / entity.getFIELDSIZE() == tx
                       && entity.getY() / entity.getFIELDSIZE() == ty) {
                  targets.add((Monster) entity);
                  break;
               }
            }
         }
      }
      return targets;
   }
}
