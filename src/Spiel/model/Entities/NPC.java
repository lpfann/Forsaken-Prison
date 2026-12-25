/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.MainModel.Richtung;
import Spiel.model.Room;
import Spiel.model.UtilFunctions;
import Spiel.model.RGB;
import java.io.Serializable;
import java.util.LinkedList;
import java.util.ListIterator;
import java.util.Random;

/**
 * Superklasse für alle Spielobjekte
 * @author lukas
 */
public abstract class NPC implements Movable, Serializable {

   private static final long serialVersionUID = -8841593066230710934L;
   private static final int HEART_PERCENT = 12;
   private static final int COIN_PERCENT = 14;
   /** Wahrscheinlichkeit einer Münze je Monster (Herz geht vor). */
   public static final double COIN_DROP_CHANCE =
           (100 - HEART_PERCENT) * COIN_PERCENT / 10000.0;

   private int x;
   private int y;
   private char icon;
   private String name;
   private MainModel main;
   private Room room;
   private int animationCounter = 0;
   private int internalCounter = 0;
   private long delay;
   private long gametick = 0;
   private int dmg;
   private int hp;
   private int defence;
   private int movex = 0;
   private int movey = 0;
   private int targetx = 0;
   private int targety;
   private double walkspeed = 2e8;
   private boolean walking;
   private final int FIELDSIZE;
   private boolean hit = false;
   private Richtung orientierung = Richtung.DOWN;
   private boolean removethis = false;
   private boolean attacking = false;
   private int attackanim = 0;

   /** Bewegt von Kachel zu Kachel in gerader Linie und führt die Karte nach. */
   void glide(int fromX, int fromY, int toX, int toY) {
      main.map[fromY][fromX] = ' ';
      main.map[toY][toX] = icon;
      x = fromX * FIELDSIZE;
      y = fromY * FIELDSIZE;
      targetx = toX * FIELDSIZE;
      targety = toY * FIELDSIZE;
      movex = targetx - x;
      movey = targety - y;
   }

   /**
    * Konstrukor für abstrake Klasse NPC, wird von den Subklassen aufgerufen
    *
    * @param x X-Koord
    * @param y Y-Koord
    * @param icon Char Icon zur Identifizierung auf Map
    * @param main MainModel wird übergeben
    */
   /** Vielfaches der Schrittdauer (Wasser bremst). */
   double paceFactor() {
      return 1;
   }

   /** Gefahr auf der Zielkachel des laufenden Schritts. */
   char targetTerrain() {
      return main.terrainAt(targetx / FIELDSIZE, targety / FIELDSIZE);
   }

   public NPC(int x, int y, char icon, MainModel main) {
      this.FIELDSIZE = main.getFIELDSIZE();
      this.x = x * FIELDSIZE;
      this.y = y * FIELDSIZE;
      this.targetx = x;
      this.targety = y;
      this.icon = icon;
      this.main = main;
   }

   /**
    * Bewegung des Objekts auf dem Spielfeld
    */
   @Override
   public void move() {

      int[] front = fieldinFront(1);
      if (walking && movex == 0 && movey == 0
              && canEnterTile(front[0], front[1])) {
         main.map[targety / FIELDSIZE][targetx / FIELDSIZE] = ' ';

         switch (orientierung) {
            case LEFT:
               movex = -FIELDSIZE;
               targetx = x - FIELDSIZE;

               break;
            case RIGHT:
               movex = +FIELDSIZE;
               targetx = x + FIELDSIZE;

               break;
            case UP:
               movey = -FIELDSIZE;
               targety = y - FIELDSIZE;
               break;
            case DOWN:
               movey = +FIELDSIZE;
               targety = y + FIELDSIZE;
               break;
         }

         main.map[targety / FIELDSIZE][targetx / FIELDSIZE] = getIcon();
      }

      if (movex != 0) {
         if (movex > 0) {
            this.x = (int) (Math.ceil(this.x + (movex * main.getDelta() / (walkspeed * paceFactor()))));
            if (x >= targetx) {
               this.x = targetx;
               movex = 0;
            }
         }
         if (movex < 0) {
            this.x = (int) (Math.floor(this.x + (movex * main.getDelta() / (walkspeed * paceFactor()))));
            if (x <= targetx) {
               this.x = targetx;
               movex = 0;

            }
         }




      } else {
      }

      if (movey != 0) {
         if (movey > 0) {
            this.y = (int) (Math.ceil(this.y + (movey * main.getDelta() / (walkspeed * paceFactor()))));
            if (y >= targety) {
               this.y = targety;
               movey = 0;
            }
         }
         if (movey < 0) {
            this.y = (int) (Math.floor(this.y + (movey * main.getDelta() / (walkspeed * paceFactor()))));
            if (y <= targety) {
               this.y = targety;
               movey = 0;

            }
         }



      }

   }

