package com.lpfann.forsakenprison;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;

/**
 * Thread-sicherer Ringpuffer für die Konsolenausgaben des Spielmodells.
 * Einträge tragen einen Zeitstempel, damit die Anzeige alte Meldungen nach
 * einer TTL ausblenden und am Ende ausblenden kann. Reines Java, ohne
 * Android-Abhängigkeiten.
 */
public final class MessageLog {

    public interface LineSink {
        void onLine(String line);
    }

    /** Injizierbare Uhr (für deterministische Tests). */
    public interface Clock {
        long currentTimeMillis();
    }

    /** Sichtbare Zeile inklusive Alter für die Fade-Berechnung. */
    public static final class VisibleLine {
        private final String text;
        private final long ageMillis;

        VisibleLine(String text, long ageMillis) {
            this.text = text;
            this.ageMillis = ageMillis;
        }

        public String getText() {
            return text;
        }

        public long getAgeMillis() {
            return ageMillis;
        }
    }

    private static final class Entry {
        final String text;
        final long timestamp;

        Entry(String text, long timestamp) {
            this.text = text;
            this.timestamp = timestamp;
        }
    }

    private static final int DEFAULT_CAPACITY = 50;
    private static final Clock SYSTEM_CLOCK = new Clock() {
        @Override
        public long currentTimeMillis() {
            return System.currentTimeMillis();
        }
    };
    private static final MessageLog SHARED = new MessageLog(DEFAULT_CAPACITY);
    private static boolean installed = false;

    private final int capacity;
    private final Clock clock;
    private final LinkedList<Entry> entries = new LinkedList<>();

    public MessageLog(int capacity) {
        this(capacity, SYSTEM_CLOCK);
    }

    public MessageLog(int capacity, Clock clock) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1");
        }
        if (clock == null) {
            throw new IllegalArgumentException("clock must not be null");
        }
        this.capacity = capacity;
        this.clock = clock;
    }

    public static MessageLog shared() {
        return SHARED;
    }

    /**
     * Ersetzt System.out einmalig durch einen PrintStream, der Zeilen in den
     * gemeinsamen Puffer schreibt und optional an einen Sink weiterleitet.
     */
    public static synchronized void install(LineSink sink) {
        if (installed) {
            return;
        }
        installed = true;
        System.setOut(SHARED.createPrintStream(sink));
    }

    public synchronized void addLine(String line) {
        if (line == null) {
            return;
        }
        entries.addLast(new Entry(line, clock.currentTimeMillis()));
        while (entries.size() > capacity) {
            entries.removeFirst();
        }
    }

    /** Legacy: letzte Zeilen unabhängig vom Alter (neueste zuletzt). */
    public synchronized List<String> getRecent(int max) {
        if (max <= 0) {
            return new ArrayList<>();
        }
        int n = Math.min(max, entries.size());
        List<String> result = new ArrayList<>(n);
        ListIterator<Entry> it = entries.listIterator(entries.size() - n);
        while (it.hasNext()) {
            result.add(it.next().text);
        }
        return result;
    }

    /** Letzte sichtbare Zeilen (Alter &lt; ttl), neueste zuletzt. */
    public synchronized List<String> getRecentVisible(int max, long nowMillis, long ttlMillis) {
        List<VisibleLine> visible = getRecentVisibleLines(max, nowMillis, ttlMillis);
        List<String> result = new ArrayList<>(visible.size());
        for (VisibleLine line : visible) {
            result.add(line.getText());
        }
        return result;
    }

    /**
     * Letzte sichtbare Zeilen inklusive Alter für die Fade-Berechnung,
     * neueste zuletzt.
     */
    public synchronized List<VisibleLine> getRecentVisibleLines(int max, long nowMillis, long ttlMillis) {
        List<VisibleLine> result = new ArrayList<>();
        if (max <= 0 || ttlMillis <= 0) {
            return result;
        }
        ListIterator<Entry> it = entries.listIterator(entries.size());
        while (it.hasPrevious() && result.size() < max) {
            Entry entry = it.previous();
            long age = nowMillis - entry.timestamp;
            if (age >= ttlMillis) {
                break;
            }
            result.add(new VisibleLine(entry.text, age));
        }
        Collections.reverse(result);
        return result;
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized void clear() {
        entries.clear();
    }

    public PrintStream createPrintStream(final LineSink sink) {
        final OutputStream out = new OutputStream() {
            private final ByteArrayOutputStream pending = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int b) throws IOException {
                if (b == '\n') {
                    flushLine();
                } else if (b != '\r') {
                    pending.write(b);
                }
            }

            @Override
            public synchronized void write(byte[] b, int off, int len) throws IOException {
                for (int i = 0; i < len; i++) {
                    write(b[off + i]);
                }
            }

            @Override
            public synchronized void flush() throws IOException {
                // Teilzeilen bleiben erhalten, bis ein Zeilenumbruch kommt.
            }

            private void flushLine() {
                String line = new String(pending.toByteArray(), StandardCharsets.UTF_8);
                pending.reset();
                MessageLog.this.addLine(line);
                if (sink != null) {
                    sink.onLine(line);
                }
            }
        };
        try {
            return new PrintStream(out, true, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
