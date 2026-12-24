package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WaypointGuideTest {
    private static final float KEY_X = 120f;
    private static final float KEY_Y = 80f;
    private static final float STAIRS_X = 420f;
    private static final float STAIRS_Y = 260f;

    @Test
    public void keyHintAppearsOnlyAfterThreeMinutesOfActiveGameplay() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, true, false, false, false);

        guide.advanceActiveTimeNanos(179_999L * 1_000_000L);
        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());

        guide.advanceActiveTimeNanos(1_000_000L);
        assertEquals(WaypointGuide.Icon.KEY, guide.getIcon());
    }

    @Test
    public void missingKeyEntityDoesNotProduceAWaypoint() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, false, false, false, false);

        guide.advanceActiveTimeNanos(WaypointGuide.KEY_HINT_DELAY_MS * 1_000_000L);

        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());
    }

    @Test
    public void undiscoveredStairsNeverProduceAWaypoint() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, false, true, true, false);

        guide.advanceActiveTimeNanos(200_000L * 1_000_000L);
        update(guide, false, true, true, false);

        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());
        assertFalse(guide.isStairsDiscovered());
    }

    @Test
    public void discoveredStairsAppearAfterShortDelayAndRemainDiscovered() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, true, false, true, true);
        assertTrue(guide.isStairsDiscovered());

        guide.advanceActiveTimeNanos((WaypointGuide.STAIRS_HINT_DELAY_MS - 1L) * 1_000_000L);
        update(guide, true, false, true, false);
        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());

        guide.advanceActiveTimeNanos(1_000_000L);
        update(guide, true, false, true, false);
        assertEquals(WaypointGuide.Icon.STAIRS, guide.getIcon());
    }

    @Test
    public void keyHintHasPriorityOverAnAlreadyVisibleStairsHint() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, true, false, true, true);
        guide.advanceActiveTimeNanos(WaypointGuide.KEY_HINT_DELAY_MS * 1_000_000L);
        update(guide, true, false, true, false);

        assertEquals(WaypointGuide.Icon.KEY, guide.getIcon());
    }

    @Test
    public void findingKeySwitchesImmediatelyToDiscoveredStairs() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, true, false, true, false);
        guide.advanceActiveTimeNanos(WaypointGuide.KEY_HINT_DELAY_MS * 1_000_000L);
        update(guide, true, false, true, true);
        assertEquals(WaypointGuide.Icon.KEY, guide.getIcon());

        update(guide, false, true, true, true);

        assertEquals(WaypointGuide.Icon.STAIRS, guide.getIcon());
    }

    @Test
    public void keyFoundDoesNotRevealUndiscoveredStairs() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, false, true, true, false);
        guide.advanceActiveTimeNanos(20_000L * 1_000_000L);
        update(guide, false, true, true, false);

        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());
    }

    @Test
    public void timersFreezeWithoutActiveDeltaAndResumeFromSamePoint() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, true, false, false, false);
        guide.advanceActiveTimeNanos(100_000L * 1_000_000L);

        for (int i = 0; i < 20; i++) {
            update(guide, true, false, false, false);
        }
        assertEquals(100_000L, guide.getActiveElapsedMillis());
        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());

        guide.advanceActiveTimeNanos(80_000L * 1_000_000L);
        assertEquals(180_000L, guide.getActiveElapsedMillis());
        assertEquals(WaypointGuide.Icon.KEY, guide.getIcon());
    }

    @Test
    public void levelResetClearsElapsedTimeDiscoveryAndTarget() {
        WaypointGuide guide = new WaypointGuide();
        update(guide, true, false, true, true);
        guide.advanceActiveTimeNanos(200_000L * 1_000_000L);
        assertEquals(WaypointGuide.Icon.KEY, guide.getIcon());

        guide.resetLevel();

        assertEquals(0L, guide.getActiveElapsedMillis());
        assertFalse(guide.isStairsDiscovered());
        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());
        update(guide, true, false, true, false);
        guide.advanceActiveTimeNanos(20_000L * 1_000_000L);
        assertEquals(WaypointGuide.Icon.NONE, guide.getIcon());
    }

    @Test
    public void negativeDeltaDoesNotRunTimersBackward() {
        WaypointGuide guide = new WaypointGuide();
        guide.advanceActiveTimeNanos(10_000L * 1_000_000L);
        guide.advanceActiveTimeNanos(-5_000L * 1_000_000L);

        assertEquals(10_000L, guide.getActiveElapsedMillis());
    }

    @Test
    public void delaysAreExactlyThreeMinutesAndNineSeconds() {
        assertEquals(180_000L, WaypointGuide.KEY_HINT_DELAY_MS);
        assertEquals(9_000L, WaypointGuide.STAIRS_HINT_DELAY_MS);
    }

    @Test
    public void rotationUsesWorldNorthAsScreenUpAndWrapsShortestDirection() {
        assertEquals(0f, WaypointGuide.rotationDegrees(0f, -10f), 0.0001f);
        assertEquals(90f, WaypointGuide.rotationDegrees(10f, 0f), 0.0001f);
        assertEquals(180f, Math.abs(WaypointGuide.rotationDegrees(0f, 10f)), 0.0001f);
        assertEquals(-90f, WaypointGuide.rotationDegrees(-10f, 0f), 0.0001f);
        assertEquals(-45f, WaypointGuide.rotationDegrees(-10f, -10f), 0.0001f);
        assertEquals(-135f, WaypointGuide.rotationDegrees(-10f, 10f), 0.0001f);
        assertEquals(135f, WaypointGuide.rotationDegrees(10f, 10f), 0.0001f);
    }

    @Test
    public void directionDistanceUsesWorldPixelUnits() {
        assertEquals(5f, WaypointGuide.directionDistance(3f, 4f), 0.0001f);
        assertEquals(0f, WaypointGuide.directionDistance(0f, 0f), 0.0001f);
    }

    @Test
    public void renderStateContainsSelectedKeyDirectionDistanceAndIcon() {
        WaypointGuide guide = new WaypointGuide();
        guide.update(true, 0f, -100f, false, false, 0f, 0f, false);
        guide.advanceActiveTimeNanos(180_000L * 1_000_000L);
        WaypointGuide.RenderState state = new WaypointGuide.RenderState();

        guide.fillRenderState(0f, 0f, state);

        assertTrue(state.visible);
        assertEquals(WaypointGuide.Icon.KEY, state.icon);
        assertEquals(0f, state.angleDegrees, 0.0001f);
        assertEquals(100f, state.distancePixels, 0.0001f);
    }

    @Test
    public void zeroVectorAndMissingTargetHideArrow() {
        WaypointGuide guide = new WaypointGuide();
        WaypointGuide.RenderState state = new WaypointGuide.RenderState();
        guide.fillRenderState(0f, 0f, state);
        assertFalse(state.visible);
        assertEquals(WaypointGuide.Icon.NONE, state.icon);

        guide.update(true, 20f, 20f, false, false, 0f, 0f, false);
        guide.advanceActiveTimeNanos(180_000L * 1_000_000L);
        guide.fillRenderState(20f, 20f, state);

        assertFalse(state.visible);
        assertEquals(WaypointGuide.Icon.KEY, state.icon);
        assertEquals(0f, state.angleDegrees, 0.0001f);
        assertEquals(0f, state.distancePixels, 0.0001f);
    }

    @Test
    public void nonFiniteCoordinatesHideArrowWithoutInvalidAngle() {
        WaypointGuide guide = new WaypointGuide();
        guide.update(true, Float.NaN, 20f, false, false, 0f, 0f, false);
        guide.advanceActiveTimeNanos(180_000L * 1_000_000L);
        WaypointGuide.RenderState state = new WaypointGuide.RenderState();

        guide.fillRenderState(0f, 0f, state);
        assertFalse(state.visible);
        assertEquals(0f, state.angleDegrees, 0.0001f);

        guide.update(true, 20f, 20f, false, false, 0f, 0f, false);
        guide.fillRenderState(Float.POSITIVE_INFINITY, 0f, state);
        assertFalse(state.visible);
        assertEquals(0f, state.angleDegrees, 0.0001f);
    }

    private static void update(WaypointGuide guide, boolean keyPresent,
                               boolean keyFound, boolean stairsPresent,
                               boolean stairsVisible) {
        guide.update(keyPresent, KEY_X, KEY_Y, keyFound,
                stairsPresent, STAIRS_X, STAIRS_Y, stairsVisible);
    }
}