   /**
    * Ausführung der Spiellogik
    *
    * @param delta Zeit seit dem letzten GameLoop-Durchlauf
    */
   @Override
   public void doLogic(long delta) {
      delay += main.getDelta() / 1e6;
      attackanim += delta / 1e6;
      if (attackanim > 500) {
         setAttacking(false);
         attackanim = 0;
      }
      if (hit) {
         if (internalCounter > 9) {
            internalCounter = 0;
            animationCounter = 0;
            hit = false;
         }
         if (animationCounter < 2) {
            animationCounter++;
         }
         internalCounter++;

      }
      if (gametick == 60) {
         gametick = 0;
      } else {
         gametick++;
      }




   }
   /**
    * Prüft ob eine Kachel betreten werden darf. Standardmäßig sind nur leere
    * Kacheln begehbar; Pickups blockieren zusätzlich auch dann, wenn ihr Icon
    * nicht (mehr) auf der Karte steht.
    */
   protected boolean canEnterTile(int tileX, int tileY) {
      if (!inMap(tileX, tileY)) {
         return false;
      }
      if (main.map[tileY][tileX] != ' ') {
         return false;
      }
      return !isCollectibleAt(tileX, tileY);
   }

   protected boolean inMap(int tileX, int tileY) {
      char[][] map = main.map;
      return map != null && tileY >= 0 && tileY < map.length
              && map[tileY] != null && tileX >= 0 && tileX < map[tileY].length;
   }

   /**
    * Prüft ob an der Kachel ein aufhebbares Objekt (Münze, Herz, Schlüssel)
    * liegt. Die Erkennung erfolgt über den Typ, nicht über das Kartenzeichen
    * (alte Schlüssel-Spielstände nutzen noch 'S').
    */
   protected boolean isCollectibleAt(int tileX, int tileY) {
      if (main.getEntities() == null) {
         return false;
      }
      for (NPC e : main.getEntities()) {
         if (e == this || e.isRemovethis()) {
            continue;
         }
         if ((e instanceof Coin || e instanceof Heart || e instanceof Key)
                 && e.getX() / FIELDSIZE == tileX
                 && e.getY() / FIELDSIZE == tileY) {
            return true;
         }
      }
      return false;
   }

   /**
    * Map im Model für das Objekt ändern
    */
   public void changeMapforObject() {
      main.map[getY() / FIELDSIZE][getX() / FIELDSIZE] = getIcon();

   }

   /**
    * Platzieren des NPC im Bereich von xy bis xy+breite/hoehe. Ist dort nichts
    * frei, wird irgendeine freie Bodenkachel der Karte genommen.
    *
    * @param x1 Obere Linke Ecke x-Wert
    * @param y1 Obere Linke Ecke y-Wert
    * @param w Breite des Bereichs wo NPC platziert werden soll
    * @param h Höhe des Bereichs wo NPC platziert werden soll
    * @return false nur wenn die Karte keine freie Kachel hat
    */
   public boolean setstartposition(int x1, int y1, int w, int h) {
      return placeWithin(x1, y1, w, h, null, false)
              || placeWithin(0, 0, main.map[0].length, main.map.length, null, false);
   }

