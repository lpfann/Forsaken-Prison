package Spiel.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Reiner Grundriss-Generator für das Gefängnis. Erzeugt nur die Zeichenkarte
 * und die Raumgrenzen; Objekte legt der {@link DungeonGenerator} an.
 *
 * <p>Ablauf: Die Fläche wird rekursiv geteilt (Flurkreuzungen, gerade Flure,
 * Flure mit Knick, gemeinsame Wände, Zellentrakte). Die Blätter werden zu
 * Räumen verschiedener Form. Danach werden Durchgänge gesetzt: erst ein
 * Spannbaum (alles erreichbar), dann zusätzliche Ausgänge und Rundwege.
 *
 * <p>Wird nicht serialisiert.
 */
final class DungeonLayout {

   private static final char WAND = '*';
   private static final char TÜR = 'D';
   private static final char BODEN = ' ';
   private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

   /** Ein Raum: innere Grenzen (einschließlich) und Form. */
   static final class Area {
      final int x0, y0, x1, y1;
      String shape;
      boolean cell;
      boolean deadEndOk;
      /** Flur-Kachel-Seite der Zellentür (nur Zellen). */
      final List<int[]> front = new ArrayList<>();

      Area(int x0, int y0, int x1, int y1) {
         this.x0 = x0;
         this.y0 = y0;
         this.x1 = x1;
         this.y1 = y1;
      }
   }

   /** Möglicher Durchgang: Wandkachel zwischen zwei Bodenflächen. */
   private static final class Opening {
      final int x, y, a, b;
      /** Richtung entlang der Wand. */
      final int ax, ay;

      Opening(int x, int y, int a, int b, int ax, int ay) {
         this.x = x;
         this.y = y;
         this.a = a;
         this.b = b;
         this.ax = ax;
         this.ay = ay;
      }
   }

   /** Lokales Koordinatensystem: u quer zum Flur, v entlang des Flurs. */
   private static final class Frame {
      final int x0, y0, uSize, vSize;
      final boolean transpose, flipU, flipV;

      Frame(int x0, int y0, int x1, int y1, boolean transpose, boolean flipU, boolean flipV) {
         this.x0 = x0;
         this.y0 = y0;
         this.transpose = transpose;
         this.flipU = flipU;
         this.flipV = flipV;
         this.uSize = transpose ? y1 - y0 + 1 : x1 - x0 + 1;
         this.vSize = transpose ? x1 - x0 + 1 : y1 - y0 + 1;
      }

      /** @return {x0, y0, x1, y1} in Kartenkoordinaten */
      int[] rect(int u0, int v0, int u1, int v1) {
         if (flipU) {
            int t = u0;
            u0 = uSize - 1 - u1;
            u1 = uSize - 1 - t;
         }
         if (flipV) {
            int t = v0;
            v0 = vSize - 1 - v1;
            v1 = vSize - 1 - t;
         }
         return transpose
                 ? new int[]{x0 + v0, y0 + u0, x0 + v1, y0 + u1}
                 : new int[]{x0 + u0, y0 + v0, x0 + u1, y0 + v1};
      }
   }

   final char[][] map;
   final List<Area> areas = new ArrayList<>();
   /** Die Bosshalle, {@code null} auf gewöhnlichen Ebenen. */
   Area bossArea;
   static final int HALL_WIDTH = 17;
   static final int HALL_HEIGHT = 12;
   private final boolean[][] corridor;
   private final int width;
   private final int height;
   private final Random random;
   /** 0 (Level 1) bis 1 (Level 10 und tiefer). */
   private final double depthFactor;
   private final int maxCellBlocks;
   private int cellBlocks;
   private boolean hallBuilt;

   DungeonLayout(int width, int height, int level, Biome biome, Random random) {
      this.width = width;
      this.height = height;
      this.random = random;
      this.depthFactor = Math.max(0, Math.min(9, level - 1)) / 9.0;
      this.maxCellBlocks = level >= 4 ? 3 : 2;
      this.map = new char[height][width];
      this.corridor = new boolean[height][width];
      for (char[] row : map) {
         java.util.Arrays.fill(row, WAND);
      }
      boolean boss = level > 0 && level % 5 == 0;
      if (biome != Biome.KERKER) {
         BiomeLayout.build(this, biome, boss, random);
         return;
      }
      if (boss) {
         bossFloor();
      } else {
         region(1, 1, width - 2, height - 2, 0);
      }
      connect();
   }

