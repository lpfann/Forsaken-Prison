package Spiel.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Grundrisse aller Gebiete außer dem Kerker. Räume liegen in einem 3x3-Raster
 * von Sektoren, damit es immer genug Platz für Treppe, Händler und Beute gibt.
 */
final class BiomeLayout {

   private static final char WAND = '*';
   private static final char BODEN = ' ';
   private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   private static final int SECTORS = 3;

   private final char[][] map;
   private final List<DungeonLayout.Area> areas;
   private final int width;
   private final int height;
   private final Random random;

   private BiomeLayout(DungeonLayout layout, Random random) {
      this.map = layout.map;
      this.areas = layout.areas;
      this.height = map.length;
      this.width = map[0].length;
      this.random = random;
   }

   static void build(DungeonLayout layout, Biome biome, boolean boss, Random random) {
      BiomeLayout b = new BiomeLayout(layout, random);
      switch (biome) {
         case HOEHLEN:
            b.cave();
            break;
         case KATAKOMBEN:
            b.maze();
            break;
         case HALLEN:
            b.halls();
            break;
         case GARTEN:
            b.clearings();
            break;
         case SCHMIEDE:
            b.workshops();
            break;
         default:
            b.crypt();
      }
      if (boss) {
         b.bossHall(layout);
      }
      b.connect();
   }

   private int between(int min, int max) {
      return max <= min ? min : min + random.nextInt(max - min + 1);
   }

   private void set(int x, int y, char c) {
      if (x > 0 && y > 0 && x < width - 1 && y < height - 1) {
         map[y][x] = c;
      }
   }

   private void fill(int x0, int y0, int x1, int y1, char c) {
      for (int y = y0; y <= y1; y++) {
         for (int x = x0; x <= x1; x++) {
            set(x, y, c);
         }
      }
   }

   /** @return {x0, y0, x1, y1} des Sektors, eine Wandkachel Abstand zum nächsten */
   private int[] sector(int i, int j) {
      return new int[]{1 + i * (width - 1) / SECTORS, 1 + j * (height - 1) / SECTORS,
         (i + 1) * (width - 1) / SECTORS - 1, (j + 1) * (height - 1) / SECTORS - 1};
   }

   private void sectorAreas() {
      for (int j = 0; j < SECTORS; j++) {
         for (int i = 0; i < SECTORS; i++) {
            int[] s = sector(i, j);
            area(s[0], s[1], s[2], s[3], "SECTOR");
         }
      }
   }

   private DungeonLayout.Area area(int x0, int y0, int x1, int y1, String shape) {
      DungeonLayout.Area a = new DungeonLayout.Area(x0, y0, x1, y1);
      a.shape = shape;
      areas.add(a);
      return a;
   }

   // ------------------------------------------------------------ Höhlen

