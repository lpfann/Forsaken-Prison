package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer für deterministische Atmosphäre und Effekt-Partikel
 * (Staub, Fackel-Glut/Rauch, Bodennebel, Laufstaub, Loot-Glitzer, Funken).
 * Alle Werte werden ausschließlich aus Index/Tile/Koordinaten und Zeit
 * abgeleitet; keine Allokationen, Android-frei und unit-testbar.
 */
public final class Atmosphere {

    public static final int DUST_COUNT = 30;
    public static final float DUST_RADIUS_MIN = 0.6f;
    public static final float DUST_RADIUS_MAX = 1.5f;
    public static final int DUST_ALPHA_MIN = 17;
    public static final int DUST_ALPHA_MAX = 55;

    public static final int EMBERS_PER_TORCH = 4;
    public static final long EMBER_CYCLE_MIN_MS = 900L;
    public static final long EMBER_CYCLE_MAX_MS = 1600L;
    public static final float EMBER_RISE_MIN = 20f;
    public static final float EMBER_RISE_MAX = 40f;
    public static final float EMBER_RADIUS_MIN = 1.05f;
    public static final float EMBER_RADIUS_MAX = 2.05f;

    public static final long SMOKE_CYCLE_MS = 2400L;
    public static final float SMOKE_RISE_MAX = 34f;
    public static final int SMOKE_ALPHA_MAX = 24;

    public static final int MIST_COUNT = 4;
    public static final int MIST_ALPHA_MIN = 8;
    public static final int MIST_ALPHA_MAX = 14;

    public static final int MAX_FOOTSTEP_PUFFS = 6;
    public static final long FOOTSTEP_LIFETIME_MS = 400L;
    public static final float FOOTSTEP_MIN_DISTANCE = 4f;

    public static final int LOOT_ALPHA_MIN = 24;
    public static final int LOOT_ALPHA_MAX = 84;

    public static final int SPARK_ALPHA_MAX = 245;
    public static final float SPARK_DIST_MIN = 8f;
    public static final float SPARK_DIST_MAX = 30f;

    private static final double TAU = Math.PI * 2.0;
    private static final long SPARK_CYCLE_MS = 620L;

    private Atmosphere() {
    }

    private static float hash(int seed, int salt) {
        return AnimationMath.hash01(seed, salt);
    }

    private static int torchSeed(int tileX, int tileY) {
        return tileX * 73856093 ^ tileY * 19349663;
    }

    /** Positive Modulo-Wicklung in [0, size). */
    public static float wrap(float value, float size) {
        if (size <= 0f || Float.isNaN(value)) {
            return 0f;
        }
        float m = value % size;
        return m < 0f ? m + size : m;
    }

    // ----------------------------------------------------------------- Staub

    /** Staub-Partikel-X in [0, width) (langsame Drift + sinusförmiges Schweben). */
    public static float dustX(int index, long nowMs, float width) {
        if (width <= 0f) {
            return 0f;
        }
        double t = nowMs / 1000.0;
        float speed = 3f + 3f * hash(index, 11);
        float base = hash(index, 12) * width;
        float freq = 0.35f + 0.5f * hash(index, 13);
        float phase = hash(index, 14) * (float) TAU;
        float sway = (float) Math.sin(t * TAU * freq + phase) * (2f + 3f * hash(index, 15));
        return wrap(base + (float) (speed * t) + sway, width);
    }

    /** Staub-Partikel-Y in [0, height). */
    public static float dustY(int index, long nowMs, float height) {
        if (height <= 0f) {
            return 0f;
        }
        double t = nowMs / 1000.0;
        float speed = 1.2f + 1.8f * hash(index, 21);
        float base = hash(index, 22) * height;
        float freq = 0.25f + 0.4f * hash(index, 23);
        float phase = hash(index, 24) * (float) TAU;
        float sway = (float) Math.sin(t * TAU * freq + phase) * (2f + 3f * hash(index, 25));
        return wrap(base + (float) (speed * t) + sway, height);
    }

    public static float dustRadius(int index) {
        return DUST_RADIUS_MIN + (DUST_RADIUS_MAX - DUST_RADIUS_MIN) * hash(index, 31);
    }