   /** Bossebene: eine große Halle in einer oberen Ecke, der Rest wie gewohnt. */
   private void bossFloor() {
      boolean left = chance(0.5);
      int x0 = left ? 1 : width - 1 - HALL_WIDTH;
      int x1 = x0 + HALL_WIDTH - 1;
      bossArea = new Area(x0, 1, x1, HALL_HEIGHT);
      bossArea.shape = "BOSS";
      areas.add(bossArea);
      fill(x0, 1, x1, HALL_HEIGHT, BODEN);
      region(1, HALL_HEIGHT + 2, width - 2, height - 2, 0);
      region(left ? x1 + 2 : 1, 1, left ? width - 2 : x0 - 2, HALL_HEIGHT, 1);
   }

   private boolean chance(double p) {
      return random.nextDouble() < p;
   }

   private int between(int min, int max) {
      return max <= min ? min : min + random.nextInt(max - min + 1);
   }

   // ---------------------------------------------------------------- Teilung

   private void region(int x0, int y0, int x1, int y1, int depth) {
      int w = x1 - x0 + 1;
      int h = y1 - y0 + 1;
      int longSide = Math.max(w, h);
      int shortSide = Math.min(w, h);
      if (depth == 0) {
         double roll = random.nextDouble();
         int cw = chance(0.7) ? 2 : 1;
         if (w >= 15 && h >= 15 && roll < 0.35) {
            cross(x0, y0, x1, y1, depth, cw);
         } else if (w >= 18 && h >= 13 && roll < 0.7) {
            jog(x0, y0, x1, y1, depth, cw, chance(0.5));
         } else if (longSide >= 12 + cw) {
            straight(x0, y0, x1, y1, depth, cw, h > w);
         } else {
            leaf(x0, y0, x1, y1);
         }
         return;
      }
      if (cellBlocks < maxCellBlocks && longSide >= 9 && shortSide >= 4 && shortSide <= 10
              && chance(0.35 + 0.2 * depthFactor)) {
         cells(x0, y0, x1, y1);
         return;
      }
      boolean must = longSide > 15 || w * h > 150;
      if (!must && !hallBuilt && shortSide >= 8 && longSide >= 9 && chance(0.4)) {
         leaf(x0, y0, x1, y1);
         return;
      }
      boolean want = must || (longSide >= 10 && chance(0.75))
              || (longSide >= 7 && chance(0.3 + 0.25 * depthFactor));
      if (!want || longSide < 7) {
         leaf(x0, y0, x1, y1);
         return;
      }
      boolean transpose = h > w;
      if (w >= 13 && h >= 13 && chance(0.2)) {
         cross(x0, y0, x1, y1, depth, 1);
      } else if (longSide >= 17 && shortSide >= 11 && chance(0.3)) {
         jog(x0, y0, x1, y1, depth, 1, transpose);
      } else if (longSide >= 13 && chance(0.55)) {
         straight(x0, y0, x1, y1, depth, longSide >= 16 && chance(0.25) ? 2 : 1, transpose);
      } else {
         wallSplit(x0, y0, x1, y1, depth, transpose);
      }
   }

   private void child(Frame f, int u0, int v0, int u1, int v1, int depth) {
      int[] r = f.rect(u0, v0, u1, v1);
      region(r[0], r[1], r[2], r[3], depth + 1);
   }

   private void wallSplit(int x0, int y0, int x1, int y1, int depth, boolean transpose) {
      Frame f = new Frame(x0, y0, x1, y1, transpose, false, false);
      int min = f.uSize >= 9 ? 4 : 3;
      int s = between(min, f.uSize - 1 - min);
      child(f, 0, 0, s - 1, f.vSize - 1, depth);
      child(f, s + 1, 0, f.uSize - 1, f.vSize - 1, depth);
   }

   private void straight(int x0, int y0, int x1, int y1, int depth, int cw, boolean transpose) {
      Frame f = new Frame(x0, y0, x1, y1, transpose, false, false);
      int min = 6;
      int max = f.uSize - cw - 6;
      int slack = Math.max(0, max - min) / 5;
      int s = between(min + slack, max - slack);
      carveCorridor(f.rect(s, 0, s + cw - 1, f.vSize - 1), !transpose);
      child(f, 0, 0, s - 2, f.vSize - 1, depth);
      child(f, s + cw + 1, 0, f.uSize - 1, f.vSize - 1, depth);
   }

