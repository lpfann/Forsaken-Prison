package Spiel.model;

/**
 * Die Gebiete des Gefängnisses. Jede Ebene hat genau eines; die Reihenfolge
 * ist fest, damit keine zwei aufeinanderfolgenden Ebenen gleich sind.
 */
public enum Biome {
   KERKER("Kerker", "Stachelfallen schnappen im Takt zu.", Terrain.SPIKE, 0.06),
   HOEHLEN("Höhlen", "Finsternis: du siehst nicht weit.", Terrain.NONE, 0),
   KATAKOMBEN("Katakomben", "Fluchrunen zehren an deinem Mana.", Terrain.RUNE, 0.14),
   HALLEN("Versunkene Hallen", "Wasser bremst jeden Schritt.", Terrain.WATER, 0.28),
   GARTEN("Überwucherter Garten", "Wurzeln halten dich fest.", Terrain.ROOT, 0.08),
   SCHMIEDE("Schmiede", "Lava verbrennt.", Terrain.LAVA, 0.10),
   EISGRUFT("Eisgruft", "Auf Eis rutschst du weiter.", Terrain.ICE, 0.30);

   private final String title;
   private final String hint;
   private final char hazard;
   private final double coverage;

   Biome(String title, String hint, char hazard, double coverage) {
      this.title = title;
      this.hint = hint;
      this.hazard = hazard;
      this.coverage = coverage;
   }

   public static Biome forFloor(int level) {
      Biome[] all = values();
      return all[((level - 1) % all.length + all.length) % all.length];
   }

   public String getTitle() {
      return title;
   }

   public String getHint() {
      return hint;
   }

   /** Art der Bodengefahr, {@link Terrain#NONE} ohne. */
   public char getHazard() {
      return hazard;
   }

   /** Anteil der Raumkacheln, der höchstens zur Gefahr wird. */
   double getCoverage() {
      return coverage;
   }

   /** Sichtweite des Helden in Kacheln. */
   public int sightRadius() {
      return this == HOEHLEN ? 6 : Vision.RADIUS;
   }
}
