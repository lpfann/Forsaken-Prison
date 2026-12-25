package Spiel.model;

/** Knoten des Fertigkeitsbaums. Namen werden gespeichert: nicht umbenennen. */
public enum Skill {
   KRAFT(Branch.KAEMPFER, "Rohe Kraft",
           "+" + SkillTuning.KRAFT_PERCENT + "% Nahkampfschaden"),
   SCHWERE_HIEBE(Branch.KAEMPFER, "Schwere Hiebe",
           "Nahkampf ignoriert " + SkillTuning.HIEBE_PIERCE_PERCENT + "% der Rüstung; Treffer betäuben "
           + SkillTuning.seconds(SkillTuning.HIEBE_STAGGER_MS) + " s", "KRAFT"),
   PRAEZISION(Branch.KAEMPFER, "Kritische Treffer",
           "+" + SkillTuning.CRIT_CHANCE_PERCENT + "% kritische Trefferchance, auch mit Bogen", "KRAFT"),
   WIRBELSCHLAG(Branch.KAEMPFER, "Wirbelschlag",
           SkillTuning.WIRBEL_PERCENT + "% Nahkampfschaden an allen Gegnern ringsum; bricht Deckung",
           3, SkillTuning.WIRBEL_MANA, SkillTuning.WIRBEL_COOLDOWN_MS, "KRAFT"),
   BLUTRAUSCH(Branch.KAEMPFER, "Blutrausch",
           "Nahkampf heilt " + SkillTuning.BLUT_LEECH_PERCENT + "% des Schadens; jeder Sieg "
           + SkillTuning.BLUT_KILL_HEAL + " LP", "PRAEZISION"),

   SCHARFSCHUETZE(Branch.JAEGER, "Scharfschütze",
           "+" + SkillTuning.BOW_PERCENT + "% Bogenschaden"),
   DURCHSCHLAG(Branch.JAEGER, "Durchschlag",
           "Pfeile durchbohren Gegner; je Treffer noch " + SkillTuning.PIERCE_KEEP_PERCENT + "% Schaden",
           2, 0, 0, "SCHARFSCHUETZE"),
   ABPRALLER(Branch.JAEGER, "Abpraller",
           "Pfeile prallen einmal ab; Pfeilhagel wirft 4 Splitter (" + SkillTuning.SPLINTER_PERCENT + "%)",
           4, 0, 0, "DURCHSCHLAG"),
   FAECHERSCHUSS(Branch.JAEGER, "Fächerschuss",
           SkillTuning.FAECHER_ARROWS + " Pfeile im Bogen (ab Stufe " + SkillTuning.FAECHER_HIGH_LEVEL + ": "
           + SkillTuning.FAECHER_ARROWS_HIGH + "), " + SkillTuning.FAECHER_PERCENT + "% Bogenschaden",
           3, SkillTuning.FAECHER_MANA, SkillTuning.FAECHER_COOLDOWN_MS, "SCHARFSCHUETZE"),
   FLINKE_FUESSE(Branch.JAEGER, "Flinke Füße",
           "Ausweichrolle lädt in " + SkillTuning.seconds(SkillTuning.FLINK_DODGE_MS) + " s statt "
           + SkillTuning.seconds(SkillTuning.DODGE_MS) + " s", "SCHARFSCHUETZE"),
   JAEGERAUGE(Branch.JAEGER, "Jägerauge",
           "+" + SkillTuning.JAEGERAUGE_PERCENT + "% kritische Chance mit Bogen", "SCHARFSCHUETZE"),
   PFEILHAGEL(Branch.JAEGER, "Pfeilhagel",
           "Pfeile regnen auf 3x3 Felder: " + SkillTuning.HAGEL_PERCENT + "% Bogenschaden",
           8, SkillTuning.HAGEL_MANA, SkillTuning.HAGEL_COOLDOWN_MS, "FAECHERSCHUSS"),
   SPARSAM(Branch.JAEGER, "Sparsamkeit",
           "Fertigkeiten kosten " + (100 - SkillTuning.SPARSAM_PERCENT) + "% weniger Mana", "JAEGERAUGE"),