    public static int dustAlpha(int index, long nowMs) {
        double t = nowMs / 1000.0;
        float base = 24f + 31f * hash(index, 41); // 24..55
        float freq = 0.2f + 0.35f * hash(index, 42);
        float phase = hash(index, 43) * (float) TAU;
        float pulse = 0.70f + 0.30f * (0.5f + 0.5f * (float) Math.sin(t * TAU * freq + phase));
        int a = Math.round(base * pulse);
        if (a < DUST_ALPHA_MIN) {
            return DUST_ALPHA_MIN;
        }
        return Math.min(DUST_ALPHA_MAX, a);
    }

    // ----------------------------------------------------- Fackel-Glut/Rauch

    public static long emberCycleMs(int tileX, int tileY, int slot) {
        int seed = torchSeed(tileX, tileY);
        float h = hash(seed, 100 + slot * 7);
        return EMBER_CYCLE_MIN_MS
                + Math.round(h * (EMBER_CYCLE_MAX_MS - EMBER_CYCLE_MIN_MS));
    }

    public static float emberPhase(int tileX, int tileY, int slot, long nowMs) {
        long cycle = emberCycleMs(tileX, tileY, slot);
        if (cycle <= 0L) {
            return 0f;
        }
        long offset = (long) (hash(torchSeed(tileX, tileY), 300 + slot) * cycle);
        long mod = Math.floorMod(nowMs + offset, cycle);
        return mod / (float) cycle;
    }

    /** Aufstieg 0..EMBER_RISE_MAX (20..40 logische px) mit weichem Auslauf. */
    public static float emberRise(int tileX, int tileY, int slot, long nowMs) {
        float p = emberPhase(tileX, tileY, slot, nowMs);
        float height = EMBER_RISE_MIN
                + (EMBER_RISE_MAX - EMBER_RISE_MIN)
                * hash(torchSeed(tileX, tileY), 400 + slot);
        return AnimationMath.floatRise(p, height);
    }

    /** Seitliche Drift/Schwebe in logischen px um die Flamme. */
    public static float emberDrift(int tileX, int tileY, int slot, long nowMs) {
        float p = emberPhase(tileX, tileY, slot, nowMs);
        int seed = torchSeed(tileX, tileY);
        float phase = hash(seed, 500 + slot) * (float) TAU;
        float sway = (float) Math.sin(p * TAU * 1.5 + phase) * 3f;
        float drift = (hash(seed, 600 + slot) - 0.5f) * 10f * p;
        return sway + drift;
    }

    public static float emberRadius(int tileX, int tileY, int slot) {
        float h = hash(torchSeed(tileX, tileY), 700 + slot);
        return EMBER_RADIUS_MIN + (EMBER_RADIUS_MAX - EMBER_RADIUS_MIN) * h;
    }

    /** Ein-/ausblendende Glut (0..1): schneller Anstieg, weicher Abfall. */
    public static float emberAlphaAt(float progress) {
        float p = AnimationMath.clamp01(progress);
        if (p < 0.15f) {
            return p / 0.15f;
        }
        return Math.max(0f, 1f - (p - 0.15f) / 0.85f);
    }

    public static float emberAlpha(int tileX, int tileY, int slot, long nowMs) {
        return emberAlphaAt(emberPhase(tileX, tileY, slot, nowMs));
    }

    public static float smokePhase(int tileX, int tileY, long nowMs) {
        long offset = (long) (hash(torchSeed(tileX, tileY), 801) * SMOKE_CYCLE_MS);
        long mod = Math.floorMod(nowMs + offset, SMOKE_CYCLE_MS);
        return mod / (float) SMOKE_CYCLE_MS;
    }

    public static float smokeRise(int tileX, int tileY, long nowMs) {
        float p = smokePhase(tileX, tileY, nowMs);
        float height = SMOKE_RISE_MAX * (0.75f + 0.25f * hash(torchSeed(tileX, tileY), 802));
        return AnimationMath.floatRise(p, height);
    }

    public static float smokeDrift(int tileX, int tileY, long nowMs) {
        float p = smokePhase(tileX, tileY, nowMs);
        int seed = torchSeed(tileX, tileY);
        float phase = hash(seed, 803) * (float) TAU;
        return (float) Math.sin(p * TAU * 1.2 + phase) * 4f
                + (hash(seed, 804) - 0.5f) * 6f * p;
    }

