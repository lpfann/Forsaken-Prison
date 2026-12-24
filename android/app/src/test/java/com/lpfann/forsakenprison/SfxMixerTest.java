package com.lpfann.forsakenprison;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.Random;

import Spiel.View.Observer;
import Spiel.model.Biome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SfxMixerTest {

    private final SfxMixer mixer = new SfxMixer(new Random(1));

    @Test
    public void repeatedSoundIsRateLimited() {
        assertNotNull(mixer.request(Sfx.STEP_KERKER, 1000));
        assertNull(mixer.request(Sfx.STEP_KERKER, 1000 + Sfx.STEP_KERKER.minIntervalMs - 1));
        assertNotNull(mixer.request(Sfx.STEP_KERKER, 1000 + Sfx.STEP_KERKER.minIntervalMs));
    }

    @Test
    public void stepsOfAllBiomesShareOneLimit() {
        assertNotNull(mixer.request(Sfx.STEP_KERKER, 1000));
        assertNull(mixer.request(Sfx.STEP_HALLEN, 1010));
    }

    @Test
    public void voicesPerSoundAreLimitedUntilTheyEnd() {
        long t = 1000;
        for (int i = 0; i < Sfx.ENEMY_DEATH.maxVoices; i++) {
            assertNotNull(mixer.request(Sfx.ENEMY_DEATH, t));
            t += Sfx.ENEMY_DEATH.minIntervalMs;
        }
        assertNull(mixer.request(Sfx.ENEMY_DEATH, t));
        assertNotNull(mixer.request(Sfx.ENEMY_DEATH, t + Sfx.ENEMY_DEATH.durationMs));
    }

    @Test
    public void totalVoicesAreCappedButImportantSoundsStillPlay() {
        int started = 0;
        for (Sfx s : Sfx.values()) {
            if (s.priority == 1 && mixer.request(s, 1000) != null) {
                started++;
            }
        }
        assertEquals(SfxMixer.MAX_VOICES, started);
        assertNotNull(mixer.request(Sfx.BOSS, 1000));
    }

    @Test
    public void volumeCurveMuteAndSilence() {
        assertEquals(0f, SfxMixer.gain(0), 0f);
        assertEquals(1f, SfxMixer.gain(100), 1e-6);
        assertEquals(1f, SfxMixer.gain(500), 1e-6);
        assertEquals(0f, SfxMixer.gain(-5), 0f);
        assertEquals(0.36f, SfxMixer.gain(SfxMixer.DEFAULT_VOLUME), 1e-6);
        assertEquals(Sfx.COIN.gain * 0.36f, mixer.request(Sfx.COIN, 0).volume, 1e-6);
        mixer.setVolume(0);
        assertNull(mixer.request(Sfx.KEY, 5000));
        mixer.setVolume(100);
        mixer.setMuted(true);
        assertNull(mixer.request(Sfx.KEY, 6000));
        mixer.setMuted(false);
        mixer.setSilenced(true);
        assertNull(mixer.request(Sfx.KEY, 7000));
        mixer.setSilenced(false);
        assertNotNull(mixer.request(Sfx.KEY, 8000));
    }

    @Test
    public void pitchVariesWithinTheJitterAndVariantsRotate() {
        float first = 0;
        boolean varied = false;
        for (int i = 0; i < 20; i++) {
            SfxMixer.Shot shot = mixer.request(Sfx.STEP_EISGRUFT, 1000L * i);
            assertEquals(i % Sfx.STEP_EISGRUFT.variants, shot.variant);
            assertTrue(Math.abs(shot.rate - 1f) <= Sfx.STEP_EISGRUFT.jitter + 1e-6);
            varied |= i > 0 && shot.rate != first;
            first = shot.rate;
        }
        assertTrue(varied);
    }

    @Test
    public void modelEventsMapToSounds() {
        assertEquals(Sfx.STEP_GARTEN, Sfx.forEvent(Observer.sounds.walkingon, Biome.GARTEN));
        assertEquals(Sfx.STEP_KERKER, Sfx.forEvent(Observer.sounds.walkingon, null));
        assertNull(Sfx.forEvent(Observer.sounds.walkingoff, Biome.GARTEN));
        for (Observer.sounds s : Observer.sounds.values()) {
            if (s != Observer.sounds.walkingoff) {
                assertNotNull(s.name(), Sfx.forEvent(s, Biome.KERKER));
            }
        }
    }

    @Test
    public void lowHealthCueFiresOnceAndRearmsAfterHealing() {
        LowHealthCue cue = new LowHealthCue();
        assertFalse(cue.update(80, 100));
        assertTrue(cue.update(25, 100));
        assertFalse(cue.update(10, 100));
        assertFalse(cue.update(30, 100));
        assertFalse(cue.update(20, 100));
        assertFalse(cue.update(50, 100));
        assertTrue(cue.update(20, 100));
        assertFalse(cue.update(0, 100));
    }

    @Test
    public void everyAssetExistsAndStaysBelowMinusSixDbfs() throws IOException {
        long total = 0;
        for (Sfx s : Sfx.values()) {
            for (int v = 0; v < s.variants; v++) {
                File f = new File("src/main/assets/" + s.path(v));
                assertTrue(f.getPath(), f.isFile());
                total += f.length();
                ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(f.toPath()))
                        .order(ByteOrder.LITTLE_ENDIAN);
                b.position(44);
                int peak = 0;
                while (b.remaining() >= 2) {
                    peak = Math.max(peak, Math.abs((int) b.getShort()));
                }
                assertTrue(f.getName() + " " + peak, peak > 0 && peak < 16422);
            }
        }
        assertTrue("size " + total, total < 1_000_000);
    }
}
