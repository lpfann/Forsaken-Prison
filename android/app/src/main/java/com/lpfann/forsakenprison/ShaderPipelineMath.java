package com.lpfann.forsakenprison;

/**
 * Reine Java-Helfer für die optionale GPU-Pixel-Pipeline: Größe des
 * Low-Res-Weltpuffers, Bloom-Halbauflösung und Niedrig-HP-Intensität.
 * Android-frei und unit-testbar.
 */
public final class ShaderPipelineMath {

    /** Niedrig-HP-Schwelle identisch zum klassischen Canvas-Post-FX. */
    public static final float LOW_HP_THRESHOLD = 0.35f;
    /** Alpha-Untergrenze des roten Randes (28/255), wie im klassischen Pfad. */
    public static final float LOW_HP_ALPHA_MIN = 28f / 255f;
    /** Alpha-Obergrenze des roten Randes (104/255), wie im klassischen Pfad. */
    public static final float LOW_HP_ALPHA_MAX = 104f / 255f;

    private ShaderPipelineMath() {
    }

    /** Low-Res-Framebuffer-Breite: 1 Texel = 1 logischer Weltpixel. */
    public static int frameWidth(float worldW) {
        if (!Float.isFinite(worldW) || worldW <= 1f) {
            return 1;
        }
        return (int) Math.ceil(worldW);
    }

    /** Low-Res-Framebuffer-Höhe: 1 Texel = 1 logischer Weltpixel. */
    public static int frameHeight(float worldH) {
        if (!Float.isFinite(worldH) || worldH <= 1f) {
            return 1;
        }
        return (int) Math.ceil(worldH);
    }

    /** Halb-Auflösung für den Bloom-Pass (mindestens 1 Pixel). */
    public static int halfRes(int size) {
        return Math.max(1, size / 2);
    }

    /**
     * Rote Niedrig-HP-Randstärke als Alpha-Anteil 0..~0.41 (klassisch:
     * 28..104 von 255, pulsierend). 0 bei HP über 35 %, bei totem Spieler
     * oder ungültigen Werten.
     */
    public static float lowHpAmount(float hp, float maxHp, long timeMs) {
        if (!(maxHp > 0f) || !(hp > 0f)) {
            return 0f;
        }
        float frac = hp / maxHp;
        if (frac > LOW_HP_THRESHOLD) {
            return 0f;
        }
        float pulse = LightingLayout.lowHpPulse(timeMs);
        if (pulse < 0f) {
            pulse = 0f;
        } else if (pulse > 1f) {
            pulse = 1f;
        }
        return LOW_HP_ALPHA_MIN + (LOW_HP_ALPHA_MAX - LOW_HP_ALPHA_MIN) * pulse;
    }
}
