/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.RGB;

/**
 *
 * @author Lukas
 */
public class Heart extends NPC implements Usable{

     private static final long serialVersionUID = -5729591828160050808L;

     public Heart(int x1,int y1,MainModel main){
     super(x1, y1, 'H', main);

    }

    @Override
    public void use(Player p) {
        if (isRemovethis()) {
            return;
        }
        this.setRemovethis(true);
        //getMain().notifyObserver(Observer.sounds.chestopen );
        p.setHp(p.getHp()+10);
        getMain().effects.add(new Effect(getX()/getFIELDSIZE(), getY()/getFIELDSIZE(), getMain(), "+10HP", RGB.GREEN, 1000));
    }

   @Override
   public void doLogic(long delta) {
      if (isRemovethis()) {
         return;
      }
      Player p = getMain().getPlayer();
      if (p != null && p.getHp() > 0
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
