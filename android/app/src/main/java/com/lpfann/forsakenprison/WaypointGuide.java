package com.lpfann.forsakenprison;

/**
 * Transient, per-level waypoint policy for the Android compass overlay.
 * Time advances only when the active game loop supplies a delta; no wall clock
 * or serialized model state is used.
 */
public final class WaypointGuide {
    public static final long KEY_HINT_DELAY_MS = 180_000L;
    public static final long STAIRS_HINT_DELAY_MS = 9_000L;
    public static final long EXPLORED_KEY_HINT_DELAY_MS = 30_000L;

    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final long EXPLORED_KEY_HINT_DELAY_NANOS =
            EXPLORED_KEY_HINT_DELAY_MS * NANOS_PER_MILLI;
    private static final long KEY_HINT_DELAY_NANOS = KEY_HINT_DELAY_MS * NANOS_PER_MILLI;
    private static final long STAIRS_HINT_DELAY_NANOS = STAIRS_HINT_DELAY_MS * NANOS_PER_MILLI;

    public enum Icon {
        NONE, KEY, STAIRS
    }

    private long activeNanos;
    private long stairsDiscoveredAtNanos = -1L;
    private boolean stairsDiscovered;
    private boolean keyExplored;
    private Object levelToken;

    private boolean keyPresent;
    private float keyX;
    private float keyY;
    private boolean keyFound;
    private boolean stairsPresent;
    private float stairsX;
    private float stairsY;

    private Icon icon = Icon.NONE;

    /** Starts a fresh level/new game/load: all hints and discovery are forgotten. */
    public synchronized void resetLevel() {
        activeNanos = 0L;
        keyExplored = false;
        stairsDiscoveredAtNanos = -1L;
        stairsDiscovered = false;
        keyPresent = false;
        keyX = 0f;
        keyY = 0f;
        keyFound = false;
        stairsPresent = false;
        stairsX = 0f;
        stairsY = 0f;
        icon = Icon.NONE;
    }

    /** Adds active simulation time; paused/covered screens simply do not call this. */
    public synchronized void advanceActiveTimeNanos(long deltaNanos) {
        if (deltaNanos > 0L) {
            if (Long.MAX_VALUE - activeNanos < deltaNanos) {
                activeNanos = Long.MAX_VALUE;
            } else {
                activeNanos += deltaNanos;
            }
            selectTarget();
        }
    }

    /** Resets whenever the token (the level's dungeon object) changes. */
    synchronized void beginLevel(Object token) {
        if (token != levelToken) {
            levelToken = token;
            resetLevel();
        }
    }

    /** Continues a saved level: {@code stairsAt} is negative if not yet discovered. */
    synchronized void restore(Object token, long active, long stairsAt) {
        resetLevel();
        levelToken = token;
        activeNanos = Math.max(0L, active);
        if (stairsAt >= 0L) {
            stairsDiscovered = true;
            stairsDiscoveredAtNanos = Math.min(stairsAt, activeNanos);
        }
    }

    /** @return {active time, stairs discovery time or -1} of the given level */
    synchronized long[] exportTimes(Object token) {
        if (token != levelToken) {
            return new long[]{0L, -1L};
        }
        return new long[]{activeNanos, stairsDiscoveredAtNanos};
    }

    public synchronized void update(boolean keyPresent, float keyX, float keyY,
                                    boolean keyFound, boolean stairsPresent,
                                    float stairsX, float stairsY,
                                    boolean stairsExplored) {
        update(keyPresent, keyX, keyY, keyFound, stairsPresent, stairsX, stairsY,
                stairsExplored, false);
    }

    /** Updates the current model snapshot and latches key/stair discoveries for this level. */
    public synchronized void update(boolean keyPresent, float keyX, float keyY,
                                    boolean keyFound, boolean stairsPresent,
                                    float stairsX, float stairsY,
                                    boolean stairsExplored, boolean keyExplored) {
        this.keyExplored = keyExplored;
        this.keyPresent = keyPresent;
        this.keyX = keyX;
        this.keyY = keyY;
        this.keyFound |= keyFound;
        this.stairsPresent = stairsPresent;
        this.stairsX = stairsX;
        this.stairsY = stairsY;
        if (stairsPresent && stairsExplored && !stairsDiscovered) {
            stairsDiscovered = true;
            stairsDiscoveredAtNanos = activeNanos;
        }
        selectTarget();
    }

    public synchronized long getActiveElapsedMillis() {
        return activeNanos / NANOS_PER_MILLI;
    }

    public synchronized boolean isStairsDiscovered() {
        return stairsDiscovered;
    }

    public synchronized Icon getIcon() {
        return icon;
    }

    private void selectTarget() {
        if (!keyFound && keyPresent && (activeNanos >= KEY_HINT_DELAY_NANOS
                || keyExplored && activeNanos >= EXPLORED_KEY_HINT_DELAY_NANOS)) {
            icon = Icon.KEY;
            return;
        }
        if (stairsPresent && stairsDiscovered
                && (keyFound || activeNanos - stairsDiscoveredAtNanos >= STAIRS_HINT_DELAY_NANOS)) {
            icon = Icon.STAIRS;
            return;
        }
        icon = Icon.NONE;
    }

    /** Reusable output object, filled on each draw without allocating. */
    public static final class RenderState {
        public boolean visible;
        public Icon icon = Icon.NONE;
        public float angleDegrees;
        public float distancePixels;
    }

    /** Fills absolute world direction from the player-centre to the selected target. */
    public synchronized void fillRenderState(float playerX, float playerY, RenderState out) {
        if (out == null) {
            return;
        }
        out.icon = icon;
        out.visible = false;
        out.angleDegrees = 0f;
        out.distancePixels = 0f;
        if (icon == Icon.NONE || !Float.isFinite(playerX) || !Float.isFinite(playerY)) {
            return;
        }
        float targetX = icon == Icon.KEY ? keyX : stairsX;
        float targetY = icon == Icon.KEY ? keyY : stairsY;
        if (!Float.isFinite(targetX) || !Float.isFinite(targetY)) {
            return;
        }
        float dx = targetX - playerX;
        float dy = targetY - playerY;
        float distance = directionDistance(dx, dy);
        out.distancePixels = distance;
        if (!(distance > 0.001f)) {
            return;
        }
        out.angleDegrees = rotationDegrees(dx, dy);
        out.visible = true;
    }

    /** Clockwise Canvas rotation from an upward arrow; world north/up is 0 degrees. */
    public static float rotationDegrees(float dx, float dy) {
        if (!Float.isFinite(dx) || !Float.isFinite(dy)
                || Math.abs(dx) <= 0.001f && Math.abs(dy) <= 0.001f) {
            return 0f;
        }
        return (float) Math.toDegrees(Math.atan2(dx, -dy));
    }

    public static float directionDistance(float dx, float dy) {
        if (!Float.isFinite(dx) || !Float.isFinite(dy)) {
            return 0f;
        }
        return (float) Math.hypot(dx, dy);
    }
}