   private void cross(int x0, int y0, int x1, int y1, int depth, int cw) {
      Frame f = new Frame(x0, y0, x1, y1, false, false, false);
      int ch = chance(0.6) ? cw : 1;
      int su = between(6 + (f.uSize - cw - 12) / 4, f.uSize - cw - 6 - (f.uSize - cw - 12) / 4);
      int sv = between(6 + (f.vSize - ch - 12) / 4, f.vSize - ch - 6 - (f.vSize - ch - 12) / 4);
      carveCorridor(f.rect(su, 0, su + cw - 1, f.vSize - 1), true);
      carveCorridor(f.rect(0, sv, f.uSize - 1, sv + ch - 1), false);
      child(f, 0, 0, su - 2, sv - 2, depth);
      child(f, su + cw + 1, 0, f.uSize - 1, sv - 2, depth);
      child(f, 0, sv + ch + 1, su - 2, f.vSize - 1, depth);
      child(f, su + cw + 1, sv + ch + 1, f.uSize - 1, f.vSize - 1, depth);
   }

   /** Flur mit zwei Knicken; die vier Teilflächen füllen den Rest lückenlos. */
   private void jog(int x0, int y0, int x1, int y1, int depth, int cw, boolean transpose) {
      Frame f = new Frame(x0, y0, x1, y1, transpose, chance(0.5), chance(0.5));
      int u = f.uSize;
      int v = f.vSize;
      int s1 = between(5, Math.min(u - cw - 8, u / 2));
      int s2 = between(Math.max(s1 + 3, u / 2), u - cw - 5);
      int m = between(5, v - cw - 5);
      // Erst beide Enden: der Anschluss an den Elternflur erfolgt je Segment.
      carveCorridor(f.rect(s1, 0, s1 + cw - 1, m + cw - 1), !transpose);
      carveCorridor(f.rect(s2, m, s2 + cw - 1, v - 1), !transpose);
      carveCorridor(f.rect(s1, m, s2 + cw - 1, m + cw - 1), transpose);
      child(f, 0, 0, s1 - 2, m + cw - 1, depth);
      child(f, 0, m + cw + 1, s2 - 2, v - 1, depth);
      child(f, s1 + cw + 1, 0, u - 1, m - 2, depth);
      child(f, s2 + cw + 1, m, u - 1, v - 1, depth);
   }

   /** Zellentrakt: Flur mit ein oder zwei Reihen kleiner Zellen. */
   private void cells(int x0, int y0, int x1, int y1) {
      cellBlocks++;
      boolean transpose = (x1 - x0) > (y1 - y0);
      Frame f = new Frame(x0, y0, x1, y1, transpose, chance(0.5), false);
      int u = f.uSize;
      boolean doubleRow = u >= 7;
      int d;
      int c;
      if (doubleRow) {
         d = u >= 9 ? 3 : 2;
         c = u - 2 * d - 2;
      } else {
         d = u >= 5 ? 3 : 2;
         c = u - d - 1;
      }
      carveCorridor(f.rect(d + 1, 0, d + c, f.vSize - 1), !transpose);
      int cellWidth = f.vSize >= 11 && chance(0.4) ? 3 : 2;
      for (int row = 0; row < (doubleRow ? 2 : 1); row++) {
         int u0 = row == 0 ? 0 : d + c + 2;
         int wall = row == 0 ? d : d + c + 1;
         int n = (f.vSize + 1) / (cellWidth + 1);
         int extra = f.vSize - (n * cellWidth + n - 1);
         int v = 0;
         for (int i = 0; i < n; i++) {
            int size = cellWidth + extra / n + (i < extra % n ? 1 : 0);
            int[] r = f.rect(u0, v, u0 + d - 1, v + size - 1);
            Area cell = new Area(r[0], r[1], r[2], r[3]);
            cell.shape = "CELL";
            cell.cell = true;
            cell.deadEndOk = chance(0.5);
            for (int k = v; k < v + size; k++) {
               int[] t = f.rect(wall, k, wall, k);
               cell.front.add(new int[]{t[0], t[1]});
            }
            fill(r[0], r[1], r[2], r[3], BODEN);
            areas.add(cell);
            v += size + 1;
         }
      }
   }

