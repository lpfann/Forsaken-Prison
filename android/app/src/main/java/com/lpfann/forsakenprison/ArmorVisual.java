package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer, die aus den ausgerüsteten Rüstungsteilen des Spielers
 * (Verteidigungswerte) einen sichtbaren Rüstungs-Tier samt Farbpalette und
 * Anzeige-Flags ableitet. Android-frei und unit-testbar.
 */
public final class ArmorVisual {

    public static final int TIER_NONE = 0;
    public static final int TIER_LIGHT = 1;   // Leder/Stoff, warmes Braun-Bronze
    public static final int TIER_IRON = 2;    // Eisen, kühles Blaustahl
    public static final int TIER_STEEL = 3;   // schwerer Stahl, helles Silber
    public static final int TIER_GOLD = 4;    // Gold/Platte, leuchtendes Gold
    public static final int MAX_TIER = TIER_GOLD;

    /** Obergrenzen der Gesamtverteidigung für Tier 1..3 (darüber Tier 4). */
    public static final int LIGHT_MAX_DEFENCE = 4;
    public static final int IRON_MAX_DEFENCE = 10;
    public static final int STEEL_MAX_DEFENCE = 19;

    public static final int[] HIGHLIGHT_COLORS = {
            0x00000000,
            0xFFD6A45C,
            0xFF9FB6CC,
            0xFFE8F1FA,
            0xFFFFE58A
    };

    public static final int[] MID_COLORS = {
            0x00000000,
            0xFF9A6A32,
            0xFF5F7488,
            0xFFAEBECC,
            0xFFD4A53A
    };

    public static final int[] DARK_COLORS = {
            0x00000000,
            0xFF4E3218,
            0xFF32414F,
            0xFF5E7080,
            0xFF8A6218
    };

    private ArmorVisual() {
    }

    /** Unveränderliches Ergebnis der Rüstungsanalyse (Snapshot-tauglich). */
    public static final class Style {
        public final int totalDefence;
        public final int tier;
        public final boolean hasBody;
        public final boolean hasHelmet;
        public final boolean hasShield;
        public final boolean hasGloves;
        public final boolean hasShoes;
        public final int highlightColor;
        public final int midColor;
        public final int darkColor;

        Style(int totalDefence, int tier, boolean hasBody, boolean hasHelmet,
              boolean hasShield, boolean hasGloves, boolean hasShoes) {
            this.totalDefence = totalDefence;
            this.tier = tier;
            this.hasBody = hasBody;
            this.hasHelmet = hasHelmet;
            this.hasShield = hasShield;
            this.hasGloves = hasGloves;
            this.hasShoes = hasShoes;
            this.highlightColor = highlightColor(tier);
            this.midColor = midColor(tier);
            this.darkColor = darkColor(tier);
        }

        public boolean visible() {
            return tier != TIER_NONE;
        }
    }

    /** Leitet aus den fünf Slot-Verteidigungswerten den Anzeige-Stil ab. */
    public static Style classify(int bodyDef, int helmetDef, int shieldDef,
                                 int glovesDef, int shoesDef) {
        int body = clampDef(bodyDef);
        int helmet = clampDef(helmetDef);
        int shield = clampDef(shieldDef);
        int gloves = clampDef(glovesDef);
        int shoes = clampDef(shoesDef);
        int total = body + helmet + shield + gloves + shoes;
        return new Style(total, tierForTotal(total), body > 0, helmet > 0,
                shield > 0, gloves > 0, shoes > 0);
    }

    /** Tier aus der Gesamtverteidigung: 0 = keine, 1..4 = steigende Optik. */
    public static int tierForTotal(int totalDefence) {
        if (totalDefence <= 0) {
            return TIER_NONE;
        }
        if (totalDefence <= LIGHT_MAX_DEFENCE) {
            return TIER_LIGHT;
        }
        if (totalDefence <= IRON_MAX_DEFENCE) {
            return TIER_IRON;
        }
        if (totalDefence <= STEEL_MAX_DEFENCE) {
            return TIER_STEEL;
        }
        return TIER_GOLD;
    }

    public static int highlightColor(int tier) {
        return colorAt(HIGHLIGHT_COLORS, tier);
    }

    public static int midColor(int tier) {
        return colorAt(MID_COLORS, tier);
    }

    public static int darkColor(int tier) {
        return colorAt(DARK_COLORS, tier);
    }

    /** Kräftige, deckende Tönungsfarbe für den Schild-Sprite (Multiply). */
    public static int shieldTint(int tier) {
        int clamped = clampTier(tier);
        if (clamped == TIER_NONE) {
            clamped = TIER_LIGHT;
        }
        return 0xFF000000 | (midColor(clamped) & 0x00FFFFFF);
    }

    private static int clampDef(int def) {
        return def > 0 ? def : 0;
    }

    private static int clampTier(int tier) {
        if (tier < TIER_NONE) {
            return TIER_NONE;
        }
        if (tier > MAX_TIER) {
            return MAX_TIER;
        }
        return tier;
    }

    private static int colorAt(int[] colors, int tier) {
        return colors[clampTier(tier)];
    }
}
