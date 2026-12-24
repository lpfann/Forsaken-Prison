package Spiel.model.Entities;

import Spiel.View.Observer;
import Spiel.model.Entities.Items.*;
import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Armor.Armor.Armortype;
import Spiel.model.MainModel;
import Spiel.model.RGB;
import Spiel.model.SlashTargeting;
import java.util.LinkedList;
import java.util.List;

/**
 * Klasse für den Spieler
 * @author Lukas
 */
public final class Player extends NPC implements Attackble {

   private static final long serialVersionUID = 8409386761542413356L;

   private int xp, lvl, mana, smallpotions, mediumpotions, bigpotions, basedamage, maxhp, coins;
   private Armor[] armor = new Armor[5];
   private Waffe weapon;
   private Bogen bogen;
   private LinkedList<Item> inventar = new LinkedList<>();
   boolean walking;
   /** Zuletzt erlittener Schaden, baut sich mit der Zeit ab (nicht gespeichert). */
   private transient double recentDamage;
   private final int[] levelups = {100, 250, 500, 750, 1000, 1300, 1700, 2000, 2500, 3000, 3600, 4500,5500};
   private boolean up, down, left, right;

   /**
    *
    * @param main
    */
   public Player(MainModel main) {
      super(0, 0, 'P', main);
      setName("Held");
      setBasedamage(3);
      setDmg(0);
      updateDmg();
      setMaxhp(100);
      setHp(100);
      setDefence(0);
      lvl = 1;
      setXp(0);
      main.getDungeon().placePlayer(this);
      findRoomLocation();
      getMain().getVisitedRooms().add(getRoom());

      Kurzbogen startbogen = new Kurzbogen();
      startbogen.setPlayer(this);
      inventar.add(startbogen);

   }

   @Override
   protected boolean canEnterTile(int tileX, int tileY) {
      if (!inMap(tileX, tileY)) {
         return false;
      }
      char tile = getMain().map[tileY][tileX];
      if (tile == ' ') {
         return true;
      }
      if (tile == '*' || tile == 'D') {
         return false;
      }
      return isCollectibleAt(tileX, tileY);
   }

   @Override
   public void doLogic(long delta) {
      super.doLogic(delta);
      recentDamage = Math.max(0,
              recentDamage - damageLimit() * Math.max(0L, delta) / 1e9);

      if (up || down || left || right) {
         setWalking(true);
         getMain().notifyObserver(Observer.sounds.walkingon);
      } else {
         setWalking(false);
         getMain().notifyObserver(Observer.sounds.walkingoff);
      }

      if (up) {
         setOrientierung(MainModel.Richtung.UP);
      }
      if (down) {

         setOrientierung(MainModel.Richtung.DOWN);
      }



      if (left) {
         setOrientierung(MainModel.Richtung.LEFT);
      }
      if (right) {

         setOrientierung(MainModel.Richtung.RIGHT);
      }

      setRoom(findRoomLocation());
   }

   /**
    * Monster vor dem Spieler angreifen
    */
   public void attackmonster() {

      if (enemyInFront() instanceof Attackble) {
         Monster monster = (Monster) enemyInFront();
         double attackspeed = (getWeapon() != null) ? getWeapon().getAttackspeed() : 1;

         if (getDelay() * attackspeed > 500) {
            setAttacking(true);
            attack(monster);

            if (monster.getHp() <= 0) {
               setXp(getXp() + monster.getXp());
               getMain().effects.add(new Effect(getX() / getFIELDSIZE(), getY() / getFIELDSIZE(), getMain(), "+" + monster.getXp() + " XP", RGB.YELLOW, 1000));
            }
            setDelay(0);
         }




      }






   }