   /**
    * Platzieren des NPC im Bereich von xy bis xy+breite/hoehe , mit Abfrage ob
    * NPC andere Objekte blockiert. Findet sich kein solcher Platz, werden die
    * Bedingungen gelockert; der Bereich wird nie verlassen.
    *
    * @param x1 Obere Linke Ecke x-Wert
    * @param y1 Obere Linke Ecke y-Wert
    * @param w Breite des Bereichs wo NPC platziert werden soll
    * @param h Höhe des Bereichs wo NPC platziert werden soll
    * @param ent Liste von Objekten die nicht blockiert werden sollen
    * @return false wenn im Bereich nichts frei ist (NPC nicht platziert)
    */
   public boolean setstartpositionWithNPCcheck(int x1, int y1, int w, int h, LinkedList<NPC> ent) {
      return placeWithin(x1, y1, w, h, ent, true)
              || placeWithin(x1, y1, w, h, null, true)
              || placeWithin(x1, y1, w, h, null, false);
   }

   /** Begrenzt viele Zufallsversuche, danach vollständige Suche. */
   private boolean placeWithin(int x1, int y1, int w, int h, LinkedList<NPC> ent,
                               boolean keepDoorsFree) {
      int left = Math.max(0, x1);
      int top = Math.max(0, y1);
      int width = Math.min(main.map[0].length, x1 + w) - left;
      int height = Math.min(main.map.length, y1 + h) - top;
      if (width <= 0 || height <= 0) {
         return false;
      }
      Random random = new Random();
      int cells = width * height;
      for (int i = 0; i < 32; i++) {
         if (tryPlace(left + random.nextInt(width), top + random.nextInt(height), ent, keepDoorsFree)) {
            return true;
         }
      }
      int offset = random.nextInt(cells);
      for (int i = 0; i < cells; i++) {
         int cell = (offset + i) % cells;
         if (tryPlace(left + cell % width, top + cell / width, ent, keepDoorsFree)) {
            return true;
         }
      }
      return false;
   }

   private boolean tryPlace(int xx, int yy, LinkedList<NPC> ent, boolean keepDoorsFree) {
      if (main.map[yy][xx] != ' ' || (keepDoorsFree && !notinFrontofDoor(xx, yy))
              || (ent != null && !noOtheNpcs(xx * FIELDSIZE, yy * FIELDSIZE, ent))) {
         return false;
      }
      this.x = xx * FIELDSIZE;
      this.y = yy * FIELDSIZE;
      this.targetx = this.x;
      this.targety = this.y;
      main.map[yy][xx] = this.icon;
      return true;
   }

   /**
    * Prüfen ob neben der Koordinate andere Objekte sind
    *
    * @param x Koordinate
    * @param y Koordinate
    * @param ent Liste von Objekten
    * @return Keine anderen Objekte -> True
    */
   private boolean noOtheNpcs(int x, int y, LinkedList<NPC> ent) {

      if (findEntitieonMap(x / FIELDSIZE - 1, y / FIELDSIZE - 1, ent) == null && findEntitieonMap(x / FIELDSIZE, y / FIELDSIZE - 1, ent) == null && findEntitieonMap(x / FIELDSIZE - 1, y / FIELDSIZE, ent) == null
              && findEntitieonMap(x / FIELDSIZE + 1, y / FIELDSIZE - 1, ent) == null && findEntitieonMap(x / FIELDSIZE + 1, y / FIELDSIZE, ent) == null && findEntitieonMap(x / FIELDSIZE + 1, y / FIELDSIZE + 1, ent) == null
              && findEntitieonMap(x / FIELDSIZE - 1, y / FIELDSIZE + 1, ent) == null && findEntitieonMap(x / FIELDSIZE, y / FIELDSIZE + 1, ent) == null) {
         return true;


      } else {
         return false;
      }

   }

   /**
    * Suche in welchem Raum das Objekt ist
    *
    * @return Raum in dem sich Objekt befindet
    */
   public Room findRoomLocation() {
      LinkedList<Room> rooms = this.main.getDungeon().getRooms();

      for (Room r : rooms) {
         if (r.getX1() <= this.x / FIELDSIZE && this.x / FIELDSIZE <= r.getX1() + r.getBreite() && r.getY1() <= this.y / FIELDSIZE && this.y / FIELDSIZE <= r.getY1() + r.getHoehe()) {
            this.room = r;
         } else {
         }

      }
      return room;
   }

