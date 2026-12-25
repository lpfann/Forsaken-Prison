package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LightMaskPendingTest {

    @Test
    public void duplicateKeyIsRejectedUntilCompleted() {
        LightMaskPending pending = new LightMaskPending(4);
        long id = pending.begin(42L, 1000L);
        assertTrue(id > 0L);
        assertTrue(pending.isPending(42L));
        assertEquals(0L, pending.begin(42L, 1001L));

        assertTrue(pending.complete(42L, id));
        assertFalse(pending.isPending(42L));
        assertTrue(pending.begin(42L, 1002L) > 0L);
    }

    @Test
    public void staleCompletionDoesNotDropNewerRequestForSameKey() {
        LightMaskPending pending = new LightMaskPending(4);
        long oldId = pending.begin(7L, 0L);
        // Timeout gibt den haengenden Key frei.
        assertEquals(1, pending.pruneExpired(5000L, 2000L));
        assertFalse(pending.isPending(7L));

        long newId = pending.begin(7L, 5000L);
        assertTrue(newId > 0L && newId != oldId);
        // Spaetes Ergebnis der alten Anfrage darf die neue nicht entfernen.
        assertFalse(pending.complete(7L, oldId));
        assertTrue(pending.isPending(7L));
        assertTrue(pending.complete(7L, newId));
        assertFalse(pending.isPending(7L));
    }

    @Test
    public void pruneExpiredKeepsFreshEntriesAndHandlesClockJump() {
        LightMaskPending pending = new LightMaskPending(4);
        pending.begin(1L, 1000L);
        pending.begin(2L, 5000L);
        // Eintrag 1 (Alter 4500ms) laeuft ab, Eintrag 2 (Alter 500ms) bleibt.
        assertEquals(1, pending.pruneExpired(5500L, 2000L));
        assertFalse(pending.isPending(1L));
        assertTrue(pending.isPending(2L));
        // Exakt am Timeout gilt als abgelaufen.
        assertEquals(1, pending.pruneExpired(7000L, 2000L));
        assertFalse(pending.isPending(2L));

        // Zeit sprung rueckwaerts: Eintrag gilt als veraltet statt ewig zu blockieren.
        pending.begin(3L, 9000L);
        assertEquals(1, pending.pruneExpired(100L, 2000L));
        assertFalse(pending.isPending(3L));
    }

    @Test
    public void capacityLimitReleasesAfterCompletionOrClear() {
        LightMaskPending pending = new LightMaskPending(2);
        long a = pending.begin(1L, 0L);
        long b = pending.begin(2L, 0L);
        assertTrue(a > 0L && b > 0L);
        assertEquals(0L, pending.begin(3L, 0L));
        assertEquals(2, pending.size());

        assertTrue(pending.complete(1L, a));
        assertTrue(pending.begin(3L, 0L) > 0L);

        pending.clear();
        assertEquals(0, pending.size());
        // Alte IDs sind nach clear ungueltig.
        assertFalse(pending.complete(2L, b));
        assertTrue(pending.begin(2L, 0L) > 0L);
    }
}
