package Spiel.model.Entities;

import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.MainModel;
import Spiel.model.RGB;
import Spiel.model.Room;
import java.util.ArrayList;
import java.util.List;

/**
 * Boss einer fünften Ebene. Er bleibt in seiner Halle, kündigt jeden Angriff
 * auf den bedrohten Kacheln an und wird ab halbem Leben schneller und härter.
 */
public class Boss extends Monster {

   private static final long serialVersionUID = 1L;
   public static final int COIN_DROPS = 5;

   public enum Kind {
      KERKERMEISTER("Kerkermeister", 90, 6, 150),
      KNOCHENKOENIGIN("Knochenkönigin", 110, 6, 300),
      WAECHTER("Gefallener Wächter", 140, 7, 500);

      public final String title;
      final int hp, dmg, xp;

      Kind(String title, int hp, int dmg, int xp) {
         this.title = title;
         this.hp = hp;
         this.dmg = dmg;
         this.xp = xp;
      }
   }

   public enum Attack {
      NONE, MELEE, SLAM, CHAINS, VOLLEY, SUMMON, CHARGE, SHOCKWAVE
   }

   /** Bosskämpfe sollen dauern; der Schaden bleibt davon unberührt. */
   private static final double HP_FACTOR = 2.5;
   private static final int LAST_BOSS_FLOOR = 15;
   private static final int[][] SIDES = {{0, -1}, {-1, 0}, {0, 1}, {1, 0}};

   private final Kind kind;
   private final int left, top, right, bottom;
   private final ArrayList<int[]> tiles = new ArrayList<>();
   private final ArrayList<NPC> minions = new ArrayList<>();
   private Attack attack = Attack.NONE;
   private double windup, windupTotal, pause = 1000, swing;
   private int turn, ring;
   private boolean awake;
   private boolean enraged;

   public static boolean isBossFloor(int level) {
      return level > 0 && level % 5 == 0;
   }

   public static Kind kindFor(int level) {
      return Kind.values()[Math.max(0, level / 5 - 1) % Kind.values().length];
   }

   /** Durchlauf im Endlosmodus, 0 = erster. */
   public static int tierFor(int level) {
      return Math.max(0, level / 5 - 1) / Kind.values().length;
   }

   public Boss(MainModel main, Room room, int x, int y) {
      super(0, 0, kindFor(main.getCurrentDungeonLevel()).hp,
              kindFor(main.getCurrentDungeonLevel()).dmg,
              kindFor(main.getCurrentDungeonLevel()).title, 'B', main);
      kind = kindFor(main.getCurrentDungeonLevel());
      int tier = tierFor(main.getCurrentDungeonLevel());
      left = room.getX1() + 1;
      top = room.getY1() + 1;
      right = room.getX1() + room.getBreite() - 1;
      bottom = room.getY1() + room.getHoehe() - 1;
      // Bosse behalten ihre eigene, steilere Skalierung.
      double floorFactor = 1 + 0.2 * main.getCurrentDungeonLevel();
      initMaxHp((int) ((int) (kind.hp * floorFactor) * (1 + 0.6 * tier) * HP_FACTOR));
      setDmg((int) ((int) (kind.dmg * floorFactor) * (1 + 0.35 * tier)));
      setDefence(2);
      setXp(kind.xp * (1 + tier));
      if (tier > 0) {
         setName(getName() + " " + (tier + 1));
      }
      setstartposition(x, y, 1, 1);
      setRoom(room);
      room.getEntities().add(this);
   }

   public Kind getKind() {
      return kind;
   }

   /** Kampf läuft: die Lebensleiste wird gezeigt. */
   public boolean isAwake() {
      return awake;
   }

   public boolean isEnraged() {
      return enraged;
   }

   public Attack getAttack() {
      return attack;
   }

   public boolean inArena(int x, int y) {
      return x >= left && x <= right && y >= top && y <= bottom;
   }

   @Override
   protected boolean canEnterTile(int x, int y) {
      return inArena(x, y) && super.canEnterTile(x, y);
   }

   @Override
   int stepMillis() {
      return enraged ? 300 : 390;
   }

   /** Bosse lassen sich nicht zurückstoßen. */
   @Override
   void stagger(int dx, int dy, boolean crit, int millis) {
   }

   @Override
   public float getWindupProgress() {
      return windup <= 0 ? 0f : (float) Math.max(0.01, 1 - windup / windupTotal);
   }

   @Override
   public List<int[]> getTelegraphTiles() {
      return windup <= 0 ? new ArrayList<int[]>() : new ArrayList<>(tiles);
   }

