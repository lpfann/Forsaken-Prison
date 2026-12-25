package Spiel.model;

/*
 * To change this template, choose Tools | Templates and open the template in
 * the editor.
 */
import Spiel.model.Entities.Boss;
import Spiel.model.Entities.Chest;
import Spiel.model.Entities.ChestFactory;
import Spiel.model.Entities.Door;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Merchant;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.MonsterFactory;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Stairs;
import Spiel.model.Entities.monsterpack.Skelett;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/**
 * Klasse zur Dungeon Generierung.
 * @author Lukas P.
 */
public class DungeonGenerator implements Serializable {

   /** Mindestanteil am weitesten Weg zur Treppe bzw. am längsten Umweg. */
   private static final double START_SHARE = 0.75;
   private static final double KEY_SHARE = 0.9;
   /** Gepinnt auf den impliziten Wert von 1.11.1, damit alte Spielstände laden. */
   private static final long serialVersionUID = -4090967503601374543L;
   /** Eine Truhe je Level, gelegentlich eine zweite. */
   private static final double SECOND_CHEST_CHANCE = 0.35;
   /** Kein Monster innerhalb dieses Abstands (Kacheln) um den Startplatz. */
   private static final int SAFE_DISTANCE = 8;
   /** Weiter sieht kein Monster: bis hier auch keine Sichtlinie zum Start. */
   private static final int MONSTER_SIGHT = 10;

   private char[][] map;
   private LinkedList rooms;
   private LinkedList<Room> dungeonTree = new LinkedList<>();
   private LinkedList<Room> roomswithDoors = new LinkedList<>();
   private LinkedList<Door> doorEntities = new LinkedList<>();
   final static char WAND = '*';
   final static char TÜR = 'D';
   private Room level;
   private MainModel main;
   private LinkedList entitiesinLevel = new LinkedList<>();
   private Stairs stairs;
   private Key key;
   private int width;
   private int height;
   /** Neu; alte Spielstände bekommen {@code null} (Kerker ohne Gefahren). */
   private Biome biome;
   private char[][] terrain;
   private transient double hazardClock;
   private transient Random random;
   private transient Room bossRoom;
   private transient List<String> roomShapes;
   private transient int startx;
   private transient int starty;

   /**
    *
    * @param w Breite des Dungeons
    * @param h Höhe des Dungeons
    * @param main Main-Model
    */
   public DungeonGenerator(int w, int h, MainModel main) {
      this(w, h, main, new Random());
   }

   /**
    * Wie oben, aber mit vorgegebenem Zufall für reproduzierbare Level.
    * @param w Breite des Dungeons
    * @param h Höhe des Dungeons
    * @param main Main-Model
    * @param random Zufallsquelle
    */
   public DungeonGenerator(int w, int h, MainModel main, Random random) {
      this(w, h, main, random, Biome.forFloor(main.getCurrentDungeonLevel()));
   }

   /** Wie oben, aber mit vorgegebenem Gebiet. */
   public DungeonGenerator(int w, int h, MainModel main, Random random, Biome biome) {
      this.biome = biome;
      this.main = main;
      this.width=w;
      this.height=h;
      this.random = random;
      this.roomShapes = new ArrayList<>();

      generate();
      rooms = dungeonTree;

   }

   /**
    * Alle erstellten Objekte in Liste einfügen. Die Positionen werden so
    * gewählt, dass Treppe, Schlüssel und Truhen nie den Weg versperren.
    * Erwartet, dass das Main-Model bereits diese Karte verwendet.
    */
   public void addEntities() {
      entitiesinLevel.addAll(doorEntities);
      boolean[][] blocked = new boolean[height][width];
      Room stairRoom = generateStairsAndKey(blocked);
      entitiesinLevel.add(stairs);
      entitiesinLevel.add(key);
      chooseStart(stairRoom, blocked);
      if (getBiome() != Biome.KERKER) {
         placeKeyOnDetour(stairRoom, blocked);
      }
      if (bossRoom != null) {
         placeBoss(blocked);
      }
      List<Chest> chests = placeChests(blocked);
      // Vor den Monstern, damit seine Kachel für sie belegt ist.
      entitiesinLevel.add(placeMerchant(blocked));
      List<Monster> monsters = placeMonsters();
      makeMiniBoss(monsters);
      distributeRewards(monsters);
      entitiesinLevel.addAll(monsters);
      entitiesinLevel.addAll(chests);
      placeHazards(blocked);
   }

