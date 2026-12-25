package Spiel.model;

import java.io.Serializable;

/**
 * AWT-freie Farbe für Effekttexte im Spielmodell.
 */
public final class RGB implements Serializable {

   private static final long serialVersionUID = 1L;

   public static final RGB RED = new RGB(255, 0, 0);
   public static final RGB GREEN = new RGB(0, 255, 0);
   public static final RGB YELLOW = new RGB(255, 255, 0);
   public static final RGB CYAN = new RGB(0, 255, 255);

   private final int r;
   private final int g;
   private final int b;

   public RGB(int r, int g, int b) {
      this.r = r;
      this.g = g;
      this.b = b;
   }

   public int getR() {
      return r;
   }

   public int getG() {
      return g;
   }

   public int getB() {
      return b;
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      }
      if (!(o instanceof RGB)) {
         return false;
      }
      RGB other = (RGB) o;
      return r == other.r && g == other.g && b == other.b;
   }

   @Override
   public int hashCode() {
      int result = r;
      result = 31 * result + g;
      result = 31 * result + b;
      return result;
   }

   @Override
   public String toString() {
      return "RGB(" + r + ", " + g + ", " + b + ")";
   }
}
