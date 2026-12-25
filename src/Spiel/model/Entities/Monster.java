/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.model.Terrain;
import Spiel.model.FloorCurve;
import Spiel.View.Observer;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Knight;
import Spiel.model.Entities.monsterpack.Ork;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;
import Spiel.model.MainModel;
import Spiel.model.PathFinder;
import Spiel.model.RGB;
import Spiel.model.UtilFunctions;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 *
 * @author lpfannschmidt
 */
public abstract class Monster extends NPC implements Attackble {

   /** Wert der bisherigen Standard-UID, damit alte Spielstände laden. */
   private static final long serialVersionUID = 1774803525205969254L;

   private static final int SIGHT_TILES = 10;
   private static final int ELITE_ITEM_PERCENT = 40;
   public static final int ELITE_COIN_DROPS = 3;
   private static final int[][] SIDES = {{0, -1}, {-1, 0}, {0, 1}, {1, 0}};

   // attackdelay/walkdelay bleiben nur wegen des Speicherformats erhalten.
   private double attackdelay = 0;
   private double walkdelay = 0;
   private double statmultiplier = 0.2;
   private int xp;
   private int monsterlvl;
   private transient MonsterBrain brain;
   private transient boolean telegraphed;
   /** Volle Lebenspunkte; 0 in Spielständen vor den Zwischenbossen. */
   private int maxHp;
   /** Eigenschaft eines Zwischenbosses; {@code null} = gewöhnliches Monster. */
   private Trait trait;
   /** Der Held hat diesen Boss schon gesehen (Karte). */
   private boolean seen;

   /** Zufällige Eigenschaft eines Zwischenbosses. */
   public enum Trait {
      SCHNELL("schnell"), VAMPIRISCH("vampirisch"), EXPLOSIV("explosiv"),
      GEPANZERT("gepanzert");

      public final String label;

      Trait(String label) {
         this.label = label;
      }
   }

   /**
    *
    * @param x
    * @param y
    * @param hp
    * @param dmg
    * @param name
    * @param icon
    * @param main
    */
   public Monster(int x, int y, int hp, int dmg, String name, char icon, MainModel main) {
      super(x, y, icon, main);
      //Monster werden stärker desto Tiefer im Dungeon sie erstellt werden
      monsterlvl = main.getCurrentDungeonLevel();
      setHp(FloorCurve.hp(hp, monsterlvl));
      setDmg(FloorCurve.damage(dmg, monsterlvl));
      setName(name);
      maxHp = getHp();
   }

   /** Macht aus dem Monster den Zwischenboss des Levels. */
   public void makeElite(Trait t) {
      makeElite(t, getHp() * 3, (int) Math.ceil(getDmg() * 1.4));
   }

   /** Wie oben, aber mit den Werten der Ebene (siehe {@link FloorCurve}). */
   public void makeElite(Trait t, int hp, int dmg) {
      trait = t;
      maxHp = hp;
      setHp(maxHp);
      setDmg(dmg);
      setXp(getXp() * 4);
      if (t == Trait.GEPANZERT) {
         setDefence(2 + monsterlvl * 2);
      }
      setName(getName() + " (" + t.label + ")");
   }

   public boolean isElite() {
      return trait != null;
   }

   public Trait getTrait() {
      return trait;
   }

   public int getMaxHp() {
      return Math.max(maxHp, getHp());
   }

   void initMaxHp(int hp) {
      maxHp = hp;
      setHp(hp);
   }

   public boolean isSeen() {
      return seen;
   }

   @Override
   public void attack(NPC d) {
      int before = d.getHp();
      boolean reaches = UtilFunctions.distance(this, d) <= reach();
      super.attack(d);
      if (reaches && d instanceof Player) {
         ((Player) d).retaliate(this);
      }
      if (trait == Trait.VAMPIRISCH && d.getHp() < before) {
         setHp(Math.min(getMaxHp(), getHp() + (before - d.getHp()) * 2));
      }
   }