    /** Sehr dezentes Rauch-Alpha 0..24 (sinusförmige Hüllkurve). */
    public static int smokeAlpha(int tileX, int tileY, long nowMs) {
        float p = smokePhase(tileX, tileY, nowMs);
        float env = (float) Math.sin(Math.PI * p);
        int a = Math.round(SMOKE_ALPHA_MAX * env);
        return Math.max(0, Math.min(SMOKE_ALPHA_MAX, a));
    }

    // ------------------------------------------------------------- Bodennebel

    public static float mistX(int index, long nowMs, float width) {
        if (width <= 0f) {
            return 0f;
        }
        double t = nowMs / 1000.0;
        float speed = 2f + 3f * hash(index, 111);
        float base = hash(index, 112) * width;
        return wrap(base + (float) (speed * t), width);
    }

    public static float mistY(int index, float height) {
        if (height <= 0f) {
            return 0f;
        }
        return height * (0.62f + 0.26f * hash(index, 121));
    }

    public static float mistWidth(int index) {
        return 300f + 200f * hash(index, 131);
    }

    public static float mistHeight(int index) {
        return 90f + 60f * hash(index, 132);
    }

    public static int mistAlpha(int index, long nowMs) {
        double t = nowMs / 1000.0;
        float base = 8f + 6f * hash(index, 141); // 8..14
        float phase = hash(index, 142) * (float) TAU;
        float pulse = 0.86f + 0.14f * (0.5f + 0.5f * (float) Math.sin(t * TAU * 0.18 + phase));
        int a = Math.round(base * pulse);
        if (a < MIST_ALPHA_MIN) {
            return MIST_ALPHA_MIN;
        }
        return Math.min(MIST_ALPHA_MAX, a);
    }

    // -------------------------------------------------------------- Laufstaub

    /** Neue Laufstaub-Wolke fällig? Erster Snapshot (Sentinel < 0) nie. */
    public static boolean footstepDue(float lastX, float lastY, float x, float y) {
        if (lastX < 0f || lastY < 0f) {
            return false;
        }
        float dx = x - lastX;
        float dy = y - lastY;
        return dx * dx + dy * dy >= FOOTSTEP_MIN_DISTANCE * FOOTSTEP_MIN_DISTANCE;
    }

    public static float footstepAlpha(float progress) {
        float p = AnimationMath.clamp01(progress);
        float inv = 1f - p;
        return inv * inv;
    }

    public static float footstepRadius(float progress) {
        return 5f + 5f * AnimationMath.clamp01(progress);
    }

    public static int footstepAlphaInt(float progress, int peakAlpha) {
        return Math.round(peakAlpha * footstepAlpha(progress));
    }

    // ------------------------------------------------------------- Loot-Glanz

    /** Weicher Puls 0..1 (~1,6 Hz), deterministische Phase pro Item. */
    public static float lootPulse(int seed, long nowMs) {
        double t = nowMs / 1000.0;
        double phase = hash(seed, 501) * TAU;
        double v = 0.5 + 0.5 * Math.sin(t * TAU * 1.6 + phase);
        return (float) v;
    }

    public static int lootGlowAlpha(int seed, long nowMs) {
        float pulse = lootPulse(seed, nowMs);
        return LOOT_ALPHA_MIN
                + Math.round((LOOT_ALPHA_MAX - LOOT_ALPHA_MIN) * pulse);
    }

    // ------------------------------------------------------------ Trefferfunken

    public static int sparkCount(int seed) {
        return 5 + (int) (hash(seed, 901) * 3f); // 5..7
    }

    public static float sparkPhase(int seed, int index, long nowMs) {
        long offset = (long) (hash(seed, 910 + index) * SPARK_CYCLE_MS);
        long mod = Math.floorMod(nowMs + offset, SPARK_CYCLE_MS);
        return mod / (float) SPARK_CYCLE_MS;
    }

    public static float sparkAngle(int seed, int index) {
        return hash(seed, 920 + index) * (float) TAU;
    }

    public static float sparkDistance(int seed, int index, long nowMs) {
        float p = sparkPhase(seed, index, nowMs);
        return SPARK_DIST_MIN + (SPARK_DIST_MAX - SPARK_DIST_MIN) * p;
    }

    public static int sparkAlpha(int seed, int index, long nowMs) {
        float p = sparkPhase(seed, index, nowMs);
        return Math.round(SPARK_ALPHA_MAX * (1f - p));
    }
}