   /**
    * Verteilt XP und Münzen der Ebene (siehe {@link FloorCurve}) auf die
    * Monster: wenige Gegner geben je Stück entsprechend mehr.
    */
   private void distributeRewards(List<Monster> monsters) {
      int level = main.getCurrentDungeonLevel();
      int total = FloorCurve.xpReward(level);
      double drops = 0;
      int pool = total;
      for (Object o : entitiesinLevel) {
         if (o instanceof Boss) {
            // Der Boss behält seine XP, die Begleiter bekommen mindestens ein Drittel.
            pool = Math.max(total - ((Boss) o).getXp(), total / 3);
            drops += Boss.COIN_DROPS;
         }
      }
      double base = 0;
      for (Monster m : monsters) {
         base += m.getXp();
         drops += m.getTrait() != null ? Monster.ELITE_COIN_DROPS
                 : Spiel.model.Entities.NPC.COIN_DROP_CHANCE;
      }
      // Laufend gerundet, damit die Summe genau aufgeht.
      double sum = 0;
      int given = 0;
      for (Monster m : monsters) {
         sum += m.getXp();
         int upTo = (int) Math.round(pool * sum / base);
         m.setXp(upTo - given);
         given = upTo;
      }
      main.setCoinValue(drops > 0 ? FloorCurve.coinReward(level) / drops : 0);
   }

   /**
    * Gefahren in Flecken über die Räume streuen. Jede Kachel muss den Ring-Test
    * bestehen, so bleibt jeder Weg auch ohne Betreten einer Gefahr offen.
    * Objekte, Figuren, ihre Nachbarn und der Startplatz bleiben frei.
    */
   private void placeHazards(boolean[][] objects) {
      terrain = new char[height][width];
      for (char[] row : terrain) {
         Arrays.fill(row, Terrain.NONE);
      }
      if (biome.getHazard() == Terrain.NONE) {
         return;
      }
      boolean[][] taken = new boolean[height][];
      for (int y = 0; y < height; y++) {
         taken[y] = objects[y].clone();
      }
      boolean[][] used = new boolean[height][width];
      for (Object o : entitiesinLevel) {
         Spiel.model.Entities.NPC e = (Spiel.model.Entities.NPC) o;
         used[e.getY() / e.getFIELDSIZE()][e.getX() / e.getFIELDSIZE()] = true;
      }
      List<int[]> seeds = new ArrayList<>();
      for (Room room : dungeonTree) {
         if (room != bossRoom) {
            seeds.addAll(safeTiles(room, taken));
         }
      }
      Collections.shuffle(seeds, random);
      int wanted = (int) Math.round(seeds.size() * biome.getCoverage()
              * FloorCurve.hazardDensity(main.getCurrentDungeonLevel()));
      int patch = biome.getHazard() == Terrain.SPIKE || biome.getHazard() == Terrain.RUNE ? 3 : 12;
      int placed = 0;
      for (int i = 0; i < seeds.size() && placed < wanted; i++) {
         int x = seeds.get(i)[0];
         int y = seeds.get(i)[1];
         int size = 1 + random.nextInt(patch);
         for (int step = size * 3; step > 0 && size > 0 && placed < wanted; step--) {
            if (hazardFits(x, y, taken, used, objects)) {
               terrain[y][x] = biome.getHazard();
               taken[y][x] = true;
               placed++;
               size--;
            }
            int[] d = {random.nextBoolean() ? 1 : -1, random.nextBoolean() ? 1 : 0};
            int nx = x + (d[1] == 1 ? d[0] : 0);
            int ny = y + (d[1] == 0 ? d[0] : 0);
            if (nx > 0 && ny > 0 && nx < width - 1 && ny < height - 1) {
               x = nx;
               y = ny;
            }
         }
      }
   }

