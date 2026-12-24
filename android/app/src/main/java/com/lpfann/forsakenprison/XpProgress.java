package com.lpfann.forsakenprison;

/** Android-freier Fortschritt innerhalb der aktuellen Stufe (XP zaehlt kumulativ). */
final class XpProgress {

    final float fraction;
    final String label;

    private XpProgress(float fraction, String label) {
        this.fraction = fraction;
        this.label = label;
    }

    /**
     * @param previous Schwelle der vorigen Stufe (0 auf Stufe 1)
     * @param next Schwelle der naechsten Stufe, oder negativ auf der Hoechststufe
     */
    static XpProgress of(int xp, int previous, int next) {
        if (next < 0) {
            return new XpProgress(1f, "XP " + xp + " (max)");
        }
        float span = Math.max(1, next - previous);
        float fraction = Math.max(0f, Math.min(1f, (xp - previous) / span));
        return new XpProgress(fraction, "XP " + xp + " / " + next);
    }
}
