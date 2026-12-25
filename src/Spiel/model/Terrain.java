package Spiel.model;

/**
 * Bodengefahren. Sie liegen in einem eigenen Raster neben der Karte: dort
 * bleibt die Kachel begehbarer Boden.
 */
public final class Terrain {
   public static final char NONE = ' ';
   public static final char WATER = '~';
   public static final char LAVA = 'l';
   public static final char ICE = 'i';
   public static final char SPIKE = '^';
   public static final char ROOT = 'r';
   public static final char RUNE = 'u';

   /** Stachel-Takt: Ruhe, Vorwarnung, ausgefahren (Millisekunden). */
   public static final int SPIKE_IDLE = 2200;
   public static final int SPIKE_WARN = 800;
   public static final int SPIKE_UP = 800;

   public enum Spikes { IDLE, WARN, UP }

   private Terrain() {
   }

   /** Monster betreten diese Kacheln nicht. */
   public static boolean avoidedByMonsters(char terrain) {
      return terrain == LAVA || terrain == SPIKE || terrain == ROOT;
   }

   public static Spikes spikes(double clockMillis) {
      double t = clockMillis % (SPIKE_IDLE + SPIKE_WARN + SPIKE_UP);
      return t < SPIKE_IDLE ? Spikes.IDLE : t < SPIKE_IDLE + SPIKE_WARN ? Spikes.WARN : Spikes.UP;
   }
}