   /** Zellulärer Automat: organische Kavernen. */
   private void cave() {
      for (int y = 1; y < height - 1; y++) {
         for (int x = 1; x < width - 1; x++) {
            map[y][x] = random.nextDouble() < 0.42 ? WAND : BODEN;
         }
      }
      for (int round = 0; round < 4; round++) {
         char[][] next = new char[height][];
         for (int y = 0; y < height; y++) {
            next[y] = map[y].clone();
         }
         for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
               int walls = 0;
               for (int dy = -1; dy <= 1; dy++) {
                  for (int dx = -1; dx <= 1; dx++) {
                     walls += map[y + dy][x + dx] == WAND ? 1 : 0;
                  }
               }
               next[y][x] = walls >= 5 ? WAND : BODEN;
            }
         }
         for (int y = 0; y < height; y++) {
            map[y] = next[y];
         }
      }
      sectorAreas();
      // Je Sektor mindestens eine kleine Grotte für Objekte.
      for (DungeonLayout.Area a : areas) {
         int cx = between(a.x0 + 2, a.x1 - 2);
         int cy = between(a.y0 + 2, a.y1 - 2);
         fill(cx - 2, cy - 1, cx + 2, cy + 1, BODEN);
         fill(cx - 1, cy - 2, cx + 1, cy + 2, BODEN);
      }
   }

   // ------------------------------------------------------------ Katakomben

   /** Enges Labyrinth mit wenigen Sackgassen und kleinen Gruftkammern. */
   private void maze() {
      int cols = (width - 1) / 2;
      int rows = (height - 1) / 2;
      boolean[] seen = new boolean[cols * rows];
      int[] stack = new int[cols * rows];
      int top = 0;
      stack[0] = random.nextInt(cols * rows);
      seen[stack[0]] = true;
      set(1 + 2 * (stack[0] % cols), 1 + 2 * (stack[0] / cols), BODEN);
      while (top >= 0) {
         int cx = stack[top] % cols;
         int cy = stack[top] / cols;
         List<int[]> free = new ArrayList<>();
         for (int[] d : DIRS) {
            int x = cx + d[0];
            int y = cy + d[1];
            if (x >= 0 && y >= 0 && x < cols && y < rows && !seen[y * cols + x]) {
               free.add(d);
            }
         }
         if (free.isEmpty()) {
            top--;
            continue;
         }
         int[] d = free.get(random.nextInt(free.size()));
         set(1 + 2 * cx + d[0], 1 + 2 * cy + d[1], BODEN);
         set(1 + 2 * (cx + d[0]), 1 + 2 * (cy + d[1]), BODEN);
         int next = (cy + d[1]) * cols + cx + d[0];
         seen[next] = true;
         stack[++top] = next;
      }
      // Sackgassen überwiegend öffnen, damit man Monstern ausweichen kann.
      for (int y = 1; y < height - 1; y += 2) {
         for (int x = 1; x < width - 1; x += 2) {
            List<int[]> walls = new ArrayList<>();
            int open = 0;
            for (int[] d : DIRS) {
               if (map[y + d[1]][x + d[0]] == BODEN) {
                  open++;
               } else if (x + 2 * d[0] > 0 && x + 2 * d[0] < width - 1
                       && y + 2 * d[1] > 0 && y + 2 * d[1] < height - 1) {
                  walls.add(d);
               }
            }
            if (open == 1 && !walls.isEmpty() && random.nextDouble() < 0.6) {
               int[] d = walls.get(random.nextInt(walls.size()));
               set(x + d[0], y + d[1], BODEN);
            }
         }
      }
      sectorAreas();
      for (DungeonLayout.Area a : areas) {
         int x = between(a.x0, a.x1 - 4);
         int y = between(a.y0, a.y1 - 4);
         x = Math.max(1, x % 2 == 0 ? x - 1 : x);
         y = Math.max(1, y % 2 == 0 ? y - 1 : y);
         fill(x, y, x + 4, y + 4, BODEN);
      }
   }

   // ------------------------------------------------------------ Hallen

   /** Weite Säulenhallen mit breiten Durchbrüchen. */
   private void halls() {
      for (int j = 0; j < SECTORS; j++) {
         for (int i = 0; i < SECTORS; i++) {
            int[] s = sector(i, j);
            fill(s[0], s[1], s[2], s[3], BODEN);
            // Ecken abschrägen.
            fill(s[0], s[1], s[0] + 1, s[1], WAND);
            fill(s[0], s[1] + 1, s[0], s[1] + 1, WAND);
            fill(s[2] - 1, s[1], s[2], s[1], WAND);
            fill(s[2], s[1] + 1, s[2], s[1] + 1, WAND);
            fill(s[0], s[3], s[0] + 1, s[3], WAND);
            fill(s[0], s[3] - 1, s[0], s[3] - 1, WAND);
            fill(s[2] - 1, s[3], s[2], s[3], WAND);
            fill(s[2], s[3] - 1, s[2], s[3] - 1, WAND);
            area(s[0], s[1], s[2], s[3], "PILLARS");
            for (int y = s[1] + 2; y <= s[3] - 2; y += 3) {
               for (int x = s[0] + 2; x <= s[2] - 2; x += 3) {
                  set(x, y, WAND);
               }
            }
            if (i + 1 < SECTORS) {
               int y = between(s[1] + 2, s[3] - 4);
               fill(s[2] + 1, y, s[2] + 1, y + 2, BODEN);
            }
            if (j + 1 < SECTORS) {
               int x = between(s[0] + 2, s[2] - 4);
               fill(x, s[3] + 1, x + 2, s[3] + 1, BODEN);
            }
         }
      }
   }

   // ------------------------------------------------------------ Garten

   /** Runde, ausgefranste Lichtungen, verbunden durch gewundene Pfade. */
   private void clearings() {
      int[][] centres = new int[SECTORS * SECTORS][];
      for (int j = 0; j < SECTORS; j++) {
         for (int i = 0; i < SECTORS; i++) {
            int[] s = sector(i, j);
            int cx = (s[0] + s[2]) / 2 + between(-1, 1);
            int cy = (s[1] + s[3]) / 2 + between(-1, 1);
            int r = between(3, 4);
            for (int y = s[1]; y <= s[3]; y++) {
               for (int x = s[0]; x <= s[2]; x++) {
                  if (Math.hypot(x - cx, y - cy) <= r + random.nextDouble() * 1.6) {
                     set(x, y, BODEN);
                  }
               }
            }
            area(s[0], s[1], s[2], s[3], "CLEARING");
            centres[j * SECTORS + i] = new int[]{cx, cy};
         }
      }
      for (int k = 0; k < centres.length; k++) {
         if (k % SECTORS + 1 < SECTORS) {
            path(centres[k], centres[k + 1]);
         }
         if (k + SECTORS < centres.length && random.nextDouble() < 0.75) {
            path(centres[k], centres[k + SECTORS]);
         }
      }
   }

   private void path(int[] from, int[] to) {
      int x = from[0];
      int y = from[1];
      while (x != to[0] || y != to[1]) {
         boolean horizontal = y == to[1] || (x != to[0] && random.nextBoolean());
         if (random.nextDouble() < 0.2) {
            int side = random.nextBoolean() ? 1 : -1;
            if (horizontal) {
               y = Math.max(1, Math.min(height - 3, y + side));
            } else {
               x = Math.max(1, Math.min(width - 3, x + side));
            }
         } else if (horizontal) {
            x += Integer.signum(to[0] - x);
         } else {
            y += Integer.signum(to[1] - y);
         }
         fill(x, y, x + 1, y + 1, BODEN);
      }
   }

   // ------------------------------------------------------------ Schmiede

   /** Rechteckige Werkstätten, verbunden durch breite Gänge mit Knick. */
   private void workshops() {
      int[][] centres = new int[SECTORS * SECTORS][];
      for (int j = 0; j < SECTORS; j++) {
         for (int i = 0; i < SECTORS; i++) {
            int[] s = sector(i, j);
            int w = between(6, s[2] - s[0] + 1);
            int h = between(6, s[3] - s[1] + 1);
            int x = between(s[0], s[2] - w + 1);
            int y = between(s[1], s[3] - h + 1);
            fill(x, y, x + w - 1, y + h - 1, BODEN);
            area(x, y, x + w - 1, y + h - 1, "WORKSHOP");
            centres[j * SECTORS + i] = new int[]{x + w / 2, y + h / 2};
         }
      }
      for (int k = 0; k < centres.length; k++) {
         if (k % SECTORS + 1 < SECTORS) {
            elbow(centres[k], centres[k + 1]);
         }
         if (k + SECTORS < centres.length && random.nextDouble() < 0.7) {
            elbow(centres[k], centres[k + SECTORS]);
         }
      }
   }

   private void elbow(int[] a, int[] b) {
      fill(Math.min(a[0], b[0]), a[1], Math.max(a[0], b[0]) + 1, a[1] + 1, BODEN);
      fill(b[0], Math.min(a[1], b[1]), b[0] + 1, Math.max(a[1], b[1]) + 1, BODEN);
   }

   // ------------------------------------------------------------ Eisgruft

   /** Streng symmetrische Achteck-Grüfte mit schmalen, geraden Gängen. */
   private void crypt() {
      for (int j = 0; j < SECTORS; j++) {
         for (int i = 0; i < SECTORS; i++) {
            int[] s = sector(i, j);
            int cx = (s[0] + s[2]) / 2;
            int cy = (s[1] + s[3]) / 2;
            int r = 4;
            int cut = between(r + 2, r + 3);
            for (int y = -r; y <= r; y++) {
               for (int x = -r; x <= r; x++) {
                  if (Math.abs(x) + Math.abs(y) <= cut) {
                     set(cx + x, cy + y, BODEN);
                  }
               }
            }
            area(cx - r, cy - r, cx + r, cy + r, "OCTAGON");
            if (i + 1 < SECTORS) {
               int[] next = sector(i + 1, j);
               fill(cx, cy, (next[0] + next[2]) / 2, cy, BODEN);
            }
            if (j + 1 < SECTORS) {
               int[] next = sector(i, j + 1);
               fill(cx, cy, cx, (next[1] + next[3]) / 2, BODEN);
            }
         }
      }
   }

   // ------------------------------------------------------------ Gemeinsam

   /** Bosshalle in einer oberen Ecke, wie im Kerker. */
   private void bossHall(DungeonLayout layout) {
      boolean left = random.nextBoolean();
      int x0 = left ? 1 : width - 1 - DungeonLayout.HALL_WIDTH;
      int x1 = x0 + DungeonLayout.HALL_WIDTH - 1;
      int y1 = DungeonLayout.HALL_HEIGHT;
      fill(x0 - 1, 1, x1 + 1, y1 + 1, WAND);
      fill(x0, 1, x1, y1, BODEN);
      List<DungeonLayout.Area> old = new ArrayList<>(areas);
      areas.clear();
      for (DungeonLayout.Area a : old) {
         if (a.x1 < x0 - 1 || a.x0 > x1 + 1 || a.y0 > y1 + 1) {
            areas.add(a);
         } else if (a.y1 - (y1 + 2) >= 3) {
            // Den Teil unter oder neben der Halle behalten, wenn er groß genug ist.
            area(a.x0, y1 + 2, a.x1, a.y1, a.shape);
         } else if (left && a.x1 - (x1 + 2) >= 3) {
            area(x1 + 2, a.y0, a.x1, a.y1, a.shape);
         } else if (!left && x0 - 2 - a.x0 >= 3) {
            area(a.x0, a.y0, x0 - 2, a.y1, a.shape);
         }
      }
      layout.bossArea = area(x0, 1, x1, y1, "BOSS");
   }

   /** Alle Flächen an die größte anschließen; winzige Taschen zumauern. */
   private void connect() {
      while (true) {
         int[] label = new int[width * height];
         Arrays.fill(label, -1);
         List<List<Integer>> regions = new ArrayList<>();
         for (int start = 0; start < label.length; start++) {
            if (map[start / width][start % width] == WAND || label[start] >= 0) {
               continue;
            }
            List<Integer> region = new ArrayList<>();
            region.add(start);
            label[start] = regions.size();
            for (int head = 0; head < region.size(); head++) {
               for (int[] d : DIRS) {
                  int x = region.get(head) % width + d[0];
                  int y = region.get(head) / width + d[1];
                  if (map[y][x] != WAND && label[y * width + x] < 0) {
                     label[y * width + x] = regions.size();
                     region.add(y * width + x);
                  }
               }
            }
            regions.add(region);
         }
         if (regions.size() <= 1) {
            return;
         }
         List<Integer> largest = Collections.max(regions, new Comparator<List<Integer>>() {
            @Override
            public int compare(List<Integer> a, List<Integer> b) {
               return a.size() - b.size();
            }
         });
         for (List<Integer> region : regions) {
            if (region == largest) {
               continue;
            }
            if (region.size() < 8) {
               for (int t : region) {
                  map[t / width][t % width] = WAND;
               }
            } else {
               tunnel(region, label, label[largest.get(0)]);
               break;
            }
         }
      }
   }

   private void tunnel(List<Integer> region, int[] label, int target) {
      int[] from = new int[width * height];
      Arrays.fill(from, -1);
      int[] queue = new int[width * height];
      int tail = 0;
      for (int t : region) {
         from[t] = t;
         queue[tail++] = t;
      }
      for (int head = 0; head < tail; head++) {
         int cur = queue[head];
         if (label[cur] == target) {
            for (int t = cur; from[t] != t; t = from[t]) {
               map[t / width][t % width] = BODEN;
            }
            return;
         }
         for (int[] d : DIRS) {
            int x = cur % width + d[0];
            int y = cur / width + d[1];
            if (x > 0 && y > 0 && x < width - 1 && y < height - 1 && from[y * width + x] < 0) {
               from[y * width + x] = cur;
               queue[tail++] = y * width + x;
            }
         }
      }
   }
}