   /**
    * Breiter Feger durch zwei dreifeldrige Frontreihen (Reichweite zwei),
    * höchstens drei Ziele. Schaden, Verteidigung, Tod und Beute verwenden
    * den normalen Nahkampf; der normale Angriffs-Cooldown gilt ebenfalls.
    */
   public void slash() {
      double attackspeed = (getWeapon() != null) ? getWeapon().getAttackspeed() : 1;
      if (getDelay() * attackspeed <= 500) {
         return;
      }
      setDelay(0);
      List<Monster> targets = SlashTargeting.selectTargets(getMain(), this);
      setAttacking(true);
      getMain().notifyObserver(Observer.transEnum.playerstats);
      getMain().notifyObserver(Observer.sounds.slash);
      for (Monster monster : targets) {
         attack(monster);
         if (monster.getHp() <= 0) {
            setXp(getXp() + monster.getXp());
            getMain().effects.add(new Effect(getX() / getFIELDSIZE(), getY() / getFIELDSIZE(),
                    getMain(), "+" + monster.getXp() + " XP", RGB.YELLOW, 1000));
         }
      }
      getMain().notifyObserver(Observer.transEnum.playerstats);
   }

   /**
    * Schießt einen Pfeil entlang der Blickrichtung bis zur Reichweite des
    * ausgerüsteten Bogens. Monster im Strahl werden getroffen; Wände, Türen,
    * Truhen usw. stoppen den Pfeil.
    */
   public void shootBow() {
      if (bogen == null) {
         System.out.println("Du hast keinen Bogen ausgerüstet");
         return;
      }
      if (getDelay() <= 550) {
         return;
      }
      setDelay(0);

      MainModel main = getMain();
      char[][] map = main.map;
      int px = getX() / getFIELDSIZE();
      int py = getY() / getFIELDSIZE();
      int dx = 0;
      int dy = 0;
      switch (getOrientierung()) {
         case UP:
            dy = -1;
            break;
         case DOWN:
            dy = 1;
            break;
         case LEFT:
            dx = -1;
            break;
         case RIGHT:
            dx = 1;
            break;
         default:
            dy = 1;
            break;
      }

      Monster target = null;
      for (int step = 1; step <= bogen.getRange(); step++) {
         int tx = px + dx * step;
         int ty = py + dy * step;
         if (tx < 0 || ty < 0 || ty >= map.length || map[ty] == null || tx >= map[ty].length) {
            break;
         }
         Monster monster = livingMonsterAt(tx, ty);
         if (monster != null) {
            target = monster;
            break;
         }
         if (map[ty][tx] != ' ') {
            break;
         }
      }

      if (target != null) {
         int dmg = bogen.getDamage() + getBasedamage();
         int def = target.getDefence();
         double dr = def / (3.0 * getLevel() + def);
         double reduceddmg = dmg * (1 - dr);
         int puredmg = (int) reduceddmg;
         int schaden = puredmg + bernoulli(reduceddmg - puredmg);
         int targetTileX = target.getX() / getFIELDSIZE();
         int targetTileY = target.getY() / getFIELDSIZE();
         if (schaden <= 0) {
            main.effects.add(new Effect(targetTileX, targetTileY, main,
                    "0", RGB.RED, 300));
         } else {
            target.setHp(target.getHp() - schaden);
            main.effects.add(new Effect(targetTileX, targetTileY, main,
                    Integer.toString(schaden), RGB.RED, 300));
            target.setHit(true);
         }
         if (target.getHp() <= 0) {
            setXp(getXp() + target.getXp());
            main.effects.add(new Effect(targetTileX, targetTileY, main,
                    "+" + target.getXp() + " XP", RGB.YELLOW, 1000));
         }
      }

      main.notifyObserver(Observer.sounds.bowshot);
      main.notifyObserver(Observer.transEnum.playerstats);
   }

   private Monster livingMonsterAt(int tileX, int tileY) {
      for (NPC e : getMain().getEntities()) {
         if (e instanceof Monster && e.getHp() > 0 && !e.isRemovethis()
                 && e.getX() / getFIELDSIZE() == tileX
                 && e.getY() / getFIELDSIZE() == tileY) {
            return (Monster) e;
         }
      }
      return null;
   }

   /**
    * Objekte die vor dem Spieler sind benutzen. Müssen Usable sein
    */
   public void action() {
      if (objectinFront() instanceof Usable) {
         ((Usable) objectinFront()).use(this);
      }
   }

   /**
    * Der Händler, mit dem die Aktionstaste gerade handeln würde: direkt
    * daneben, und vor dem Helden steht nichts anderes Benutzbares.
    */
   public Merchant merchantToTrade() {
      if (getHp() <= 0 || objectinFront() instanceof Usable) {
         return null;
      }
      for (NPC e : getMain().getEntities()) {
         if (e instanceof Merchant
                 && Math.abs(e.getX() / getFIELDSIZE() - getX() / getFIELDSIZE())
                 + Math.abs(e.getY() / getFIELDSIZE() - getY() / getFIELDSIZE()) == 1) {
            return (Merchant) e;
         }
      }
      return null;
   }

