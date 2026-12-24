package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reine Java-Helfer für visuelle Animationen (Übergangserkennung,
 * Fortschritts-/Alpha-Kurven, deterministische Partikel). Android-frei und
 * unit-testbar.
 */
public final class AnimationMath {

    public static final long CHEST_OPEN_MS = 650L;
    public static final long CHEST_POP_MS = 250L;
    public static final long DOOR_OPEN_MS = 350L;
    public static final long HEAL_MS = 600L;
    public static final long DEATH_PUFF_MS = 400L;
    public static final long LEVEL_UP_MS = 600L;
    public static final long SLASH_MS = 280L;

    private AnimationMath() {
    }

    /** Flag-Wechsel false -> true (z. B. Truhe/Tür öffnet). */
    public static boolean flagTurnedTrue(boolean previous, boolean current) {
        return !previous && current;
    }

    /** Heilung: HP ist gegenüber dem vorherigen Snapshot gestiegen. */
    public static boolean hpIncreased(int previousHp, int currentHp) {
        return previousHp >= 0 && currentHp > previousHp;
    }

    /**
     * Liefert die letzten Positionen der Einträge, die im aktuellen Snapshot
     * fehlen (stabile IDs als Map-Schlüssel, z. B. Entity-Identität). Laufende
     * Monster behalten ihre ID, auch wenn sich ihre Koordinaten ändern, und
     * lösen daher keinen Todes-Puff aus.
     */
    public static <K> List<int[]> vanishedPositions(Map<K, int[]> previous,
                                                    Map<K, int[]> current) {
        List<int[]> vanished = new ArrayList<>();
        for (Map.Entry<K, int[]> entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey())) {
                vanished.add(entry.getValue());
            }
        }
        return vanished;
    }

    /** Linearer Fortschritt 0..1, geklemmt; 1 sobald die Dauer erreicht ist. */
    public static float progress(long elapsedMs, long durationMs) {
        if (durationMs <= 0L) {
            return 1f;
        }
        if (elapsedMs <= 0L) {
            return 0f;
        }
        if (elapsedMs >= durationMs) {
            return 1f;
        }
        return elapsedMs / (float) durationMs;
    }

    public static float clamp01(float v) {
        if (v < 0f) {
            return 0f;
        }
        if (v > 1f) {
            return 1f;
        }
        return v;
    }

    /** Blending: startet bei 1 und fällt linear auf 0. */
    public static float fadeOut(float progress) {
        return 1f - clamp01(progress);
    }

    /** Partikel-Alpha: schneller Einblend (15 %), danach weiches Ausblenden. */
    public static float particleAlpha(float progress) {
        float p = clamp01(progress);
        if (p < 0.15f) {
            return p / 0.15f;
        }
        return 1f - (p - 0.15f) / 0.85f;
    }

    public static float easeOutCubic(float t) {
        float p = clamp01(t);
        float inv = 1f - p;
        return 1f - inv * inv * inv;
    }

    /** Deterministische Pseudo-Zufallszahl in [0, 1) aus Seed + Salt. */
    public static float hash01(int seed, int salt) {
        int h = seed * 374761393 + salt * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= (h >>> 16);
        return (h & 0x7FFFFFFF) / (float) 0x80000000L;
    }

    /** Aufsteigende Partikelhöhe (0..height) mit weichem Ausklang. */
    public static float riseOffset(float progress, float height) {
        return easeOutCubic(progress) * height;
    }

    /** Aufsteigende Partikel mit linearem Anteil (gleichmäßigeres Schweben). */
    public static float floatRise(float progress, float height) {
        float p = clamp01(progress);
        return (0.35f * p + 0.65f * easeOutCubic(p)) * height;
    }

    public static final long IDLE_BOB_CYCLE_MS = 2600L;
    public static final float IDLE_BOB_AMPLITUDE = 0.65f;

    /**
     * Deterministische, vertikale Atembewegung (logische Pixel) für stehende
     * Einheiten; nur aus Position und Zeit abgeleitet, kein Zustand nötig.
     */
    public static float idleBob(int tileX, int tileY, long nowMs) {
        int seed = tileX * 73856093 ^ tileY * 19349663;
        float phase = hash01(seed, 977) * (float) (Math.PI * 2.0);
        long mod = Math.floorMod(nowMs, IDLE_BOB_CYCLE_MS);
        double angle = (mod / (double) IDLE_BOB_CYCLE_MS) * Math.PI * 2.0 + phase;
        return (float) (Math.sin(angle) * IDLE_BOB_AMPLITUDE);
    }
}
