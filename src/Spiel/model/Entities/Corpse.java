package Spiel.model.Entities;

import Spiel.model.MainModel;

/**
 * Hinterlassener Körper eines besiegten Monsters. Rein dekorativ: kein
 * Karteneintrag, keine Kollision, keine Zielauswahl, keine Logik.
 */
public class Corpse extends NPC {

   private static final long serialVersionUID = 1L;

   private final int variant;

   public Corpse(int tileX, int tileY, String sourceName, MainModel main) {
      super(tileX, tileY, ' ', main);
      int hash = sourceName == null ? 0 : sourceName.hashCode();
      this.variant = (hash & 1);
   }

   public int getVariant() {
      return variant;
   }

   @Override
   public void doLogic(long delta) {
      // Keine Logik; bleibt bis Ebenenwechsel/Neustart liegen.
   }

   @Override
   public void move() {
   }

   @Override
   public int getLevel() {
      return 0;
   }
}
