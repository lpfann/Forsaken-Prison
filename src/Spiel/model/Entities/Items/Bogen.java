package Spiel.model.Entities.Items;

import Spiel.model.Entities.Player;

/**
 * Bogen als Fernkampfwaffe. Wird im eigenen Bogen-Slot des Spielers getragen
 * und verdrängt beim Ausrüsten einen bereits ausgerüsteten Bogen zurück ins
 * Inventar.
 */
public abstract class Bogen extends Item {

   private static final int BOW_BASE_PRICE = 30;

   private int damage;
   private int range;

   protected Bogen(String name, int damage, int range, double droprate, int itemlvl) {
      super();
      setName(name);
      this.damage = damage;
      this.range = range;
      setDroprate(droprate);
      setItemlvl(itemlvl);
      setSubimagex(1);
      setSubimagey(4);
   }

   @Override
   public String showStat() {
      return damage + " Schaden, Rw " + range;
   }

   @Override
   public int itemPrice() {
      return getItemlvl() * BOW_BASE_PRICE;
   }

   public int getDamage() {
      return damage;
   }

   public int getRange() {
      return range;
   }

   @Override
   public void useItem() {
      Player player = getPlayer();
      if (player == null) {
         return;
      }
      Bogen old = player.getBogen();
      if (old != null && old != this) {
         player.getInventar().add(old);
      }
      player.setBogen(this);
      player.getInventar().remove(this);
   }
}
