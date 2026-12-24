package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer für das HUD-Layout (linke obere Ecke): großes Herz +
 * HP-Zeile + Gesundheitsbalken, Levelabzeichen mit XP-Balken, darunter eine
 * kompakte Sekundärzeile.
 * Alle Maße in Pixeln; die Skalierung erfolgt über {@code density}.
 */
public final class HudLayout {

    public static final float MARGIN_DP = 8f;
    public static final float GAP_TO_BUTTONS_DP = 12f;
    public static final float COMPACT_WIDTH_DP = 700f;

    public final boolean compact;
    public final float left;
    public final float top;
    public final float width;
    public final float height;
    public final float padding;

    public final float heartLeft;
    public final float heartTop;
    public final float heartSize;
    public final float hpTextLeft;
    public final float hpTextSize;
    public final float heroCenterY;

    /** Schlüsselanzeige rechtsbündig in der Herzzeile. */
    public final float keyLeft;
    public final float keyTop;
    public final float keySize;

    public final float barLeft;
    public final float barTop;
    public final float barWidth;
    public final float barHeight;

    public final float manaTop;
    public final float manaHeight;

    public final float badgeLeft;
    public final float badgeSize;
    public final float xpLeft;
    public final float xpTop;
    public final float xpWidth;
    public final float xpHeight;

    public final float secondaryTop;
    public final float secondaryHeight;
    public final float secondaryCenterY;
    public final float secondaryTextSize;
    public final float secondaryIconSize;
    public final float secondaryGap;

    private HudLayout(boolean compact, float left, float top, float width,
                      float padding, float heartSize, float hpTextSize,
                      float heroGap, float barHeight, float rowGap,
                      float secondaryHeight, float secondaryTextSize,
                      float secondaryIconSize, float secondaryGap) {
        this.compact = compact;
        this.left = left;
        this.top = top;
        this.width = width;
        this.padding = padding;
        this.heartLeft = left + padding;
        this.heartTop = top + padding;
        this.heartSize = heartSize;
        this.heroCenterY = this.heartTop + heartSize / 2f;
        this.hpTextLeft = this.heartLeft + heartSize + heroGap;
        this.hpTextSize = hpTextSize;
        this.keySize = heartSize * 0.8f;
        this.keyLeft = left + width - padding - this.keySize;
        this.keyTop = this.heroCenterY - this.keySize / 2f;
        this.barLeft = left + padding;
        this.barTop = this.heartTop + heartSize + rowGap;
        this.barWidth = Math.max(0f, width - padding * 2f);
        this.barHeight = barHeight;
        this.manaTop = this.barTop + barHeight + rowGap * 0.6f;
        this.manaHeight = barHeight;
        this.xpHeight = barHeight * 2f;
        this.badgeSize = this.xpHeight;
        this.badgeLeft = left + padding;
        this.xpTop = this.manaTop + this.manaHeight + rowGap;
        this.xpLeft = this.badgeLeft + this.badgeSize + heroGap;
        this.xpWidth = Math.max(0f, left + width - padding - this.xpLeft);
        this.secondaryTop = this.xpTop + this.xpHeight + rowGap;
        this.secondaryHeight = secondaryHeight;
        this.secondaryCenterY = this.secondaryTop + secondaryHeight / 2f;
        this.secondaryTextSize = secondaryTextSize;
        this.secondaryIconSize = secondaryIconSize;
        this.secondaryGap = secondaryGap;
        this.height = this.secondaryTop + secondaryHeight + padding - top;
    }

    public static HudLayout compute(int viewW, int viewH, float density,
                                    float safeLeft, float safeTop, float safeRight,
                                    float topRightLeft) {
        float dp = density > 0f ? density : 1f;
        float margin = MARGIN_DP * dp;
        float left = safeLeft + margin;
        float top = safeTop + margin;

        boolean compact = viewW / dp < COMPACT_WIDTH_DP;
        float desiredW = (compact ? 244f : 260f) * dp;
        float maxW = topRightLeft - GAP_TO_BUTTONS_DP * dp - left;
        if (maxW < 120f * dp) {
            maxW = viewW - safeRight - margin - left;
        }
        float width = Math.max(0f, Math.min(maxW, desiredW));

        float padding = (compact ? 8f : 10f) * dp;
        float heartSize = (compact ? 28f : 32f) * dp;
        float hpTextSize = (compact ? 20f : 23f) * dp;
        float heroGap = (compact ? 6f : 8f) * dp;
        float barHeight = (compact ? 12f : 13f) * dp;
        float rowGap = (compact ? 5f : 7f) * dp;
        float secondaryHeight = (compact ? 14f : 16f) * dp;
        float secondaryTextSize = (compact ? 10.5f : 11.5f) * dp;
        float secondaryIconSize = (compact ? 11f : 12f) * dp;
        float secondaryGap = (compact ? 6f : 8f) * dp;

        return new HudLayout(compact, left, top, width, padding, heartSize,
                hpTextSize, heroGap, barHeight, rowGap, secondaryHeight,
                secondaryTextSize, secondaryIconSize, secondaryGap);
    }

    /** Am linken Rand verankert; rückt nur ein, wenn das Panel selbst kollidiert. */
    static HudLayout compute(ScreenShape shape, float density, float topRightLeft) {
        HudLayout edge = compute(shape.width, shape.height, density, 0f, 0f, 0f,
                topRightLeft);
        float shift = shape.inwardShift(true, density, new float[]{edge.left, edge.top,
                edge.right(), edge.bottom(), UiStyle.RADIUS_DP * density});
        return shift <= 0f ? edge : compute(shape.width, shape.height, density, shift, 0f,
                0f, topRightLeft);
    }

    /** Rechte Kante des HUD-Panels. */
    public float right() {
        return left + width;
    }

    /** Untere Kante des HUD-Panels. */
    public float bottom() {
        return top + height;
    }

    public float barRight() {
        return barLeft + barWidth;
    }

    public float barBottom() {
        return barTop + barHeight;
    }
}
