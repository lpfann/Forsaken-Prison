package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Lautstärke, Drosselung und Stimmenbegrenzung der Effekte (reines Java). */
final class SfxMixer {

    static final int MAX_VOICES = 8;
    static final int DEFAULT_VOLUME = 60;

    static final class Shot {
        final int variant;
        final float volume;
        final float rate;

        Shot(int variant, float volume, float rate) {
            this.variant = variant;
            this.volume = volume;
            this.rate = rate;
        }
    }

    private static final class Voice {
        final Sfx sfx;
        final long endMs;

        Voice(Sfx sfx, long endMs) {
            this.sfx = sfx;
            this.endMs = endMs;
        }
    }

    private final Random random;
    private final List<Voice> voices = new ArrayList<>();
    private final Map<Sfx, Long> lastPlayed = new EnumMap<>(Sfx.class);
    private final Map<Sfx, Integer> nextVariant = new EnumMap<>(Sfx.class);
    private int volume = DEFAULT_VOLUME;
    private boolean muted;
    private boolean silenced;

    SfxMixer(Random random) {
        this.random = random;
    }

    /** Reglerstellung 0..100 zu Verstärkung; quadratisch, weil das gleichmäßiger klingt. */
    static float gain(int percent) {
        float v = Math.max(0, Math.min(100, percent)) / 100f;
        return v * v;
    }

    synchronized void setVolume(int percent) {
        volume = percent;
    }

    synchronized void setMuted(boolean muted) {
        this.muted = muted;
    }

    /** Vom System stummgeschaltet: Lautlosmodus, Anruf oder Audiofokus. */
    synchronized void setSilenced(boolean silenced) {
        this.silenced = silenced;
    }

    /** @return was abzuspielen ist, oder {@code null}, wenn der Effekt entfällt */
    synchronized Shot request(Sfx sfx, long nowMs) {
        float level = gain(volume) * sfx.gain;
        if (muted || silenced || level <= 0f) {
            return null;
        }
        // Alle Schritte teilen sich Takt und Stimmen, egal in welchem Gebiet.
        Sfx group = sfx.isStep() ? Sfx.STEP_KERKER : sfx;
        Long last = lastPlayed.get(group);
        if (last != null && nowMs - last < sfx.minIntervalMs) {
            return null;
        }
        int same = 0;
        int lowest = Integer.MAX_VALUE;
        for (Iterator<Voice> it = voices.iterator(); it.hasNext();) {
            Voice v = it.next();
            if (v.endMs <= nowMs) {
                it.remove();
                continue;
            }
            if (v.sfx == group) {
                same++;
            }
            lowest = Math.min(lowest, v.sfx.priority);
        }
        if (same >= sfx.maxVoices) {
            return null;
        }
        if (voices.size() >= MAX_VOICES) {
            if (sfx.priority <= lowest) {
                return null;
            }
            // SoundPool verdrängt selbst; hier nur die Buchführung nachziehen.
            for (int i = 0; i < voices.size(); i++) {
                if (voices.get(i).sfx.priority == lowest) {
                    voices.remove(i);
                    break;
                }
            }
        }
        voices.add(new Voice(group, nowMs + sfx.durationMs));
        lastPlayed.put(group, nowMs);
        Integer n = nextVariant.get(group);
        int variant = n == null ? 0 : n % sfx.variants;
        nextVariant.put(group, variant + 1);
        float rate = 1f + (random.nextFloat() * 2f - 1f) * sfx.jitter;
        return new Shot(variant, level, rate);
    }
}
