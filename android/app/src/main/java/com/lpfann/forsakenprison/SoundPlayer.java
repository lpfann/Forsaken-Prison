package com.lpfann.forsakenprison;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.SystemClock;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import Spiel.View.Observer;
import Spiel.model.Biome;
import Spiel.model.MainModel;
import Spiel.model.Entities.Player;

/**
 * Android-Soundausgabe auf Basis eines {@link SoundPool}; was wann wie laut
 * klingt, entscheidet {@link SfxMixer}. Fehler oder fehlende Audio-Hardware
 * dürfen den Spielfluss nicht stören.
 */
public final class SoundPlayer implements Observer {

    private static final String PREF_VOLUME = "sfx_volume";
    private static final String PREF_MUTED = "sfx_muted";

    private final SharedPreferences prefs;
    private final AudioManager audio;
    private final SoundPool pool;
    private final Map<Sfx, int[]> sampleIds = new EnumMap<>(Sfx.class);
    private final Set<Integer> loaded = ConcurrentHashMap.newKeySet();
    private final SfxMixer mixer = new SfxMixer(new Random());
    private final LowHealthCue lowHealth = new LowHealthCue();
    private final AudioManager.OnAudioFocusChangeListener focusListener =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int change) {
                    // Beim Ducking regelt das System die Lautstärke selbst.
                    focusLost = change == AudioManager.AUDIOFOCUS_LOSS
                            || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT;
                    systemCheckedMs = 0;
                }
            };
    private volatile Biome biome;
    private volatile boolean paused;
    private volatile boolean focusLost;
    private volatile long systemCheckedMs;
    private int volume;
    private boolean muted;

    SoundPlayer(Context context, SharedPreferences prefs) {
        this.prefs = prefs;
        volume = prefs.getInt(PREF_VOLUME, SfxMixer.DEFAULT_VOLUME);
        muted = prefs.getBoolean(PREF_MUTED, false);
        mixer.setVolume(volume);
        mixer.setMuted(muted);
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        SoundPool created = null;
        try {
            created = new SoundPool.Builder()
                    .setMaxStreams(SfxMixer.MAX_VOICES)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .build();
            created.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
                @Override
                public void onLoadComplete(SoundPool soundPool, int sampleId, int status) {
                    if (status == 0) {
                        loaded.add(sampleId);
                    }
                }
            });
        } catch (Throwable t) {
            created = null;
        }
        pool = created;
        if (pool != null) {
            AssetManager assets = context.getAssets();
            for (Sfx sfx : Sfx.values()) {
                int[] ids = new int[sfx.variants];
                for (int v = 0; v < sfx.variants; v++) {
                    try (AssetFileDescriptor afd = assets.openFd(sfx.path(v))) {
                        ids[v] = pool.load(afd, 1);
                    } catch (Throwable ignored) {
                    }
                }
                sampleIds.put(sfx, ids);
            }
        }
    }

    void play(Sfx sfx) {
        if (pool == null || sfx == null || paused) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        checkSystem(now);
        SfxMixer.Shot shot = mixer.request(sfx, now);
        if (shot == null) {
            return;
        }
        int id = sampleIds.get(sfx)[shot.variant];
        if (loaded.contains(id)) {
            try {
                pool.play(id, shot.volume, shot.volume, sfx.priority, 0, shot.rate);
            } catch (Throwable ignored) {
            }
        }
    }

    /** Lautlos-/Vibrationsmodus, Anrufe und Fokusverlust; höchstens zweimal je Sekunde geprüft. */
    private void checkSystem(long now) {
        if (audio == null || (systemCheckedMs != 0 && now - systemCheckedMs < 500)) {
            return;
        }
        systemCheckedMs = now;
        mixer.setSilenced(focusLost
                || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL
                || audio.getMode() != AudioManager.MODE_NORMAL);
    }

    @Override
    public void update(transEnum enu, MainModel mm) {
        if (mm == null) {
            return;
        }
        biome = mm.getBiome();
        Player player = mm.getPlayer();
        if (player != null && lowHealth.update(player.getHp(), player.getMaxhp())) {
            play(Sfx.LOW_HEALTH);
        }
    }

    @Override
    public void update(char[][] map) {
    }

    @Override
    public void update(sounds s, long delta) {
        play(Sfx.forEvent(s, biome));
    }

    int getVolume() {
        return volume;
    }

    boolean isMuted() {
        return muted;
    }

    void setVolume(int percent) {
        volume = percent;
        mixer.setVolume(percent);
        prefs.edit().putInt(PREF_VOLUME, percent).apply();
    }

    void setMuted(boolean value) {
        muted = value;
        mixer.setMuted(value);
        prefs.edit().putBoolean(PREF_MUTED, value).apply();
    }

    @SuppressWarnings("deprecation") // AudioFocusRequest gibt es erst ab API 26.
    void resume() {
        paused = false;
        focusLost = false;
        systemCheckedMs = 0;
        // Fremde Musik läuft weiter: dann ohne Fokus dazumischen statt sie anzuhalten.
        if (audio != null && !audio.isMusicActive()) {
            focusLost = audio.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        if (pool != null) {
            pool.autoResume();
        }
    }

    @SuppressWarnings("deprecation")
    void pause() {
        paused = true;
        if (pool != null) {
            pool.autoPause();
        }
        if (audio != null) {
            audio.abandonAudioFocus(focusListener);
        }
    }

    void release() {
        paused = true;
        if (pool != null) {
            pool.release();
        }
    }
}