   private void fill(int x0, int y0, int x1, int y1, char c) {
      for (int y = y0; y <= y1; y++) {
         for (int x = x0; x <= x1; x++) {
            map[y][x] = c;
         }
      }
   }

   /** Flur anlegen und an beiden Enden an vorhandene Flure anschließen. */
   private void carveCorridor(int[] r, boolean vertical) {
      for (int y = r[1]; y <= r[3]; y++) {
         for (int x = r[0]; x <= r[2]; x++) {
            map[y][x] = BODEN;
            corridor[y][x] = true;
         }
      }
      if (vertical) {
         junction(r[0], r[2], r[1] - 1, -1, true);
         junction(r[0], r[2], r[3] + 1, 1, true);
      } else {
         junction(r[1], r[3], r[0] - 1, -1, false);
         junction(r[1], r[3], r[2] + 1, 1, false);
      }
   }

   private void junction(int from, int to, int wall, int step, boolean vertical) {
      int beyond = wall + step;
      int limit = vertical ? height : width;
      if (beyond <= 0 || beyond >= limit - 1) {
         return;
      }
      for (int i = from; i <= to; i++) {
         if (!(vertical ? corridor[beyond][i] : corridor[i][beyond])) {
            return;
         }
      }
      for (int i = from; i <= to; i++) {
         int x = vertical ? i : wall;
         int y = vertical ? wall : i;
         map[y][x] = BODEN;
         corridor[y][x] = true;
      }
   }

   // ------------------------------------------------------------- Raumformen

   private void leaf(int x0, int y0, int x1, int y1) {
      int w = x1 - x0 + 1;
      int h = y1 - y0 + 1;
      Area area = new Area(x0, y0, x1, y1);
      areas.add(area);
      fill(x0, y0, x1, y1, BODEN);
      int shortSide = Math.min(w, h);
      double roll = random.nextDouble();
      if (shortSide >= 7 && w * h >= 63) {
         if (!hallBuilt || roll < 0.35) {
            hallBuilt = true;
            area.shape = "PILLARS";
            pillars(area);
         } else if (roll < 0.5) {
            area.shape = "CROSS";
            cross(area);
         } else if (roll < 0.65) {
            area.shape = "CHAMFER";
            chamfer(area);
         } else if (roll < 0.75) {
            area.shape = "T";
            tee(area);
         } else if (roll < 0.85) {
            area.shape = "L";
            ell(area);
         } else if (roll < 0.93) {
            area.shape = "ALCOVE";
            alcoves(area);
         } else {
            area.shape = "HALL";
         }
      } else if (shortSide >= 5) {
         double shaped = 0.15 * depthFactor;
         if (roll < 0.16) {
            area.shape = "CHAMFER";
            chamfer(area);
         } else if (roll < 0.32 + shaped) {
            area.shape = "L";
            ell(area);
         } else if (roll < 0.48 + shaped) {
            area.shape = "ALCOVE";
            alcoves(area);
         } else if (roll < 0.58 + shaped && shortSide >= 6) {
            area.shape = "CROSS";
            cross(area);
         } else {
            area.shape = "RECT";
         }
      } else {
         area.shape = "SMALL";
         area.deadEndOk = chance(0.3);
      }
   }

   private void pillars(Area a) {
      int w = a.x1 - a.x0 + 1;
      int h = a.y1 - a.y0 + 1;
      // Mindestens zwei freie Kacheln zwischen Wand und Säule, mittig verteilt.
      int offX = 2 + ((w - 5) % 3) / 2;
      int offY = 2 + ((h - 5) % 3) / 2;
      for (int y = a.y0 + offY; y <= a.y1 - 2; y += 3) {
         for (int x = a.x0 + offX; x <= a.x1 - 2; x += 3) {
            map[y][x] = WAND;
         }
      }
   }

   private void corner(Area a, int which, int cw, int ch) {
      int x0 = (which & 1) == 0 ? a.x0 : a.x1 - cw + 1;
      int y0 = (which & 2) == 0 ? a.y0 : a.y1 - ch + 1;
      fill(x0, y0, x0 + cw - 1, y0 + ch - 1, WAND);
   }

