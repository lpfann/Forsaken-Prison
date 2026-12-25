package com.lpfann.forsakenprison;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Reine Java-Verwaltung laufender Lichtmasken-Anfragen (Key -> Request-ID +
 * Startzeit). Verhindert doppelte Anfragen pro Key, begrenzt die Anzahl
 * gleichzeitiger Anfragen und gibt haengengebliebene Keys nach einem Timeout
 * wieder frei, damit ein verlorenes Worker-Ergebnis einen Key nie dauerhaft
 * blockiert. Abschluesse sind an eine monotone Request-ID gebunden: das
 * spaete Ergebnis einer aelteren Anfrage entfernt niemals den Eintrag einer
 * neueren Anfrage fuer denselben Key. Android-frei, unit-testbar.
 */
public final class LightMaskPending {

    private static final class Entry {
        final long requestId;
        final long submittedAtMs;

        Entry(long requestId, long submittedAtMs) {
            this.requestId = requestId;
            this.submittedAtMs = submittedAtMs;
        }
    }

    private final Map<Long, Entry> entries = new HashMap<>();
    private final int maxPending;
    private long nextRequestId = 1L;

    public LightMaskPending(int maxPending) {
        this.maxPending = Math.max(1, maxPending);
    }

    /**
     * Meldet eine neue Anfrage fuer {@code key} an. Liefert eine positive
     * Request-ID oder {@code 0}, wenn der Key bereits laeuft oder das Limit
     * erreicht ist.
     */
    public long begin(long key, long nowMs) {
        if (entries.containsKey(key) || entries.size() >= maxPending) {
            return 0L;
        }
        long id = nextRequestId++;
        entries.put(key, new Entry(id, nowMs));
        return id;
    }

    /**
     * Entfernt haengengebliebene Eintraege, deren Startzeit mindestens
     * {@code timeoutMs} zurueckliegt (oder negativ, also in der Zukunft,
     * liegt). Liefert die Anzahl entfernter Eintraege.
     */
    public int pruneExpired(long nowMs, long timeoutMs) {
        if (entries.isEmpty()) {
            return 0;
        }
        int removed = 0;
        Iterator<Map.Entry<Long, Entry>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            long age = nowMs - e.submittedAtMs;
            if (age < 0L || age >= timeoutMs) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    /**
     * Schliesst eine Anfrage ab. Entfernt den Eintrag nur, wenn er zu dieser
     * Request-ID gehoert; eine aeltere Anfrage kann so keine neuere fuer
     * denselben Key loeschen.
     */
    public boolean complete(long key, long requestId) {
        Entry e = entries.get(key);
        if (e == null || e.requestId != requestId) {
            return false;
        }
        entries.remove(key);
        return true;
    }

    public boolean isPending(long key) {
        return entries.containsKey(key);
    }

    public int size() {
        return entries.size();
    }

    /** Setzt alle laufenden Anfragen zurueck; IDs bleiben monoton. */
    public void clear() {
        entries.clear();
    }
}