   private boolean hazardFits(int x, int y, boolean[][] taken, boolean[][] used,
                              boolean[][] objects) {
      return map[y][x] == ' ' && !taken[y][x] && !used[y][x] && !nextToDoor(x, y)
              && !nextToObject(x, y, objects) && !isPassage(x, y)
              && !isPassage(x - 1, y) && !isPassage(x + 1, y)
              && !isPassage(x, y - 1) && !isPassage(x, y + 1)
              && (startx <= 0 || Math.max(Math.abs(x - startx), Math.abs(y - starty)) > 3)
              && keepsConnected(x, y, taken);
   }

   /** @return Gebiet der Ebene */
   public Biome getBiome() {
      return biome == null ? Biome.KERKER : biome;
   }

   /** @return Gefahr auf der Kachel, {@link Terrain#NONE} ohne */
   public char terrainAt(int x, int y) {
      return terrain == null || y < 0 || y >= terrain.length || x < 0 || x >= terrain[y].length
              ? Terrain.NONE : terrain[y][x];
   }

   public void tickHazards(double millis) {
      hazardClock += millis;
   }

   public double getHazardClock() {
      return hazardClock;
   }

   /** Boss in die Hallenmitte, seine Truhe an den entferntesten Platz. */
   private void placeBoss(boolean[][] blocked) {
      int cx = bossRoom.getX1() + bossRoom.getBreite() / 2;
      int cy = bossRoom.getY1() + bossRoom.getHoehe() / 2;
      int[] centre = null;
      for (int[] t : safeTiles(bossRoom, blocked)) {
         if (centre == null || Math.abs(t[0] - cx) + Math.abs(t[1] - cy)
                 < Math.abs(centre[0] - cx) + Math.abs(centre[1] - cy)) {
            centre = t;
         }
      }
      if (centre == null) {
         centre = anyFloorTile(blocked);
      }
      entitiesinLevel.add(new Boss(main, bossRoom, centre[0], centre[1]));
      blocked[centre[1]][centre[0]] = true;

      int[] corner = null;
      int best = -1;
      for (int[] t : safeTiles(bossRoom, blocked)) {
         if (nextToObject(t[0], t[1], blocked)) {
            continue;
         }
         int score = wallNeighbours(t[0], t[1]) * 100
                 + Math.abs(t[0] - centre[0]) + Math.abs(t[1] - centre[1]);
         if (score > best) {
            best = score;
            corner = t;
         }
      }
      if (corner == null) {
         corner = anyFloorTile(blocked);
      }
      entitiesinLevel.add(new ChestFactory(main).createBossChest(bossRoom,
              corner[0], corner[1], random));
      blocked[corner[1]][corner[0]] = true;
      // Der Boss läuft weiter und versperrt keinen Weg.
      blocked[centre[1]][centre[0]] = false;
   }

   /** Genau ein Monster je Level wird zum Zwischenboss. */
   private void makeMiniBoss(List<Monster> monsters) {
      if (monsters.isEmpty()) {
         return;
      }
      Monster monster = monsters.get(random.nextInt(monsters.size()));
      Monster.Trait[] traits = Monster.Trait.values();
      Monster.Trait trait = traits[random.nextInt(traits.length)];
      int level = main.getCurrentDungeonLevel();
      // Pfeile heilen den Schützen nicht.
      if (trait == Monster.Trait.VAMPIRISCH && monster instanceof Skelett) {
         trait = Monster.Trait.SCHNELL;
      }
      monster.makeElite(trait, FloorCurve.miniBossHp(level), FloorCurve.miniBossDamage(level));
   }

   /**
    * Setzt den Spieler auf den für dieses Level gewählten Startplatz.
    * @param player der Spieler
    */
   public void placePlayer(Player player) {
      if (startx > 0 && main.map[starty][startx] == ' ') {
         player.setstartposition(startx, starty, 1, 1);
      } else {
         player.setstartposition(1, 1, width - 2, height - 2);
      }
   }