   @Override
   protected void dropLoot() {
      if (trait == null) {
         super.dropLoot();
         return;
      }
      MainModel main = getMain();
      main.countMiniBossDefeated();
      int x = getX() / getFIELDSIZE();
      int y = getY() / getFIELDSIZE();
      for (int i = 0; i < ELITE_COIN_DROPS; i++) {
         main.getTempEntities().add(new Coin(x, y, main));
      }
      Player pl = main.getPlayer();
      if (pl != null && UtilFunctions.gambler(ELITE_ITEM_PERCENT)) {
         Item item = new ChestFactory(main).randomItem();
         if (item != null) {
            ChestFactory.grant(pl, item);
            main.effects.add(new Effect(x, y, main, item.getName() + " gefunden",
                    RGB.GREEN, 3000));
         }
      }
      if (trait == Trait.EXPLOSIV) {
         main.getTempEntities().add(new Explosion(x, y, getDmg(), getLevel(), main));
      }
   }

   @Override
   public void doLogic(long delta) {
      super.doLogic(delta);
      Player pl = getMain().getPlayer();
      MonsterBrain b = brain();
      if (pl == null || pl.getHp() < 1 || getHp() < 1 || isRemovethis()) {
         b.windup = 0;
         setWalking(false);
         return;
      }
      double ms = Math.max(0L, delta) / 1e6;
      b.cooldown = Math.max(0, b.cooldown - ms);
      b.swing = Math.max(0, b.swing - ms);
      b.guardDown = Math.max(0, b.guardDown - ms);
      b.blockChain = Math.max(0, b.blockChain - ms);
      if (b.blockChain == 0) {
         b.blockedHits = 0;
      }
      if (!seen && (trait != null || this instanceof Boss)) {
         int size = getFIELDSIZE();
         int x = getX() / size;
         int y = getY() / size;
         int px = pl.getX() / size;
         int py = pl.getY() / size;
         seen = Math.abs(px - x) <= SIGHT_TILES && Math.abs(py - y) <= SIGHT_TILES
                 && PathFinder.hasSightLine(getMain().map, x, y, px, py);
      }
      think(b, pl, ms);
      setAttacking(b.windup > 0 || b.swing > 0);
   }

   void think(MonsterBrain b, Player pl, double ms) {
      int size = getFIELDSIZE();
      int x = getX() / size;
      int y = getY() / size;
      // Während eines Schritts zählt bereits die Zielkachel des Helden.
      int px = (pl.getMovex() != 0 ? pl.getTargetx() : pl.getX()) / size;
      int py = (pl.getMovey() != 0 ? pl.getTargety() : pl.getY()) / size;

      b.staggerImmune = Math.max(0, b.staggerImmune - ms);
      b.turnLock = Math.max(0, b.turnLock - ms);
      if (b.stagger > 0) {
         b.stagger -= ms;
         setWalking(false);
         return;
      }
      if (b.charging) {
         setWalking(false);
         if (getMovex() == 0 && getMovey() == 0) {
            b.charging = false;
            b.dashMillis = 0;
            if (Math.abs(px - x) + Math.abs(py - y) == 1) {
               strikeHero(pl, 1.5);
            }
         }
         return;
      }
      if (b.windup > 0) {
         setWalking(false);
         b.windup -= ms;
         if (b.windup <= 0) {
            b.windup = 0;
            release(b, pl, x, y, px, py);
         }
         return;
      }

      int dx = px - x;
      int dy = py - y;
      // Kurz nach der Ankunft bemerkt niemand den Helden von selbst.
      if (!getMain().isArrivalGrace() && dx * dx + dy * dy <= SIGHT_TILES * SIGHT_TILES
              && PathFinder.hasSightLine(getMain().map, x, y, px, py)) {
         if (b.seenX < 0) {
            b.reaction = b.between(0, 250);
         }
         b.seenX = px;
         b.seenY = py;
      }
      if (b.seenX < 0) {
         setWalking(false);
         return;
      }
      if (b.reaction > 0) {
         b.reaction -= ms;
         if (b.reaction > 0) {
            setWalking(false);
            return;
         }
      }
      if (getMovex() != 0 || getMovey() != 0) {
         setWalking(true);
         return;
      }

      int dist = Math.abs(dx) + Math.abs(dy);
      if (this instanceof Troll) {
         if (Math.max(Math.abs(dx), Math.abs(dy)) <= 1) {
            setWalking(false);
            face(dx, dy);
            if (b.cooldown <= 0) {
               windUp(b, MonsterBrain.SLAM, 900, x, y);
            }
            return;
         }
      } else if (dist == 1) {
         if (this instanceof Skelett && b.cooldown > 0 && retreat(x, y, px, py)) {
            return;
         }
         setWalking(false);
         turn(dx, dy);
         b.claimX = x;
         b.claimY = y;
         if (b.cooldown <= 0) {
            windUp(b, MonsterBrain.MELEE, MonsterBrain.WINDUP_MS, px, py);
         }
         return;
      }
      if (this instanceof Skelett && dist < 3 && retreat(x, y, px, py)) {
         return;
      }
      if (this instanceof Ork && monsterlvl >= FloorCurve.ORK_CHARGE_FLOOR
              && b.cooldown <= 0 && (dx == 0 || dy == 0)
              && dist >= 3 && dist <= 5 && clearLane(x, y, px, py)) {
         setWalking(false);
         face(dx, dy);
         windUp(b, MonsterBrain.CHARGE, 650, px, py);
         return;
      }
      if (this instanceof EvilMonk && b.cooldown <= 0 && dist >= 2 && dist <= 6
              && PathFinder.hasSightLine(getMain().map, x, y, px, py)) {
         setWalking(false);
         face(dx, dy);
         windUp(b, MonsterBrain.CAST, 900, px, py);
         return;
      }
      if (tryRangedAttack(pl, x, y, px, py)) {
         setWalking(false);
         return;
      }
      chase(b, x, y, px, py);
   }

