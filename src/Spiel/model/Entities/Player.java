package Spiel.model.Entities;

import Spiel.model.DungeonGenerator;
import Spiel.model.Terrain;
import Spiel.model.FloorCurve;
import Spiel.View.Observer;
import Spiel.model.Entities.Items.*;
import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Armor.Armor.Armortype;
import Spiel.model.MainModel;
import Spiel.model.Skill;
import Spiel.model.SkillTuning;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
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

   // Ab hier neu; fehlt in alten Spielständen und bekommt dann Standardwerte.
   private EnumSet<Skill> skills;
   private int manapotions;
   private boolean manaInitialised;
   private double bonusManaRegen;
   private int dodgeReductionMs, bonusSkillPoints;

   public static final double CRIT_FACTOR = 1.8;
   private static final double DODGE_INVULNERABLE_MS = 350;
   private transient double dodgeCooldown, invulnerable, barrier, manaFraction;
   private transient double critMeter, bowCritMeter, leechFraction, regenFraction;
   private transient double[] skillCooldowns;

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
      mana = getMaxMana();
      manaInitialised = true;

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
      tickTimers(Math.max(0L, delta) / 1e6);
      tickTerrain(Math.max(0L, delta) / 1e6);

      boolean moving = isMoving();
      setWalking(moving || wanted() != null);
      // Schritte nur, wenn er wirklich vorankommt (nicht gegen die Wand).
      if (moving) {
         getMain().notifyObserver(Observer.sounds.walkingon);
      } else if (wanted() == null) {
         getMain().notifyObserver(Observer.sounds.walkingoff);
      }

      setRoom(findRoomLocation());
   }

   private transient double snare;
   private transient double burnWait;
   private transient int rootTile;
   private transient long spikeHit;
   private transient Object hazardLevel;

   @Override
   double paceFactor() {
      return targetTerrain() == Terrain.WATER ? 1.7 : 1;
   }

   // ---------------------------------------------------------------- Laufen

   /** Schritte je Sekunde; eine Rolle über zwei Kacheln ist doppelt so schnell. */
   private static final double STEPS_PER_SECOND = 6;
   /** So lange bleibt ein kurzer Tastendruck vorgemerkt. */
   private static final double BUFFER_MS = 150;
   private static final double MAX_TICK_MS = 100;
   /** Kacheln je Durchlauf der Laufanimation. */
   private static final double TILES_PER_WALK_CYCLE = 1.5;

   private transient MainModel.Richtung latest, queued;
   private transient double queuedMs, subPixel, walked;
   /** Nur selbst gelaufene Schritte lassen sich umkehren, Rollen und Eis nicht. */
   private transient boolean walkStep;

   private boolean isMoving() {
      return getMovex() != 0 || getMovey() != 0;
   }

   private boolean isHeld(MainModel.Richtung r) {
      if (r == MainModel.Richtung.UP) {
         return up;
      }
      if (r == MainModel.Richtung.DOWN) {
         return down;
      }
      if (r == MainModel.Richtung.LEFT) {
         return left;
      }
      return r == MainModel.Richtung.RIGHT && right;
   }

   /** Vorgemerkter Druck, sonst die zuletzt gedrückte noch gehaltene Richtung. */
   private MainModel.Richtung wanted() {
      if (queued != null) {
         return queued;
      }
      if (isHeld(latest)) {
         return latest;
      }
      return right ? MainModel.Richtung.RIGHT : left ? MainModel.Richtung.LEFT
              : down ? MainModel.Richtung.DOWN : up ? MainModel.Richtung.UP : null;
   }

   private void press(boolean before, boolean now, MainModel.Richtung r) {
      if (now && !before) {
         latest = r;
         queued = r;
         queuedMs = BUFFER_MS;
      }
   }

   /** Laufbild nach zurückgelegter Strecke; im Stand beginnt es wieder bei 0. */
   public int getWalkFrame(int frames) {
      return (int) (walked * frames / (TILES_PER_WALK_CYCLE * getFIELDSIZE())) % frames;
   }

   @Override
   public void move() {
      double ms = Math.min(MAX_TICK_MS, getMain().getDelta() / 1e6);
      if (!isMoving()) {
         startStep();
      } else {
         reverseStep();
      }
      double rest = ms;
      while (isMoving() && rest > 0) {
         rest = advance(rest);
      }
      if (queued != null) {
         queuedMs -= ms;
         if (queuedMs <= 0) {
            queued = null;
         }
      }
      boolean walkingNow = isMoving() || wanted() != null;
      setWalking(walkingNow);
      if (!walkingNow) {
         walked = 0;
      }
   }

   /** Dreht sich in die gewünschte Richtung und läuft los, wenn der Weg frei ist. */
   private void startStep() {
      MainModel.Richtung r = wanted();
      if (r == null) {
         return;
      }
      setOrientierung(r);
      queued = null;
      int[] front = fieldinFront(1);
      if (snare <= 0 && canEnterTile(front[0], front[1])) {
         glide(getX() / getFIELDSIZE(), getY() / getFIELDSIZE(), front[0], front[1]);
         walkStep = true;
      }
   }

   /** Kehrtwende mitten im Schritt zurück auf die Ausgangskachel. */
   private void reverseStep() {
      MainModel.Richtung r = wanted();
      if (!walkStep || r == null) {
         return;
      }
      int dx = Integer.signum(getMovex());
      int dy = Integer.signum(getMovey());
      int wx = r == MainModel.Richtung.LEFT ? -1 : r == MainModel.Richtung.RIGHT ? 1 : 0;
      int wy = r == MainModel.Richtung.UP ? -1 : r == MainModel.Richtung.DOWN ? 1 : 0;
      int size = getFIELDSIZE();
      int tx = getTargetx() / size;
      int ty = getTargety() / size;
      if (wx != -dx || wy != -dy || !canEnterTile(tx - dx, ty - dy)) {
         return;
      }
      getMain().map[ty][tx] = ' ';
      getMain().map[ty - dy][tx - dx] = getIcon();
      setTargetx((tx - dx) * size);
      setTargety((ty - dy) * size);
      setMovex(-getMovex());
      setMovey(-getMovey());
      setOrientierung(r);
      queued = null;
      subPixel = 0;
   }

   /** Läuft höchstens {@code ms} lang; liefert die nach der Ankunft übrige Zeit. */
   private double advance(double ms) {
      int dx = Integer.signum(getMovex());
      int dy = Integer.signum(getMovey());
      int remaining = Math.abs(dx != 0 ? getTargetx() - getX() : getTargety() - getY());
      // movex bleibt während des Schritts konstant und gibt die Schrittweite an.
      double rate = Math.abs(getMovex() + getMovey()) * STEPS_PER_SECOND / 1000 / paceFactor();
      double need = Math.max(0, remaining - subPixel) / rate;
      if (ms >= need - 1e-4) {
         walked += remaining;
         subPixel = 0;
         setX(getTargetx());
         setY(getTargety());
         setMovex(0);
         setMovey(0);
         arrive(dx, dy);
         return Math.max(0, ms - need);
      }
      subPixel += ms * rate;
      int pixels = (int) (subPixel + 1e-4);
      subPixel -= pixels;
      walked += pixels;
      setX(getX() + dx * pixels);
      setY(getY() + dy * pixels);
      return 0;
   }

   private void arrive(int dx, int dy) {
      int x = getX() / getFIELDSIZE();
      int y = getY() / getFIELDSIZE();
      char terrain = getMain().terrainAt(x, y);
      // Auf Eis geht es in derselben Richtung weiter.
      if (terrain == Terrain.ICE && canEnterTile(x + dx, y + dy)) {
         glide(x, y, x + dx, y + dy);
         walkStep = false;
      } else if (terrain != Terrain.ROOT) {
         // Wurzeln greifen erst im Stand, darum dort nicht gleich weiterlaufen.
         startStep();
      }
   }

   /** Wirkung der Gefahr unter den Füßen. */
   private void tickTerrain(double ms) {
      DungeonGenerator dungeon = getMain().getDungeon();
      if (dungeon == null || getHp() <= 0) {
         return;
      }
      if (hazardLevel != dungeon) {
         hazardLevel = dungeon;
         snare = 0;
         burnWait = 0;
         rootTile = -1;
         spikeHit = -1;
      }
      dungeon.tickHazards(ms);
      snare = Math.max(0, snare - ms);
      burnWait = Math.max(0, burnWait - ms);
      int size = getFIELDSIZE();
      int x = (getX() + size / 2) / size;
      int y = (getY() + size / 2) / size;
      char terrain = getMain().terrainAt(x, y);
      int tile = y * 1000 + x;
      if (terrain != Terrain.ROOT) {
         rootTile = -1;
      }
      if (terrain == Terrain.LAVA && burnWait <= 0) {
         burnWait = 600;
         hazardDamage(FloorCurve.lavaPercent(getMain().getCurrentDungeonLevel()));
      } else if (terrain == Terrain.RUNE && burnWait <= 0 && mana > 0) {
         burnWait = 600;
         mana = Math.max(0, mana - 6);
         warn(x, y, "-MANA", RGB.CYAN);
         getMain().notifyObserver(Observer.transEnum.playerstats);
      } else if (terrain == Terrain.ROOT && tile != rootTile
              && getMovex() == 0 && getMovey() == 0) {
         rootTile = tile;
         snare = 800;
         warn(x, y, "Gefesselt!", RGB.YELLOW);
      } else if (terrain == Terrain.SPIKE
              && Terrain.spikes(dungeon.getHazardClock()) == Terrain.Spikes.UP) {
         long cycle = (long) (dungeon.getHazardClock()
                 / (Terrain.SPIKE_IDLE + Terrain.SPIKE_WARN + Terrain.SPIKE_UP));
         if (cycle != spikeHit) {
            spikeHit = cycle;
            hazardDamage(FloorCurve.spikePercent(getMain().getCurrentDungeonLevel()));
         }
      }
   }

   /** Schaden in Prozent der Lebenspunkte; Rüstung hilft nicht, Rollen schon. */
   private void hazardDamage(int percent) {
      int damage = limitDamage(Math.max(2, maxhp * percent / 100));
      if (damage > 0) {
         warn(getX() / getFIELDSIZE(), getY() / getFIELDSIZE(), Integer.toString(damage), RGB.RED);
         setHit(true);
         setHp(getHp() - damage);
         getMain().notifyObserver(Observer.transEnum.playerstats);
      }
   }

   private void warn(int x, int y, String text, RGB colour) {
      getMain().effects.add(new Effect(x, y, getMain(), text, colour, 600));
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
            getMain().notifyObserver(Observer.sounds.swing);
            strikeMelee(monster, 1.0);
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
         strikeMelee(monster, 1.0);
      }
      getMain().notifyObserver(Observer.transEnum.playerstats);
   }

   /**
    * Schießt einen Pfeil entlang der Blickrichtung bis zur Reichweite des
    * ausgerüsteten Bogens. Der Schaden entsteht erst beim Einschlag.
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
      double[] dir = facing();
      spawnArrow(centerX(), centerY(), dir[0], dir[1], bowRange(), bowDamage(1.0),
              new ArrayList<Monster>());
      getMain().notifyObserver(Observer.sounds.bowshot);
      getMain().notifyObserver(Observer.transEnum.playerstats);
   }

   private double[] facing() {
      MainModel.Richtung r = getOrientierung();
      if (r == MainModel.Richtung.UP) {
         return new double[]{0, -1};
      }
      if (r == MainModel.Richtung.LEFT) {
         return new double[]{-1, 0};
      }
      if (r == MainModel.Richtung.RIGHT) {
         return new double[]{1, 0};
      }
      return new double[]{0, 1};
   }

   private double centerX() {
      return getX() + getFIELDSIZE() / 2;
   }

   private double centerY() {
      return getY() + getFIELDSIZE() / 2;
   }

   private double bowRange() {
      return bogen.getRange() * getFIELDSIZE();
   }

   private double bowDamage(double factor) {
      return (bogen.getDamage() + getBasedamage()) * factor;
   }

   private void spawnArrow(double x, double y, double dx, double dy, double range,
                           double damage, ArrayList<Monster> salvo) {
      getMain().getTempEntities().add(new PlayerArrow(getMain(), x, y, dx, dy, range, damage,
              hasSkill(Skill.ABPRALLER), hasSkill(Skill.DURCHSCHLAG), salvo));
   }

   /** Fächerschuss: 5 Pfeile über 60°, ab Stufe 8 sieben über 90°. */
   private void shootFan() {
      int count = lvl >= SkillTuning.FAECHER_HIGH_LEVEL
              ? SkillTuning.FAECHER_ARROWS_HIGH : SkillTuning.FAECHER_ARROWS;
      double step = Math.toRadians(15);
      double[] dir = facing();
      double base = Math.atan2(dir[1], dir[0]);
      ArrayList<Monster> salvo = new ArrayList<>();
      for (int i = 0; i < count; i++) {
         double angle = base + (i - count / 2) * step;
         spawnArrow(centerX(), centerY(), Math.cos(angle), Math.sin(angle), bowRange(),
                 bowDamage(SkillTuning.FAECHER_PERCENT / 100.0), salvo);
      }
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
      mana = getMaxMana();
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
      this.mana = Math.max(0, Math.min(getMaxMana(), mana));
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
   /** Legt das Rüstungsteil ins Inventar zurück; {@code false}, wenn keins getragen wird. */
   public boolean unequipArmor(Armortype type) {
      Armor old = armor[type.getValue()];
      if (old == null) {
         return false;
      }
      armor[type.getValue()] = null;
      setDefence(calcDefence());
      return stow(old);
   }

   public boolean unequipWeapon() {
      Waffe old = weapon;
      if (old == null) {
         return false;
      }
      setWeapon(null);
      return stow(old);
   }

   public boolean unequipBow() {
      Bogen old = bogen;
      if (old == null) {
         return false;
      }
      bogen = null;
      return stow(old);
   }

   private boolean stow(Item item) {
      item.setPlayer(this);
      inventar.add(item);
      getMain().notifyObserver(Observer.transEnum.playerstats);
      return true;
   }

/**
 * Zählt die Verteidigungswerte aller Rüstungsgegenstände zusammen
 * @return gesamter Verteidigungswerte
 */
   private int calcDefence() {
      int def = hasSkill(Skill.DICKE_HAUT) ? SkillTuning.HAUT_DEFENCE : 0;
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
      boolean heal = smallpotions > 0 || mediumpotions > 0 || bigpotions > 0;
      if (manapotions > 0 && mana < getMaxMana() && (getHp() >= maxhp || !heal)) {
         manapotions--;
         setMana(mana + potionStrength(50));
         getMain().notifyObserver(Observer.transEnum.playerstats);
         return;
      }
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
      if (isInvulnerable() || getMain().isGodMode()) {
         return 0;
      }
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
      if (getMain().isGodMode() && hp < getHp()) {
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
      press(this.up, up, MainModel.Richtung.UP);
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
      press(this.down, down, MainModel.Richtung.DOWN);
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
      press(this.left, left, MainModel.Richtung.LEFT);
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
      press(this.right, right, MainModel.Richtung.RIGHT);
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

   // ------------------------------------------------- Kampf und Fertigkeiten

   private void tickTimers(double ms) {
      if (!manaInitialised) {
         manaInitialised = true;
         mana = getMaxMana();
      }
      dodgeCooldown = Math.max(0, dodgeCooldown - ms);
      invulnerable = Math.max(0, invulnerable - ms);
      boolean shielded = barrier > 0;
      barrier = Math.max(0, barrier - ms);
      if (shielded && barrier == 0 && getHp() > 0) {
         barrierWave();
      }
      regenerate(ms);
      for (int i = 0; i < cooldowns().length; i++) {
         skillCooldowns[i] = Math.max(0, skillCooldowns[i] - ms);
      }
      if (mana < getMaxMana()) {
         manaFraction += ms / 1000 * ((hasSkill(Skill.MEDITATION) ? SkillTuning.MEDITATION_REGEN
                 : SkillTuning.MANA_REGEN) + bonusManaRegen);
         int whole = (int) manaFraction;
         manaFraction -= whole;
         mana = Math.min(getMaxMana(), mana + whole);
      }
   }

   private double[] cooldowns() {
      if (skillCooldowns == null) {
         skillCooldowns = new double[Skill.values().length];
      } else if (skillCooldowns.length < Skill.values().length) {
         // Feld aus einem Stand mit weniger Fertigkeiten.
         skillCooldowns = Arrays.copyOf(skillCooldowns, Skill.values().length);
      }
      return skillCooldowns;
   }

   public int getMaxMana() {
      return 45 + 5 * Math.max(1, lvl);
   }

   public int potionStrength(int base) {
      return hasSkill(Skill.ALCHEMIE)
              ? base * (100 + SkillTuning.ALCHEMIE_PERCENT) / 100 : base;
   }

   public int getManapotions() {
      return manapotions;
   }

   public void setManapotions(int manapotions) {
      this.manapotions = manapotions;
   }

   public void applyStartBonus(int hp, int potions, int coins, double manaRegen,
           int dodgeMs, int skillPoints) {
      setMaxhp(maxhp + hp);
      setHp(maxhp);
      smallpotions += potions;
      this.coins += coins;
      bonusManaRegen = manaRegen;
      dodgeReductionMs = dodgeMs;
      bonusSkillPoints = skillPoints;
   }

   public boolean hasSkill(Skill s) {
      return skills != null && skills.contains(s);
   }

   /** Ein Punkt je Stufenaufstieg; alte Stände haben so Stufe - 1 Punkte. */
   public int getSkillPoints() {
      return Math.max(0, lvl - 1 + bonusSkillPoints - (skills == null ? 0 : skills.size()));
   }

   public boolean canLearn(Skill s) {
      return getSkillPoints() > 0 && !hasSkill(s) && lvl >= s.heroLevel
              && (s.prerequisite() == null || hasSkill(s.prerequisite()));
   }

   public boolean learn(Skill s) {
      if (!canLearn(s)) {
         return false;
      }
      if (skills == null) {
         skills = EnumSet.noneOf(Skill.class);
      }
      skills.add(s);
      if (s == Skill.ZAEHIGKEIT) {
         setMaxhp(maxhp + SkillTuning.ZAEHIGKEIT_HP);
         setHp(getHp() + SkillTuning.ZAEHIGKEIT_HP);
      } else if (s == Skill.DICKE_HAUT) {
         setDefence(getDefence() + SkillTuning.HAUT_DEFENCE);
      }
      getMain().notifyObserver(Observer.transEnum.playerstats);
      return true;
   }

   public int getManaCost(Skill s) {
      return hasSkill(Skill.SPARSAM) ? s.mana * SkillTuning.SPARSAM_PERCENT / 100 : s.mana;
   }

   public double getCooldownLeft(Skill s) {
      return cooldowns()[s.ordinal()];
   }

   public double getDodgeCooldownLeft() {
      return dodgeCooldown;
   }

   public int getDodgeCooldown() {
      return (hasSkill(Skill.FLINKE_FUESSE) ? SkillTuning.FLINK_DODGE_MS
              : SkillTuning.DODGE_MS) - dodgeReductionMs;
   }

   public boolean isInvulnerable() {
      return invulnerable > 0 || barrier > 0;
   }

   public boolean isBarrierActive() {
      return barrier > 0;
   }

   /** Ausweichrolle: bis zu zwei Kacheln in Blickrichtung, nie durch Wände. */
   public boolean dodge() {
      if (dodgeCooldown > 0 || getHp() <= 0) {
         return false;
      }
      int size = getFIELDSIZE();
      // Ein laufender Schritt wird zuerst beendet.
      int x = (getMovex() != 0 ? getTargetx() : getX()) / size;
      int y = (getMovey() != 0 ? getTargety() : getY()) / size;
      // Eine gerade gedrückte Richtung gilt, auch wenn der Schritt noch läuft.
      MainModel.Richtung r = wanted() != null ? wanted() : getOrientierung();
      int dx = r == MainModel.Richtung.LEFT ? -1 : r == MainModel.Richtung.RIGHT ? 1 : 0;
      int dy = r == MainModel.Richtung.UP ? -1 : r == MainModel.Richtung.DOWN ? 1 : 0;
      int n = 0;
      while (n < 2 && canEnterTile(x + dx * (n + 1), y + dy * (n + 1))) {
         n++;
      }
      if (n == 0) {
         return false;
      }
      setOrientierung(r);
      queued = null;
      walkStep = false;
      glide(x, y, x + dx * n, y + dy * n);
      dodgeCooldown = getDodgeCooldown();
      invulnerable = DODGE_INVULNERABLE_MS;
      getMain().notifyObserver(Observer.sounds.dodge);
      return true;
   }

   /** Wirkt eine aktive Fertigkeit; {@code false} = nicht möglich. */
   public boolean useSkill(Skill s) {
      if (!s.isActive() || !hasSkill(s) || getHp() <= 0 || cooldowns()[s.ordinal()] > 0
              || mana < getManaCost(s) || ((s == Skill.PFEILHAGEL || s == Skill.FAECHERSCHUSS) && bogen == null)) {
         return false;
      }
      mana -= getManaCost(s);
      getMain().notifyObserver(Observer.sounds.skill);
      skillCooldowns[s.ordinal()] = s.cooldownMs;
      MainModel main = getMain();
      int px = getX() / getFIELDSIZE();
      int py = getY() / getFIELDSIZE();
      if (s == Skill.WIRBELSCHLAG) {
         setAttacking(true);
         main.notifyObserver(Observer.sounds.slash);
         for (Monster m : monstersAround(px, py)) {
            if (m instanceof Spiel.model.Entities.monsterpack.Knight) {
               m.breakGuard();
            }
            strikeMelee(m, SkillTuning.WIRBEL_PERCENT / 100.0);
         }
      } else if (s == Skill.PFEILHAGEL) {
         int[] target = volleyTarget();
         main.notifyObserver(Observer.sounds.bowshot);
         for (int oy = -1; oy <= 1; oy++) {
            for (int ox = -1; ox <= 1; ox++) {
               int tx = target[0] + ox;
               int ty = target[1] + oy;
               if (inMap(tx, ty) && main.map[ty][tx] != '*') {
                  main.effects.add(new Effect(tx, ty, main, "\u2193", RGB.YELLOW, 500));
               }
            }
         }
         ArrayList<Monster> salvo = new ArrayList<>();
         double[] dir = facing();
         for (Monster m : monstersAround(target[0], target[1])) {
            salvo.add(m);
            strikeBow(m, bowDamage(SkillTuning.HAGEL_PERCENT / 100.0), dir[0], dir[1], hasSkill(Skill.DURCHSCHLAG));
         }
         if (hasSkill(Skill.ABPRALLER)) {
            // Der Hagel springt vom Boden ab: vier Splitter über Eck.
            int size = getFIELDSIZE();
            for (int i = 0; i < 4; i++) {
               spawnArrow(target[0] * size + size / 2, target[1] * size + size / 2,
                       i < 2 ? 1 : -1, i % 2 == 0 ? 1 : -1, 4 * size,
                       bowDamage(SkillTuning.SPLINTER_PERCENT / 100.0), salvo);
            }
         }
      } else if (s == Skill.FAECHERSCHUSS) {
         main.notifyObserver(Observer.sounds.bowshot);
         shootFan();
      } else {
         barrier = SkillTuning.BARRIERE_MS;
         setHp(getHp() + maxhp * SkillTuning.BARRIERE_HEAL_PERCENT / 100);
         main.effects.add(new Effect(px, py, main, "BARRIERE", RGB.CYAN, 1500));
      }
      main.notifyObserver(Observer.transEnum.playerstats);
      return true;
   }

   /** Der Hinweis zum Schild erscheint nur beim ersten Block. */
   private transient boolean blockHintShown;

   /** Erstes Monster in Blickrichtung, sonst bis zu drei Kacheln voraus. */
   private int[] volleyTarget() {
      int[] last = fieldinFront(0);
      for (int step = 1; step <= 6; step++) {
         int[] t = fieldinFront(step);
         if (!inMap(t[0], t[1])) {
            break;
         }
         if (livingMonsterAt(t[0], t[1]) != null) {
            return t;
         }
         if (getMain().map[t[1]][t[0]] != ' ') {
            break;
         }
         if (step <= 3) {
            last = t;
         }
      }
      return last;
   }

   /** Lebende Monster im 3x3-Feld um {@code x/y}. */
   private List<Monster> monstersAround(int x, int y) {
      List<Monster> result = new ArrayList<>();
      for (NPC e : getMain().getEntities()) {
         if (e instanceof Monster && e.getHp() > 0 && !e.isRemovethis()
                 && Math.abs(e.getX() / getFIELDSIZE() - x) <= 1
                 && Math.abs(e.getY() / getFIELDSIZE() - y) <= 1) {
            result.add((Monster) e);
         }
      }
      return result;
   }

   private static double percent(int bonus) {
      return 1 + bonus / 100.0;
   }

   private void strikeMelee(Monster m, double factor) {
      if (hasSkill(Skill.KRAFT)) {
         factor *= percent(SkillTuning.KRAFT_PERCENT);
      }
      if (hasSkill(Skill.BERSERKER)) {
         factor *= percent(SkillTuning.BERSERKER_PERCENT);
      }
      if (hasSkill(Skill.VERGELTUNG)) {
         factor *= percent(SkillTuning.VERGELTUNG_DAMAGE_PERCENT);
      }
      if (hasSkill(Skill.HINRICHTEN)
              && m.getHp() * 100 < m.getMaxHp() * SkillTuning.HINRICHTEN_BELOW_PERCENT) {
         factor *= percent(SkillTuning.HINRICHTEN_PERCENT);
      }
      // Kein Zufall: die Chance sammelt sich bis zum nächsten kritischen Treffer.
      critMeter += 0.1 + (hasSkill(Skill.PRAEZISION)
              ? SkillTuning.CRIT_CHANCE_PERCENT / 100.0 : 0);
      boolean crit = critMeter >= 0.999;
      if (crit) {
         critMeter -= 1;
      }
      int size = getFIELDSIZE();
      int before = m.getHp();
      int pierced = hasSkill(Skill.SCHWERE_HIEBE) ? SkillTuning.HIEBE_PIERCE_PERCENT : 0;
      strike(m, getDmg() * factor, crit, m.getX() / size - getX() / size,
              m.getY() / size - getY() / size, pierced);
      leech(before - Math.max(0, m.getHp()));
   }

   /** Blutrausch: ein Anteil des Nahkampfschadens kommt als Leben zurück. */
   private void leech(int dealt) {
      if (!hasSkill(Skill.BLUTRAUSCH) || dealt <= 0) {
         return;
      }
      int share = SkillTuning.BLUT_LEECH_PERCENT;
      if (hasSkill(Skill.BERSERKER)
              && getHp() * 100 < maxhp * SkillTuning.BERSERKER_BELOW_PERCENT) {
         share *= 2;
      }
      leechFraction += dealt * share / 100.0;
      int whole = (int) leechFraction;
      leechFraction -= whole;
      if (whole > 0) {
         setHp(getHp() + whole);
      }
   }

   private void regenerate(double ms) {
      if (!hasSkill(Skill.ALCHEMIE) || getHp() <= 0 || getHp() >= maxhp) {
         return;
      }
      regenFraction += maxhp * SkillTuning.ALCHEMIE_REGEN_PERMILLE / 1000.0 * ms / 1000;
      int whole = (int) regenFraction;
      regenFraction -= whole;
      if (whole > 0) {
         setHp(getHp() + whole);
         getMain().notifyObserver(Observer.transEnum.playerstats);
      }
   }

   /** Dornen und Barrierenwelle: Anteil der maximalen LP, ohne Rüstung. */
   private double retaliation(int share) {
      return maxhp * share / 100.0
              * (hasSkill(Skill.VERGELTUNG) ? SkillTuning.VERGELTUNG_FACTOR : 1);
   }

   /** Ein Monster hat im Nahkampf angegriffen (auch gegen die Barriere). */
   void retaliate(Monster attacker) {
      // Die Ausweichrolle entgeht dem Schlag, also auch den Dornen.
      if (hasSkill(Skill.DORNEN) && getHp() > 0 && invulnerable <= 0) {
         hurt(attacker, retaliation(SkillTuning.DORNEN_PERCENT));
      }
   }

   private void barrierWave() {
      int size = getFIELDSIZE();
      MainModel main = getMain();
      main.effects.add(new Effect(getX() / size, getY() / size, main, "WELLE", RGB.CYAN, 700));
      for (Monster m : monstersAround(getX() / size, getY() / size)) {
         hurt(m, retaliation(SkillTuning.BARRIERE_WAVE_PERCENT));
      }
      main.notifyObserver(Observer.transEnum.playerstats);
   }

   /**
    * Bogentreffer aus Flugrichtung {@code dirX/dirY}.
    *
    * @return {@code false}, wenn ein Schild den Pfeil aufgehalten hat
    */
   boolean strikeBow(Monster m, double raw, double dirX, double dirY, boolean ignoreDefence) {
      if (hasSkill(Skill.SCHARFSCHUETZE)) {
         raw *= percent(SkillTuning.BOW_PERCENT);
      }
      if (hasSkill(Skill.VERGELTUNG)) {
         raw *= percent(SkillTuning.VERGELTUNG_DAMAGE_PERCENT);
      }
      bowCritMeter += 0.1
              + (hasSkill(Skill.PRAEZISION) ? SkillTuning.CRIT_CHANCE_PERCENT / 100.0 : 0)
              + (hasSkill(Skill.JAEGERAUGE) ? SkillTuning.JAEGERAUGE_PERCENT / 100.0 : 0);
      boolean crit = bowCritMeter >= 0.999;
      if (crit) {
         bowCritMeter -= 1;
      }
      return strike(m, raw, crit, (int) Math.round(dirX * 100),
              (int) Math.round(dirY * 100), ignoreDefence ? 100 : 0);
   }

   /** {@code dx/dy}: Richtung vom Angreifer zum Monster. */
   private boolean strike(Monster m, double raw, boolean crit, int dx, int dy,
                          int piercePercent) {
      if (m.getHp() <= 0) {
         return true;
      }
      MainModel main = getMain();
      int size = getFIELDSIZE();
      int tx = m.getX() / size;
      int ty = m.getY() / size;
      if (m.blocks(-dx, -dy)) {
         if (m.registerBlock()) {
            main.effects.add(new Effect(tx, ty, main, "Deckung gebrochen!", RGB.YELLOW, 1200));
         } else if (!blockHintShown) {
            blockHintShown = true;
            main.effects.add(new Effect(tx, ty, main,
                    "Geblockt \u2013 warte auf seinen Angriff", RGB.CYAN, 3000));
         } else {
            main.effects.add(new Effect(tx, ty, main, "Geblockt", RGB.CYAN, 600));
         }
         m.notice(this);
         return false;
      }
      int def = m.getDefence() * (100 - piercePercent) / 100;
      double reduced = raw * (crit ? CRIT_FACTOR : 1) * (1 - def / (3.0 * getLevel() + def));
      int damage = (int) reduced;
      damage += bernoulli(reduced - damage);
      if (damage <= 0) {
         main.effects.add(new Effect(tx, ty, main, "0", RGB.RED, 300));
         return true;
      }
      wound(m, damage, crit);
      if (m.getHp() > 0) {
         if (Math.abs(dx) >= Math.abs(dy)) {
            dy = 0;
         } else {
            dx = 0;
         }
         m.stagger(Integer.signum(dx), Integer.signum(dy), crit,
                 hasSkill(Skill.SCHWERE_HIEBE)
                         ? SkillTuning.HIEBE_STAGGER_MS : SkillTuning.STAGGER_MS);
         return true;
      }
      reward(m);
      return true;
   }

   private void wound(Monster m, int damage, boolean crit) {
      MainModel main = getMain();
      m.setHp(m.getHp() - damage);
      main.effects.add(new Effect(m.getX() / getFIELDSIZE(), m.getY() / getFIELDSIZE(), main,
              damage + (crit ? "!" : ""), crit ? RGB.YELLOW : RGB.RED, crit ? 700 : 300));
      m.setHit(true);
      if (crit) {
         main.notifyObserver(Observer.sounds.crit);
      }
   }

   /** Schaden ohne Angriffsschwung: weder Deckung noch Betäubung noch Kritisch. */
   private void hurt(Monster m, double raw) {
      int damage = (int) raw;
      if (m.getHp() <= 0 || damage <= 0) {
         return;
      }
      wound(m, damage, false);
      if (m.getHp() <= 0) {
         reward(m);
      }
   }

   private void reward(Monster m) {
      MainModel main = getMain();
      int size = getFIELDSIZE();
      if (hasSkill(Skill.BLUTRAUSCH)) {
         setHp(getHp() + SkillTuning.BLUT_KILL_HEAL);
      }
      setXp(getXp() + m.getXp());
      main.effects.add(new Effect(getX() / size, getY() / size, main,
              "+" + m.getXp() + " XP", RGB.YELLOW, 1000));
   }
}
