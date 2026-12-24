package Spiel.model.Entities;

import Spiel.model.Entities.Items.Item;
import Spiel.model.MainModel;
import Spiel.model.RGB;
import java.util.List;

/** Truhe des Bossraums: öffnet sich erst, wenn der Boss gefallen ist. */
public class BossChest extends Chest {

   private static final long serialVersionUID = 1L;

   BossChest(MainModel main, List<Item> allitems) {
      super(0, 0, 'C', main, allitems);
   }

   @Override
   public void use(Player p) {
      if (!isOpened() && getMain().isBossAlive()) {
         getMain().effects.add(new Effect(getX() / getFIELDSIZE(), getY() / getFIELDSIZE(),
                 getMain(), "Verschlossen", RGB.RED, 1200));
         return;
      }
      super.use(p);
   }
}
