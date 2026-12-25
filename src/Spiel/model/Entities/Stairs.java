/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.model.MainModel;
import java.util.LinkedList;

/**
 *
 * @author Gamer
 */
public class Stairs extends NPC implements Usable{
    /** Gepinnt auf den impliziten Wert von 1.11.1, damit alte Spielstände laden. */
    private static final long serialVersionUID = 8341416463027212356L;
    private boolean locked=true;

    public Stairs(int x1,int y1,int w, int h,MainModel main,LinkedList<NPC> list){
     super(0, 0, 'S', main);
     if (!this.setstartpositionWithNPCcheck(x1, y1, w, h, list)) {
         this.setstartposition(x1, y1, w, h);
     }
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    @Override
    public void use(Player p) {
        if (locked) {
            System.out.println("Der Weg ist verschlossen.");
        } else if (getMain().isBossAlive()) {
           getMain().effects.add(new Effect(getX() / getFIELDSIZE(), getY() / getFIELDSIZE(),
                   getMain(), "Erst muss der Boss fallen!", Spiel.model.RGB.RED, 1500));
        } else {
           getMain().notifyObserver(Spiel.View.Observer.sounds.stairs);
           getMain().changeLevel();

        }
    }

    @Override
    public int getLevel() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

}
