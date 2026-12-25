package Spiel.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Die Schwierigkeitskurve aller Ebenen an einer Stelle. Jede Stellschraube
 * (Anzahl, Lebenspunkte, Schaden, Anteil starker Gegner, Gefahren) wächst
 * linear mit der Ebene. Gebiete ändern nur, welche Gegner kommen: das Budget
 * an Bedrohung ist in jedem Gebiet gleich.
 */
public final class FloorCurve {

   /** Gegnerarten mit ihrer Bedrohung (Grund-LP mal Grundschaden je Sekunde). */
   public enum Kind {
      TROLL(8), SKELETT(8.6), ORK(52), MONK(66), KNIGHT(114);

      public final double units;

      Kind(double units) {
         this.units = units;
      }
   }

   public static final int ORK_CHARGE_FLOOR = 3;
   public static final int MONK_FLOOR = 4;
   public static final int KNIGHT_FLOOR = 6;

   private static final double BOSS_FLOOR_SHARE = 0.6;
   private static final double WEAK_UNITS = 8.3;
   private static final double STRONG_UNITS = 90;

   private FloorCurve() {
   }

   private static int steps(int level) {
      return Math.max(0, level - 1);
   }

   public static int monsterCount(int level) {
      return 24 + 2 * steps(level);
   }

   private static double orkShare(int level) {
      return Math.min(0.40, 0.10 + 0.008 * steps(level));
   }

   private static double strongShare(int level) {
      return Math.min(0.25, 0.01 * Math.max(0, level - MONK_FLOOR + 1));
   }

   /** Bedrohung aller gewöhnlichen Monster vor der Ebenen-Skalierung. */
   static double budget(int level) {
      double ork = orkShare(level);
      double strong = strongShare(level);
      return monsterCount(level) * ((1 - ork - strong) * WEAK_UNITS
              + ork * Kind.ORK.units + strong * STRONG_UNITS);
   }

   public static int hp(int base, int level) {
      return (int) (base * (1.2 + 0.07 * steps(level)) + 1e-9);
   }

   public static int damage(int base, int level) {
      return (int) (base * (1.2 + 0.035 * steps(level)) + 1e-9);
   }

   /** Zwischenboss: gleich stark, egal welche Art ihn stellt (Maß: Ork). */
   public static int miniBossHp(int level) {
      return 3 * hp(14, level);
   }

   public static int miniBossDamage(int level) {
      return (int) Math.ceil(1.4 * damage(5, level));
   }

   /** Anteil an der Gefahrendichte des Gebiets; die erste Ebene hat keine. */
   public static double hazardDensity(int level) {
      return level <= 1 ? 0 : Math.min(1, 0.4 + 0.05 * (level - 2));
   }

   /** Lava: Prozent der Lebenspunkte je Treffer. */
   public static int lavaPercent(int level) {
      return Math.min(8, 4 + steps(level) / 4);
   }

   /** Stacheln: Prozent der Lebenspunkte je Treffer. */
   public static int spikePercent(int level) {
      return Math.min(14, 7 + steps(level) / 3);
   }

   /** XP aller Monster einer Ebene zusammen, samt Boss. */
   public static int xpReward(int level) {
      if (level <= 1) {
         return 200;
      }
      return level <= 8 ? 320 + 20 * (level - 2) : 440 + 25 * (level - 8);
   }

   /** Erwartete Münzen, wenn man eine Ebene ganz räumt. */
   public static int coinReward(int level) {
      switch (level) {
         case 1:
            return 33;
         case 2:
            return 90;
         case 3:
            return 156;
         default:
            return 296 + 50 * Math.max(0, level - 4);
      }
   }

   /** Die gewöhnlichen Monster einer Ebene in zufälliger Reihenfolge. */
   public static List<Kind> roster(int level, Biome biome, Random random) {
      double left = budget(level);
      if (level % 5 == 0) {
         left *= BOSS_FLOOR_SHARE;
      }
      double scale = level % 5 == 0 ? BOSS_FLOOR_SHARE : 1;
      List<Kind> roster = new ArrayList<>();

      if (level >= MONK_FLOOR) {
         Kind strong = level >= KNIGHT_FLOOR && prefersKnight(biome, random)
                 ? Kind.KNIGHT : Kind.MONK;
         double share = monsterCount(level) * strongShare(level) * STRONG_UNITS * scale;
         left -= add(roster, strong, (int) Math.round(share / strong.units));
      }
      double orks = monsterCount(level) * orkShare(level) * Kind.ORK.units * scale;
      left -= add(roster, Kind.ORK, (int) Math.round(orks / Kind.ORK.units));

      // Der Rest des Budgets geht an schwache Gegner, das gleicht Rundungen aus.
      int weak = Math.max(0, (int) Math.round(left / WEAK_UNITS));
      int trolls = (int) Math.round(weak * trollShare(biome));
      add(roster, Kind.TROLL, trolls);
      add(roster, Kind.SKELETT, weak - trolls);
      Collections.shuffle(roster, random);
      return roster;
   }

   private static double add(List<Kind> roster, Kind kind, int count) {
      for (int i = 0; i < count; i++) {
         roster.add(kind);
      }
      return Math.max(0, count) * kind.units;
   }

   private static double trollShare(Biome biome) {
      switch (biome) {
         case HOEHLEN:
         case HALLEN:
            return 0.75;
         case KATAKOMBEN:
         case GARTEN:
         case EISGRUFT:
            return 0.25;
         default:
            return 0.5;
      }
   }

   private static boolean prefersKnight(Biome biome, Random random) {
      switch (biome) {
         case SCHMIEDE:
         case EISGRUFT:
            return true;
         case HALLEN:
         case KATAKOMBEN:
            return false;
         default:
            return random.nextBoolean();
      }
   }
}
