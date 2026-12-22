package com.lpfann.forsakenprison;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Thread-sicherer Ringpuffer für die Konsolenausgaben des Spielmodells.
 * Reines Java, ohne Android-Abhängigkeiten.
 */
public final class MessageLog {

    public interface LineSink {
        void onLine(String line);
    }

    private static final int DEFAULT_CAPACITY = 50;
    private static final MessageLog SHARED = new MessageLog(DEFAULT_CAPACITY);
    private static boolean installed = false;

    private final int capacity;
    private final LinkedList<String> lines = new LinkedList<>();

    public MessageLog(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1");
        }
        this.capacity = capacity;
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
        lines.addLast(line);
        while (lines.size() > capacity) {
            lines.removeFirst();
        }
    }

    public synchronized List<String> getRecent(int max) {
        if (max <= 0) {
            return new ArrayList<>();
        }
        int n = Math.min(max, lines.size());
        return new ArrayList<>(lines.subList(lines.size() - n, lines.size()));
    }

    public synchronized int size() {
        return lines.size();
    }

    public synchronized void clear() {
        lines.clear();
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
