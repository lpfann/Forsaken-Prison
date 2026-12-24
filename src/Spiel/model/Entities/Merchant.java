package Spiel.model.Entities;

import Spiel.View.Observer;
import Spiel.model.Entities.Items.Armor.BodyArmor;
import Spiel.model.Entities.Items.Armor.Gloves;
import Spiel.model.Entities.Items.Armor.Helmet;
import Spiel.model.Entities.Items.Armor.Shield;
import Spiel.model.Entities.Items.Armor.Shoes;
import Spiel.model.Entities.Items.Heiltrank;
import Spiel.model.Entities.Items.Manatrank;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Kriegsbogen;
import Spiel.model.Entities.Items.Kurzbogen;
import Spiel.model.Entities.Items.Langbogen;
import Spiel.model.Entities.Items.Meisterbogen;
import Spiel.model.Entities.Items.Schwert;
import Spiel.model.Entities.Items.Trank;
import Spiel.model.MainModel;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Friedlicher Händler: steht still und verkauft einen kleinen Zufallsbestand. */
public class Merchant extends NPC {

   private static final long serialVersionUID = 1L;

   /** Ein Angebot; jedes kann genau einmal gekauft werden. */
   public static final class Offer implements Serializable {

      private static final long serialVersionUID = 1L;
      private final Item item;
      private final int price;
      private boolean sold;

      Offer(Item item, int price) {
         this.item = item;
         this.price = price;
      }

      public Item getItem() {
         return item;
      }

      public int getPrice() {
         return price;
      }

      public boolean isSold() {
         return sold;
      }
   }

   private final ArrayList<Offer> offers = new ArrayList<>();

   public Merchant(MainModel main, Random random) {
      super(0, 0, 'N', main);
      setName("Händler");
      stock(main.getCurrentDungeonLevel(), random);
   }

   private void stock(int level, Random random) {
      add(new Heiltrank(Trank.Size.KLEIN, null));
      add(new Heiltrank(level >= 4 && random.nextBoolean() ? Trank.Size.GROß
              : Trank.Size.MITTEL, null));
      add(pick(level, random, Arrays.<Item>asList(new Schwert.Dolch(),
              new Schwert.Kurzschwert(), new Schwert.Flammenschwert(),
              new Schwert.Frostschwert(), new Schwert.Grasklinge(),
              new Schwert.Donnerschwert(), new Schwert.MagischesSchwert(),
              new Schwert.Zweihänder(), new Kurzbogen(), new Langbogen(),
              new Kriegsbogen(), new Meisterbogen())));
      List<List<Item>> slots = new ArrayList<>();
      slots.add(Arrays.<Item>asList(new BodyArmor.LHemd(), new BodyArmor.DHemd(),
              new BodyArmor.Lederruestung(), new BodyArmor.Eisenruestung(),
              new BodyArmor.Bronzeruestung(), new BodyArmor.Silberruestung(),
              new BodyArmor.Goldruestung()));
      slots.add(Arrays.<Item>asList(new Gloves.Lederhandschuhe(), new Gloves.GLederhandschuhe(),
              new Gloves.VLederhandschuhe(), new Gloves.BrauneLederhandschuhe(),
              new Gloves.GenieteteHandschuhe(), new Gloves.EisenplattenHandschuhe(),
              new Gloves.BlutroteHandschuhe()));
      slots.add(Arrays.<Item>asList(new Shoes.Stoffschuhe(), new Shoes.WaldlaeuferSchuhe(),
              new Shoes.GepanzerteSandalen(), new Shoes.Plattenschuhe(),
              new Shoes.HermesStiefel(), new Shoes.SchwarzeStiefel(),
              new Shoes.BlutroteSchuhe()));
      slots.add(Arrays.<Item>asList(new Shield.Holzschild(), new Shield.VerstaerktesHolzschild(),
              new Shield.Wappenschild(), new Shield.VerstaerktesWappenschild(),
              new Shield.RundesEisenschild(), new Shield.GehaertetesRundesEisenschild(),
              new Shield.EisernesWappenschild(), new Shield.Plattenschild(),
              new Shield.RundesPlattenschild(), new Shield.GoldenesSchild()));
      slots.add(Arrays.<Item>asList(new Helmet.Kappe(), new Helmet.LederHelm(),
              new Helmet.Eisenhelm(), new Helmet.Kriegshelm(), new Helmet.Ritterhelm()));
      Collections.shuffle(slots, random);
      add(pick(level, random, slots.get(0)));
      add(pick(level, random, slots.get(1)));
      add(new Manatrank(Trank.Size.MITTEL));
   }

   /**
    * Zufällig aus den Stufen {@code level - 1 .. level + 1}; gibt es dort
    * nichts, das beste darunter.
    */
   private static Item pick(int level, Random random, List<Item> all) {
      List<Item> fitting = new ArrayList<>();
      Item best = all.get(0);
      for (Item item : all) {
         if (item.getItemlvl() > level + 1) {
            continue;
         }
         if (item.getItemlvl() >= level - 1) {
            fitting.add(item);
         }
         if (item.getItemlvl() > best.getItemlvl()) {
            best = item;
         }
      }
      return fitting.isEmpty() ? best : fitting.get(random.nextInt(fitting.size()));
   }

   private void add(Item item) {
      int price;
      if (item instanceof Trank) {
         Trank.Size size = ((Trank) item).getSize();
         price = size == Trank.Size.KLEIN ? 15 : size == Trank.Size.MITTEL ? 35 : 70;
      } else {
         price = Math.max(20, item.itemPrice() * 2);
      }
      offers.add(new Offer(item, price));
   }

   public List<Offer> getOffers() {
      return Collections.unmodifiableList(offers);
   }

   /** @return true, wenn bezahlt und übergeben wurde */
   public boolean buy(int index, Player player) {
      if (index < 0 || index >= offers.size()) {
         return false;
      }
      Offer offer = offers.get(index);
      if (offer.sold || player.getHp() <= 0 || player.getCoins() < offer.price) {
         return false;
      }
      offer.sold = true;
      player.setCoins(player.getCoins() - offer.price);
      Item item = offer.item;
      if (item instanceof Heiltrank) {
         Trank.Size size = ((Trank) item).getSize();
         if (size == Trank.Size.KLEIN) {
            player.setSmallpotions(player.getSmallpotions() + 1);
         } else if (size == Trank.Size.MITTEL) {
            player.setMediumpotions(player.getMediumpotions() + 1);
         } else {
            player.setBigpotions(player.getBigpotions() + 1);
         }
      } else if (item instanceof Manatrank) {
         player.setManapotions(player.getManapotions() + 1);
      } else {
         item.setPlayer(player);
         player.getInventar().add(item);
      }
      getMain().notifyObserver(Observer.transEnum.playerstats);
      getMain().notifyObserver(Observer.sounds.buy);
      return true;
   }

   @Override
   public void doLogic(long delta) {
   }

   @Override
   public int getLevel() {
      return getMain().getCurrentDungeonLevel();
   }
}