   private void cross(Area a) {
      int cw = Math.max(2, Math.min(3, (a.x1 - a.x0 + 1) / 4));
      int ch = Math.max(2, Math.min(3, (a.y1 - a.y0 + 1) / 4));
      for (int i = 0; i < 4; i++) {
         corner(a, i, cw, ch);
      }
   }

   private void ell(Area a) {
      int w = a.x1 - a.x0 + 1;
      int h = a.y1 - a.y0 + 1;
      corner(a, random.nextInt(4), between(2, Math.min(4, w / 2)), between(2, Math.min(4, h / 2)));
   }

   private void tee(Area a) {
      int w = a.x1 - a.x0 + 1;
      int h = a.y1 - a.y0 + 1;
      int cw = between(2, Math.max(2, Math.min(3, w / 3)));
      int ch = between(2, Math.max(2, Math.min(3, h / 2)));
      int side = random.nextInt(4);
      int first = side == 0 ? 0 : side == 1 ? 2 : side == 2 ? 0 : 1;
      int second = side == 0 ? 1 : side == 1 ? 3 : side == 2 ? 2 : 3;
      corner(a, first, cw, ch);
      corner(a, second, cw, ch);
   }

   private void chamfer(Area a) {
      int k = Math.min(a.x1 - a.x0, a.y1 - a.y0) >= 7 ? 3 : 2;
      for (int y = a.y0; y <= a.y1; y++) {
         for (int x = a.x0; x <= a.x1; x++) {
            if (Math.min(x - a.x0, a.x1 - x) + Math.min(y - a.y0, a.y1 - y) < k) {
               map[y][x] = WAND;
            }
         }
      }
   }

   /** Nischen an zwei gegenüberliegenden Längsseiten. */
   private void alcoves(Area a) {
      boolean horizontal = a.x1 - a.x0 >= a.y1 - a.y0;
      Frame f = new Frame(a.x0, a.y0, a.x1, a.y1, horizontal, false, false);
      for (int side = 0; side < 2; side++) {
         int u = side == 0 ? 0 : f.uSize - 1;
         for (int v = 0; v < f.vSize; v++) {
            if (v % 2 == 0) {
               int[] t = f.rect(u, v, u, v);
               map[t[1]][t[0]] = WAND;
            }
         }
      }
   }

   // ------------------------------------------------------------ Durchgänge

   private int[][] labelFloor() {
      int[][] label = new int[height][width];
      for (int[] row : label) {
         java.util.Arrays.fill(row, -1);
      }
      int next = 0;
      int[] queue = new int[width * height];
      for (int sy = 1; sy < height - 1; sy++) {
         for (int sx = 1; sx < width - 1; sx++) {
            if (map[sy][sx] == WAND || label[sy][sx] >= 0) {
               continue;
            }
            int head = 0;
            int tail = 0;
            queue[tail++] = sy * width + sx;
            label[sy][sx] = next;
            while (head < tail) {
               int cx = queue[head] % width;
               int cy = queue[head++] / width;
               for (int[] d : DIRS) {
                  int x = cx + d[0];
                  int y = cy + d[1];
                  if (map[y][x] != WAND && label[y][x] < 0) {
                     label[y][x] = next;
                     queue[tail++] = y * width + x;
                  }
               }
            }
            next++;
         }
      }
      return label;
   }

   private static int root(int[] parent, int i) {
      while (parent[i] != i) {
         parent[i] = parent[parent[i]];
         i = parent[i];
      }
      return i;
   }

   private Opening openingAt(int[][] label, int x, int y) {
      if (map[y][x] != WAND) {
         return null;
      }
      if (map[y][x - 1] != WAND && map[y][x + 1] != WAND
              && map[y - 1][x] == WAND && map[y + 1][x] == WAND) {
         int a = label[y][x - 1];
         int b = label[y][x + 1];
         return a == b ? null : new Opening(x, y, a, b, 0, 1);
      }
      if (map[y - 1][x] != WAND && map[y + 1][x] != WAND
              && map[y][x - 1] == WAND && map[y][x + 1] == WAND) {
         int a = label[y - 1][x];
         int b = label[y + 1][x];
         return a == b ? null : new Opening(x, y, a, b, 1, 0);
      }
      return null;
   }

