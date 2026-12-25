/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.UtilFunctions;
import Spiel.model.RGB;

/**
 *
 * @author Lukas
 */
public class Coin extends NPC implements Usable{

     private static final long serialVersionUID = 9108091947660817297L;

     public Coin(int x1,int y1,MainModel main){
     super(x1, y1, 'Z', main);
    }

    @Override
    public void use(Player p) {
        if (isRemovethis()) {
            return;
        }
        this.setRemovethis(true);
        getMain().notifyObserver(Observer.sounds.coin);
        double value = getMain().getCoinValue();
        // Ohne Wert (alter Spielstand) wie früher.
        int rand = value > 0
                ? UtilFunctions.randomizer((int) Math.round(value * 0.5), (int) Math.round(value * 1.5))
                : UtilFunctions.randomizer(1, 10*getMain().getCurrentDungeonLevel());
        p.setCoins(p.getCoins()+rand);
        getMain().effects.add(new Effect(getX()/getFIELDSIZE(), getY()/getFIELDSIZE(), getMain(), "+"+rand+" Münzen", RGB.YELLOW, 1000));
    }

   @Override
   public void doLogic(long delta) {
      if (isRemovethis()) {
         return;
      }
      Player p = getMain().getPlayer();
      if (p != null
              && p.getX() / getFIELDSIZE() == getX() / getFIELDSIZE()
              && p.getY() / getFIELDSIZE() == getY() / getFIELDSIZE()) {
         use(p);
      }




   }

    @Override
    public int getLevel() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

}