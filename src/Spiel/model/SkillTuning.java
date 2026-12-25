package Spiel.model;

/**
 * Alle Zahlen des Fertigkeitsbaums. Spielregeln und Beschreibungstexte lesen
 * dieselben Werte.
 */
public final class SkillTuning {

   /** Mana je Sekunde ohne und mit Meditation (ohne dauerhafte Aufwertungen). */
   public static final double MANA_REGEN = 4.0;
   public static final double MEDITATION_REGEN = 6.0;
   /** Sparsamkeit: Manakosten in Prozent. */
   public static final int SPARSAM_PERCENT = 75;

   // Kämpfer
   public static final int KRAFT_PERCENT = 15;
   public static final int HIEBE_PIERCE_PERCENT = 50;
   public static final int HIEBE_STAGGER_MS = 550;
   public static final int STAGGER_MS = 350;
   public static final int CRIT_CHANCE_PERCENT = 10;
   public static final int WIRBEL_MANA = 18;
   public static final int WIRBEL_COOLDOWN_MS = 4500;
   public static final int WIRBEL_PERCENT = 160;
   public static final int BLUT_LEECH_PERCENT = 8;
   public static final int BLUT_KILL_HEAL = 4;
   public static final int HINRICHTEN_PERCENT = 30;
   public static final int HINRICHTEN_BELOW_PERCENT = 35;
   public static final int BERSERKER_PERCENT = 15;
   public static final int BERSERKER_BELOW_PERCENT = 50;

   // Jäger
   public static final int BOW_PERCENT = 20;
   public static final int PIERCE_KEEP_PERCENT = 85;
   public static final int SPLINTER_PERCENT = 50;
   public static final int FAECHER_MANA = 18;
   public static final int FAECHER_COOLDOWN_MS = 4500;
   public static final int FAECHER_PERCENT = 150;
   public static final int FAECHER_ARROWS = 5;
   public static final int FAECHER_ARROWS_HIGH = 7;
   public static final int FAECHER_HIGH_LEVEL = 8;
   public static final int DODGE_MS = 2500;
   public static final int FLINK_DODGE_MS = 1750;
   public static final int JAEGERAUGE_PERCENT = 15;
   public static final int HAGEL_MANA = 26;
   public static final int HAGEL_COOLDOWN_MS = 6500;
   public static final int HAGEL_PERCENT = 220;

   // Überlebender
   public static final int ZAEHIGKEIT_HP = 25;
   public static final int HAUT_DEFENCE = 3;
   public static final int DORNEN_PERCENT = 12;
   public static final int BARRIERE_MANA = 36;
   public static final int BARRIERE_COOLDOWN_MS = 14500;
   public static final int BARRIERE_MS = 3000;
   public static final int BARRIERE_HEAL_PERCENT = 15;
   public static final int BARRIERE_WAVE_PERCENT = 15;
   public static final int ALCHEMIE_PERCENT = 30;
   /** Lebenspunkte je Sekunde in Promille der maximalen LP. */
   public static final int ALCHEMIE_REGEN_PERMILLE = 5;
   public static final int VERGELTUNG_FACTOR = 2;
   public static final int VERGELTUNG_DAMAGE_PERCENT = 30;

   private SkillTuning() {
   }

   /** {@code 4500 -> "4,5"}, {@code 3000 -> "3"}. */
   public static String seconds(int millis) {
      return number(millis / 1000.0);
   }

   /** Deutsche Schreibweise mit höchstens einer Nachkommastelle. */
   public static String number(double value) {
      long tenths = Math.round(value * 10);
      return tenths % 10 == 0 ? Long.toString(tenths / 10)
              : (tenths / 10) + "," + (tenths % 10);
   }
}