   private void windUp(MonsterBrain b, int kind, double millis, int tx, int ty) {
      b.kind = kind;
      b.windup = millis;
      b.windupTotal = millis;
      b.strikeX = tx;
      b.strikeY = ty;
      getMain().notifyObserver(Observer.sounds.windup);
   }

   /** Ende des Ausholens: der angekündigte Angriff findet statt. */
   private void release(MonsterBrain b, Player pl, int x, int y, int px, int py) {
      b.swing = MonsterBrain.SWING_MS;
      b.cooldown = b.between(800, 1100) * (trait == Trait.SCHNELL ? 0.7 : 1);
      if (b.kind == MonsterBrain.MELEE) {
         if (this instanceof Knight) {
            // Der Schild ist nach dem Hieb unten; danach bleibt kurz Deckung.
            b.guardDown = MonsterBrain.GUARD_DOWN_MS;
            b.cooldown = b.between(1500, 1800) * (trait == Trait.SCHNELL ? 0.8 : 1);
         }
         if (px == b.strikeX && py == b.strikeY) {
            attack(pl);
         }
      } else if (b.kind == MonsterBrain.SHOT) {
         b.cooldown = b.between(1500, 1800);
         b.swing = 400;
         getMain().getTempEntities().add(
                 new Arrow(x, y, b.strikeX, b.strikeY, getDmg(), getLevel(), getMain()));
      } else if (b.kind == MonsterBrain.CHARGE) {
         b.cooldown = b.between(2200, 2800);
         int sx = Integer.signum(b.strikeX - x);
         int sy = Integer.signum(b.strikeY - y);
         int n = 0;
         while (n < 5 && canEnterTile(x + sx * (n + 1), y + sy * (n + 1))) {
            n++;
         }
         b.charging = true;
         b.dashMillis = 70;
         if (n > 0) {
            glide(x, y, x + sx * n, y + sy * n);
         }
      } else {
         b.cooldown = b.between(1800, 2400);
         for (int[] tile : area(b, x, y)) {
            getMain().effects.add(new Effect(tile[0], tile[1], getMain(), "*",
                    b.kind == MonsterBrain.SLAM ? RGB.YELLOW : RGB.CYAN, 300));
            if (tile[0] == px && tile[1] == py) {
               strikeHero(pl, 1.5);
            }
         }
      }
   }

   void strikeHero(Player pl, double factor) {
      int base = getDmg();
      setDmg((int) Math.round(base * factor));
      telegraphed = true;
      attack(pl);
      telegraphed = false;
      setDmg(base);
   }

   /** Angekündigte Flächen treffen unabhängig von der Entfernung. */
   @Override
   double reach() {
      return telegraphed ? Double.MAX_VALUE : super.reach();
   }

