package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.View.Observer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class SoundRuleTest {

    @Test
    public void oneShotEventsMapToTheirSoundKeys() {
        assertEquals("enemyhit", new SoundRule().onSound(Observer.sounds.enemyhit, 0));
        assertEquals("playerhit", new SoundRule().onSound(Observer.sounds.playerhit, 0));
        assertEquals("enemydead", new SoundRule().onSound(Observer.sounds.enemydead, 0));
        assertEquals("dooropen", new SoundRule().onSound(Observer.sounds.dooropen, 0));
        assertEquals("levelup", new SoundRule().onSound(Observer.sounds.levelup, 0));
        assertEquals("chestopen", new SoundRule().onSound(Observer.sounds.chestopen, 0));
    }

    @Test
    public void walkingOffIsIgnored() {
        SoundRule rule = new SoundRule();
        assertNull(rule.onSound(Observer.sounds.walkingoff, 500_000_000L));
    }

    @Test
    public void walkingCadenceCyclesOneToFourAt251ms() {
        SoundRule rule = new SoundRule();
        long step = 251_000_000L;
        assertNull(rule.onSound(Observer.sounds.walkingon, 0));
        assertEquals("walking1", rule.onSound(Observer.sounds.walkingon, step));
        assertEquals("walking2", rule.onSound(Observer.sounds.walkingon, step));
        assertEquals("walking3", rule.onSound(Observer.sounds.walkingon, step));
        assertEquals("walking4", rule.onSound(Observer.sounds.walkingon, step));
        assertEquals("walking1", rule.onSound(Observer.sounds.walkingon, step));
        assertEquals("walking2", rule.onSound(Observer.sounds.walkingon, step));
    }

    @Test
    public void bowshotIsOneShotAndDoesNotResetWalkingCadence() {
        SoundRule rule = new SoundRule();
        assertNull(rule.onSound(Observer.sounds.walkingon, 0));
        assertEquals("walking1", rule.onSound(Observer.sounds.walkingon, 251_000_000L));
        assertEquals("bowshot", rule.onSound(Observer.sounds.bowshot, 0));
        assertEquals("bowshot", rule.onSound(Observer.sounds.bowshot, 0));
        assertEquals("walking2", rule.onSound(Observer.sounds.walkingon, 251_000_000L));
    }

    @Test
    public void walkingDelayThresholdIsStrictlyGreaterThan250ms() {
        SoundRule rule = new SoundRule();
        assertNull(rule.onSound(Observer.sounds.walkingon, 250_000_000L));
        // 250 ms akkumuliert + 1 ms = 251 ms > 250 ms
        assertNull(rule.onSound(Observer.sounds.walkingoff, 1_000_000L));
        // Nächster walkingon-Aufruf mit 0 ms nutzt den akkumulierten Delay.
        assertEquals("walking1", rule.onSound(Observer.sounds.walkingon, 0));
    }

    @Test
    public void delayAccumulatesAcrossWalkingTicks() {
        SoundRule rule = new SoundRule();
        for (int i = 0; i < 10; i++) {
            assertNull(rule.onSound(Observer.sounds.walkingon, 20_000_000L));
        }
        // 10 * 20 ms = 200 ms akkumuliert; +60 ms = 260 ms > 250 ms
        assertEquals("walking1", rule.onSound(Observer.sounds.walkingon, 60_000_000L));
    }
}