   //Getter und Setter
   /**
    *
    * @return
    */
   public int getLvl() {
      return lvl;
   }

   /**
    *
    * @param lvl
    */
   public void setLvl(int lvl) {

      this.lvl = lvl;
   }

    @Override
    public int getLevel() {
        return getLvl();
    }   

   /**
    * Stufe des Spielers erhöhen. Kümmert sich um die Statserhöhung
    */
   public void increaseLevel() {
      setLvl(getLvl() + 1);
      getMain().notifyObserver(Observer.sounds.levelup);
      setBasedamage(getBasedamage() + 1);
      updateDmg();
      setMaxhp(maxhp + 10);
      setHp(maxhp);
      getMain().effects.add(new Effect(getX() / getFIELDSIZE(), getY() / getFIELDSIZE(), getMain(), "LEVEL UP!", RGB.CYAN, 4000));
      System.out.println("Du bist ein Level aufgestiegen! Dein Schaden und deine max. Lebenspunkte haben sich erhöht!");




   }

   /**
    *
    * @return
    */
   public int getMana() {
      return mana;
   }

   /**
    *
    * @param mana
    */
   public void setMana(int mana) {
      this.mana = mana;
   }

   /** XP-Schwelle, die Stufe {@code level} beendet; -1 ausserhalb der Tabelle. */
   public int getLevelThreshold(int level) {
      return level >= 1 && level <= levelups.length ? levelups[level - 1] : -1;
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

      if (getLvl() <= levelups.length && xp >= levelups[getLvl() - 1]) {
         increaseLevel();
      }

   }

   /**
    *
    * @return Liste des Inventars
    */
   public LinkedList<Item> getInventar() {
      return inventar;
   }

   /**
    *
    * @param inventar
    */
   public void setInventar(LinkedList<Item> inventar) {
      this.inventar = inventar;
   }

   /**
    * Gibt die ausgerüstete Rüstung des Spielers aus
    * @param a Typ der Rüstung die ausgegeben werden soll
    * @return Rüstung des Typs a die der Spieler anhat
    */
   public Armor getArmor(Armortype a) {
      return this.armor[a.getValue()];
   }

   /**
    * Rüstung setzen
    * @param a Typ der Rüstung
    */
   public void setArmor(Armor a) {

      this.armor[a.getType().getValue()] = a;
      setDefence(calcDefence());
   }
/**
 * Zählt die Verteidigungswerte aller Rüstungsgegenstände zusammen
 * @return gesamter Verteidigungswerte
 */
   private int calcDefence() {
      int def = 0;
      for (int i = 0; i < armor.length; i++) {
         if (armor[i] != null) {
            def += armor[i].getDefence();

         }
      }
      return def;
   }

   /**
    *
    * @return Die ausgerüstete Waffe
    */
   public Waffe getWeapon() {

      return weapon;


   }

   /**
    *
    * @param weapon Die Waffe die  ausgerüstet werden soll
    */
   public void setWeapon(Waffe weapon) {
      this.weapon = weapon;
      updateDmg();
   }

   /**
    *
    * @return Der ausgerüstete Bogen oder null
    */
   public Bogen getBogen() {
      return bogen;
   }

   /**
    *
    * @param bogen Der auszurüstende Bogen
    */
   public void setBogen(Bogen bogen) {
      this.bogen = bogen;
   }

   /**
    * Das ausgewählte Item benutzen
    * @param selected Item
    */
   public void useItem(Item selected) {
      selected.useItem();
      getMain().notifyObserver(Observer.transEnum.playerstats);

   }

   /**
    *
    * @return DIe Zahl der großen Tränke
    */
   public int getBigpotions() {
      return bigpotions;
   }

   /**
    *
    * @param bigpotions Die Zahl der großen Tränke
    */
   public void setBigpotions(int bigpotions) {
      this.bigpotions = bigpotions;
   }

   /**
    *
    * @return Die Zahl der mittleren Tränke
    */
   public int getMediumpotions() {
      return mediumpotions;
   }

