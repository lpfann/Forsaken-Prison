package com.lpfann.forsakenprison;

/**
 * Reine Layout-Metrik für den Inventar-Bildschirm (ohne Android-Abhängigkeiten).
 * Standardwerte entsprechen dem 2400x1080-Layout; bei schmalen/kleinen
 * Inhaltsflächen wird auf kompakte Werte umgeschaltet.
 */
final class InventoryLayout {

    static final float PANEL_SIZE_FRACTION = 0.96f;
    private static final float COMPACT_WIDTH_DP = 840f;
    private static final float COMPACT_HEIGHT_DP = 330f;

    final boolean compact;

    final int panelPaddingH;
    final int panelPaddingV;
    final int panelCornerDp;
    final int panelStrokeDp;

    final int headerHeight;
    final int headerIconDp;
    final float headerTitleSp;
    final int headerTitleMarginLeft;
    final float closeTextSp;
    final int closeWidth;
    final int closeHeight;
    final int headerDividerMargin;

    final float leftWeight;
    final float rightWeight;
    final int dividerWidth;
    final int dividerMargin;
    /** Freiraum für die Framework-Scrollleiste (createInventoryScroll nutzt Default-Drawables). */
    final int scrollbarInsetDp;

    // Linke Spalte: Paper-Doll + Ausrüstungs-Sockets + Werte-Leiste.
    final int leftPanePaddingH;
    final int leftPanePaddingV;
    final int dollColumnGap;
    final int dollRowGap;
    final int dollStatsGap;
    final int dollSocketHeight;
    final int dollCharacterHeight;
    final int dollIconDp;
    final float dollSlotLabelSp;
    final float dollNameSp;
    final float dollStatSp;
    final float dollMinTextSp;
    final int dollNameHeight;
    final int socketCornerDp;
    final int socketPaddingH;
    final int socketPaddingV;

    final int statsStripHeight;
    final int statsStripPaddingH;
    final int statsStripPaddingV;
    final int statsRowHeight;
    final int statsRowGap;
    final int potionRowHeight;
    final int potionIconDp;
    final float statsTextSp;
    final float potionTextSp;

    // Rechte Spalte: Rucksack-Liste.
    final int listHeaderHeight;
    final int listHeaderIconDp;
    final int listHeaderDividerHeight;
    final float listTitleSp;
    final int itemRowHeight;
    final int itemRowGap;
    final int itemRowPadH;
    final int itemCornerDp;
    final int itemIconDp;
    final int itemLabelGapLeft;
    final int itemLabelGapRight;
    final int itemLabelHeight;
    final int itemListBottomPadding;
    final int itemButtonWidth;
    final int itemButtonHeight;
    final float itemButtonTextSp;
    final int itemButtonPadH;
    final int itemButtonGap;
    final float itemTextSp;
    final float itemDetailTextSp;
    final float emptyTextSp;

