package com.lpfann.forsakenprison;

import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Bogen;
import Spiel.model.Entities.Items.Heiltrank;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Manatrank;
import Spiel.model.Entities.Items.Trank;
import Spiel.model.Entities.Items.Waffe;

/**
 * Reine Textformatierung für den Inventar-Bildschirm (ohne Android-Abhängigkeiten).
 */
public final class InventoryText {

    private InventoryText() {
    }

    /**
     * Erste Zeile einer Rucksack-Karte: "Name +Stat", bei Tränken nur der
     * Name (deren showStat() ist null) und bei Bögen "Name +Schaden".
     */
    public static String rowLabel(Item item) {
        if (item == null) {
            return "";
        }
        String name = item.getName() == null ? "" : item.getName();
        if (item instanceof Bogen) {
            return name + " +" + ((Bogen) item).getDamage();
        }
        String stat = item.showStat();
        if (stat == null || stat.isEmpty()) {
            return name;
        }
        return name + " +" + stat;
    }

    /**
     * Zweite, konsistente Stat-/Beschreibungszeile einer Rucksack-Karte:
     * Waffen "Schaden: X", Bögen "Schaden: X, Rw: Y", Rüstung "X Def",
     * Tränke mit Heil-/Manawirkung.
     */
    public static String rowDetail(Item item) {
        if (item == null) {
            return "";
        }
        if (item instanceof Waffe) {
            return weaponStat((Waffe) item);
        }
        if (item instanceof Bogen) {
            return bowStat((Bogen) item);
        }
        if (item instanceof Armor) {
            return armorStat((Armor) item);
        }
        if (item instanceof Trank) {
            return potionDetail((Trank) item);
        }
        String stat = item.showStat();
        return stat == null || stat.isEmpty() ? "Gegenstand" : stat;
    }

    static String potionDetail(Trank potion) {
        if (potion == null) {
            return "";
        }
        int amount;
        switch (potion.getSize()) {
            case MITTEL:
                amount = 50;
                break;
            case GROß:
                amount = 100;
                break;
            case KLEIN:
            default:
                amount = 20;
                break;
        }
        if (potion instanceof Heiltrank) {
            return "Heilung: " + amount + " HP";
        }
        if (potion instanceof Manatrank) {
            return "Mana: " + amount + " MP";
        }
        return "Trank";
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
        if (bogen == null) {
            return "";
        }
        return "Schaden: " + bogen.getDamage() + ", Rw: " + bogen.getRange();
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