   /** Vom Angriff bedrohte Kacheln, {@code x/y} = eigene Kachel. */
   private List<int[]> area(MonsterBrain b, int x, int y) {
      List<int[]> tiles = new ArrayList<>();
      if (b.kind == MonsterBrain.SLAM) {
         for (int oy = -1; oy <= 1; oy++) {
            for (int ox = -1; ox <= 1; ox++) {
               if (ox != 0 || oy != 0) {
                  addTile(tiles, x + ox, y + oy);
               }
            }
         }
      } else if (b.kind == MonsterBrain.CAST) {
         addTile(tiles, b.strikeX, b.strikeY);
         for (int[] side : SIDES) {
            addTile(tiles, b.strikeX + side[0], b.strikeY + side[1]);
         }
      } else if (b.kind == MonsterBrain.CHARGE) {
         int sx = Integer.signum(b.strikeX - x);
         int sy = Integer.signum(b.strikeY - y);
         int n = 1;
         while (n <= 5 && addTile(tiles, x + sx * n, y + sy * n)) {
            n++;
         }
      } else {
         addTile(tiles, b.strikeX, b.strikeY);
      }
      return tiles;
   }

   private boolean addTile(List<int[]> tiles, int x, int y) {
      if (!inMap(x, y) || getMain().map[y][x] == '*' || getMain().map[y][x] == 'D') {
         return false;
      }
      tiles.add(new int[]{x, y});
      return true;
   }

   /** Angekündigte Gefahrenkacheln {x, y}; leer, wenn nicht ausgeholt wird. */
   public List<int[]> getTelegraphTiles() {
      MonsterBrain b = brain;
      if (b == null || b.windup <= 0) {
         return new ArrayList<>();
      }
      return area(b, getX() / getFIELDSIZE(), getY() / getFIELDSIZE());
   }

   private boolean clearLane(int x, int y, int px, int py) {
      int sx = Integer.signum(px - x);
      int sy = Integer.signum(py - y);
      for (int tx = x + sx, ty = y + sy; tx != px || ty != py; tx += sx, ty += sy) {
         if (!canEnterTile(tx, ty)) {
            return false;
         }
      }
      return true;
   }

   /** Ein Schritt vom Helden weg; {@code false}, wenn in die Enge getrieben. */
   private boolean retreat(int x, int y, int px, int py) {
      int now = Math.abs(px - x) + Math.abs(py - y);
      for (int[] side : SIDES) {
         int tx = x + side[0];
         int ty = y + side[1];
         if (Math.abs(px - tx) + Math.abs(py - ty) > now && canEnterTile(tx, ty)) {
            face(side[0], side[1]);
            setWalking(true);
            return true;
         }
      }
      return false;
   }

   /** Ritter drehen sich träge: so lässt sich ihr Schild umgehen. */
   private void turn(int dx, int dy) {
      if (!(this instanceof Knight)) {
         face(dx, dy);
         return;
      }
      MonsterBrain b = brain();
      if (b.turnLock > 0) {
         return;
      }
      MainModel.Richtung before = getOrientierung();
      face(dx, dy);
      if (getOrientierung() != before) {
         b.turnLock = 900;
      }
   }

   /** Ritter ohne Deckung: beim Ausholen, nach dem Hieb oder im Taumeln. */
   public boolean isGuardOpen() {
      if (!(this instanceof Knight)) {
         return false;
      }
      MonsterBrain b = brain();
      return b.stagger > 0 || b.windup > 0 || b.guardDown > 0;
   }

   /** @return {@code true}, wenn dieser geblockte Treffer die Deckung bricht */
   boolean registerBlock() {
      MonsterBrain b = brain();
      b.blockChain = MonsterBrain.BLOCK_CHAIN_MS;
      if (++b.blockedHits < MonsterBrain.GUARD_BREAK_HITS) {
         return false;
      }
      breakGuard();
      return true;
   }

   /** Der Ritter taumelt: ohne Schild und ohne Angriff. */
   void breakGuard() {
      MonsterBrain b = brain();
      b.blockedHits = 0;
      b.stagger = MonsterBrain.GUARD_BROKEN_MS;
      b.windup = 0;
      b.swing = 0;
      b.cooldown = Math.max(b.cooldown, 300);
   }

   /** Schild des Ritters: Treffer von vorn ({@code dx/dy} zum Angreifer). */
   boolean blocks(int dx, int dy) {
      if (!(this instanceof Knight) || isGuardOpen()) {
         return false;
      }
      switch (getOrientierung()) {
         case LEFT:
            return dx < 0 && -dx >= Math.abs(dy);
         case RIGHT:
            return dx > 0 && dx >= Math.abs(dy);
         case UP:
            return dy < 0 && -dy >= Math.abs(dx);
         default:
            return dy > 0 && dy >= Math.abs(dx);
      }
   }

