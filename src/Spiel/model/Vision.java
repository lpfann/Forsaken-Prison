package Spiel.model;

import java.util.Arrays;

/**
 * Deterministische Sicht- und Nebelberechnung für den Dungeon.
 *
 * <p>Nur echte Wände ({@code '*'}) und geschlossene Türen ({@code 'D'})
 * blockieren die Sicht. Entity-Icons (Spieler, Monster, Truhen, Beute,
 * Treppen, Leichen, Pfeile) und offene Türen ({@code ' '}) sind transparent.
 * Die Zielkachel selbst darf eine Wand oder Tür sein und gilt als sichtbar,
 * sobald der Strahl sie erreicht; Kacheln dahinter bleiben verdeckt.
 */
public final class Vision {

   /** Sichtweite in Kacheln (euklidischer Radius, ganzzahlig). */
   public static final int RADIUS = 16;

   private Vision() {
   }

   /** Ob eine Kartenzelle die Sicht blockiert (nur Wände und geschlossene Türen). */
   public static boolean blocksSight(char cell) {
      return cell == '*' || cell == 'D';
   }

   /**
    * Sichtlinie zwischen zwei Kacheln via DDA-Grid-Traversal.
    * Die Startzelle wird nie als Blocker gewertet; Zwischenkacheln blockieren,
    * die Zielkachel selbst wird als sichtbar (auch als Wand/Tür) gewertet.
    * An Zellecken werden beide angrenzenden Seitenzellen geprüft, damit kein
    * Strahl durch Wanddiagonalen leckt.
    */
   public static boolean hasLineOfSight(char[][] map, int fromX, int fromY,
                                        int toX, int toY) {
      if (!inBounds(map, fromX, fromY) || !inBounds(map, toX, toY)) {
         return false;
      }
      if (fromX == toX && fromY == toY) {
         return true;
      }
      double ox = fromX + 0.5;
      double oy = fromY + 0.5;
      double tx = toX + 0.5;
      double ty = toY + 0.5;
      double dx = tx - ox;
      double dy = ty - oy;
      int stepX = dx > 0.0 ? 1 : (dx < 0.0 ? -1 : 0);
      int stepY = dy > 0.0 ? 1 : (dy < 0.0 ? -1 : 0);
      double tDeltaX = stepX != 0 ? Math.abs(1.0 / dx) : Double.POSITIVE_INFINITY;
      double tDeltaY = stepY != 0 ? Math.abs(1.0 / dy) : Double.POSITIVE_INFINITY;
      double tMaxX;
      if (stepX > 0) {
         tMaxX = (fromX + 1 - ox) / dx;
      } else if (stepX < 0) {
         tMaxX = (fromX - ox) / dx;
      } else {
         tMaxX = Double.POSITIVE_INFINITY;
      }
      double tMaxY;
      if (stepY > 0) {
         tMaxY = (fromY + 1 - oy) / dy;
      } else if (stepY < 0) {
         tMaxY = (fromY - oy) / dy;
      } else {
         tMaxY = Double.POSITIVE_INFINITY;
      }

      int cellX = fromX;
      int cellY = fromY;
      int maxSteps = Math.abs(toX - fromX) + Math.abs(toY - fromY) + 8;
      for (int step = 0; step < maxSteps; step++) {
         if (cellX == toX && cellY == toY) {
            return true;
         }
         if (Math.abs(tMaxX - tMaxY) <= 1e-12) {
            // Exakt durch eine Zellecke: beide Seitenzellen prüfen.
            if (!inBounds(map, cellX + stepX, cellY)
                    || blocksSight(map[cellY][cellX + stepX])
                    || !inBounds(map, cellX, cellY + stepY)
                    || blocksSight(map[cellY + stepY][cellX])) {
               return false;
            }
            cellX += stepX;
            cellY += stepY;
            tMaxX += tDeltaX;
            tMaxY += tDeltaY;
         } else if (tMaxX < tMaxY) {
            cellX += stepX;
            tMaxX += tDeltaX;
         } else {
            cellY += stepY;
            tMaxY += tDeltaY;
         }
         if (cellX == toX && cellY == toY) {
            return true;
         }
         if (!inBounds(map, cellX, cellY) || blocksSight(map[cellY][cellX])) {
            return false;
         }
      }
      return cellX == toX && cellY == toY;
   }

