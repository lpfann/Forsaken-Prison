package com.lpfann.forsakenprison;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import Spiel.View.Observer;
import Spiel.model.MainModel;

/**
 * Native Android-Soundausgabe (Port von {@code Spiel.View.Sounds}) auf Basis
 * eines {@link SoundPool}. Fehler oder fehlende Audio-Hardware dürfen den
 * Spielfluss nicht stören.
 */
public final class SoundPlayer implements Observer {

    private final SoundPool pool;
    private final Map<String, Integer> sampleIds = new HashMap<>();
    private final Set<Integer> loaded = Collections.synchronizedSet(new HashSet<Integer>());
    private final SoundRule rule = new SoundRule();

    public SoundPlayer(Context context) {
        SoundPool created = null;
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            SoundPool.Builder builder = new SoundPool.Builder();
            builder.setMaxStreams(8);
            builder.setAudioAttributes(attrs);
            created = builder.build();
            if (created != null) {
                created.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
                    @Override
                    public void onLoadComplete(SoundPool soundPool, int sampleId, int status) {
                        if (status == 0) {
                            loaded.add(sampleId);
                        }
                    }
                });
            }
        } catch (Throwable t) {
            created = null;
        }
        this.pool = created;

        if (pool != null) {
            AssetManager assets = context.getAssets();
            loadAsset(assets, "enemyhit", "resources/sounds/enemyhit.wav");
            loadAsset(assets, "playerhit", "resources/sounds/playerhit.wav");
            loadAsset(assets, "enemydead", "resources/sounds/enemydead.wav");
            loadAsset(assets, "dooropen", "resources/sounds/dooropen.wav");
            loadAsset(assets, "levelup", "resources/sounds/levelup.wav");
            loadAsset(assets, "chestopen", "resources/sounds/chestopen.wav");
            loadAsset(assets, "bowshot", "resources/sounds/bowshot.wav");
            for (int i = 1; i <= 4; i++) {
                loadAsset(assets, "walking" + i, "resources/sounds/step_lth" + i + ".wav");
            }
        }
    }

    private void loadAsset(AssetManager assets, String key, String path) {
        if (pool == null) {
            return;
        }
        try {
            android.content.res.AssetFileDescriptor afd = assets.openFd(path);
            int id;
            try {
                id = pool.load(afd, 1);
            } finally {
                afd.close();
            }
            if (id != 0) {
                synchronized (sampleIds) {
                    sampleIds.put(key, id);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void play(String key) {
        if (pool == null || key == null) {
            return;
        }
        Integer id;
        synchronized (sampleIds) {
            id = sampleIds.get(key);
        }
        if (id != null && loaded.contains(id)) {
            try {
                pool.play(id, 1f, 1f, 1, 0, 1f);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void update(transEnum enu, MainModel mm) {
    }

    @Override
    public void update(char[][] map) {
    }

    @Override
    public void update(sounds s, long delta) {
        if (pool == null) {
            return;
        }
        play(rule.onSound(s, delta));
    }

    public void autoPause() {
        if (pool != null) {
            try {
                pool.autoPause();
            } catch (Throwable ignored) {
            }
        }
    }

    public void autoResume() {
        if (pool != null) {
            try {
                pool.autoResume();
            } catch (Throwable ignored) {
            }
        }
    }

    public void release() {
        if (pool != null) {
            try {
                pool.release();
            } catch (Throwable ignored) {
            }
        }
    }
}