   /**
    * Rückstoß und kurzes Taumeln, unterbricht das Ausholen. Ritter und Trolle
    * sind zu schwer und wanken nur bei kritischen Treffern.
    */
   void stagger(int dx, int dy, boolean crit, int millis) {
      MonsterBrain b = brain();
      boolean heavy = this instanceof Knight || this instanceof Troll || trait != null;
      if (!crit && (heavy || b.staggerImmune > 0)) {
         return;
      }
      b.stagger = millis;
      b.staggerImmune = millis + 900;
      b.windup = 0;
      b.swing = 0;
      b.charging = false;
      b.cooldown = Math.max(b.cooldown, 300);
      int size = getFIELDSIZE();
      int x = getX() / size;
      int y = getY() / size;
      if (!heavy && getMovex() == 0 && getMovey() == 0 && canEnterTile(x + dx, y + dy)) {
         b.dashMillis = 90;
         glide(x, y, x + dx, y + dy);
      }
   }

   public boolean isStaggered() {
      MonsterBrain b = brain;
      return b != null && b.stagger > 0;
   }

   /** Wer angegriffen wird, bemerkt den Angreifer. */
   void notice(Player pl) {
      brain().seenX = pl.getX() / getFIELDSIZE();
      brain().seenY = pl.getY() / getFIELDSIZE();
   }

   /** Fernkämpfer schießen hier; {@code true} = stehen bleiben. */
   protected boolean tryRangedAttack(Player pl, int x, int y, int px, int py) {
      return false;
   }

   protected void shootWhenReady(int px, int py) {
      MonsterBrain b = brain();
      if (b.cooldown > 0) {
         return;
      }
      face(px - getX() / getFIELDSIZE(), py - getY() / getFIELDSIZE());
      windUp(b, MonsterBrain.SHOT, 450, px, py);
   }

   @Override
   protected boolean canEnterTile(int tileX, int tileY) {
      return !Terrain.avoidedByMonsters(getMain().terrainAt(tileX, tileY))
              && super.canEnterTile(tileX, tileY);
   }

   void chase(MonsterBrain b, int x, int y, int px, int py) {
      char[][] map = getMain().map;
      boolean[][] occupied = new boolean[map.length][map[0].length];
      boolean[][] blocked = new boolean[map.length][map[0].length];
      int[][] penalty = new int[map.length][map[0].length];
      int size = getFIELDSIZE();
      for (NPC e : getMain().getEntities()) {
         if (e == this || e.isRemovethis()) {
            continue;
         }
         if (e instanceof Coin || e instanceof Heart || e instanceof Key) {
            blocked[e.getY() / size][e.getX() / size] = true;
         } else if (e instanceof Monster) {
            int ox = (e.getMovex() != 0 ? e.getTargetx() : e.getX()) / size;
            int oy = (e.getMovey() != 0 ? e.getTargety() : e.getY()) / size;
            occupied[oy][ox] = true;
            MonsterBrain other = ((Monster) e).brain;
            if (other != null && other.claimX >= 0) {
               penalty[other.claimY][other.claimX] = 6;
            }
         }
      }

      for (int ty = 0; ty < map.length; ty++) {
         for (int tx = 0; tx < map[ty].length; tx++) {
            if (Terrain.avoidedByMonsters(getMain().terrainAt(tx, ty))) {
               blocked[ty][tx] = true;
            }
         }
      }

      // Ziel: ein Platz neben dem Helden, sonst die zuletzt gesehene Kachel.
      boolean inSight = b.seenX == px && b.seenY == py;
      List<int[]> goals = new ArrayList<>();
      if (inSight) {
         for (int[] side : SIDES) {
            int gx = px + side[0];
            int gy = py + side[1];
            if (inMap(gx, gy) && (map[gy][gx] == ' ' || occupied[gy][gx])
                    && !blocked[gy][gx]) {
               goals.add(new int[]{gx, gy});
               if (occupied[gy][gx]) {
                  penalty[gy][gx] = 8;
               }
            }
         }
      } else if (x != b.seenX || y != b.seenY) {
         goals.add(new int[]{b.seenX, b.seenY});
      }
      if (inMap(px, py)) {
         blocked[py][px] = true;
      }

      int[] route = PathFinder.route(map, occupied, blocked, penalty, x, y, goals);
      if (route == null) {
         if (!inSight) {
            b.seenX = -1;
         }
         b.claimX = -1;
         setWalking(false);
         return;
      }
      b.claimX = route[2];
      b.claimY = route[3];
      face(route[0], route[1]);
      setWalking(canEnterTile(x + route[0], y + route[1]));
   }

