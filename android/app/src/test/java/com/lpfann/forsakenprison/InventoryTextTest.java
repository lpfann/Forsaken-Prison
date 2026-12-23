package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.Entities.Items.Armor.BodyArmor;
import Spiel.model.Entities.Items.Kurzbogen;
import Spiel.model.Entities.Items.Meisterbogen;
import Spiel.model.Entities.Items.Schwert;

import static org.junit.Assert.assertEquals;

public class InventoryTextTest {

    @Test
    public void rowLabelMatchesDesktopRendererFormat() {
        assertEquals("Dolch +1", InventoryText.rowLabel(new Schwert.Dolch()));
        assertEquals("Leichtes Hemd +1", InventoryText.rowLabel(new BodyArmor.LHemd()));
        assertEquals("Lederrüstung +4", InventoryText.rowLabel(new BodyArmor.Lederruestung()));
    }

    @Test
    public void weaponFormattingHandlesEquippedAndEmpty() {
        assertEquals("Keine Waffe", InventoryText.weaponName(null));
        assertEquals("0", InventoryText.weaponDamage(null));
        Schwert.Dolch dolch = new Schwert.Dolch();
        assertEquals("Dolch", InventoryText.weaponName(dolch));
        assertEquals("1", InventoryText.weaponDamage(dolch));
    }

    @Test
    public void bowFormattingShowsDamageAndRange() {
        assertEquals("Kein Bogen", InventoryText.bowLabel(null, "Kein Bogen"));
        assertEquals("Kurzbogen 2 Schaden, Rw 5",
                InventoryText.bowLabel(new Kurzbogen(), "Kein Bogen"));
        assertEquals("Meisterbogen 8 Schaden, Rw 8",
                InventoryText.bowLabel(new Meisterbogen(), "Kein Bogen"));
        assertEquals("Meisterbogen +8 Schaden, Rw 8",
                InventoryText.rowLabel(new Meisterbogen()));
    }

    @Test
    public void armorFormattingHandlesEquippedAndEmpty() {
        assertEquals("Kein Helm", InventoryText.armorLabel(null, "Kein Helm"));
        assertEquals("Lederrüstung 4 Def",
                InventoryText.armorLabel(new BodyArmor.Lederruestung(), "Keine Rüstung"));
        assertEquals("12", InventoryText.defenseLabel(12));
    }

    @Test
    public void statsSummaryShowsDefenseDamageAndCoins() {
        assertEquals("Verteidigung: 4   Schaden: 1   Münzen: 123",
                InventoryText.statsSummary(4, new Schwert.Dolch(), 123));
        assertEquals("Verteidigung: 0   Schaden: 0   Münzen: 0",
                InventoryText.statsSummary(0, null, 0));
    }

    @Test
    public void socketPartsSeparateNameAndStat() {
        assertEquals("Keine Waffe", InventoryText.weaponName(null));
        assertEquals("", InventoryText.weaponStat(null));
        assertEquals("Schaden: 1", InventoryText.weaponStat(new Schwert.Dolch()));

        assertEquals("Kein Bogen", InventoryText.bowName(null, "Kein Bogen"));
        assertEquals("", InventoryText.bowStat(null));
        assertEquals("Meisterbogen", InventoryText.bowName(new Meisterbogen(), "Kein Bogen"));
        assertEquals("8 Schaden, Rw 8", InventoryText.bowStat(new Meisterbogen()));

        assertEquals("Kein Helm", InventoryText.armorName(null, "Kein Helm"));
        assertEquals("", InventoryText.armorStat(null));
        assertEquals("Lederrüstung", InventoryText.armorName(
                new BodyArmor.Lederruestung(), "Keine Rüstung"));
        assertEquals("4 Def", InventoryText.armorStat(new BodyArmor.Lederruestung()));
    }

    @Test
    public void equipmentSummaryMentionsEverySlot() {
        String summary = InventoryText.equipmentSummary(new Schwert.Dolch(),
                new Kurzbogen(), new BodyArmor.Lederruestung(), null, null, null, null);
        assertEquals("Ausrüstung: Waffe Dolch (Schaden: 1), Bogen Kurzbogen 2 Schaden, Rw 5, "
                + "Helm Kein Helm, Rüstung Lederrüstung 4 Def, "
                + "Handschuhe Keine Handschuhe, Schild Kein Schild, "
                + "Stiefel Keine Schuhe", summary);
        String empty = InventoryText.equipmentSummary(null, null, null, null, null, null, null);
        assertEquals("Ausrüstung: Waffe Keine Waffe, Bogen Kein Bogen, Helm Kein Helm, "
                + "Rüstung Keine Rüstung, Handschuhe Keine Handschuhe, Schild Kein Schild, "
                + "Stiefel Keine Schuhe", empty);
    }
}