   /**
    * Füllt {@code out} mit {@code true} (unseen) und markiert alle vom
    * Ursprung aus im Sichtradius sichtbaren Kacheln mit {@code false}.
    * {@code out} muss dieselbe Zeilen-/Spaltengeometrie wie die Karte haben.
    */
   public static void computeFog(char[][] map, int originX, int originY, boolean[][] out) {
      computeFog(map, originX, originY, out, RADIUS);
   }

   /** Wie oben mit eigener Sichtweite in Kacheln. */
   public static void computeFog(char[][] map, int originX, int originY, boolean[][] out,
                                 int radius) {
      if (out == null) {
         return;
      }
      for (int y = 0; y < out.length; y++) {
         if (out[y] != null) {
            Arrays.fill(out[y], true);
         }
      }
      if (map == null || !inBounds(map, originX, originY)) {
         return;
      }
      int radiusSq = radius * radius;
      int minY = Math.max(0, originY - radius);
      int maxY = Math.min(map.length - 1, originY + radius);
      for (int y = minY; y <= maxY; y++) {
         if (map[y] == null || y >= out.length || out[y] == null) {
            continue;
         }
         int dy = y - originY;
         int minX = Math.max(0, originX - radius);
         int maxX = Math.min(map[y].length - 1, originX + radius);
         for (int x = minX; x <= maxX; x++) {
            if (x >= out[y].length) {
               continue;
            }
            int dx = x - originX;
            if (dx * dx + dy * dy > radiusSq) {
               continue;
            }
            if (hasLineOfSight(map, originX, originY, x, y)) {
               out[y][x] = false;
            }
         }
      }
      revealWallFaces(map, originX, originY, out, radius);
   }

   /**
    * Zweiter Pass: Der Strahl zur Mitte einer Wandkachel streift flache Wände
    * und trifft vorher die Nachbarkachel derselben Wand. Eine Wand/Tür im
    * Radius gilt deshalb auch als sichtbar, wenn eine bereits sichtbare,
    * <em>nicht blockierende</em> Kachel sie auf der Seite des Betrachters
    * berührt. Da nur solche Kacheln als Beleg zählen (und dieser Pass nur
    * blockierende ändert), kettet sich nichts von Wand zu Wand fort.
    * Diagonal zählt nur an echten Raumecken (beide Seitenkacheln blockieren).
    */
   private static void revealWallFaces(char[][] map, int originX, int originY,
                                       boolean[][] out, int radius) {
      int radiusSq = radius * radius;
      int maxY = Math.min(Math.min(map.length, out.length) - 1, originY + radius);
      for (int y = Math.max(0, originY - radius); y <= maxY; y++) {
         if (map[y] == null || out[y] == null) {
            continue;
         }
         int dy = y - originY;
         int sy = Integer.signum(-dy);
         int maxX = Math.min(Math.min(map[y].length, out[y].length) - 1, originX + radius);
         for (int x = Math.max(0, originX - radius); x <= maxX; x++) {
            int dx = x - originX;
            if (!out[y][x] || !blocksSight(map[y][x]) || dx * dx + dy * dy > radiusSq) {
               continue;
            }
            int sx = Integer.signum(-dx);
            if ((sx != 0 && isVisibleOpen(map, out, x + sx, y))
                    || (sy != 0 && isVisibleOpen(map, out, x, y + sy))
                    || (sx != 0 && sy != 0 && isVisibleOpen(map, out, x + sx, y + sy)
                        && blocksSight(map[y][x + sx]) && blocksSight(map[y + sy][x]))) {
               out[y][x] = false;
            }
         }
      }
   }

   private static boolean isVisibleOpen(char[][] map, boolean[][] out, int x, int y) {
      return inBounds(map, x, y) && !blocksSight(map[y][x])
              && y < out.length && out[y] != null && x < out[y].length && !out[y][x];
   }

   private static boolean inBounds(char[][] map, int x, int y) {
      return map != null && y >= 0 && y < map.length && map[y] != null
              && x >= 0 && x < map[y].length;
   }
}
