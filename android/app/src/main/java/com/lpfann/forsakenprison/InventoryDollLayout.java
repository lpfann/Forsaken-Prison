package com.lpfann.forsakenprison;

/**
 * Reine dp-Geometrie der linken Inventar-Spalte: Paper-Doll in der Mitte,
 * sieben Ausrüstungs-Sockets drumherum und die Werte-Leiste darunter.
 * Alle Koordinaten sind relativ zur linken Spalte (0..leftPaneWidthDp,
 * 0..contentHeightDp) und ohne Android-Abhängigkeiten testbar.
 */
final class InventoryDollLayout {

    enum Slot {
        HELM, WEAPON, BOW, ARMOR, GLOVES, SHIELD, BOOTS
    }

    static final class Rect {
        final int left;
        final int top;
        final int right;
        final int bottom;

        Rect(int left, int top, int right, int bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        int width() {
            return right - left;
        }

        int height() {
            return bottom - top;
        }

        boolean intersects(Rect other) {
            return left < other.right && right > other.left
                    && top < other.bottom && bottom > other.top;
        }

        boolean inside(int width, int height) {
            return left >= 0 && top >= 0 && right <= width && bottom <= height
                    && right >= left && bottom >= top;
        }
    }

    final int paneWidthDp;
    final int contentHeightDp;
    final int socketWidthDp;
    final int centerWidthDp;
    final int socketContentWidthDp;

    final Rect helm;
    final Rect weapon;
    final Rect bow;
    final Rect armor;
    final Rect gloves;
    final Rect shield;
    final Rect boots;
    final Rect doll;
    final Rect stats;

    private final Rect[] sockets;
    private final Rect[] all;

    private InventoryDollLayout(int paneWidthDp, int contentHeightDp,
                                int socketWidthDp, int centerWidthDp,
                                int socketContentWidthDp,
                                Rect helm, Rect weapon, Rect bow, Rect armor,
                                Rect gloves, Rect shield, Rect boots,
                                Rect doll, Rect stats) {
        this.paneWidthDp = paneWidthDp;
        this.contentHeightDp = contentHeightDp;
        this.socketWidthDp = socketWidthDp;
        this.centerWidthDp = centerWidthDp;
        this.socketContentWidthDp = socketContentWidthDp;
        this.helm = helm;
        this.weapon = weapon;
        this.bow = bow;
        this.armor = armor;
        this.gloves = gloves;
        this.shield = shield;
        this.boots = boots;
        this.doll = doll;
        this.stats = stats;
        this.sockets = new Rect[]{helm, weapon, bow, armor, gloves, shield, boots};
        this.all = new Rect[]{helm, weapon, bow, armor, gloves, shield, boots,
                doll, stats};
    }

    static InventoryDollLayout compute(InventoryLayout m, int leftPaneWidthDp) {
        int paneW = Math.max(0, leftPaneWidthDp);
        int padX = m.leftPanePaddingH;
        int padY = m.leftPanePaddingV;
        int usableW = Math.max(0, paneW - 2 * padX);
        int gapX = m.dollColumnGap;
        int gapY = m.dollRowGap;

        int socketW = Math.max(0, (usableW - 2 * gapX) / 3);
        int centerW = Math.max(0, usableW - 2 * socketW - 2 * gapX);

        int xLeft = padX;
        int xCenter = xLeft + socketW + gapX;
        int xRight = xCenter + centerW + gapX;

        int top = padY;

        Rect helm = new Rect(xCenter, top, xCenter + centerW, top + m.dollSocketHeight);
        top += m.dollSocketHeight + gapY;

        int middleTop = top;
        Rect doll = new Rect(xCenter, middleTop, xCenter + centerW,
                middleTop + m.dollCharacterHeight);
        int sideTop = middleTop + Math.max(0, (m.dollCharacterHeight - m.dollSocketHeight) / 2);
        Rect weapon = new Rect(xLeft, sideTop, xLeft + socketW, sideTop + m.dollSocketHeight);
        Rect bow = new Rect(xRight, sideTop, xRight + socketW, sideTop + m.dollSocketHeight);
        top += m.dollCharacterHeight + gapY;

        Rect gloves = new Rect(xLeft, top, xLeft + socketW, top + m.dollSocketHeight);
        Rect armor = new Rect(xCenter, top, xCenter + centerW, top + m.dollSocketHeight);
        Rect shield = new Rect(xRight, top, xRight + socketW, top + m.dollSocketHeight);
        top += m.dollSocketHeight + gapY;

        Rect boots = new Rect(xCenter, top, xCenter + centerW, top + m.dollSocketHeight);
        top += m.dollSocketHeight + m.dollStatsGap;

        Rect stats = new Rect(padX, top, Math.max(padX, paneW - padX),
                top + m.statsStripHeight);
        top += m.statsStripHeight + padY;

        int socketContentW = Math.max(0, socketW - 2 * m.socketPaddingH);
        return new InventoryDollLayout(paneW, top, socketW, centerW, socketContentW,
                helm, weapon, bow, armor, gloves, shield, boots, doll, stats);
    }

    Rect socket(Slot slot) {
        return sockets[slot.ordinal()];
    }

    Rect[] socketRects() {
        return sockets.clone();
    }

    Rect[] allRects() {
        return all.clone();
    }

    /** Breite einer Textzeile in einem Socket (Name oder Stat). */
    int socketTextWidthDp() {
        return socketContentWidthDp;
    }
}