   /**
    * Treppe und Schlüssel erstellen
    * @return Raum der Treppe
    */
   private Room generateStairsAndKey(boolean[][] blocked) {
      List<Room> shuffled = shuffledRooms();
      Room stairRoom = null;
      int[] stairTile = null;
      if (bossRoom != null) {
         Collections.swap(shuffled, 0, shuffled.indexOf(bossRoom));
      }
      for (Room room : shuffled) {
         List<int[]> tiles = safeTiles(room, blocked);
         if (!tiles.isEmpty()) {
            stairRoom = room;
            stairTile = tiles.get(random.nextInt(tiles.size()));
            break;
         }
      }
      if (stairTile == null) {
         stairTile = anyFloorTile(blocked);
      }
      stairs = new Stairs(stairTile[0], stairTile[1], 1, 1, main, entitiesinLevel);
      blocked[stairTile[1]][stairTile[0]] = true;

      int[] keyTile = null;
      for (Room room : shuffled) {
         List<int[]> tiles = safeTiles(room, blocked);
         if (room != stairRoom && room != bossRoom && !tiles.isEmpty()) {
            keyTile = tiles.get(random.nextInt(tiles.size()));
            break;
         }
      }
      if (keyTile == null) {
         keyTile = anyFloorTile(blocked);
      }
      key = new Key(keyTile[0], keyTile[1], 1, 1, main);
      return stairRoom;
   }

   /** Startplatz abseits der Treppe wählen (vor Truhen und Monstern). */
   private void chooseStart(Room stairRoom, boolean[][] blocked) {
      int[][] fromStairs = walkingDistance(stairs.getX() / stairs.getFIELDSIZE(),
              stairs.getY() / stairs.getFIELDSIZE());
      List<int[]> pool = new ArrayList<>();
      for (Room room : dungeonTree) {
         if (room != stairRoom) {
            for (int[] t : safeTiles(room, blocked)) {
               if (map[t[1]][t[0]] == ' ') {
                  pool.add(t);
               }
            }
         }
      }
      if (bossRoom != null) {
         // Auch der Boss in der Hallenmitte hält den Sicherheitsabstand.
         int cx = bossRoom.getX1() + bossRoom.getBreite() / 2;
         int cy = bossRoom.getY1() + bossRoom.getHoehe() / 2;
         List<int[]> away = new ArrayList<>();
         for (int[] t : pool) {
            if ((t[0] - cx) * (t[0] - cx) + (t[1] - cy) * (t[1] - cy)
                    > (SAFE_DISTANCE + 2) * (SAFE_DISTANCE + 2)) {
               away.add(t);
            }
         }
         if (!away.isEmpty()) {
            pool = away;
         }
      }
      // In den offeneren Gebieten liegt der Start weit von der Treppe.
      int farthest = 0;
      if (getBiome() != Biome.KERKER) {
         for (int[] t : pool) {
            farthest = Math.max(farthest, fromStairs[t[1]][t[0]]);
         }
      }
      for (int wanted = Math.max(24, (int) (farthest * START_SHARE)); wanted > 0; wanted -= 6) {
         List<int[]> far = new ArrayList<>();
         for (int[] t : pool) {
            if (fromStairs[t[1]][t[0]] >= wanted) {
               far.add(t);
            }
         }
         if (!far.isEmpty()) {
            pool = far;
            break;
         }
      }
      int[] start = pool.isEmpty() ? anyFloorTile(blocked) : pool.get(random.nextInt(pool.size()));
      startx = start[0];
      starty = start[1];
   }

