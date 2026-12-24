package Spiel.model;

/** Knoten des Fertigkeitsbaums. Namen werden gespeichert: nicht umbenennen. */
public enum Skill {
   KRAFT(Branch.KAEMPFER, "Rohe Kraft", "+15% Nahkampfschaden"),
   SCHWERE_HIEBE(Branch.KAEMPFER, "Schwere Hiebe", "Treffer betäuben länger", "KRAFT"),
   PRAEZISION(Branch.KAEMPFER, "Kritische Treffer", "+10% kritische Trefferchance", "KRAFT"),
   WIRBELSCHLAG(Branch.KAEMPFER, "Wirbelschlag", "Trifft alle Gegner ringsum", 3, 20, 6000, "KRAFT"),
   BLUTRAUSCH(Branch.KAEMPFER, "Blutrausch", "Jeder Sieg heilt 4 HP", "PRAEZISION"),

   SCHARFSCHUETZE(Branch.JAEGER, "Scharfschütze", "+20% Bogenschaden"),
   DURCHSCHLAG(Branch.JAEGER, "Durchschlag", "Pfeile durchbohren Gegner", 2, 0, 0,
           "SCHARFSCHUETZE"),
   ABPRALLER(Branch.JAEGER, "Abpraller", "Pfeile prallen einmal von Wänden ab", 4, 0, 0,
           "DURCHSCHLAG"),
   FAECHERSCHUSS(Branch.JAEGER, "Fächerschuss", "5 Pfeile im Bogen, ab Stufe 8 sieben",
           3, 22, 5000, "SCHARFSCHUETZE"),
   FLINKE_FUESSE(Branch.JAEGER, "Flinke Füße", "Ausweichrolle lädt schneller", "SCHARFSCHUETZE"),
   JAEGERAUGE(Branch.JAEGER, "Jägerauge", "+15% kritische Chance mit Bogen", "SCHARFSCHUETZE"),
   PFEILHAGEL(Branch.JAEGER, "Pfeilhagel", "Pfeile regnen auf ein Gebiet", 6, 25, 8000, "SCHARFSCHUETZE"),
   SPARSAM(Branch.JAEGER, "Sparsamkeit", "Fertigkeiten kosten 25% weniger Mana", "JAEGERAUGE"),

   ZAEHIGKEIT(Branch.UEBERLEBENDER, "Zähigkeit", "+25 maximale HP"),
   DICKE_HAUT(Branch.UEBERLEBENDER, "Dicke Haut", "+3 Verteidigung", "ZAEHIGKEIT"),
   MEDITATION(Branch.UEBERLEBENDER, "Meditation", "Mana regeneriert schneller", "ZAEHIGKEIT"),
   BARRIERE(Branch.UEBERLEBENDER, "Heilige Barriere", "4 s unverwundbar, heilt 15%", 9, 30, 20000, "ZAEHIGKEIT"),
   ALCHEMIE(Branch.UEBERLEBENDER, "Alchemie", "Tränke wirken 30% stärker", "MEDITATION");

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
