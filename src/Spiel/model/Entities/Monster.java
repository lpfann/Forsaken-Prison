/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.View.Observer;
import Spiel.model.Entities.monsterpack.EvilMonk;
import Spiel.model.Entities.monsterpack.Ork;
import Spiel.model.Entities.monsterpack.Skelett;
import Spiel.model.Entities.monsterpack.Troll;
import Spiel.model.MainModel;
import Spiel.model.PathFinder;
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
   private static final int[][] SIDES = {{0, -1}, {-1, 0}, {0, 1}, {1, 0}};

   // attackdelay/walkdelay bleiben nur wegen des Speicherformats erhalten.
   private double attackdelay = 0;
   private double walkdelay = 0;
   private double statmultiplier = 0.2;
   private int xp;
   private int monsterlvl;
   private transient MonsterBrain brain;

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
      setHp((int) (hp + (hp * monsterlvl * statmultiplier)));
      setDmg((int) (dmg + (dmg * monsterlvl * statmultiplier)));
      setName(name);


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
      think(b, pl, ms);
      setAttacking(b.windup > 0 || b.swing > 0);
   }

   private void think(MonsterBrain b, Player pl, double ms) {
      int size = getFIELDSIZE();
      int x = getX() / size;
      int y = getY() / size;
      // Während eines Schritts zählt bereits die Zielkachel des Helden.
      int px = (pl.getMovex() != 0 ? pl.getTargetx() : pl.getX()) / size;
      int py = (pl.getMovey() != 0 ? pl.getTargety() : pl.getY()) / size;

      if (b.windup > 0) {
         setWalking(false);
         b.windup -= ms;
         if (b.windup <= 0) {
            b.windup = 0;
            b.swing = MonsterBrain.SWING_MS;
            b.cooldown = b.between(800, 1100);
            if (px == b.strikeX && py == b.strikeY) {
               attack(pl);
            }
         }
         return;
      }

      int dx = px - x;
      int dy = py - y;
      if (dx * dx + dy * dy <= SIGHT_TILES * SIGHT_TILES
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

      if (Math.abs(dx) + Math.abs(dy) == 1) {
         setWalking(false);
         face(dx, dy);
         b.claimX = x;
         b.claimY = y;
         if (b.cooldown <= 0) {
            b.windup = MonsterBrain.WINDUP_MS;
            b.strikeX = px;
            b.strikeY = py;
         }
         return;
      }
      if (tryRangedAttack(pl, x, y, px, py)) {
         setWalking(false);
         return;
      }
      chase(b, x, y, px, py);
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
      int sx = getX() / getFIELDSIZE();
      int sy = getY() / getFIELDSIZE();
      face(px - sx, py - sy);
      b.cooldown = b.between(1500, 1800);
      b.swing = 400;
      getMain().getTempEntities().add(
              new Arrow(sx, sy, px, py, getDmg(), getLevel(), getMain()));
   }

   private void chase(MonsterBrain b, int x, int y, int px, int py) {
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

   private void face(int dx, int dy) {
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
   private int stepMillis() {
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
         return;
      }
      b.stepPixels += size * (getMain().getDelta() / 1e6) / stepMillis();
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
      return (float) Math.max(0.01, 1 - b.windup / MonsterBrain.WINDUP_MS);
   }

   /** Macht Reaktionszeit und Angriffstakt reproduzierbar (Tests). */
   public void seedAi(long seed) {
      brain().seed(new Random(seed));
   }

   private MonsterBrain brain() {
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