   /**
    * Schlüssel so legen, dass der Umweg Start - Schlüssel - Treppe fast so
    * lang wie möglich wird. So ist kein Gebiet schneller durchquert als der
    * Kerker.
    */
   private void placeKeyOnDetour(Room stairRoom, boolean[][] blocked) {
      int[][] fromStairs = walkingDistance(stairs.getX() / stairs.getFIELDSIZE(),
              stairs.getY() / stairs.getFIELDSIZE());
      int[][] fromStart = walkingDistance(startx, starty);
      List<int[]> pool = new ArrayList<>();
      int longest = 0;
      for (Room room : dungeonTree) {
         if (room != stairRoom && room != bossRoom) {
            for (int[] t : safeTiles(room, blocked)) {
               if (fromStart[t[1]][t[0]] > 0 && fromStairs[t[1]][t[0]] > 0) {
                  pool.add(t);
                  longest = Math.max(longest, fromStart[t[1]][t[0]] + fromStairs[t[1]][t[0]]);
               }
            }
         }
      }
      List<int[]> far = new ArrayList<>();
      for (int[] t : pool) {
         if (fromStart[t[1]][t[0]] + fromStairs[t[1]][t[0]] >= longest * KEY_SHARE) {
            far.add(t);
         }
      }
      if (!far.isEmpty()) {
         int[] tile = far.get(random.nextInt(far.size()));
         key.setstartposition(tile[0], tile[1], 1, 1);
      }
   }

   /** Truhen nach Bodenfläche, bevorzugt in Zellen, Nischen und Ecken. */
   private List<Chest> placeChests(boolean[][] blocked) {
      int wanted = random.nextDouble() < SECOND_CHEST_CHANCE ? 2 : 1;
      List<Chest> chests = new ArrayList<>();
      ChestFactory factory = new ChestFactory(main);
      List<Room> shuffled = shuffledRooms();
      shuffled.remove(bossRoom);
      for (int round = 0; round < 3 && chests.size() < wanted; round++) {
         for (Room room : shuffled) {
            if (chests.size() >= wanted) {
               break;
            }
            List<int[]> tiles = new ArrayList<>();
            List<int[]> snug = new ArrayList<>();
            for (int[] t : safeTiles(room, blocked)) {
               if ((t[0] == startx && t[1] == starty) || nextToObject(t[0], t[1], blocked)) {
                  continue;
               }
               tiles.add(t);
               if (wallNeighbours(t[0], t[1]) >= 2) {
                  snug.add(t);
               }
            }
            if (!snug.isEmpty()) {
               tiles = snug;
            }
            if (!tiles.isEmpty()) {
               int[] t = tiles.get(random.nextInt(tiles.size()));
               chests.add(factory.createChest(room, t[0], t[1]));
               blocked[t[1]][t[0]] = true;
            }
         }
      }
      return chests;
   }

   /** Ein Händler je Level, auf einer Kachel, die keinen Weg trennt. */
   private Merchant placeMerchant(boolean[][] blocked) {
      List<int[]> tiles = new ArrayList<>();
      for (Room room : dungeonTree) {
         if (room == bossRoom) {
            continue;
         }
         for (int[] t : safeTiles(room, blocked)) {
            if (map[t[1]][t[0]] == ' ' && !(t[0] == startx && t[1] == starty)
                    && !nextToObject(t[0], t[1], blocked)) {
               tiles.add(t);
            }
         }
      }
      int[] t = tiles.isEmpty() ? anyFloorTile(blocked) : tiles.get(random.nextInt(tiles.size()));
      Merchant merchant = new Merchant(main, random);
      merchant.setstartposition(t[0], t[1], 1, 1);
      blocked[t[1]][t[0]] = true;
      return merchant;
   }

   /**
    * Monster gleichmäßig nach Fläche auf die Räume verteilen (Flure bleiben
    * frei), mit Sicherheitsabstand zum Startplatz.
    */
   private List<Monster> placeMonsters() {
      List<int[]> tiles = new ArrayList<>();
      List<Room> owners = new ArrayList<>();
      for (Room room : dungeonTree) {
         if (room == bossRoom) {
            continue;
         }
         for (int y = room.getY1() + 1; y < room.getY1() + room.getHoehe(); y++) {
            for (int x = room.getX1() + 1; x < room.getX1() + room.getBreite(); x++) {
               if (map[y][x] == ' ' && safeFromStart(x, y) && !nextToDoor(x, y)) {
                  tiles.add(new int[]{x, y, owners.size()});
                  owners.add(room);
               }
            }
         }
      }
      Collections.shuffle(tiles, random);
      List<FloorCurve.Kind> roster = FloorCurve.roster(
              main.getCurrentDungeonLevel(), getBiome(), random);
      int wanted = Math.min(roster.size(), tiles.size());
      MonsterFactory factory = new MonsterFactory(main);
      List<Monster> monsters = new ArrayList<>();
      for (int i = 0; i < wanted; i++) {
         int[] t = tiles.get(i);
         monsters.add(factory.createMonster(owners.get(t[2]), t[0], t[1], roster.get(i)));
      }
      return monsters;
   }

