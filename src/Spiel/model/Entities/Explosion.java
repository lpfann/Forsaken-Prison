package Spiel.model.Entities;

import Spiel.model.MainModel;
import Spiel.model.RGB;
import java.util.ArrayList;
import java.util.List;

/** Angekündigte Explosion eines gefallenen Zwischenbosses (3x3). */
public class Explosion extends NPC {

   private static final long serialVersionUID = 1L;
   private static final double FUSE_MS = 1000;

   private final int attackerLevel;
   private double fuse = FUSE_MS;

   Explosion(int tileX, int tileY, int damage, int attackerLevel, MainModel main) {
      super(tileX, tileY, ' ', main);
      this.attackerLevel = attackerLevel;
      setDmg(damage);
   }

   public float getProgress() {
      return (float) Math.max(0.01, Math.min(1, 1 - fuse / FUSE_MS));
   }

   public List<int[]> getTelegraphTiles() {
      List<int[]> tiles = new ArrayList<>();
      int x = getX() / getFIELDSIZE();
      int y = getY() / getFIELDSIZE();
      for (int dy = -1; dy <= 1; dy++) {
         for (int dx = -1; dx <= 1; dx++) {
            if (inMap(x + dx, y + dy) && getMain().map[y + dy][x + dx] != '*') {
               tiles.add(new int[]{x + dx, y + dy});
            }
         }
      }
      return tiles;
   }

   @Override
   public void doLogic(long delta) {
      if (isRemovethis()) {
         return;
      }
      fuse -= Math.max(0L, delta) / 1e6;
      if (fuse > 0) {
         return;
      }
      Player p = getMain().getPlayer();
      for (int[] t : getTelegraphTiles()) {
         getMain().effects.add(new Effect(t[0], t[1], getMain(), "*", RGB.YELLOW, 300));
         if (p != null && p.getX() / getFIELDSIZE() == t[0]
                 && p.getY() / getFIELDSIZE() == t[1]) {
            attack(p);
         }
      }
      setRemovethis(true);
   }

   @Override
   public void move() {
   }

   @Override
   public int getLevel() {
      return attackerLevel;
   }
}
