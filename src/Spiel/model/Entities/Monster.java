/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.View.Observer;
import Spiel.model.MainModel;
import Spiel.model.PathFinder;
import Spiel.model.UtilFunctions;

/**
 *
 * @author lpfannschmidt
 */
public abstract class Monster extends NPC implements Attackble {

   private double attackdelay = 0;
   private double walkdelay = 0;
   private double statmultiplier = 0.2;
   private int xp;
   private int monsterlvl;

   /**
    *
    * @param x
    * @param y
    * @param hp
    * @param dmg
    * @param name
    * @param icon
    * @param main
    */
   public Monster(int x, int y, int hp, int dmg, String name, char icon, MainModel main) {
      super(x, y, icon, main);
      //Monster werden stärker desto Tiefer im Dungeon sie erstellt werden
      monsterlvl = main.getCurrentDungeonLevel();
      setHp((int) (hp + (hp * monsterlvl * statmultiplier)));
      setDmg((int) (dmg + (dmg * monsterlvl * statmultiplier)));
      setName(name);


   }

   @Override
   public void doLogic(long delta) {
      super.doLogic(delta);
      attackdelay += delta / 1e6;
      walkdelay += delta / 1e6;


      Player pl = getMain().getPlayer();

      if (attackdelay > 2200 && Spiel.model.UtilFunctions.distance(this, pl) == 1 && enemyInFront() instanceof Player) {
         setWalking(false);
         setAttacking(true);
         attack(enemyInFront());
         attackdelay = 0;
      } else {
         double rand = (double) UtilFunctions.randomizer(85, 100) / 100;
         if (walkdelay * rand > 700 && UtilFunctions.distance(this, pl) <= 8
                 && getMovex() == 0 && getMovey() == 0) {
            int fromX = getX() / getFIELDSIZE();
            int fromY = getY() / getFIELDSIZE();
            int toX = pl.getX() / pl.getFIELDSIZE();
            int toY = pl.getY() / pl.getFIELDSIZE();
            int[] step = PathFinder.nextStep(getMain().map, fromX, fromY, toX, toY);
            if (step != null) {
               int nextX = fromX + step[0];
               int nextY = fromY + step[1];
               boolean playerTile = (nextX == toX && nextY == toY);
               if (!playerTile) {
                  if (step[0] < 0) {
                     setOrientierung(MainModel.Richtung.LEFT);
                  } else if (step[0] > 0) {
                     setOrientierung(MainModel.Richtung.RIGHT);
                  } else if (step[1] < 0) {
                     setOrientierung(MainModel.Richtung.UP);
                  } else if (step[1] > 0) {
                     setOrientierung(MainModel.Richtung.DOWN);
                  }
                  setWalking(true);
               }
            }
            walkdelay = 0;
         }
      }




   }

   @Override
   public void move() {
      super.move();
      setWalking(false);

   }

   /**
    *
    * @return
    */
   public int getXp() {
      return xp;
   }

   /**
    *
    * @param xp
    */
   public void setXp(int xp) {
      this.xp = xp;
   }

   @Override
   public void setHit(boolean t) {
      super.setHit(t);
      getMain().notifyObserver(Observer.sounds.enemyhit);
   }

   /**
    *
    * @return
    */
   public int getMonsterlvl() {
      return monsterlvl;
   }

   /**
    *
    * @param monsterlvl
    */
   public void setMonsterlvl(int monsterlvl) {
      this.monsterlvl = monsterlvl;
   }

    @Override
    public int getLevel() {
        return getMonsterlvl();
    }
   
   
}
