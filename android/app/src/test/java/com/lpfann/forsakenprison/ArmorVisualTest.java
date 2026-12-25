package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class ArmorVisualTest {

    @Test
    public void noArmorHasTierNoneAndHiddenStyle() {
        ArmorVisual.Style style = ArmorVisual.classify(0, 0, 0, 0, 0);
        assertEquals(ArmorVisual.TIER_NONE, style.tier);
        assertEquals(0, style.totalDefence);
        assertFalse(style.visible());
        assertFalse(style.hasBody);
        assertFalse(style.hasHelmet);
        assertFalse(style.hasShield);
        assertFalse(style.hasGloves);
        assertFalse(style.hasShoes);
        assertEquals(0, style.highlightColor);
        assertEquals(0, style.midColor);
        assertEquals(0, style.darkColor);
    }

    @Test
    public void negativeDefenceIsClampedToNoArmor() {
        ArmorVisual.Style style = ArmorVisual.classify(-5, -1, 0, -3, 0);
        assertEquals(ArmorVisual.TIER_NONE, style.tier);
        assertEquals(0, style.totalDefence);
        assertFalse(style.visible());
    }

    @Test
    public void tierThresholdsAreDeterministic() {
        assertEquals(ArmorVisual.TIER_NONE, ArmorVisual.tierForTotal(0));
        assertEquals(ArmorVisual.TIER_LIGHT, ArmorVisual.tierForTotal(1));
        assertEquals(ArmorVisual.TIER_LIGHT, ArmorVisual.tierForTotal(4));
        assertEquals(ArmorVisual.TIER_IRON, ArmorVisual.tierForTotal(5));
        assertEquals(ArmorVisual.TIER_IRON, ArmorVisual.tierForTotal(10));
        assertEquals(ArmorVisual.TIER_STEEL, ArmorVisual.tierForTotal(11));
        assertEquals(ArmorVisual.TIER_STEEL, ArmorVisual.tierForTotal(19));
        assertEquals(ArmorVisual.TIER_GOLD, ArmorVisual.tierForTotal(20));
        assertEquals(ArmorVisual.TIER_GOLD, ArmorVisual.tierForTotal(44));
    }

    @Test
    public void classifySetsFlagsAndPaletteFromParts() {
        // Leichte Teile (3 + 1 = 4) -> leichter Tier (Braun-Bronze).
        ArmorVisual.Style light = ArmorVisual.classify(3, 1, 0, 0, 0);
        assertEquals(4, light.totalDefence);
        assertEquals(ArmorVisual.TIER_LIGHT, light.tier);
        assertTrue(light.hasBody);
        assertTrue(light.hasHelmet);
        assertFalse(light.hasShield);
        assertEquals(ArmorVisual.highlightColor(ArmorVisual.TIER_LIGHT),
                light.highlightColor);

        // Eisenrüstung (6) + Eisenhelm (3) -> Eisen-Tier (Blaustahl).
        ArmorVisual.Style iron = ArmorVisual.classify(6, 3, 0, 0, 0);
        assertEquals(9, iron.totalDefence);
        assertEquals(ArmorVisual.TIER_IRON, iron.tier);
        assertTrue(iron.hasBody);
        assertTrue(iron.hasHelmet);
        assertFalse(iron.hasShield);

        // Eisenrüstung (6) + Eisenhelm (3) + Eisenschild (5) -> Stahl-Tier.
        ArmorVisual.Style steel = ArmorVisual.classify(6, 3, 5, 0, 0);
        assertEquals(14, steel.totalDefence);
        assertEquals(ArmorVisual.TIER_STEEL, steel.tier);
        assertTrue(steel.hasShield);
        assertTrue(steel.hasHelmet);
        assertTrue(steel.hasBody);
        assertFalse(steel.hasGloves);
        assertFalse(steel.hasShoes);

        ArmorVisual.Style full = ArmorVisual.classify(12, 5, 10, 9, 8);
        assertEquals(44, full.totalDefence);
        assertEquals(ArmorVisual.TIER_GOLD, full.tier);
        assertTrue(full.hasBody && full.hasHelmet && full.hasShield
                && full.hasGloves && full.hasShoes);
    }

    @Test
    public void shieldOnlySetsShieldFlagAndLightTier() {
        ArmorVisual.Style style = ArmorVisual.classify(0, 0, 1, 0, 0);
        assertEquals(1, style.totalDefence);
        assertEquals(ArmorVisual.TIER_LIGHT, style.tier);
        assertTrue(style.hasShield);
        assertFalse(style.hasBody);
        assertFalse(style.hasHelmet);
        assertFalse(style.hasGloves);
        assertFalse(style.hasShoes);
    }

    @Test
    public void paletteColorsAreOpaqueDistinctAndDeterministic() {
        for (int tier = 1; tier <= ArmorVisual.MAX_TIER; tier++) {
            int hi = ArmorVisual.highlightColor(tier);
            int mid = ArmorVisual.midColor(tier);
            int dark = ArmorVisual.darkColor(tier);
            assertEquals(0xFF, (hi >>> 24) & 0xFF);
            assertEquals(0xFF, (mid >>> 24) & 0xFF);
            assertEquals(0xFF, (dark >>> 24) & 0xFF);
            assertEquals(hi, ArmorVisual.highlightColor(tier));
            assertEquals(mid, ArmorVisual.midColor(tier));
            assertEquals(dark, ArmorVisual.darkColor(tier));
        }
        assertNotEquals(ArmorVisual.midColor(ArmorVisual.TIER_LIGHT),
                ArmorVisual.midColor(ArmorVisual.TIER_IRON));
        assertNotEquals(ArmorVisual.midColor(ArmorVisual.TIER_IRON),
                ArmorVisual.midColor(ArmorVisual.TIER_STEEL));
        assertNotEquals(ArmorVisual.midColor(ArmorVisual.TIER_STEEL),
                ArmorVisual.midColor(ArmorVisual.TIER_GOLD));
        // Außerhalb der Tiers wird geklemmt.
        assertEquals(ArmorVisual.highlightColor(0), ArmorVisual.highlightColor(-7));
        assertEquals(ArmorVisual.highlightColor(ArmorVisual.MAX_TIER),
                ArmorVisual.highlightColor(99));
    }

    @Test
    public void shieldTintIsOpaqueAndFallsBackForNoArmor() {
        int tint = ArmorVisual.shieldTint(ArmorVisual.TIER_GOLD);
        assertEquals(0xFF, (tint >>> 24) & 0xFF);
        assertEquals(tint, ArmorVisual.shieldTint(ArmorVisual.TIER_GOLD));
        assertEquals(ArmorVisual.shieldTint(ArmorVisual.TIER_LIGHT),
                ArmorVisual.shieldTint(ArmorVisual.TIER_NONE));
        assertNotEquals(ArmorVisual.shieldTint(ArmorVisual.TIER_LIGHT),
                ArmorVisual.shieldTint(ArmorVisual.TIER_GOLD));
    }

    @Test
    public void classifyIsRepeatable() {
        ArmorVisual.Style a = ArmorVisual.classify(4, 2, 3, 1, 1);
        ArmorVisual.Style b = ArmorVisual.classify(4, 2, 3, 1, 1);
        assertEquals(a.totalDefence, b.totalDefence);
        assertEquals(a.tier, b.tier);
        assertEquals(a.hasBody, b.hasBody);
        assertEquals(a.hasHelmet, b.hasHelmet);
        assertEquals(a.hasShield, b.hasShield);
        assertEquals(a.hasGloves, b.hasGloves);
        assertEquals(a.hasShoes, b.hasShoes);
        assertEquals(a.highlightColor, b.highlightColor);
        assertEquals(a.midColor, b.midColor);
        assertEquals(a.darkColor, b.darkColor);
    }
}
