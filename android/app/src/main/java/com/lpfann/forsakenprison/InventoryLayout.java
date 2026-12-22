package com.lpfann.forsakenprison;

/**
 * Reine Layout-Metrik für den Inventar-Bildschirm (ohne Android-Abhängigkeiten).
 * Standardwerte entsprechen dem 2400x1080-Layout; bei schmalen/kleinen
 * Inhaltsflächen wird auf kompakte Werte umgeschaltet.
 */
final class InventoryLayout {

    static final float PANEL_SIZE_FRACTION = 0.94f;
    private static final float COMPACT_WIDTH_DP = 840f;
    private static final float COMPACT_HEIGHT_DP = 330f;

    final boolean compact;

    final int panelPaddingH;
    final int panelPaddingV;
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

    final int sectionHeight;
    final float sectionTextSp;
    final float bodyTextSp;
    final float emptyTextSp;

    final int weaponIconDp;
    final int weaponRowMinHeight;
    final int weaponTextGap;

    final int armorLabelWidth;
    final int armorIconDp;
    final int armorRowMinHeight;
    final int armorGap;

    final float statsTextSp;
    final int statsRowMinHeight;
    final boolean statsSingleLine;

    final int potionIconDp;
    final int potionRowHeight;
    final int potionTextLeftMargin;
    final int potionTextRightMargin;

    final int itemRowHeight;
    final int itemRowPadH;
    final int itemIconDp;
    final int itemLabelGapLeft;
    final int itemLabelGapRight;
    final int itemButtonWidth;
    final int itemButtonHeight;
    final float itemButtonTextSp;
    final int itemButtonPadH;
    final int itemButtonGap;
    final float itemTextSp;

    private InventoryLayout(boolean compact) {
        this.compact = compact;
        if (compact) {
            panelPaddingH = 12;
            panelPaddingV = 3;
            headerHeight = 34;
            headerIconDp = 24;
            headerTitleSp = 17f;
            headerTitleMarginLeft = 8;
            closeTextSp = 12f;
            closeWidth = 88;
            closeHeight = 30;
            headerDividerMargin = 2;

            leftWeight = 0.48f;
            rightWeight = 0.52f;
            dividerWidth = 1;
            dividerMargin = 4;

            sectionHeight = 14;
            sectionTextSp = 12f;
            bodyTextSp = 12f;
            emptyTextSp = 12f;

            weaponIconDp = 18;
            weaponRowMinHeight = 18;
            weaponTextGap = 4;

            armorLabelWidth = 104;
            armorIconDp = 18;
            armorRowMinHeight = 18;
            armorGap = 3;

            statsTextSp = 12f;
            statsRowMinHeight = 19;
            statsSingleLine = false;

            potionIconDp = 18;
            potionRowHeight = 18;
            potionTextLeftMargin = 1;
            potionTextRightMargin = 6;

            itemRowHeight = 44;
            itemRowPadH = 3;
            itemIconDp = 24;
            itemLabelGapLeft = 4;
            itemLabelGapRight = 3;
            itemButtonWidth = 68;
            itemButtonHeight = 40;
            itemButtonTextSp = 12f;
            itemButtonPadH = 2;
            itemButtonGap = 3;
            itemTextSp = 12f;
        } else {
            panelPaddingH = 16;
            panelPaddingV = 6;
            headerHeight = 40;
            headerIconDp = 28;
            headerTitleSp = 22f;
            headerTitleMarginLeft = 10;
            closeTextSp = 14f;
            closeWidth = 120;
            closeHeight = 40;
            headerDividerMargin = 2;

            leftWeight = 0.42f;
            rightWeight = 0.58f;
            dividerWidth = 1;
            dividerMargin = 6;

            sectionHeight = 19;
            sectionTextSp = 15f;
            bodyTextSp = 14f;
            emptyTextSp = 14f;

            weaponIconDp = 22;
            weaponRowMinHeight = 22;
            weaponTextGap = 6;

            armorLabelWidth = 114;
            armorIconDp = 20;
            armorRowMinHeight = 22;
            armorGap = 6;

            statsTextSp = 14f;
            statsRowMinHeight = 20;
            statsSingleLine = true;

            potionIconDp = 20;
            potionRowHeight = 22;
            potionTextLeftMargin = 2;
            potionTextRightMargin = 10;

            itemRowHeight = 46;
            itemRowPadH = 4;
            itemIconDp = 32;
            itemLabelGapLeft = 8;
            itemLabelGapRight = 4;
            itemButtonWidth = 100;
            itemButtonHeight = 44;
            itemButtonTextSp = 13f;
            itemButtonPadH = 4;
            itemButtonGap = 4;
            itemTextSp = 14f;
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

    int armorValueWidthDp(int leftPaneWidthDp) {
        return Math.max(0, leftPaneWidthDp - armorLabelWidth - armorIconDp - armorGap);
    }

    int itemLabelWidthDp(int rightPaneWidthDp) {
        return Math.max(0, rightPaneWidthDp - 2 * itemRowPadH - itemIconDp
                - itemLabelGapLeft - itemLabelGapRight
                - 2 * itemButtonWidth - itemButtonGap);
    }

    /** Höhe des Body-Bereichs (unter Header + Trennlinie) dp. */
    int bodyHeightDp(int panelHeightDp) {
        return Math.max(0, panelHeightDp - 2 * panelPaddingV - headerHeight
                - (1 + 2 * headerDividerMargin));
    }

    /** Mindesthöhe des linken Inhalts bei gegebener Zeilenzahl der Werte. */
    int leftContentHeightDp(int statsLines) {
        int lines = Math.max(1, statsLines);
        int statsHeight = statsSingleLine
                ? statsRowMinHeight
                : Math.max(statsRowMinHeight,
                        (int) Math.ceil(statsTextSp * 1.3f * lines));
        // "Waffen"-Sektion: Waffe + Bogen; "Rüstung": 5 Slots; "Werte"; "Tränke".
        return 4 * sectionHeight
                + 2 * Math.max(weaponRowMinHeight, weaponIconDp)
                + 5 * Math.max(armorRowMinHeight, armorIconDp)
                + statsHeight
                + potionRowHeight;
    }

    private int availableBodyWidthDp(int panelWidthDp) {
        return Math.max(0, panelWidthDp - 2 * panelPaddingH
                - (dividerWidth + 2 * dividerMargin));
    }
}