   /**
    * Raum an Koordinate XY
    *
    * @param x
    * @param y
    * @return Raum
    */
   public Room findRoomLocationatXY(int x, int y) {
      LinkedList<Room> rooms = this.main.getDungeon().getRooms();
      Room foundroom = null;

      for (Room r : rooms) {
         if (r.getX1() <= x && x <= r.getX1() + r.getBreite() && r.getY1() <= y && y <= r.getY1() + r.getHoehe()) {
            foundroom = r;
            return foundroom;
         }


      }
      return foundroom;
   }

   /**
    *
    * @return Objekt vor dem NPC
    */
   public NPC objectinFront() {
      switch (getOrientierung()) {
         case RIGHT:
            return findEntitieonMap(getX() / FIELDSIZE + 1, getY() / FIELDSIZE);
         case LEFT:
            return findEntitieonMap(getX() / FIELDSIZE - 1, getY() / FIELDSIZE);
         case UP:
            return findEntitieonMap(getX() / FIELDSIZE, getY() / FIELDSIZE - 1);
         case DOWN:
            return findEntitieonMap(getX() / FIELDSIZE, getY() / FIELDSIZE + 1);
         default:
            return null;

      }


   }

   /**
    *
    * @param x
    * @param y
    * @return NPC NPC an der Stelle XY
    */
   private NPC findEntitieonMap(int x, int y) {
      if (main.getEntities() != null) {

         for (ListIterator<NPC> it = main.getEntities().listIterator(); it.hasNext();) {
            NPC e = it.next();
            if (e instanceof Arrow || e instanceof Corpse) {
               continue;
            }
            if (e.getX() / e.getFIELDSIZE() == x && e.getY() / e.getFIELDSIZE() == y) {
               return e;
            }
         }

      } else {
         return null;
      }
      return null;



   }

   /**
    *
    * @param x
    * @param y
    * @param ents Eingabeliste
    * @return Objekt aus der Eingabeliste an der Stelle XY
    */
   private NPC findEntitieonMap(int x, int y, LinkedList<NPC> ents) {
      if (ents != null) {

         for (ListIterator<NPC> it = ents.listIterator(); it.hasNext();) {
            NPC e = it.next();
            if (e instanceof Arrow || e instanceof Corpse) {
               continue;
            }
            if (e.getX() / e.getFIELDSIZE() == x && e.getY() / e.getFIELDSIZE() == y) {
               return e;
            }
         }

      } else {
         return null;
      }
      return null;



   }

   /**
    *
    * @param n Zahl der Felder vor dem NPC
    * @return Koordinaten vor dem NPC
    */
   public int[] fieldinFront(int n) {
      int[] coord = new int[2];
      switch (getOrientierung()) {
         case RIGHT:
            coord[0] = x / FIELDSIZE + n;
            coord[1] = y / FIELDSIZE;
            return coord;
         case LEFT:
            coord[0] = x / FIELDSIZE - n;
            coord[1] = y / FIELDSIZE;
            return coord;
         case UP:
            coord[0] = x / FIELDSIZE;
            coord[1] = y / FIELDSIZE - n;
            return coord;
         case DOWN:
            coord[0] = x / FIELDSIZE;
            coord[1] = y / FIELDSIZE + n;
            return coord;
         default:
            return null;

      }



   }

   /**
    * Prüft ob NPC vor Tür steht
    *
    * @param x
    * @param y
    * @return
    */
   public boolean notinFrontofDoor(int x, int y) {
      return !isDoorTile(x, y - 1) && !isDoorTile(x, y + 1)
              && !isDoorTile(x + 1, y) && !isDoorTile(x - 1, y);

   }

   /** Würfel für das Runden des Schadens; Simulationen setzen eine Saat. */
   private static Random dice = new Random();

   public static void seedDice(long seed) {
      dice = new Random(seed);
   }

   protected int bernoulli(double p) {
       if (dice.nextDouble() < p) {
           return 1;
       }
       return 0;
   }

   private boolean isDoorTile(int x, int y) {
      return inMap(x, y) && main.map[y][x] == 'D';
   }

