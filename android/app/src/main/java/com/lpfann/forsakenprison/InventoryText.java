package com.lpfann.forsakenprison;

import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Bogen;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Waffe;

/**
 * Reine Textformatierung für den Inventar-Bildschirm (ohne Android-Abhängigkeiten).
 */
public final class InventoryText {

    private InventoryText() {
    }

    /** Zeilenbeschriftung wie im Desktop-ItemListRenderer: "Name +Stat". */
    public static String rowLabel(Item item) {
        return item.getName() + " +" + item.showStat();
    }

    public static String weaponName(Waffe weapon) {
        return weapon == null ? "Keine Waffe" : weapon.getName();
    }

    public static String weaponDamage(Waffe weapon) {
        return Integer.toString(weapon == null ? 0 : weapon.getDamage());
    }

    public static String bowLabel(Bogen bogen, String emptyText) {
        if (bogen == null) {
            return emptyText;
        }
        return bogen.getName() + " " + bogen.showStat();
    }

    public static String armorLabel(Armor armor, String emptyText) {
        if (armor == null) {
            return emptyText;
        }
        return armor.getName() + " " + armor.showStat() + " Def";
    }

    public static String defenseLabel(int defence) {
        return Integer.toString(defence);
    }

    public static String statsSummary(int defence, Waffe weapon, int coins) {
        return "Verteidigung: " + defenseLabel(defence)
                + "   Schaden: " + weaponDamage(weapon)
                + "   Münzen: " + coins;
    }
}