   @Override
   void think(MonsterBrain b, Player pl, double ms) {
      int size = getFIELDSIZE();
      int x = getX() / size;
      int y = getY() / size;
      int px = (pl.getMovex() != 0 ? pl.getTargetx() : pl.getX()) / size;
      int py = (pl.getMovey() != 0 ? pl.getTargety() : pl.getY()) / size;
      swing = Math.max(0, swing - ms);
      if (!awake) {
         if (!inArena(px, py) && getHp() >= getMaxHp()) {
            setWalking(false);
            return;
         }
         awake = true;
         getMain().notifyObserver(Spiel.View.Observer.sounds.boss);
         say(x, y, getName() + "!", RGB.RED);
      }
      if (!enraged && getHp() * 2 <= getMaxHp()) {
         enraged = true;
         pause = Math.min(pause, 500);
         say(x, y, "Phase 2!", RGB.YELLOW);
      }
      if (getMovex() != 0 || getMovey() != 0) {
         setWalking(attack == Attack.NONE);
         return;
      }
      b.dashMillis = 0;
      if (windup > 0) {
         setWalking(false);
         windup -= ms;
         if (windup <= 0) {
            windup = 0;
            release(b, pl, x, y, px, py);
         }
         return;
      }
      pause -= ms;
      int dist = Math.abs(px - x) + Math.abs(py - y);
      if (pause <= 0 && inArena(px, py)) {
         setWalking(false);
         face(px - x, py - y);
         prepare(x, y, px, py);
         return;
      }
      if (dist > 1 && inArena(px, py)) {
         b.seenX = px;
         b.seenY = py;
         chase(b, x, y, px, py);
      } else {
         setWalking(false);
         face(px - x, py - y);
      }
   }

   /** Nächsten Angriff wählen und seine Gefahrenkacheln festlegen. */
   private void prepare(int x, int y, int px, int py) {
      int dx = px - x;
      int dy = py - y;
      int dist = Math.abs(dx) + Math.abs(dy);
      int step = turn++;
      if (dist == 1 && step % 3 == 2) {
         start(Attack.MELEE, 500);
         add(px, py);
      } else if (kind == Kind.KERKERMEISTER) {
         if (Math.max(Math.abs(dx), Math.abs(dy)) <= 2 && step % 2 == 0) {
            start(Attack.SLAM, 1000);
            square(x, y, enraged ? 2 : 1);
         } else {
            start(Attack.CHAINS, 900);
            chains(x, y, dx, dy);
         }
      } else if (kind == Kind.KNOCHENKOENIGIN) {
         if (step % 3 == 0 && livingMinions() < (enraged ? 5 : 3)) {
            start(Attack.SUMMON, 1100);
            summonTiles(x, y);
         } else {
            start(Attack.VOLLEY, 850);
            volleyTiles(px, py);
         }
      } else if (((dx == 0 || dy == 0) && dist >= 2) || (dist >= 5 && step % 2 == 0)) {
         boolean horizontal = Math.abs(dx) >= Math.abs(dy);
         start(Attack.CHARGE, 900);
         lane(x, y, horizontal ? Integer.signum(dx) : 0,
                 horizontal ? 0 : Integer.signum(dy), 8);
      } else {
         ring = 1;
         start(Attack.SHOCKWAVE, 800);
         ring(x, y, ring);
      }
   }

   private void start(Attack next, double millis) {
      attack = next;
      windupTotal = enraged ? millis * 0.75 : millis;
      windup = windupTotal;
      tiles.clear();
      getMain().notifyObserver(Spiel.View.Observer.sounds.windup);
   }

   private void release(MonsterBrain b, Player pl, int x, int y, int px, int py) {
      swing = 300;
      boolean hit = false;
      for (int[] t : tiles) {
         hit |= t[0] == px && t[1] == py;
      }
      if (attack == Attack.VOLLEY) {
         for (int[] t : tiles) {
            getMain().getTempEntities().add(
                    new Arrow(x, y, t[0], t[1], getDmg(), getLevel(), getMain()));
         }
      } else if (attack == Attack.SUMMON) {
         summon();
      } else {
         if (attack != Attack.MELEE) {
            for (int[] t : tiles) {
               say(t[0], t[1], "*", attack == Attack.CHAINS ? RGB.CYAN : RGB.YELLOW);
            }
         }
         if (hit) {
            strikeHero(pl, attack == Attack.MELEE ? 1.0 : 1.4);
         }
         if (attack == Attack.CHARGE) {
            dash(b, x, y, px, py);
         }
         if (attack == Attack.SHOCKWAVE && ring < (enraged ? 4 : 3)) {
            ring++;
            start(Attack.SHOCKWAVE, 500);
            ring(x, y, ring);
            return;
         }
      }
      attack = Attack.NONE;
      pause = enraged ? 900 : 1500;
   }