   void face(int dx, int dy) {
      if (Math.abs(dx) >= Math.abs(dy) && dx != 0) {
         setOrientierung(dx < 0 ? MainModel.Richtung.LEFT : MainModel.Richtung.RIGHT);
      } else if (dy != 0) {
         setOrientierung(dy < 0 ? MainModel.Richtung.UP : MainModel.Richtung.DOWN);
      }
   }

   /**
    * Millisekunden pro Kachel; der Held braucht 200. Bewusst hier statt in den
    * Unterklassen, deren Standard-UIDs sich sonst ändern würden.
    */
   int stepMillis() {
      int millis = baseStepMillis();
      return trait == Trait.SCHNELL ? millis * 13 / 20 : millis;
   }

   private int baseStepMillis() {
      if (this instanceof EvilMonk) {
         return 260;
      }
      if (this instanceof Ork) {
         return 290;
      }
      if (this instanceof Skelett) {
         return 340;
      }
      if (this instanceof Troll) {
         return 360;
      }
      return 320;
   }

   /** Eigene Bewegung: Teilpixel werden gesammelt, damit die Framerate egal ist. */
   @Override
   public void move() {
      MonsterBrain b = brain();
      int size = getFIELDSIZE();
      if (isWalking() && getMovex() == 0 && getMovey() == 0) {
         int[] front = fieldinFront(1);
         if (canEnterTile(front[0], front[1])) {
            getMain().map[getY() / size][getX() / size] = ' ';
            int dx = front[0] * size - getX();
            int dy = front[1] * size - getY();
            setTargetx(getX() + dx);
            setTargety(getY() + dy);
            setMovex(dx);
            setMovey(dy);
            getMain().map[front[1]][front[0]] = getIcon();
         }
      }
      if (getMovex() == 0 && getMovey() == 0) {
         b.stepPixels = 0;
         if (!b.charging) {
            b.dashMillis = 0;
         }
         return;
      }
      b.stepPixels += size * (getMain().getDelta() / 1e6)
              / (b.dashMillis > 0 ? b.dashMillis
                      : stepMillis() * (targetTerrain() == Terrain.WATER ? 1.6 : 1));
      int pixels = (int) (b.stepPixels + 1e-6);
      b.stepPixels -= pixels;
      if (getMovex() != 0) {
         int left = getTargetx() - getX();
         if (Math.abs(left) <= pixels) {
            setX(getTargetx());
            setMovex(0);
         } else {
            setX(getX() + Integer.signum(left) * pixels);
         }
      } else {
         int left = getTargety() - getY();
         if (Math.abs(left) <= pixels) {
            setY(getTargety());
            setMovey(0);
         } else {
            setY(getY() + Integer.signum(left) * pixels);
         }
      }
   }

   /** 0 = holt nicht aus, sonst Fortschritt bis zum Schlag (bis 1). */
   public float getWindupProgress() {
      MonsterBrain b = brain;
      if (b == null || b.windup <= 0) {
         return 0f;
      }
      return (float) Math.max(0.01, 1 - b.windup / b.windupTotal);
   }

   /** Macht Reaktionszeit und Angriffstakt reproduzierbar (Tests). */
   public void seedAi(long seed) {
      brain().seed(new Random(seed));
   }

   MonsterBrain brain() {
      if (brain == null) {
         brain = new MonsterBrain();
      }
      return brain;
   }

   /**
    *
    * @return
    */
   public int getXp() {
      return xp;
   }

   /**
    *
    * @param xp
    */
   public void setXp(int xp) {
      this.xp = xp;
   }

   @Override
   public void setHit(boolean t) {
      super.setHit(t);
      // Wer getroffen wird, bemerkt den Angreifer auch ohne Blick.
      Player pl = getMain().getPlayer();
      if (t && pl != null) {
         brain().seenX = pl.getX() / getFIELDSIZE();
         brain().seenY = pl.getY() / getFIELDSIZE();
      }
      getMain().notifyObserver(Observer.sounds.enemyhit);
   }

   /**
    *
    * @return
    */
   public int getMonsterlvl() {
      return monsterlvl;
   }

   /**
    *
    * @param monsterlvl
    */
   public void setMonsterlvl(int monsterlvl) {
      this.monsterlvl = monsterlvl;
   }

    @Override
    public int getLevel() {
        return getMonsterlvl();
    }


}
