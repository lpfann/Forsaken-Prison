package com.lpfann.forsakenprison;

/**
 * Reine dp-Metriken für den Story-Bildschirm. Auf breiten Landscape-Screens
 * (z. B. 2400x1080@420 und 1920x1080@420) werden die Absätze zweispaltig
 * gesetzt, sodass Titel, Zitat, alle Absätze, Schlusszeile und Start-Button
 * ohne Scrollen sichtbar sind. Auf schmalen Screens (z. B. 1280x720@320)
 * wird einspaltig gescrollt (Titel und Start-Button bleiben fix).
 */
public final class StoryLayout {

    private static final float WIDE_MIN_WIDTH_DP = 660f;
    private static final float WIDE_MIN_HEIGHT_DP = 330f;

    public final boolean twoColumn;
    public final boolean dense;
    public final float titleTextSp;
    public final float quoteTextSp;
    public final float bodyTextSp;
    public final float closingTextSp;
    public final float lineSpacingMultiplier;
    public final int panelMarginH;
    public final int panelMarginV;
    public final int panelPaddingH;
    public final int panelPaddingV;
    public final int panelMaxWidth;
    public final int columnGap;
    public final int paragraphGap;
    public final int quoteBottomMargin;
    public final int closingTopMargin;
    public final int closingBottomMargin;
    public final int startButtonHeight;
    public final int startButtonTopMargin;
    public final int hintHeight;

    private StoryLayout(boolean twoColumn, boolean dense) {
        this.twoColumn = twoColumn;
        this.dense = dense;
        if (twoColumn && dense) {
            // Kompaktes Zweispalten-Layout für schmale Landscape-Inhaltsflächen
            // (z. B. 1920x1080@420 inkl. Cutout/Gesten-Insets ~682x355dp).
            titleTextSp = 19f;
            quoteTextSp = 11.5f;
            bodyTextSp = 13f;
            closingTextSp = 13f;
            lineSpacingMultiplier = 1.12f;
            panelMarginH = 4;
            panelMarginV = 3;
            panelPaddingH = 12;
            panelPaddingV = 5;
            panelMaxWidth = 860;
            columnGap = 12;
            paragraphGap = 4;
            quoteBottomMargin = 4;
            closingTopMargin = 2;
            closingBottomMargin = 2;
            startButtonHeight = 36;
            startButtonTopMargin = 4;
            hintHeight = 0;
        } else if (twoColumn) {
            titleTextSp = 22f;
            quoteTextSp = 12.5f;
            bodyTextSp = 14f;
            closingTextSp = 14f;
            lineSpacingMultiplier = 1.12f;
            panelMarginH = 6;
            panelMarginV = 4;
            panelPaddingH = 16;
            panelPaddingV = 6;
            panelMaxWidth = 860;
            columnGap = 18;
            paragraphGap = 5;
            quoteBottomMargin = 6;
            closingTopMargin = 3;
            closingBottomMargin = 4;
            startButtonHeight = 40;
            startButtonTopMargin = 6;
            hintHeight = 0;
        } else {
            titleTextSp = 22f;
            quoteTextSp = 13f;
            bodyTextSp = 14f;
            closingTextSp = 15f;
            lineSpacingMultiplier = 1.12f;
            panelMarginH = 6;
            panelMarginV = 6;
            panelPaddingH = 14;
            panelPaddingV = 8;
            panelMaxWidth = 660;
            columnGap = 0;
            paragraphGap = 8;
            quoteBottomMargin = 8;
            closingTopMargin = 4;
            closingBottomMargin = 4;
            startButtonHeight = 44;
            startButtonTopMargin = 6;
            hintHeight = 14;
        }
    }

    public static StoryLayout forContent(float widthDp, float heightDp) {
        boolean wide = widthDp >= WIDE_MIN_WIDTH_DP && heightDp >= WIDE_MIN_HEIGHT_DP;
        if (!wide) {
            return new StoryLayout(false, false);
        }
        boolean dense = !(heightDp >= 380f || widthDp >= 850f);
        return new StoryLayout(true, dense);
    }

    public float panelWidthDp(float contentWidthDp) {
        float width = contentWidthDp - 2f * panelMarginH;
        return Math.min(panelMaxWidth, Math.max(200f, width));
    }

    public float panelHeightDp(float contentHeightDp) {
        return Math.max(120f, contentHeightDp - 2f * panelMarginV);
    }

    public float innerWidthDp(float contentWidthDp) {
        return panelWidthDp(contentWidthDp) - 2f * panelPaddingH;
    }

    public float innerHeightDp(float contentHeightDp) {
        return panelHeightDp(contentHeightDp) - 2f * panelPaddingV;
    }

    public float columnWidthDp(float contentWidthDp) {
        float inner = innerWidthDp(contentWidthDp);
        return (inner - columnGap) / 2f;
    }

    /** Feste Höhe oberhalb der Spalten (Titel + Zitat). */
    public float headerHeightDp() {
        float title = titleTextSp * 1.25f + 4f;
        float quote = quoteTextSp * 1.35f + quoteBottomMargin;
        return title + quote;
    }

    /** Feste Höhe unterhalb der Spalten (Schlusszeile + Start-Footer). */
    public float footerHeightDp() {
        float closing = closingTextSp * 1.35f + closingTopMargin + closingBottomMargin;
        float start = startButtonHeight + startButtonTopMargin;
        return closing + start;
    }

    /** Verfügbare Höhe für die Absatzspalten im Zweispalten-Layout. */
    public float columnsBudgetDp(float contentWidthDp, float contentHeightDp) {
        return innerHeightDp(contentHeightDp) - headerHeightDp() - footerHeightDp();
    }

    /**
     * Konservative Zeilenschätzung (Serif-Durchschnitt ~0,5 em pro Zeichen)
     * für das Höhenbudget des Zweispalten-Layouts.
     */
    public float estimatedColumnHeightDp(float contentWidthDp, String[] columnParagraphs) {
        float charWidth = bodyTextSp * 0.5f;
        float charsPerLine = Math.max(1f, columnWidthDp(contentWidthDp) / charWidth);
        float lineHeight = bodyTextSp * lineSpacingMultiplier * 1.18f;
        int lines = 0;
        for (int i = 0; i < columnParagraphs.length; i++) {
            int chars = columnParagraphs[i] == null ? 0 : columnParagraphs[i].length();
            lines += Math.max(1, (int) Math.ceil(chars / charsPerLine));
        }
        return lines * lineHeight + Math.max(0, columnParagraphs.length - 1) * paragraphGap;
    }
}