   /** Ein Gleitschritt über die freie Bahn, vor dem Helden endend. */
   private void dash(MonsterBrain b, int x, int y, int px, int py) {
      int tx = x;
      int ty = y;
      for (int[] t : tiles) {
         if ((t[0] == px && t[1] == py) || !canEnterTile(t[0], t[1])) {
            break;
         }
         tx = t[0];
         ty = t[1];
      }
      if (tx != x || ty != y) {
         b.dashMillis = 60;
         glide(x, y, tx, ty);
      }
   }

   private boolean add(int x, int y) {
      if (!inMap(x, y) || getMain().map[y][x] == '*' || getMain().map[y][x] == 'D') {
         return false;
      }
      tiles.add(new int[]{x, y});
      return true;
   }

   private void square(int x, int y, int radius) {
      for (int dy = -radius; dy <= radius; dy++) {
         for (int dx = -radius; dx <= radius; dx++) {
            if (dx != 0 || dy != 0) {
               add(x + dx, y + dy);
            }
         }
      }
   }

   private void ring(int x, int y, int radius) {
      for (int dy = -radius; dy <= radius; dy++) {
         for (int dx = -radius; dx <= radius; dx++) {
            if (Math.max(Math.abs(dx), Math.abs(dy)) == radius) {
               add(x + dx, y + dy);
            }
         }
      }
   }

   private void lane(int x, int y, int sx, int sy, int length) {
      if (sx == 0 && sy == 0) {
         return;
      }
      int n = 1;
      while (n <= length && add(x + sx * n, y + sy * n)) {
         n++;
      }
   }

   /** Ketten zum Helden; in Phase 2 in alle Richtungen. */
   private void chains(int x, int y, int dx, int dy) {
      if (enraged) {
         for (int[] side : SIDES) {
            lane(x, y, side[0], side[1], 8);
         }
         for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
               lane(x, y, sx, sy, 6);
            }
         }
         return;
      }
      int length = Math.max(Math.abs(dx), Math.abs(dy));
      // Gerade Linie auf den Helden zu, darüber hinaus verlängert.
      for (int n = 1; n <= 8 && length > 0; n++) {
         if (!add(x + (int) Math.round(dx * n / (double) length),
                 y + (int) Math.round(dy * n / (double) length))) {
            break;
         }
      }
   }

   private void volleyTiles(int px, int py) {
      add(px, py);
      for (int[] side : SIDES) {
         add(px + side[0], py + side[1]);
      }
      if (enraged) {
         for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
               add(px + sx, py + sy);
            }
         }
      }
   }

   private void summonTiles(int x, int y) {
      int wanted = enraged ? 3 : 2;
      for (int radius = 2; radius <= 4 && tiles.size() < wanted; radius++) {
         for (int[] side : SIDES) {
            int tx = x + side[0] * radius;
            int ty = y + side[1] * radius;
            if (tiles.size() < wanted && canEnterTile(tx, ty)) {
               add(tx, ty);
            }
         }
      }
   }

   private void summon() {
      for (int[] t : tiles) {
         if (canEnterTile(t[0], t[1])) {
            Skelett minion = new Skelett(t[0], t[1], 1, 1, getMain());
            minion.setRoom(getRoom());
            getRoom().getEntities().add(minion);
            minions.add(minion);
            getMain().getTempEntities().add(minion);
         }
      }
   }

   private int livingMinions() {
      int n = 0;
      for (NPC m : minions) {
         if (m.getHp() > 0) {
            n++;
         }
      }
      return n;
   }

   private void say(int x, int y, String text, RGB color) {
      getMain().effects.add(new Effect(x, y, getMain(), text, color,
              text.length() > 1 ? 1500 : 300));
   }

   @Override
   public boolean isAttacking() {
      return windup > 0 || swing > 0;
   }

   @Override
   protected void dropLoot() {
      MainModel main = getMain();
      main.countBossDefeated();
      int x = getX() / getFIELDSIZE();
      int y = getY() / getFIELDSIZE();
      for (int i = 0; i < COIN_DROPS; i++) {
         main.getTempEntities().add(new Coin(x, y, main));
      }
      main.getTempEntities().add(new Heart(x, y, main));
      say(x, y, getName() + " besiegt!", RGB.GREEN);
      if (main.getCurrentDungeonLevel() == LAST_BOSS_FLOOR) {
         main.setVictoryPending(true);
      }
   }
}