   /**
    * Angriffsfunktion
    *
    * @param d Das anzugreifende Ziel
    */
   public void attack(NPC d) {
      NPC a = this;

      int dmg = a.getDmg();
      int def = d.getDefence();
      
      // Berechne Schadensreduktion:
      double dr = def / (3.0 * a.getLevel() + def);
      double reduceddmg = dmg * (1 - dr);
      int puredmg = (int) reduceddmg;
      // Der Rest wird ausgewürfelt:
      int schaden = puredmg + bernoulli(reduceddmg-puredmg);
      if (d instanceof Player && schaden > 0) {
         schaden = ((Player) d).limitDamage(schaden);
         if (schaden == 0) {
            return;
         }
      }

      if (Spiel.model.UtilFunctions.distance(a, d) > reach()) {
         System.out.println("Ausser Reichweite");
      } else {
         if (d.getHp() < 1) {
         } else {
            if (schaden <= 0) {
               System.out.println(d.getName() +
                                  " hat den Angriff komplett abgeblockt");
               main.effects.add(new Effect(d.getX() / FIELDSIZE,
                                d.getY() / FIELDSIZE, main, "0",
                                RGB.RED, 300));
            } else {
               d.setHp(d.getHp() - schaden);
               main.effects.add(new Effect(d.getX() / FIELDSIZE, d.getY() / FIELDSIZE,
                                main, Integer.toString(schaden),
                                RGB.RED, 300));
               d.setHit(true);
            }
         }
      }
   }

   /**
    *
    * @return NPC der vor Objekt steht
    */
   public NPC enemyInFront() {

      // In Fluren gibt es keinen Raum.
      for (int i = 0; getRoom() != null && i < getRoom().getEntities().size(); i++) {
         NPC e = getRoom().getEntities().get(i);
         if (e.getX() / FIELDSIZE == fieldinFront(1)[0] && e.getY() / FIELDSIZE == fieldinFront(1)[1] && (e instanceof Monster || e instanceof Player)) {
            return e;
         }
      }

      if (findEntitieonMap(fieldinFront(1)[0], fieldinFront(1)[1]) instanceof Monster
              || findEntitieonMap(fieldinFront(1)[0], fieldinFront(1)[1]) instanceof Player) {
         return findEntitieonMap(fieldinFront(1)[0], fieldinFront(1)[1]);

      } else if (findEntitieonMap(fieldinFront(1)[0], fieldinFront(1)[1]) instanceof Door) {
         for (NPC n : main.entities) {
            if (n.getX() / FIELDSIZE == fieldinFront(1)[0]
                    && n.getY() / FIELDSIZE == fieldinFront(1)[1] && !(n instanceof Door)) {
               return n;
            }
         }

      }
      return null;
   }

   //
   //
   //
   //
   //
   //Getter und Setter:
   /**
    *
    * @return
    */
   public int getDefence() {
      return defence;
   }

   /**
    *
    * @param defence
    */
   public void setDefence(int defence) {
      this.defence = defence;
   }

   /**
    *
    * @return
    */
   public int getCounter() {
      return animationCounter;
   }

   /**
    *
    * @param counter
    */
   public void setCounter(int counter) {
      this.animationCounter = counter;
   }

   /**
    *
    * @return
    */
   public int getDmg() {
      return dmg;
   }

   /**
    *
    * @param dmg
    */
   public void setDmg(int dmg) {
      this.dmg = dmg;
   }

   /**
    *
    * @return
    */
   public int getHp() {
      return hp;
   }

   /**
    *
    * @param hp
    */
   public void setHp(int hp) {
      this.hp = hp;
      if (hp < 1) {
         death();
      }
   }

   /**
    * Todesfunktion markiert NPC zum löschen vor
    *
    */
   private void death() {
      if (removethis) {
         return;
      }
      dropLoot();
      //markieren
      this.removethis = true;
      //Sound
      getMain().notifyObserver(Observer.sounds.enemydead);

      //Aus Raum löschen
      if (this.room != null) {
         this.room.getEntities().remove(this);
      }


   }

   /** Höchste Entfernung in Kacheln, aus der ein Angriff noch trifft. */
   double reach() {
      return 3;
   }

