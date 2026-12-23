package Spiel.model;

/**
 * Reine, deterministische BFS-Pfadsuche auf der Zeichenkarte.
 * Begehbar sind ausschließlich leere Felder (' '); das Ziel darf ein
 * beliebiges Feld sein (z. B. das Spielerfeld). Alle anderen Zeichen
 * (Wände, Türen, Truhen, Entities) blockieren.
 */
public final class PathFinder {

   private static final int[][] DIRECTIONS = {
      {0, -1}, // hoch
      {-1, 0}, // links
      {0, 1},  // runter
      {1, 0}   // rechts
   };

   private PathFinder() {
   }

   /**
    * Berechnet den nächsten Schritt einer kürzesten 4-Richtungs-Pfadroute.
    *
    * @return {@code {dx, dy}} als Richtung des nächsten Feldes oder {@code null},
    *         wenn das Ziel nicht erreichbar ist.
    */
   public static int[] nextStep(char[][] map, int fromX, int fromY, int toX, int toY) {
      if (map == null || map.length == 0) {
         return null;
      }
      if (!inBounds(map, fromX, fromY) || !inBounds(map, toX, toY)) {
         return null;
      }
      if (fromX == toX && fromY == toY) {
         return null;
      }
      int height = map.length;
      int width = 0;
      for (int y = 0; y < height; y++) {
         if (map[y] != null && map[y].length > width) {
            width = map[y].length;
         }
      }
      if (width == 0) {
         return null;
      }

      boolean[][] seen = new boolean[height][width];
      int[][] firstDx = new int[height][width];
      int[][] firstDy = new int[height][width];
      int[] queueX = new int[height * width];
      int[] queueY = new int[height * width];
      int head = 0;
      int tail = 0;

      seen[fromY][fromX] = true;
      queueX[tail] = fromX;
      queueY[tail] = fromY;
      tail++;

      while (head < tail) {
         int cx = queueX[head];
         int cy = queueY[head];
         head++;
         for (int i = 0; i < DIRECTIONS.length; i++) {
            int dx = DIRECTIONS[i][0];
            int dy = DIRECTIONS[i][1];
            int nx = cx + dx;
            int ny = cy + dy;
            if (!inBounds(map, nx, ny)) {
               continue;
            }
            if (seen[ny][nx]) {
               continue;
            }
            boolean goal = (nx == toX && ny == toY);
            if (!goal && map[ny][nx] != ' ') {
               continue;
            }
            int stepX;
            int stepY;
            if (cx == fromX && cy == fromY) {
               stepX = dx;
               stepY = dy;
            } else {
               stepX = firstDx[cy][cx];
               stepY = firstDy[cy][cx];
            }
            if (goal) {
               return new int[]{stepX, stepY};
            }
            seen[ny][nx] = true;
            firstDx[ny][nx] = stepX;
            firstDy[ny][nx] = stepY;
            queueX[tail] = nx;
            queueY[tail] = ny;
            tail++;
         }
      }
      return null;
   }

   /**
    * Deterministische Sichtlinie zwischen zwei Kacheln (Bresenham).
    * Start- und Zielkachel werden nicht geprüft (dort stehen Schütze und
    * Ziel); jede Zwischenkachel muss frei (' ') sein. Wände, geschlossene
    * Türen und andere Belegungen blockieren die Sicht.
    */
   public static boolean hasLineOfSight(char[][] map, int fromX, int fromY,
                                        int toX, int toY) {
      if (!inBounds(map, fromX, fromY) || !inBounds(map, toX, toY)) {
         return false;
      }
      if (fromX == toX && fromY == toY) {
         return true;
      }
      int x = fromX;
      int y = fromY;
      int dx = Math.abs(toX - fromX);
      int dy = Math.abs(toY - fromY);
      int sx = Integer.compare(toX, fromX);
      int sy = Integer.compare(toY, fromY);
      int err = dx - dy;
      while (x != toX || y != toY) {
         int e2 = 2 * err;
         if (e2 > -dy) {
            err -= dy;
            x += sx;
         }
         if (e2 < dx) {
            err += dx;
            y += sy;
         }
         if (x == toX && y == toY) {
            return true;
         }
         if (!inBounds(map, x, y) || map[y][x] != ' ') {
            return false;
         }
      }
      return true;
   }

   /**
    * Sichtlinie für Wesen und Schützen: nur Wände ({@code '*'}) und
    * geschlossene Türen ({@code 'D'}) blockieren. Entity-Icons, Truhen,
    * Gegenstände und offene Türen sind transparent; die Zielkachel selbst
    * darf ein Blocker sein.
    */
   public static boolean hasSightLine(char[][] map, int fromX, int fromY,
                                      int toX, int toY) {
      return Vision.hasLineOfSight(map, fromX, fromY, toX, toY);
   }

   private static boolean inBounds(char[][] map, int x, int y) {
      return map != null && y >= 0 && y < map.length && map[y] != null
              && x >= 0 && x < map[y].length;
   }
}
