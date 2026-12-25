/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package Spiel.model.Entities;

import Spiel.model.Entities.Items.Armor.Armor.Armortype;
import Spiel.model.Entities.Items.Armor.BodyArmor;
import Spiel.model.Entities.Items.Armor.Gloves;
import Spiel.model.Entities.Items.Armor.Helmet;
import Spiel.model.Entities.Items.Armor.Shield;
import Spiel.model.Entities.Items.Armor.Shoes;
import Spiel.model.Entities.Items.Heiltrank;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Manatrank;
import Spiel.model.Entities.Items.Kriegsbogen;
import Spiel.model.Entities.Items.Kurzbogen;
import Spiel.model.Entities.Items.Langbogen;
import Spiel.model.Entities.Items.Meisterbogen;
import Spiel.model.Entities.Items.Schwert;
import Spiel.model.Entities.Items.Trank;
import Spiel.model.MainModel;
import Spiel.model.Room;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/**
 * Klasse zur Truhen-Erstellung
 * @author Lukas
 */
public class ChestFactory {
       private static final int RARE_DROPRATE = 200;
       private LinkedList chestlist;
       private MainModel main;
       private ArrayList items= new ArrayList();

      /**
    * Initalisiert die Truhen Erstellung. Bereitet alle existierenden Items vor.
    * @param main
    */
   public ChestFactory(MainModel main) {
        this.main = main;
            for (Armortype t: Armortype.values()) {
                for (int i = 0; i < 10; i++) {

                }
          }
            items.add(new Heiltrank(Trank.Size.GROß,null));
            items.add(new Heiltrank(Trank.Size.MITTEL,null));
            items.add(new Heiltrank(Trank.Size.KLEIN,null));
            items.add(new Manatrank(Trank.Size.MITTEL));
            items.add(new Schwert.Dolch());
            items.add(new Schwert.Kurzschwert());
            items.add(new Schwert.Flammenschwert());
            items.add(new Schwert.Frostschwert());
            items.add(new Schwert.Grasklinge());
            items.add(new Schwert.Donnerschwert());
            items.add(new Schwert.MagischesSchwert());
            items.add(new Schwert.Zweihänder());
            items.add(new Kurzbogen());
            items.add(new Langbogen());
            items.add(new Kriegsbogen());
            items.add(new Meisterbogen());
            items.add(new BodyArmor.LHemd());
            items.add(new BodyArmor.DHemd());
            items.add(new BodyArmor.Lederruestung());
            items.add(new BodyArmor.Eisenruestung());
            items.add(new BodyArmor.Bronzeruestung());
            items.add(new BodyArmor.Silberruestung());
            items.add(new BodyArmor.Goldruestung());
            items.add(new Gloves.Lederhandschuhe());
            items.add(new Gloves.GLederhandschuhe());
            items.add(new Gloves.VLederhandschuhe());
            items.add(new Gloves.BrauneLederhandschuhe());
            items.add(new Gloves.BlutroteHandschuhe());
            items.add(new Gloves.GenieteteHandschuhe());
            items.add(new Gloves.EisenplattenHandschuhe());
            items.add(new Shoes.Stoffschuhe());
            items.add(new Shoes.WaldlaeuferSchuhe());
            items.add(new Shoes.GepanzerteSandalen());
            items.add(new Shoes.Plattenschuhe());
            items.add(new Shoes.HermesStiefel());
            items.add(new Shoes.SchwarzeStiefel());
            items.add(new Shoes.BlutroteSchuhe());
            items.add(new Shield.Holzschild());
            items.add(new Shield.VerstaerktesHolzschild());
            items.add(new Shield.Wappenschild());
            items.add(new Shield.VerstaerktesWappenschild());
            items.add(new Shield.RundesEisenschild());
            items.add(new Shield.GehaertetesRundesEisenschild());
            items.add(new Shield.EisernesWappenschild());
            items.add(new Shield.Plattenschild());
            items.add(new Shield.RundesPlattenschild());
            items.add(new Shield.GoldenesSchild());
            items.add(new Helmet.Kappe());
            items.add(new Helmet.LederHelm());
            items.add(new Helmet.Eisenhelm());
            items.add(new Helmet.Kriegshelm());
            items.add(new Helmet.Ritterhelm());




      }




   /**
    * Erzeugt eine Truhe auf der angegebenen Kachel.
    * @param room Raum der Truhe
    * @param x freie Kachel
    * @param y freie Kachel
    * @return die Truhe
    */
   public Chest createChest(Room room, int x, int y) {
      Chest chest = new Chest(0, 0, 'C', main, items);
      chest.setstartposition(x, y, 1, 1);
      room.getEntities().add(chest);
      return chest;
   }

   /** Ein zum Level passender Fund, häufige Dinge öfter. */
   Item randomItem() {
      int level = main.getCurrentDungeonLevel();
      List<Item> fitting = new ArrayList<>();
      double total = 0;
      for (Object o : items) {
         Item item = (Item) o;
         if (item.getItemlvl() <= level) {
            fitting.add(item);
            total += item.getDroprate();
         }
      }
      double roll = Math.random() * total;
      for (Item item : fitting) {
         roll -= item.getDroprate();
         if (roll < 0) {
            return item;
         }
      }
      return fitting.isEmpty() ? null : fitting.get(fitting.size() - 1);
   }

   /** Seltene Ausrüstung, die zur Tiefe passt. */
   private List<Item> rareGear(int level) {
      List<Item> rare = new ArrayList<>();
      int lowest = Math.max(2, Math.min(5, level / 2));
      for (Object o : items) {
         Item item = (Item) o;
         if (!(item instanceof Trank) && item.getDroprate() <= RARE_DROPRATE
                 && item.getItemlvl() >= lowest && item.getItemlvl() <= level + 2) {
            rare.add(item);
         }
      }
      return rare;
   }

   /**
    * Verschlossene Truhe des Bossraums mit zwei seltenen Ausrüstungsteilen und
    * einem großen Trank.
    */
   public BossChest createBossChest(Room room, int x, int y, Random random) {
      List<Item> pool = rareGear(main.getCurrentDungeonLevel());
      Collections.shuffle(pool, random);
      LinkedList<Item> content = new LinkedList<>();
      for (int i = 0; i < 2 && i < pool.size(); i++) {
         content.add(pool.get(i));
      }
      content.add(new Heiltrank(Trank.Size.GROß, null));
      BossChest chest = new BossChest(main, new ArrayList<Item>(items));
      chest.setItems(content);
      chest.setstartposition(x, y, 1, 1);
      room.getEntities().add(chest);
      return chest;
   }

   /** Legt einen Fund beim Helden ab. */
   static void grant(Player p, Item item) {
      item.setPlayer(p);
      if (item instanceof Heiltrank) {
         switch (((Trank) item).getSize()) {
            case KLEIN:
               p.setSmallpotions(p.getSmallpotions() + 1);
               break;
            case MITTEL:
               p.setMediumpotions(p.getMediumpotions() + 1);
               break;
            default:
               p.setBigpotions(p.getBigpotions() + 1);
               break;
         }
      } else if (item instanceof Manatrank) {
         p.setManapotions(p.getManapotions() + 1);
      } else {
         p.getInventar().add(item);
      }
   }

      /**
    *
    * @return
    */
   public LinkedList getChestlist() {
            return chestlist;
      }

      /**
    *
    * @param chestlist
    */
   public void setChestlist(LinkedList chestlist) {
            this.chestlist = chestlist;
      }
}