   /** Keine Türhaufen: Mindestabstand zu allen bereits gesetzten Durchgängen. */
   private static boolean spaced(List<Opening> chosen, Opening o, int minManhattan) {
      for (Opening c : chosen) {
         int dx = Math.abs(c.x - o.x);
         int dy = Math.abs(c.y - o.y);
         if (Math.max(dx, dy) <= 1 || dx + dy < minManhattan) {
            return false;
         }
      }
      return true;
   }

   private void connect() {
      int[][] label = labelFloor();
      int count = 0;
      for (int[] row : label) {
         for (int l : row) {
            count = Math.max(count, l + 1);
         }
      }
      Area[] areaOf = new Area[count];
      for (Area a : areas) {
         for (int y = a.y0; y <= a.y1; y++) {
            for (int x = a.x0; x <= a.x1; x++) {
               if (label[y][x] >= 0) {
                  areaOf[label[y][x]] = a;
               }
            }
         }
      }
      List<Opening> candidates = new ArrayList<>();
      for (int y = 1; y < height - 1; y++) {
         for (int x = 1; x < width - 1; x++) {
            Opening o = openingAt(label, x, y);
            if (o != null) {
               candidates.add(o);
            }
         }
      }
      Collections.shuffle(candidates, random);

      int[] parent = new int[count];
      for (int i = 0; i < count; i++) {
         parent[i] = i;
      }
      List<Opening> chosen = new ArrayList<>();

      // Zellentüren zum Flur.
      for (Area a : areas) {
         if (!a.cell) {
            continue;
         }
         for (Opening o : candidates) {
            if (isFront(a, o) && spaced(chosen, o, 2)) {
               add(chosen, parent, o);
               break;
            }
         }
      }
      // Spannbaum, bevorzugt Raum an Flur.
      for (int pass = 0; pass < 3; pass++) {
         for (Opening o : candidates) {
            if (pass == 0 && (areaOf[o.a] == null) == (areaOf[o.b] == null)) {
               continue;
            }
            if (root(parent, o.a) != root(parent, o.b) && spaced(chosen, o, pass == 2 ? 2 : 3)) {
               add(chosen, parent, o);
            }
         }
      }
      // Zweiter Ausgang für Räume, die keine Sackgasse sein sollen.
      for (int i = 0; i < count; i++) {
         Area a = areaOf[i];
         if (a == null || a.deadEndOk || degree(chosen, i) >= 2) {
            continue;
         }
         secondExit(candidates, chosen, parent, areaOf, i);
      }
      // Weitere Rundwege.
      for (Opening o : candidates) {
         Area a = areaOf[o.a];
         Area b = areaOf[o.b];
         boolean cellCorridor = (a != null && a.cell && b == null)
                 || (b != null && b.cell && a == null);
         if (cellCorridor || !spaced(chosen, o, 4)) {
            continue;
         }
         int links = 0;
         boolean near = false;
         for (Opening c : chosen) {
            if ((c.a == o.a && c.b == o.b) || (c.a == o.b && c.b == o.a)) {
               links++;
               near |= Math.abs(c.x - o.x) + Math.abs(c.y - o.y) < 7;
            }
         }
         boolean cellPair = (a != null && a.cell) || (b != null && b.cell);
         double p = links == 0 ? (cellPair ? 0.03 : 0.12) : links == 1 && !near && !cellPair ? 0.02 : 0;
         if (p > 0 && chance(p)) {
            add(chosen, parent, o);
         }
      }
      repair(label, parent, chosen);
      carveOpenings(label, areaOf, chosen);
   }

   private static boolean isFront(Area a, Opening o) {
      for (int[] t : a.front) {
         if (t[0] == o.x && t[1] == o.y) {
            return true;
         }
      }
      return false;
   }

   private void secondExit(List<Opening> candidates, List<Opening> chosen, int[] parent,
                           Area[] areaOf, int i) {
      // 0: neuer Nachbar mit Abstand, 1: beliebiger Nachbar, 2: enger Abstand
      for (int pass = 0; pass < 3; pass++) {
         for (Opening o : candidates) {
            if (o.a != i && o.b != i) {
               continue;
            }
            boolean fresh = true;
            boolean apart = true;
            for (Opening c : chosen) {
               if (c.a == i || c.b == i) {
                  apart &= Math.abs(c.x - o.x) + Math.abs(c.y - o.y) >= (pass == 2 ? 3 : 4);
                  int other = o.a == i ? o.b : o.a;
                  fresh &= c.a != other && c.b != other;
               }
            }
            if (apart && (fresh || pass > 0) && spaced(chosen, o, pass == 2 ? 2 : 3)) {
               add(chosen, parent, o);
               return;
            }
         }
      }
   }

