package com.lpfann.forsakenprison;

import Spiel.model.Entities.Items.Armor.Armor;
import Spiel.model.Entities.Items.Armor.Armor.Armortype;
import Spiel.model.Entities.Items.Armor.BodyArmor;
import Spiel.model.Entities.Items.Armor.Shield;
import Spiel.model.Entities.Items.Item;
import Spiel.model.Entities.Items.Meisterbogen;
import Spiel.model.Entities.Items.Schwert;
import Spiel.model.Entities.Player;
import Spiel.model.MainModel;
import Spiel.model.Skill;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HeroStatsTest {

    /** Neuer Held; der Startbogen liegt im Rucksack und wird angelegt. */
    private static Player hero() {
        Player p = new MainModel().getPlayer();
        p.getInventar().getFirst().setPlayer(p);
        p.getInventar().getFirst().useItem();
        return p;
    }

    private static <T extends Item> T give(Player p, T item) {
        item.setPlayer(p);
        p.getInventar().add(item);
        return item;
    }

    private static double get(Player p, HeroStats.Stat s) {
        return HeroStats.of(p, 1).get(s);
    }

    @Test
    public void valuesAreTheOnesCombatUses() {
        Player p = hero();
        give(p, new Schwert.Frostschwert()).useItem();
        give(p, new BodyArmor.Lederruestung()).useItem();
        assertEquals(p.getDmg(), get(p, HeroStats.Stat.MELEE), 1e-9);
        assertEquals(p.getDefence(), get(p, HeroStats.Stat.DEFENCE), 1e-9);
        assertEquals(p.getBogen().getDamage() + p.getBasedamage(),
                get(p, HeroStats.Stat.BOW), 1e-9);
        assertEquals(p.getBogen().getRange(), get(p, HeroStats.Stat.RANGE), 1e-9);
        assertEquals(p.getMaxhp(), get(p, HeroStats.Stat.MAX_HP), 1e-9);
        // NPC.attack: def / (3 * Stufe des Angreifers + def)
        assertEquals(100.0 * 4 / (3 * 2 + 4),
                HeroStats.of(p, 2).get(HeroStats.Stat.REDUCTION), 1e-9);
    }

    @Test
    public void skillsAreIncluded() {
        Player p = hero();
        while (p.getLvl() < 12) {
            p.increaseLevel();
        }
        for (Skill s : new Skill[]{Skill.KRAFT, Skill.DICKE_HAUT, Skill.SCHARFSCHUETZE}) {
            if (s.prerequisite() != null) {
                p.learn(s.prerequisite());
            }
            assertTrue(s.name(), p.learn(s));
        }
        assertEquals(p.getDmg() * 1.15, get(p, HeroStats.Stat.MELEE), 1e-9);
        assertEquals((p.getBogen().getDamage() + p.getBasedamage()) * 1.2,
                get(p, HeroStats.Stat.BOW), 1e-9);
        assertEquals(p.getDefence(), get(p, HeroStats.Stat.DEFENCE), 1e-9);
    }

    @Test
    public void attackSpeedMatchesTheSwordCooldown() {
        Player p = hero();
        assertEquals(2.0, get(p, HeroStats.Stat.ATTACK_SPEED), 1e-9);
        give(p, new Schwert.Dolch()).useItem();
        assertEquals(2.2, get(p, HeroStats.Stat.ATTACK_SPEED), 1e-9);
    }

    @Test
    public void previewEqualsReallyEquippingAndDoesNotMutate() {
        for (Item item : new Item[]{new Schwert.Zweihänder(), new Meisterbogen(),
                new Shield.GoldenesSchild()}) {
            Player p = hero();
            give(p, item);
            int dmg = p.getDmg();
            int def = p.getDefence();
            HeroStats preview = HeroStats.preview(p, item, 3);
            assertEquals(dmg, p.getDmg());
            assertEquals(def, p.getDefence());
            item.useItem();
            HeroStats real = HeroStats.of(p, 3);
            for (HeroStats.Stat s : HeroStats.Stat.values()) {
                assertEquals(s.name(), real.get(s), preview.get(s), 1e-9);
            }
        }
    }

    @Test
    public void comparisonListsAffectedStatsWithDirection() {
        Player p = hero();
        give(p, new BodyArmor.Goldruestung()).useItem();
        Armor shirt = give(p, new BodyArmor.LHemd());
        List<HeroStats.Change> changes = HeroStats.compare(p, shirt, 1);
        assertEquals(2, changes.size());
        assertEquals(HeroStats.Stat.DEFENCE, changes.get(0).stat);
        assertEquals(-1, changes.get(0).sign());
        assertEquals("Verteidigung 12 → 1 ▼ 11", changes.get(0).text());

        List<HeroStats.Change> sword = HeroStats.compare(p, give(p, new Schwert.Dolch()), 1);
        assertEquals(HeroStats.Stat.MELEE, sword.get(0).stat);
        assertEquals("Nahkampfschaden 3 → 4 ▲ 1", sword.get(0).text());
        assertEquals("Angriffstempo 2/s → 2,2/s ▲ 0,2", sword.get(1).text());
    }

    @Test
    public void consumablesHaveNoComparison() {
        Player p = hero();
        assertTrue(HeroStats.compare(p, new Spiel.model.Entities.Items.Heiltrank(
                Spiel.model.Entities.Items.Trank.Size.KLEIN, p), 1).isEmpty());
    }

    @Test
    public void unequippingMovesTheItemToTheBackpack() {
        Player p = hero();
        Armor body = give(p, new BodyArmor.Lederruestung());
        body.useItem();
        Schwert sword = give(p, new Schwert.Frostschwert());
        sword.useItem();
        assertTrue(p.unequipArmor(Armortype.BodyArmor));
        assertNull(p.getArmor(Armortype.BodyArmor));
        assertEquals(0, p.getDefence());
        assertTrue(p.getInventar().contains(body));
        assertFalse(p.unequipArmor(Armortype.BodyArmor));
        assertTrue(p.unequipWeapon());
        assertEquals(p.getBasedamage(), p.getDmg());
        assertTrue(p.getInventar().contains(sword));
        assertTrue(p.unequipBow());
        assertNull(p.getBogen());
        assertFalse(p.unequipBow());
    }

    @Test
    public void levelAndRarityAreNamed() {
        assertEquals("Stufe 1 · Gewöhnlich", InventoryText.quality(new Schwert.Dolch()));
        assertEquals("Stufe 3 · Ungewöhnlich", InventoryText.quality(new Schwert.Frostschwert()));
        assertEquals("Stufe 5 · Selten", InventoryText.quality(new Schwert.Donnerschwert()));
        assertEquals("Stufe 10 · Episch", InventoryText.quality(new Shield.GoldenesSchild()));
    }
}