    private InventoryLayout(boolean compact) {
        this.compact = compact;
        if (compact) {
            panelPaddingH = 12;
            panelPaddingV = 2;
            panelCornerDp = 14;
            panelStrokeDp = 2;

            headerHeight = 48;
            headerIconDp = 24;
            headerTitleSp = 20f;
            headerTitleMarginLeft = 8;
            closeTextSp = 13.5f;
            closeWidth = 96;
            closeHeight = 48;
            headerDividerMargin = 0;

            leftWeight = 0.47f;
            rightWeight = 0.53f;
            dividerWidth = 1;
            dividerMargin = 4;
            scrollbarInsetDp = 7;

            leftPanePaddingH = 4;
            leftPanePaddingV = 2;
            dollColumnGap = 4;
            dollRowGap = 3;
            dollStatsGap = 4;
            dollSocketHeight = 50;
            dollCharacterHeight = 82;
            dollIconDp = 16;
            dollSlotLabelSp = 9f;
            dollNameSp = 12f;
            dollStatSp = 11f;
            dollMinTextSp = 7f;
            dollNameHeight = 17;
            socketCornerDp = 7;
            socketPaddingH = 2;
            socketPaddingV = 1;

            statsStripPaddingH = 5;
            statsStripPaddingV = 2;
            statsRowHeight = 18;
            statsRowGap = 2;
            potionRowHeight = 18;
            potionIconDp = 16;
            statsTextSp = 13f;
            potionTextSp = 12f;
            statsStripHeight = 2 * statsStripPaddingV + statsRowHeight
                    + statsRowGap + potionRowHeight;

            listHeaderHeight = 28;
            listHeaderIconDp = 20;
            listHeaderDividerHeight = 1;
            listTitleSp = 17f;

            itemRowHeight = 56;
            itemRowGap = 3;
            itemRowPadH = 4;
            itemCornerDp = 7;
            itemIconDp = 32;
            itemLabelGapLeft = 6;
            itemLabelGapRight = 4;
            itemLabelHeight = 34;
            itemListBottomPadding = 10;
            itemButtonWidth = 76;
            itemButtonHeight = 48;
            itemButtonTextSp = 14f;
            itemButtonPadH = 2;
            itemButtonGap = 4;
            itemTextSp = 14f;
            itemDetailTextSp = 12.5f;
            emptyTextSp = 14.5f;
        } else {
            panelPaddingH = 16;
            panelPaddingV = 2;
            panelCornerDp = 18;
            panelStrokeDp = 2;

            headerHeight = 48;
            headerIconDp = 28;
            headerTitleSp = 26f;
            headerTitleMarginLeft = 10;
            closeTextSp = 15f;
            closeWidth = 116;
            closeHeight = 48;
            headerDividerMargin = 2;

            leftWeight = 0.48f;
            rightWeight = 0.52f;
            dividerWidth = 1;
            dividerMargin = 5;
            scrollbarInsetDp = 7;

            leftPanePaddingH = 6;
            leftPanePaddingV = 2;
            dollColumnGap = 6;
            dollRowGap = 3;
            dollStatsGap = 4;
            dollSocketHeight = 56;
            dollCharacterHeight = 104;
            dollIconDp = 18;
            dollSlotLabelSp = 10.5f;
            dollNameSp = 13f;
            dollStatSp = 12f;
            dollMinTextSp = 7f;
            dollNameHeight = 19;
            socketCornerDp = 8;
            socketPaddingH = 3;
            socketPaddingV = 2;

            statsStripPaddingH = 8;
            statsStripPaddingV = 3;
            statsRowHeight = 20;
            statsRowGap = 2;
            potionRowHeight = 20;
            potionIconDp = 18;
            statsTextSp = 14.5f;
            potionTextSp = 13.5f;
            statsStripHeight = 2 * statsStripPaddingV + statsRowHeight
                    + statsRowGap + potionRowHeight;

            listHeaderHeight = 32;
            listHeaderIconDp = 24;
            listHeaderDividerHeight = 1;
            listTitleSp = 21f;

            itemRowHeight = 66;
            itemRowGap = 4;
            itemRowPadH = 6;
            itemCornerDp = 9;
            itemIconDp = 38;
            itemLabelGapLeft = 10;
            itemLabelGapRight = 6;
            itemLabelHeight = 39;
            itemListBottomPadding = 12;
            itemButtonWidth = 94;
            itemButtonHeight = 50;
            itemButtonTextSp = 15f;
            itemButtonPadH = 4;
            itemButtonGap = 6;
            itemTextSp = 16f;
            itemDetailTextSp = 14f;
            emptyTextSp = 17f;
        }
    }

    static InventoryLayout forContent(float contentWidthDp, float contentHeightDp) {
        boolean compact = contentWidthDp < COMPACT_WIDTH_DP
                || contentHeightDp < COMPACT_HEIGHT_DP;
        return new InventoryLayout(compact);
    }

    /** Breite der linken Spalte innerhalb des Panel-Innenraums (dp). */
    int leftPaneWidthDp(int panelWidthDp) {
        int available = availableBodyWidthDp(panelWidthDp);
        return Math.round(available * (leftWeight / (leftWeight + rightWeight)));
    }

    int rightPaneWidthDp(int panelWidthDp) {
        return availableBodyWidthDp(panelWidthDp) - leftPaneWidthDp(panelWidthDp);
    }

    /** Breite der Item-Beschriftung (Name + Stat) in einer Rucksack-Zeile. */
    int itemLabelWidthDp(int rightPaneWidthDp) {
        int contentWidthDp = Math.max(0, rightPaneWidthDp - scrollbarInsetDp);
        return Math.max(0, contentWidthDp - 2 * itemRowPadH - itemIconDp
                - itemLabelGapLeft - itemLabelGapRight
                - 2 * itemButtonWidth - itemButtonGap);
    }

    /** Höhe des Body-Bereichs (unter Header + Trennlinie) dp. */
    int bodyHeightDp(int panelHeightDp) {
        return Math.max(0, panelHeightDp - 2 * panelPaddingV - headerHeight
                - (1 + 2 * headerDividerMargin));
    }

    /** Höhe des scrollbaren Rucksack-Bereichs (ohne Listenkopf) dp. */
    int rightListHeightDp(int panelHeightDp) {
        return Math.max(0, bodyHeightDp(panelHeightDp) - listHeaderHeight
                - listHeaderDividerHeight);
    }

    /** Höhe des Doll-Rasters (4 Reihen: Helm, Doll/Waffe/Bogen, Handschuhe/Rüstung/Schild, Stiefel). */
    int dollGridHeightDp() {
        return 3 * dollSocketHeight + dollCharacterHeight + 3 * dollRowGap;
    }

    /** Gesamthöhe des linken Spalteninhalts inklusive Werte-Leiste. */
    int leftContentHeightDp(int statsLines) {
        return 2 * leftPanePaddingV + dollGridHeightDp() + dollStatsGap
                + statsStripHeight;
    }

    private int availableBodyWidthDp(int panelWidthDp) {
        return Math.max(0, panelWidthDp - 2 * panelPaddingH
                - (dividerWidth + 2 * dividerMargin));
    }
}
