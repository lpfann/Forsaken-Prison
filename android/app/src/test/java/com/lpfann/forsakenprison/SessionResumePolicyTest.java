package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SessionResumePolicyTest {

    @Test
    public void activeMarkerAndSaveResumePlayingByDefault() {
        assertEquals(SessionResumePolicy.PLAYING,
                SessionResumePolicy.resumeState(true, true, SessionResumePolicy.PLAYING));
    }

    @Test
    public void missingMarkerDoesNotResumeOldManualSave() {
        assertEquals(SessionResumePolicy.NONE,
                SessionResumePolicy.resumeState(false, true, SessionResumePolicy.PLAYING));
    }

    @Test
    public void markerWithoutSaveDoesNotResume() {
        assertEquals(SessionResumePolicy.NONE,
                SessionResumePolicy.resumeState(true, false, SessionResumePolicy.PLAYING));
    }

    @Test
    public void pauseOverlayIsRestoredAfterProcessDeath() {
        assertEquals(SessionResumePolicy.PAUSE,
                SessionResumePolicy.resumeState(true, true, SessionResumePolicy.PAUSE));
    }

    @Test
    public void inventoryOverlayIsRestoredAfterProcessDeath() {
        assertEquals(SessionResumePolicy.INVENTORY,
                SessionResumePolicy.resumeState(true, true, SessionResumePolicy.INVENTORY));
    }

    @Test
    public void unknownSavedViewFallsBackToPlayingWithoutLosingRun() {
        assertEquals(SessionResumePolicy.PLAYING,
                SessionResumePolicy.resumeState(true, true, 9876));
    }

    @Test
    public void backgroundViewCapturesPauseAndInventory() {
        assertEquals(SessionResumePolicy.PLAYING,
                SessionResumePolicy.backgroundState(false, false));
        assertEquals(SessionResumePolicy.PAUSE,
                SessionResumePolicy.backgroundState(true, false));
        assertEquals(SessionResumePolicy.INVENTORY,
                SessionResumePolicy.backgroundState(false, true));
        assertEquals(SessionResumePolicy.INVENTORY,
                SessionResumePolicy.backgroundState(true, true));
    }
}