   /** Beute beim Tod: seltene Herzen und Münzen. */
   protected void dropLoot() {
      if (UtilFunctions.gambler(HEART_PERCENT)) {
         main.getTempEntities().add(new Heart(x / FIELDSIZE, y / FIELDSIZE, main));
      } else if (UtilFunctions.gambler(COIN_PERCENT)) {
         main.getTempEntities().add(new Coin(x / FIELDSIZE, y / FIELDSIZE, main));
      }
   }

   /**
    *
    * @return
    */
   public char getIcon() {
      return icon;
   }

   /**
    *
    * @param icon
    */
   public void setIcon(char icon) {
      this.icon = icon;
   }

   /**
    *
    * @return
    */
   public MainModel getMain() {
      return main;
   }

   /**
    *
    * @param main
    */
   public void setMain(MainModel main) {
      this.main = main;
   }

   /**
    *
    * @return
    */
   public String getName() {
      return name;
   }

   /**
    *
    * @param name
    */
   public void setName(String name) {
      this.name = name;
   }

   /**
    *
    * @return
    */
   public Richtung getOrientierung() {
      return orientierung;
   }

   /**
    *
    * @param orientierung
    */
   public void setOrientierung(Richtung orientierung) {
      this.orientierung = orientierung;

   }

   /**
    *
    * @return
    */
   public Room getRoom() {
      return room;
   }

   /**
    *
    * @param room
    */
   public void setRoom(Room room) {
      this.room = room;
   }

   /**
    *
    * @return
    */
   public int getX() {
      return x;
   }

   /**
    *
    * @param x
    */
   public void setX(int x) {
      this.x = x;
   }

   /**
    *
    * @return
    */
   public int getY() {
      return y;
   }

   /**
    *
    * @param y
    */
   public void setY(int y) {
      this.y = y;
   }

   /**
    *
    * @return
    */
   public int getMovex() {
      return movex;
   }

   /**
    *
    * @param movex
    */
   public void setMovex(int movex) {
      this.movex = movex;
   }

   /**
    *
    * @return
    */
   public int getMovey() {
      return movey;
   }

   /**
    *
    * @param movey
    */
   public void setMovey(int movey) {
      this.movey = movey;
   }

   /**
    *
    * @return
    */
   public long getAnimation() {
      return gametick;
   }

   /**
    *
    * @param animation
    */
   public void setAnimation(long animation) {
      this.gametick = animation;
   }

   /**
    *
    * @return
    */
   public long getDelay() {
      return delay;
   }

   /**
    *
    * @param delay
    */
   public void setDelay(long delay) {
      this.delay = delay;
   }

   /**
    *
    * @return
    */
   public boolean isHit() {
      return hit;
   }

   /**
    *
    * @param hit
    */
   public void setHit(boolean hit) {
      this.hit = hit;
      this.animationCounter = 0;
   }

   /**
    *
    * @return
    */
   public boolean isRemovethis() {
      return removethis;
   }

   /**
    *
    * @param removethis
    */
   public void setRemovethis(boolean removethis) {
      this.removethis = removethis;
   }

   /**
    *
    * @return
    */
   public boolean isWalking() {
      return walking;
   }

   /**
    *
    * @param walking
    */
   public void setWalking(boolean walking) {
      this.walking = walking;
   }

   /**
    *
    * @return
    */
   public int getTargetx() {
      return targetx;
   }

   /**
    *
    * @param targetx
    */
   public void setTargetx(int targetx) {
      this.targetx = targetx;
   }

   /**
    *
    * @return
    */
   public int getTargety() {
      return targety;
   }

   /**
    *
    * @param targety
    */
   public void setTargety(int targety) {
      this.targety = targety;
   }

   /**
    *
    * @return
    */
   public double getWalkspeed() {
      return walkspeed;
   }

   /**
    *
    * @param walkspeed
    */
   public void setWalkspeed(double walkspeed) {
      this.walkspeed = walkspeed;
   }

   /**
    *
    * @return
    */
   public int getFIELDSIZE() {
      return FIELDSIZE;
   }
   
    /**
     *
     * @return
     */
    public abstract int getLevel();

   /**
    *
    * @return
    */
   public boolean isAttacking() {
      return attacking;
   }

   /**
    *
    * @param attacking
    */
   public void setAttacking(boolean attacking) {
      this.attacking = attacking;
   }
}
