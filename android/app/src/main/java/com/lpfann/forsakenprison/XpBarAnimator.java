package com.lpfann.forsakenprison;

/** Android-freie Animation des XP-Balkens: Auffuellen, Gewinn-Glimmen, Levelblitz. */
final class XpBarAnimator {

    static final long FILL_MS = 600L;
    static final long FLASH_MS = 1400L;
    private static final long NEVER = -1L;

    private int level = -1;
    private int xp;
    private float from;
    private float target;
    private long fillStart = NEVER;
    private long gainStart = NEVER;
    private long flashStart = NEVER;

    void update(int newLevel, int newXp, float fraction, long now) {
        if (level < 0 || newXp < xp || newLevel < level || newLevel > level + 1) {
            // Erster Stand oder geladener Spielstand: ohne Animation uebernehmen.
            from = fraction;
            target = fraction;
            fillStart = NEVER;
            gainStart = NEVER;
            flashStart = NEVER;
        } else if (newLevel > level) {
            from = 0f;
            target = fraction;
            fillStart = now;
            gainStart = now;
            flashStart = now;
        } else if (newXp > xp) {
            from = shownFraction(now);
            target = fraction;
            fillStart = now;
            gainStart = now;
        }
        level = newLevel;
        xp = newXp;
    }

    float shownFraction(long now) {
        if (fillStart == NEVER) {
            return target;
        }
        float p = Math.max(0f, Math.min(1f, (now - fillStart) / (float) FILL_MS));
        return from + (target - from) * AnimationMath.easeOutCubic(p);
    }

    float gainGlow(long now) {
        return fade(gainStart, now, FILL_MS * 2);
    }

    float levelFlash(long now) {
        return fade(flashStart, now, FLASH_MS);
    }

    private static float fade(long start, long now, long duration) {
        if (start == NEVER) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, 1f - (now - start) / (float) duration));
    }
}