   ZAEHIGKEIT(Branch.UEBERLEBENDER, "Zähigkeit", "+" + SkillTuning.ZAEHIGKEIT_HP + " maximale LP"),
   DICKE_HAUT(Branch.UEBERLEBENDER, "Dicke Haut",
           "+" + SkillTuning.HAUT_DEFENCE + " Verteidigung", "ZAEHIGKEIT"),
   MEDITATION(Branch.UEBERLEBENDER, "Meditation",
           SkillTuning.number(SkillTuning.MEDITATION_REGEN) + " statt " + SkillTuning.number(SkillTuning.MANA_REGEN) + " Mana je Sekunde",
           "ZAEHIGKEIT"),
   BARRIERE(Branch.UEBERLEBENDER, "Heilige Barriere",
           SkillTuning.seconds(SkillTuning.BARRIERE_MS) + " s unverwundbar, heilt " + SkillTuning.BARRIERE_HEAL_PERCENT
           + "%; endet mit einer Welle (" + SkillTuning.BARRIERE_WAVE_PERCENT + "% deiner max. LP)",
           6, SkillTuning.BARRIERE_MANA, SkillTuning.BARRIERE_COOLDOWN_MS, "ZAEHIGKEIT"),
   ALCHEMIE(Branch.UEBERLEBENDER, "Alchemie",
           "Tränke wirken " + SkillTuning.ALCHEMIE_PERCENT + "% stärker; regeneriert "
           + SkillTuning.number(SkillTuning.ALCHEMIE_REGEN_PERMILLE / 10.0) + "% LP je Sekunde", "MEDITATION"),

   // Neue Knoten immer anhängen: die Reihenfolge ist Teil gespeicherter Indizes.
   DORNEN(Branch.UEBERLEBENDER, "Dornenpanzer",
           "Wer dich im Nahkampf angreift, erleidet " + SkillTuning.DORNEN_PERCENT + "% deiner max. LP",
           3, 0, 0, "DICKE_HAUT"),
   VERGELTUNG(Branch.UEBERLEBENDER, "Vergeltung",
           "Dornen und Barrierenwelle x" + SkillTuning.VERGELTUNG_FACTOR + "; +"
           + SkillTuning.VERGELTUNG_DAMAGE_PERCENT + "% Waffen- und Bogenschaden",
           9, 0, 0, "DORNEN"),
   HINRICHTEN(Branch.KAEMPFER, "Hinrichten",
           "+" + SkillTuning.HINRICHTEN_PERCENT + "% Nahkampfschaden gegen Gegner unter "
           + SkillTuning.HINRICHTEN_BELOW_PERCENT + "% LP", 6, 0, 0, "PRAEZISION"),
   BERSERKER(Branch.KAEMPFER, "Berserker",
           "+" + SkillTuning.BERSERKER_PERCENT + "% Nahkampfschaden; unter " + SkillTuning.BERSERKER_BELOW_PERCENT
           + "% LP heilt Blutrausch doppelt", 9, 0, 0, "WIRBELSCHLAG");

   public enum Branch {
      KAEMPFER("Kämpfer"), JAEGER("Jäger"), UEBERLEBENDER("Überlebender");

      public final String title;

      Branch(String title) {
         this.title = title;
      }
   }

   public final Branch branch;
   public final String title;
   public final String description;
   /** Nötige Heldenstufe. */
   public final int heroLevel;
   /** Manakosten und Abklingzeit aktiver Fertigkeiten, 0 bei passiven. */
   public final int mana;
   public final int cooldownMs;
   private final String requires;

   Skill(Branch branch, String title, String description) {
      this(branch, title, description, 1, 0, 0, null);
   }

   Skill(Branch branch, String title, String description, String requires) {
      this(branch, title, description, 1, 0, 0, requires);
   }

   Skill(Branch branch, String title, String description, int heroLevel, int mana,
         int cooldownMs, String requires) {
      this.branch = branch;
      this.title = title;
      this.description = description;
      this.heroLevel = heroLevel;
      this.mana = mana;
      this.cooldownMs = cooldownMs;
      this.requires = requires;
   }

   public boolean isActive() {
      return cooldownMs > 0;
   }

   /** Vorausgesetzter Knoten oder {@code null}. */
   public Skill prerequisite() {
      return requires == null ? null : valueOf(requires);
   }
}
