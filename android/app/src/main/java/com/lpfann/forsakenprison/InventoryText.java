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

    /** Kurze Schadenszeile für den Waffen-Socket. */
    public static String weaponStat(Waffe weapon) {
        if (weapon == null) {
            return "";
        }
        return "Schaden: " + weaponDamage(weapon);
    }

    public static String bowLabel(Bogen bogen, String emptyText) {
        if (bogen == null) {
            return emptyText;
        }
        return bogen.getName() + " " + bogen.showStat();
    }

    public static String bowName(Bogen bogen, String emptyText) {
        return bogen == null ? emptyText : bogen.getName();
    }

    public static String bowStat(Bogen bogen) {
        return bogen == null ? "" : bogen.showStat();
    }

    public static String armorLabel(Armor armor, String emptyText) {
        if (armor == null) {
            return emptyText;
        }
        return armor.getName() + " " + armor.showStat() + " Def";
    }

    public static String armorName(Armor armor, String emptyText) {
        return armor == null ? emptyText : armor.getName();
    }

    public static String armorStat(Armor armor) {
        return armor == null ? "" : armor.showStat() + " Def";
    }

    public static String defenseLabel(int defence) {
        return Integer.toString(defence);
    }

    public static String statsSummary(int defence, Waffe weapon, int coins) {
        return "Verteidigung: " + defenseLabel(defence)
                + "   Schaden: " + weaponDamage(weapon)
                + "   Münzen: " + coins;
    }

    /** Accessibility-Zusammenfassung der kompletten Ausrüstung. */
    public static String equipmentSummary(Waffe weapon, Bogen bow, Armor body,
                                          Armor helmet, Armor gloves, Armor shield,
                                          Armor shoes) {
        StringBuilder sb = new StringBuilder("Ausrüstung: ");
        sb.append("Waffe ").append(weaponName(weapon));
        if (weapon != null) {
            sb.append(" (").append(weaponStat(weapon)).append(")");
        }
        sb.append(", Bogen ").append(bowLabel(bow, "Kein Bogen"));
        sb.append(", Helm ").append(armorLabel(helmet, "Kein Helm"));
        sb.append(", Rüstung ").append(armorLabel(body, "Keine Rüstung"));
        sb.append(", Handschuhe ").append(armorLabel(gloves, "Keine Handschuhe"));
        sb.append(", Schild ").append(armorLabel(shield, "Kein Schild"));
        sb.append(", Stiefel ").append(armorLabel(shoes, "Keine Schuhe"));
        return sb.toString();
    }
}