   private static void add(List<Opening> chosen, int[] parent, Opening o) {
      chosen.add(o);
      parent[root(parent, o.a)] = root(parent, o.b);
   }

   private static int degree(List<Opening> chosen, int area) {
      int n = 0;
      for (Opening o : chosen) {
         if (o.a == area || o.b == area) {
            n++;
         }
      }
      return n;
   }

   /** Sicherheitsnetz: nicht angeschlossene Flächen per Tunnel verbinden. */
   private void repair(int[][] label, int[] parent, List<Opening> chosen) {
      for (int area = 1; area < parent.length; area++) {
         if (root(parent, area) == root(parent, 0)) {
            continue;
         }
         int[] from = new int[width * height];
         java.util.Arrays.fill(from, -1);
         int[] queue = new int[width * height];
         int head = 0;
         int tail = 0;
         for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
               if (label[y][x] == area) {
                  from[y * width + x] = y * width + x;
                  queue[tail++] = y * width + x;
               }
            }
         }
         while (head < tail) {
            int cur = queue[head++];
            int cx = cur % width;
            int cy = cur / width;
            int l = label[cy][cx];
            if (l >= 0 && root(parent, l) == root(parent, 0)) {
               for (int t = cur; from[t] != t; t = from[t]) {
                  map[t / width][t % width] = BODEN;
               }
               parent[root(parent, area)] = root(parent, 0);
               break;
            }
            for (int[] d : DIRS) {
               int x = cx + d[0];
               int y = cy + d[1];
               if (x > 0 && y > 0 && x < width - 1 && y < height - 1 && from[y * width + x] < 0) {
                  from[y * width + x] = cur;
                  queue[tail++] = y * width + x;
               }
            }
         }
      }
   }

   /** Jeder Durchgang wird Tür oder offener (teils breiter) Torbogen. */
   private void carveOpenings(int[][] label, Area[] areaOf, List<Opening> chosen) {
      List<Opening> arches = new ArrayList<>();
      for (Opening o : chosen) {
         if (map[o.y][o.x] != WAND) {
            continue;
         }
         Area a = areaOf[o.a];
         Area b = areaOf[o.b];
         boolean cell = (a != null && a.cell) || (b != null && b.cell);
         double doorChance = a == null && b == null ? 0 : cell ? 0.85 : 0.6;
         if (chance(doorChance)) {
            map[o.y][o.x] = TÜR;
         } else {
            map[o.y][o.x] = BODEN;
            if (!cell) {
               arches.add(o);
            }
         }
      }
      for (Opening o : arches) {
         if (!chance(a2bothOpen(areaOf, o) ? 0.6 : 0.3)) {
            continue;
         }
         int extra = between(1, 2);
         for (int i = 1; i <= extra; i++) {
            int x = o.x + o.ax * i;
            int y = o.y + o.ay * i;
            if (x <= 0 || y <= 0 || x >= width - 1 || y >= height - 1 || !widen(label, o, x, y)) {
               break;
            }
            map[y][x] = BODEN;
         }
      }
   }

   private static boolean a2bothOpen(Area[] areaOf, Opening o) {
      return areaOf[o.a] == null && areaOf[o.b] == null;
   }

   private boolean widen(int[][] label, Opening o, int x, int y) {
      if (map[y][x] != WAND) {
         return false;
      }
      // Quer zur Wand muss beiderseits Boden derselben zwei Flächen liegen.
      int sideA = label[y - o.ax][x - o.ay];
      int sideB = label[y + o.ax][x + o.ay];
      if (sideA != o.a || sideB != o.b) {
         return false;
      }
      for (int dy = -1; dy <= 1; dy++) {
         for (int dx = -1; dx <= 1; dx++) {
            if (map[y + dy][x + dx] == TÜR) {
               return false;
            }
         }
      }
      // Dahinter muss die Wand weitergehen, sonst bliebe ein Wandstummel.
      return map[y + o.ay][x + o.ax] == WAND;
   }
}