   private boolean safeFromStart(int x, int y) {
      int dx = x - startx;
      int dy = y - starty;
      int square = dx * dx + dy * dy;
      return square > SAFE_DISTANCE * SAFE_DISTANCE
              && (square > MONSTER_SIGHT * MONSTER_SIGHT
              || !PathFinder.hasSightLine(map, x, y, startx, starty));
   }

   private List<Room> shuffledRooms() {
      List<Room> shuffled = new ArrayList<>(dungeonTree);
      Collections.shuffle(shuffled, random);
      return shuffled;
   }

   private boolean passable(int x, int y, boolean[][] blocked) {
      return x >= 0 && y >= 0 && x < width && y < height && map[y][x] != WAND && !blocked[y][x];
   }

   /**
    * Ein Objekt auf dieser Kachel trennt keinen Weg: die freien Nachbarn
    * bleiben über den Ring der acht Umgebungskacheln verbunden.
    */
   private boolean keepsConnected(int x, int y, boolean[][] blocked) {
      final int[][] ring = {{0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}};
      boolean[] open = new boolean[8];
      for (int i = 0; i < 8; i++) {
         open[i] = passable(x + ring[i][0], y + ring[i][1], blocked);
      }
      // Zahl der Ring-Abschnitte mit direktem Nachbarn: höchstens einer.
      int groups = 0;
      for (int i = 0; i < 8; i += 2) {
         if (open[i] && !(open[(i + 6) % 8] && open[(i + 7) % 8])) {
            groups++;
         }
      }
      return groups <= 1;
   }

   /** Schmaler Durchgang: Wände gegenüber, Boden in Durchgangsrichtung. */
   private boolean isPassage(int x, int y) {
      if (x <= 0 || y <= 0 || x >= width - 1 || y >= height - 1 || map[y][x] == WAND) {
         return false;
      }
      return (map[y][x - 1] == WAND && map[y][x + 1] == WAND
              && map[y - 1][x] != WAND && map[y + 1][x] != WAND)
              || (map[y - 1][x] == WAND && map[y + 1][x] == WAND
              && map[y][x - 1] != WAND && map[y][x + 1] != WAND);
   }

   private boolean nextToDoor(int x, int y) {
      return map[y - 1][x] == TÜR || map[y + 1][x] == TÜR
              || map[y][x - 1] == TÜR || map[y][x + 1] == TÜR;
   }

   /** Freie Raumkacheln, die weder Türen noch Durchgänge zustellen. */
   private List<int[]> safeTiles(Room room, boolean[][] blocked) {
      List<int[]> tiles = new ArrayList<>();
      for (int y = room.getY1() + 1; y < room.getY1() + room.getHoehe(); y++) {
         for (int x = room.getX1() + 1; x < room.getX1() + room.getBreite(); x++) {
            if (map[y][x] == ' ' && !blocked[y][x] && !nextToDoor(x, y)
                    && !isPassage(x, y) && !isPassage(x - 1, y) && !isPassage(x + 1, y)
                    && !isPassage(x, y - 1) && !isPassage(x, y + 1)
                    && keepsConnected(x, y, blocked)) {
               tiles.add(new int[]{x, y});
            }
         }
      }
      return tiles;
   }

   /** Letzter Ausweg: irgendeine freie, möglichst nicht trennende Bodenkachel. */
   private int[] anyFloorTile(boolean[][] blocked) {
      int[] any = {1, 1};
      for (int y = 1; y < height - 1; y++) {
         for (int x = 1; x < width - 1; x++) {
            if (map[y][x] == ' ' && !blocked[y][x]) {
               any = new int[]{x, y};
               if (keepsConnected(x, y, blocked)) {
                  return any;
               }
            }
         }
      }
      return any;
   }

