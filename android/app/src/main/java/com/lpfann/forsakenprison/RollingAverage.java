package com.lpfann.forsakenprison;

/**
 * Fester Ringpuffer für Millisekunden-Messwerte (Android-frei).
 * Werte außerhalb [0, MAX_MS] werden geklemmt, damit ein einzelner
 * Ausreißer oder eine negative Messung die Anzeige nicht verfälscht.
 */
public final class RollingAverage {

    public static final float MAX_MS = 10_000f;

    private final float[] samples;
    private int count;
    private int next;
    private double sum;

    public RollingAverage(int capacity) {
        samples = new float[Math.max(1, capacity)];
    }

    public static float clampMs(float value) {
        if (Float.isNaN(value) || value <= 0f) {
            return 0f;
        }
        return Math.min(value, MAX_MS);
    }

    public void add(float value) {
        float clamped = clampMs(value);
        if (count == samples.length) {
            sum -= samples[next];
        } else {
            count++;
        }
        samples[next] = clamped;
        sum += clamped;
        next = (next + 1) % samples.length;
    }

    /** Arithmetisches Mittel der gültigen Samples, oder -1 wenn leer. */
    public float average() {
        if (count == 0) {
            return -1f;
        }
        return (float) (sum / count);
    }

    /** Größter Sample im Fenster, oder -1 wenn leer. */
    public float max() {
        if (count == 0) {
            return -1f;
        }
        float max = samples[0];
        for (int i = 1; i < count; i++) {
            if (samples[i] > max) {
                max = samples[i];
            }
        }
        return max;
    }

    public int count() {
        return count;
    }

    public void reset() {
        count = 0;
        next = 0;
        sum = 0.0;
    }
}
