package com.lpfann.forsakenprison;

import Spiel.View.Observer;
import Spiel.model.Biome;

/**
 * Alle Effekte mit ihren Abspielregeln. Die Dateien unter assets/sfx erzeugt
 * android/tools/gen_sfx.py.
 */
enum Sfx {
    // Datei, Varianten, Lautstärke, Mindestabstand ms, Stimmen, Dauer ms, Tonhöhenstreuung, Rang
    STEP_KERKER("step_kerker", 3, 0.35f, 260, 2, 120, 0.08f, 0),
    STEP_HOEHLEN("step_hoehlen", 3, 0.35f, 260, 2, 220, 0.08f, 0),
    STEP_KATAKOMBEN("step_katakomben", 3, 0.32f, 260, 2, 120, 0.08f, 0),
    STEP_HALLEN("step_hallen", 3, 0.32f, 260, 2, 180, 0.08f, 0),
    STEP_GARTEN("step_garten", 3, 0.32f, 260, 2, 140, 0.08f, 0),
    STEP_SCHMIEDE("step_schmiede", 3, 0.32f, 260, 2, 180, 0.06f, 0),
    STEP_EISGRUFT("step_eisgruft", 3, 0.30f, 260, 2, 140, 0.08f, 0),
    SWING("swing", 1, 0.55f, 150, 2, 180, 0.07f, 1),
    HIT("hit", 1, 0.65f, 70, 3, 150, 0.07f, 1),
    CRIT("crit", 1, 0.75f, 120, 2, 280, 0.04f, 2),
    BOW_SHOT("bow_shot", 1, 0.60f, 150, 2, 200, 0.06f, 1),
    BOW_HIT("bow_hit", 1, 0.55f, 80, 3, 120, 0.07f, 1),
    BOUNCE("bounce", 1, 0.45f, 100, 2, 160, 0.08f, 1),
    SKILL("skill", 1, 0.60f, 250, 2, 450, 0.03f, 2),
    DODGE("dodge", 1, 0.50f, 200, 1, 220, 0.05f, 1),
    HURT("hurt", 1, 0.70f, 250, 2, 220, 0.05f, 2),
    WINDUP("windup", 1, 0.35f, 250, 2, 300, 0.06f, 1),
    ENEMY_DEATH("enemy_death", 1, 0.55f, 90, 3, 380, 0.08f, 1),
    BOSS("boss", 1, 0.80f, 2000, 1, 1300, 0f, 3),
    COIN("coin", 1, 0.50f, 80, 3, 220, 0.04f, 1),
    PICKUP("pickup", 1, 0.55f, 100, 2, 260, 0.03f, 1),
    KEY("key", 1, 0.65f, 300, 1, 500, 0f, 2),
    CHEST("chest", 1, 0.65f, 200, 2, 520, 0.03f, 2),
    DOOR("door", 1, 0.55f, 200, 2, 400, 0.05f, 1),
    STAIRS("stairs", 1, 0.60f, 500, 1, 700, 0f, 2),
    LEVEL_UP("level_up", 1, 0.70f, 500, 1, 800, 0f, 3),
    BUY("buy", 1, 0.60f, 150, 2, 350, 0.02f, 2),
    TAP("tap", 1, 0.35f, 60, 2, 60, 0.03f, 1),
    LOW_HEALTH("low_health", 1, 0.60f, 4000, 1, 700, 0f, 3);

    final String file;
    final int variants;
    final float gain;
    final long minIntervalMs;
    final int maxVoices;
    final long durationMs;
    final float jitter;
    final int priority;

    Sfx(String file, int variants, float gain, long minIntervalMs, int maxVoices,
        long durationMs, float jitter, int priority) {
        this.file = file;
        this.variants = variants;
        this.gain = gain;
        this.minIntervalMs = minIntervalMs;
        this.maxVoices = maxVoices;
        this.durationMs = durationMs;
        this.jitter = jitter;
        this.priority = priority;
    }

    boolean isStep() {
        return ordinal() <= STEP_EISGRUFT.ordinal();
    }

    String path(int variant) {
        return "sfx/" + file + (variants > 1 ? "_" + (variant + 1) : "") + ".wav";
    }

    /** @return der Effekt zum Modell-Ereignis, {@code null} für stumme Ereignisse */
    static Sfx forEvent(Observer.sounds s, Biome biome) {
        switch (s) {
            case walkingon:
                return values()[STEP_KERKER.ordinal() + (biome == null ? 0 : biome.ordinal())];
            case slash:
            case swing: return SWING;
            case enemyhit: return HIT;
            case crit: return CRIT;
            case bowshot: return BOW_SHOT;
            case arrowhit: return BOW_HIT;
            case bounce: return BOUNCE;
            case skill: return SKILL;
            case dodge: return DODGE;
            case playerhit: return HURT;
            case windup: return WINDUP;
            case enemydead: return ENEMY_DEATH;
            case boss: return BOSS;
            case coin: return COIN;
            case pickup: return PICKUP;
            case key: return KEY;
            case chestopen: return CHEST;
            case dooropen: return DOOR;
            case stairs: return STAIRS;
            case levelup: return LEVEL_UP;
            case buy: return BUY;
            default: return null;
        }
    }
}