   private boolean nextToObject(int x, int y, boolean[][] blocked) {
      for (int dy = -1; dy <= 1; dy++) {
         for (int dx = -1; dx <= 1; dx++) {
            if (blocked[y + dy][x + dx]) {
               return true;
            }
         }
      }
      return false;
   }

   private int wallNeighbours(int x, int y) {
      return (map[y - 1][x] == WAND ? 1 : 0) + (map[y + 1][x] == WAND ? 1 : 0)
              + (map[y][x - 1] == WAND ? 1 : 0) + (map[y][x + 1] == WAND ? 1 : 0);
   }

   private int floorCount() {
      int n = 0;
      for (char[] row : map) {
         for (char c : row) {
            if (c != WAND && c != TÜR) {
               n++;
            }
         }
      }
      return n;
   }

   /** Schrittdistanzen; nur Wände blockieren. Unerreichbar = sehr groß. */
   private int[][] walkingDistance(int sx, int sy) {
      int[][] distance = new int[height][width];
      for (int[] row : distance) {
         Arrays.fill(row, Integer.MAX_VALUE);
      }
      int[] queue = new int[width * height];
      int head = 0;
      int tail = 0;
      distance[sy][sx] = 0;
      queue[tail++] = sy * width + sx;
      final int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
      while (head < tail) {
         int cx = queue[head] % width;
         int cy = queue[head++] / width;
         for (int[] d : directions) {
            int x = cx + d[0];
            int y = cy + d[1];
            if (x >= 0 && y >= 0 && x < width && y < height && map[y][x] != WAND
                    && distance[y][x] == Integer.MAX_VALUE) {
               distance[y][x] = distance[cy][cx] + 1;
               queue[tail++] = y * width + x;
            }
         }
      }
      return distance;
   }

   /**
    * Grundriss erzeugen und daraus Räume und Türen anlegen
    */
   private void generate() {
      DungeonLayout layout = new DungeonLayout(width, height,
              main.getCurrentDungeonLevel(), biome, random);
      map = layout.map;
      level = Room.leaf(0, 0, width - 1, height - 1, this);
      for (DungeonLayout.Area a : layout.areas) {
         dungeonTree.add(Room.leaf(a.x0 - 1, a.y0 - 1, a.x1 - a.x0 + 2, a.y1 - a.y0 + 2, this));
         roomShapes.add(a.shape);
         if (a == layout.bossArea) {
            bossRoom = dungeonTree.getLast();
         }
      }
      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            if (map[y][x] == TÜR) {
               Door door = new Door(x, y, this.main);
               doorEntities.add(door);
               door.setRoom(roomAt(x, y));
            }
         }
      }
   }

   private Room roomAt(int x, int y) {
      for (Room r : dungeonTree) {
         if (r.getX1() <= x && x <= r.getX1() + r.getBreite()
                 && r.getY1() <= y && y <= r.getY1() + r.getHoehe()) {
            return r;
         }
      }
      return null;
   }

   /**
    * @return Form je Raum in der Reihenfolge von {@link #getRooms()}; nach dem
    * Laden eines Spielstands leer.
    */
   public List<String> getRoomShapes() {
      return roomShapes == null ? Collections.<String>emptyList()
              : Collections.unmodifiableList(roomShapes);
   }

   /**
    *
    * @return Dungeon-Map
    */
   public char[][] getMap() {
      return map;
   }

   /**
    *
    * @return alle generierten Räume
    */
   public LinkedList getRooms() {
      return rooms;
   }

   /**
    *
    * @return alle Türen
    */
   public LinkedList getDoors() {
      return doorEntities;
   }




   /**
    *
    * @return Alle Räume als Baumstruktur
    */
   public LinkedList<Room> getTree() {
      return dungeonTree;
   }










   /**
    *
    * @return Alle generierten Spielobjekte
    */
   public LinkedList getEntitiesinLevel() {
      return entitiesinLevel;
   }

   /**
    *
    * @return Die Treppe ins nächste Level
    */
   void setStairs(Stairs stairs) {
      this.stairs = stairs;
   }

   public Stairs getStairs() {
      return stairs;
   }
}
