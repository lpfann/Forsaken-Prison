package Spiel.model;

import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Stairs;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Macht ein Level wieder lösbar. Erreichbarkeit: alles außer Wänden ist
 * begehbar (Türen lassen sich öffnen, Monster besiegen), Treppe, Truhen und
 * Händler versperren den Weg.
 */
final class LevelRepair {
   private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

   private final MainModel main;
   private final DungeonGenerator dungeon;
   private final char[][] map;

   LevelRepair(MainModel main, DungeonGenerator dungeon) {
      this.main = main;
      this.dungeon = dungeon;
      this.map = main.map;
   }

   boolean run() {
      boolean repaired = false;
      Stairs stairs = dungeon.getStairs();
      if (stairs == null || !main.entities.contains(stairs)) {
         repaired = true;
         stairs = restoreStairs();
         if (stairs == null) {
            return false;
         }
      }
      if (!stairs.isLocked()) {
         return repaired;
      }
      boolean[][] reachable = reachable();
      List<Key> lost = new ArrayList<>();
      for (NPC e : main.entities) {
         if (e instanceof Key && !e.isRemovethis()) {
            if (reachable[tileY(e)][tileX(e)]) {
               return repaired;
            }
            lost.add((Key) e);
         }
      }
      for (Key key : lost) {
         main.entities.remove(key);
         if (map[tileY(key)][tileX(key)] == key.getIcon()) {
            map[tileY(key)][tileX(key)] = ' ';
         }
      }
      int[] tile = freeTile(reachable);
      if (tile == null) {
         // Kein Platz für einen Schlüssel: dann darf die Treppe nicht zu sein.
         stairs.setLocked(false);
      } else {
         main.entities.add(new Key(tile[0], tile[1], 1, 1, main));
      }
      return true;
   }

   private Stairs restoreStairs() {
      for (NPC e : main.entities) {
         if (e instanceof Stairs) {
            dungeon.setStairs((Stairs) e);
            return (Stairs) e;
         }
      }
      Stairs stairs = dungeon.getStairs();
      if (stairs == null) {
         int[] tile = freeTile(reachable());
         if (tile == null) {
            return null;
         }
         stairs = new Stairs(tile[0], tile[1], 1, 1, main, new LinkedList<NPC>());
         dungeon.setStairs(stairs);
      } else {
         map[tileY(stairs)][tileX(stairs)] = stairs.getIcon();
      }
      main.entities.add(stairs);
      return stairs;
   }

   /** Vom Helden aus erreichbare Kacheln. */
   private boolean[][] reachable() {
      boolean[][] blocked = new boolean[map.length][map[0].length];
      for (NPC e : main.entities) {
         if (e instanceof Chest || e instanceof Merchant || e instanceof Stairs) {
            blocked[tileY(e)][tileX(e)] = true;
         }
      }
      boolean[][] seen = new boolean[map.length][map[0].length];
      LinkedList<int[]> queue = new LinkedList<>();
      int[] start = {tileX(main.getPlayer()), tileY(main.getPlayer())};
      seen[start[1]][start[0]] = true;
      queue.add(start);
      while (!queue.isEmpty()) {
         int[] t = queue.removeFirst();
         for (int[] step : STEPS) {
            int x = t[0] + step[0];
            int y = t[1] + step[1];
            if (y < 0 || y >= map.length || x < 0 || x >= map[y].length
                    || seen[y][x] || map[y][x] == DungeonGenerator.WAND) {
               continue;
            }
            seen[y][x] = true;
            // Versperrte Kacheln sind erreichbar, führen aber nicht weiter.
            if (!blocked[y][x]) {
               queue.add(new int[]{x, y});
            }
         }
      }
      return seen;
   }

   /**
    * Freie erreichbare Bodenkachel, möglichst offen (viele Bodennachbarn),
    * damit eine neue Treppe keinen Weg versperrt, und fern vom Helden.
    */
   private int[] freeTile(boolean[][] reachable) {
      boolean[][] taken = new boolean[map.length][map[0].length];
      for (NPC e : main.entities) {
         taken[tileY(e)][tileX(e)] = true;
      }
      taken[tileY(main.getPlayer())][tileX(main.getPlayer())] = true;
      int[] best = null;
      int bestScore = -1;
      for (int y = 1; y < map.length - 1; y++) {
         for (int x = 1; x < map[y].length - 1; x++) {
            if (!reachable[y][x] || taken[y][x] || map[y][x] != ' ') {
               continue;
            }
            int open = 0;
            for (int dy = -1; dy <= 1; dy++) {
               for (int dx = -1; dx <= 1; dx++) {
                  if (map[y + dy][x + dx] == ' ') {
                     open++;
                  }
               }
            }
            int distance = Math.abs(x - tileX(main.getPlayer()))
                    + Math.abs(y - tileY(main.getPlayer()));
            int score = open * 1000 + distance;
            if (score > bestScore) {
               bestScore = score;
               best = new int[]{x, y};
            }
         }
      }
      return best;
   }

   private static int tileX(NPC e) {
      return e.getX() / e.getFIELDSIZE();
   }

   private static int tileY(NPC e) {
      return e.getY() / e.getFIELDSIZE();
   }
}
