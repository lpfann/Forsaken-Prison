package com.lpfann.forsakenprison;

import java.util.EnumMap;
import java.util.Map;

import Spiel.model.Skill;

/**
 * Reine Layout-Metrik des Fertigkeitsbaums in dp (ohne Android-Abhängigkeiten):
 * links drei Pfadspalten, rechts die Detailtafel.
 */
final class SkillTreeLayout {

    static final int PADDING = 8;
    static final int GAP = 8;
    static final int HEADER_HEIGHT = 52;
    static final int COLUMN_HEADER_HEIGHT = 32;
    static final int TIERS = 4;
    static final int MIN_ROW = 72;
    private static final int MAX_ROW = 90;
    private static final int MAX_NODE_WIDTH = 84;
    /** Abstand zweier Zeilen; hier laufen die Verbindungslinien. */
    private static final int ROW_GAP = 8;

    /** Plätze je Spalte in der Reihenfolge von {@link Skill.Branch}. */
    private static final int[] SLOTS = {3, 4, 3};

    static final class Box {
        final int x, y, width, height;

        Box(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        int centerX() {
            return x + width / 2;
        }

        int bottom() {
            return y + height;
        }
    }

    final int detailWidth;
    final int treeWidth;
    /** Höhe des sichtbaren Baumbereichs samt Spaltenköpfen. */
    final int viewportHeight;
    /** Höhe des Inhalts; größer als der Bereich nur im Notfall (Scrollen). */
    final int treeHeight;
    final Box[] columns = new Box[SLOTS.length];
    final Map<Skill, Box> nodes = new EnumMap<>(Skill.class);

    private SkillTreeLayout(int width, int height) {
        detailWidth = Math.max(216, Math.min(280, Math.round(width * 0.26f)));
        treeWidth = width - 2 * PADDING - GAP - detailWidth;
        viewportHeight = height - 2 * PADDING - HEADER_HEIGHT;
        int row = Math.max(MIN_ROW,
                Math.min(MAX_ROW, (viewportHeight - COLUMN_HEADER_HEIGHT) / TIERS));
        treeHeight = COLUMN_HEADER_HEIGHT + TIERS * row;

        int slots = 0;
        for (int s : SLOTS) {
            slots += s;
        }
        int usable = treeWidth - (SLOTS.length - 1) * GAP;
        int x = 0;
        for (int c = 0; c < SLOTS.length; c++) {
            int w = usable * SLOTS[c] / slots;
            columns[c] = new Box(x, 0, w, treeHeight);
            x += w + GAP;
        }
        for (Skill s : Skill.values()) {
            Box column = columns[s.branch.ordinal()];
            float cell = column.width / (float) SLOTS[s.branch.ordinal()];
            int w = Math.min(MAX_NODE_WIDTH, (int) cell - 4);
            int left = column.x + Math.round(slot(s) * cell + (cell - w) / 2f);
            nodes.put(s, new Box(left, COLUMN_HEADER_HEIGHT + tier(s) * row, w, row - ROW_GAP));
        }
    }

    static SkillTreeLayout forContent(int widthDp, int heightDp) {
        return new SkillTreeLayout(widthDp, heightDp);
    }

    boolean scrolls() {
        return treeHeight > viewportHeight;
    }

    /** Tiefe im Baum: Zahl der Vorgänger. */
    static int tier(Skill s) {
        int depth = 0;
        for (Skill p = s.prerequisite(); p != null; p = p.prerequisite()) {
            depth++;
        }
        return depth;
    }

    /** Waagerechter Platz in der Spalte, so gewählt, dass sich keine Linien kreuzen. */
    private static float slot(Skill s) {
        switch (s) {
            case SCHWERE_HIEBE:
            case BLUTRAUSCH:
            case DURCHSCHLAG:
            case ABPRALLER:
            case MEDITATION:
            case ALCHEMIE:
                return 0;
            case KRAFT:
            case PRAEZISION:
            case HINRICHTEN:
            case FAECHERSCHUSS:
            case PFEILHAGEL:
            case ZAEHIGKEIT:
            case DICKE_HAUT:
            case DORNEN:
            case VERGELTUNG:
                return 1;
            case SCHARFSCHUETZE:
                return 1.5f;
            case WIRBELSCHLAG:
            case BERSERKER:
            case JAEGERAUGE:
            case SPARSAM:
            case BARRIERE:
                return 2;
            case FLINKE_FUESSE:
                return 3;
            default:
                throw new IllegalStateException("Kein Platz für " + s);
        }
    }
}