   /**
    *
    * @param mediumpotions Die Zahl der mittleren Tränke
    */
   public void setMediumpotions(int mediumpotions) {
      this.mediumpotions = mediumpotions;
   }

   /**
    *
    * @return Die Zahl der kleinen Tränke
    */
   public int getSmallpotions() {
      return smallpotions;
   }

   /**
    *
    * @param smallpotions Die Zahl der kleinen Tränke
    */
   public void setSmallpotions(int smallpotions) {
      this.smallpotions = smallpotions;
   }

   /**
    * Item verkaufen
    * @param it Item was verkauft werden soll
    */
   public void sellItem(Item it) {
      this.coins += it.itemPrice();
      getInventar().remove(it);
      getMain().notifyObserver(Observer.transEnum.playerstats);

   }

   /**
    * Heiltrank benutzen
    */
   public void usePotion() {
      if (smallpotions > 0) {
         useItem(new Heiltrank(Trank.Size.KLEIN, this));
         smallpotions--;
      } else if (mediumpotions > 0) {
         useItem(new Heiltrank(Trank.Size.MITTEL, this));
         mediumpotions--;
      } else if (bigpotions > 0) {
         useItem(new Heiltrank(Trank.Size.GROß, this));
         bigpotions--;
      } else {
         System.out.println("Du hast keine Tränke");
      }



   }

   /** Höchstens ein Viertel der vollen HP je Sekunde, egal wie viele angreifen. */
   private double damageLimit() {
      return maxhp * 0.25;
   }

   int limitDamage(int damage) {
      int allowed = Math.max(0, Math.min(damage, (int) (damageLimit() - recentDamage)));
      recentDamage += allowed;
      return allowed;
   }

   @Override
   public void setHit(boolean t) {
      super.setHit(t);
      getMain().notifyObserver(Observer.sounds.playerhit);
   }

   /**
    *
    * @return der Grundschaden
    */
   public int getBasedamage() {
      return basedamage;
   }

   /**
    *
    * @param basedamage der Grundschaden
    */
   public void setBasedamage(int basedamage) {
      this.basedamage = basedamage;
   }

   @Override
   public void setHp(int hp) {
      // Nach dem Tod heilt nichts mehr (Herz oder Levelaufstieg im selben Tick).
      if (hp > 0 && getMain().isGameover()) {
         return;
      }
      if (hp < 1) {
         super.setHp(0);
         getMain().setGameover(true);

      } else {

         if (hp > maxhp) {
            super.setHp(maxhp);

         } else {
            super.setHp(hp);

         }
      }
   }

   @Override
   public void setDmg(int dmg) {
      super.setDmg(dmg);
   }

   /**
    *
    * @return Die obere Grenze der HP
    */
   public int getMaxhp() {
      return maxhp;
   }

   /**
    *
    * @param maxhp Die obere Grenze der HP
    */
   public void setMaxhp(int maxhp) {
      this.maxhp = maxhp;
   }

   /**
    * Zählt Basisschaden und Waffenschaden zusammen
    */
   public void updateDmg() {
      if (getWeapon() != null) {
         setDmg(getWeapon().getDamage() + getBasedamage());

      } else {

         setDmg(getBasedamage());
      }
   }



   /**
    *
    * @return
    */
   public boolean isUp() {
      return up;
   }

   /**
    *
    * @param up
    */
   public void setUp(boolean up) {
      this.up = up;
   }

   /**
    *
    * @return
    */
   public boolean isDown() {
      return down;
   }

   /**
    *
    * @param down
    */
   public void setDown(boolean down) {
      this.down = down;
   }

   /**
    *
    * @return
    */
   public boolean isLeft() {
      return left;
   }

   /**
    *
    * @param left
    */
   public void setLeft(boolean left) {
      this.left = left;
   }

   /**
    *
    * @return
    */
   public boolean isRight() {
      return right;
   }

   /**
    *
    * @param right
    */
   public void setRight(boolean right) {
      this.right = right;
   }

   /**
    *
    * @return  die Anzahl der Münzen
    */
   public int getCoins() {
      return coins;
   }

   /**
    *
    * @param coins  die Anzahl der Münzen
    */
   public void setCoins(int coins) {
      this.coins = coins;
   }
}
