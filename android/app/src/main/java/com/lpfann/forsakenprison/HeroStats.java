package com.lpfann.forsakenprison;

import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Armor.Armor.Armortype;
import Spiel.model.Entities.Items.Bogen;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Waffe;
import Spiel.model.Entities.Player;
import Spiel.model.Skill;
import Spiel.model.SkillTuning;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Die Heldenwerte, auf die Ausrüstung wirkt, gerechnet wie im Kampf
 * ({@code Player.strike/strikeBow/slash}, {@code NPC.attack}).
 */
final class HeroStats {

    enum Stat {
        MELEE("Nahkampfschaden", "Schaden je Hieb: Grundschaden + Waffe, "
                + "vor der Verteidigung des Gegners."),
        ATTACK_SPEED("Angriffstempo", "Höchstens so viele Nahkampfhiebe pro Sekunde."),
        BOW("Bogenschaden", "Schaden je Pfeil: Grundschaden + Bogen."),
        RANGE("Reichweite", "So viele Felder weit fliegt ein Pfeil."),
        DEFENCE("Verteidigung", "Summe der Rüstungsteile; wirkt gegen Gegner, "
                + "nicht gegen Lava und Stacheln."),
        REDUCTION("Schadensschutz", "So viel Schaden fängt deine Verteidigung bei "
                + "Gegnern dieser Ebene ab."),
        MAX_HP("Max. Leben", "Wächst durch Stufen und Fertigkeiten, nicht durch Gegenstände.");

        final String label;
        final String explanation;

        Stat(String label, String explanation) {
            this.label = label;
            this.explanation = explanation;
        }

        /** Höchstens eine Nachkommastelle, mit Komma. */
        String number(double value) {
            long tenths = Math.round(value * 10);
            return tenths % 10 == 0 ? Long.toString(tenths / 10)
                    : String.format(Locale.GERMANY, "%.1f", tenths / 10.0);
        }

        String format(double value) {
            switch (this) {
                case ATTACK_SPEED:
                    return number(value) + "/s";
                case REDUCTION:
                    return Math.round(value) + " %";
                case RANGE:
                    return number(value) + (value == 1 ? " Feld" : " Felder");
                default:
                    return number(value);
            }
        }
    }

    /** Unterschied eines Werts zwischen jetziger und neuer Ausrüstung. */
    static final class Change {
        final Stat stat;
        final double before;
        final double after;

        Change(Stat stat, double before, double after) {
            this.stat = stat;
            this.before = before;
            this.after = after;
        }

        int sign() {
            return Math.abs(after - before) < 0.05 ? 0 : after > before ? 1 : -1;
        }

        String text() {
            String text = stat.label + " " + stat.format(before) + " → " + stat.format(after);
            if (sign() == 0) {
                return text + " =";
            }
            double delta = Math.abs(after - before);
            return text + (sign() > 0 ? " ▲ " : " ▼ ")
                    + (stat == Stat.REDUCTION ? Math.round(delta) + " %" : stat.number(delta));
        }
    }

    private final double[] values = new double[Stat.values().length];

    private HeroStats(Player p, Waffe weapon, Bogen bow, int defence, int enemyLevel) {
        int base = p.getBasedamage();
        set(Stat.MELEE, (base + (weapon == null ? 0 : weapon.getDamage()))
                * (p.hasSkill(Skill.KRAFT) ? 1 + SkillTuning.KRAFT_PERCENT / 100.0 : 1)
                * (p.hasSkill(Skill.BERSERKER) ? 1 + SkillTuning.BERSERKER_PERCENT / 100.0 : 1)
                * (p.hasSkill(Skill.VERGELTUNG)
                ? 1 + SkillTuning.VERGELTUNG_DAMAGE_PERCENT / 100.0 : 1));
        // Cooldown: delay * attackspeed > 500 ms
        set(Stat.ATTACK_SPEED, 2 * (weapon == null ? 1 : weapon.getAttackspeed()));
        set(Stat.BOW, bow == null ? 0 : (base + bow.getDamage())
                * (p.hasSkill(Skill.SCHARFSCHUETZE) ? 1 + SkillTuning.BOW_PERCENT / 100.0 : 1)
                * (p.hasSkill(Skill.VERGELTUNG)
                ? 1 + SkillTuning.VERGELTUNG_DAMAGE_PERCENT / 100.0 : 1));
        set(Stat.RANGE, bow == null ? 0 : bow.getRange());
        set(Stat.DEFENCE, defence);
        int level = Math.max(1, enemyLevel);
        set(Stat.REDUCTION, 100.0 * defence / (3.0 * level + defence));
        set(Stat.MAX_HP, p.getMaxhp());
    }

    private void set(Stat s, double value) {
        values[s.ordinal()] = value;
    }

    double get(Stat s) {
        return values[s.ordinal()];
    }

    static HeroStats of(Player p, int enemyLevel) {
        return new HeroStats(p, p.getWeapon(), p.getBogen(), p.getDefence(), enemyLevel);
    }

    /** Werte, als wäre {@code item} angelegt; der Held bleibt unverändert. */
    static HeroStats preview(Player p, Item item, int enemyLevel) {
        Waffe weapon = item instanceof Waffe ? (Waffe) item : p.getWeapon();
        Bogen bow = item instanceof Bogen ? (Bogen) item : p.getBogen();
        int defence = p.getDefence();
        if (item instanceof Armor) {
            Armor old = p.getArmor(((Armor) item).getType());
            defence += ((Armor) item).getDefence() - (old == null ? 0 : old.getDefence());
        }
        return new HeroStats(p, weapon, bow, defence, enemyLevel);
    }

    /** Alle Werte, die diese Gegenstandsart beeinflusst; leer bei Verbrauchsgütern. */
    static List<Change> compare(Player p, Item item, int enemyLevel) {
        Stat[] affected;
        if (item instanceof Waffe) {
            affected = new Stat[]{Stat.MELEE, Stat.ATTACK_SPEED};
        } else if (item instanceof Bogen) {
            affected = new Stat[]{Stat.BOW, Stat.RANGE};
        } else if (item instanceof Armor) {
            affected = new Stat[]{Stat.DEFENCE, Stat.REDUCTION};
        } else {
            affected = new Stat[0];
        }
        HeroStats now = of(p, enemyLevel);
        HeroStats next = preview(p, item, enemyLevel);
        List<Change> changes = new ArrayList<>();
        for (Stat s : affected) {
            changes.add(new Change(s, now.get(s), next.get(s)));
        }
        return changes;
    }

    /** Das angelegte Gegenstück zu {@code item}, sonst {@code null}. */
    static Item equippedCounterpart(Player p, Item item) {
        if (item instanceof Waffe) {
            return p.getWeapon();
        }
        if (item instanceof Bogen) {
            return p.getBogen();
        }
        if (item instanceof Armor) {
            Armortype type = ((Armor) item).getType();
            return type == null ? null : p.getArmor(type);
        }
        return null;
    }
}
