package com.lpfann.forsakenprison;

import java.util.HashMap;
import java.util.Map;

/**
 * Reine Java-Zustandsmaschine für Touch-Steuerung: D-Pad mit Finger-Tracking,
 * Slide zwischen Richtungen, Multi-Touch-Isolation und Button-Hit-Testing.
 */
public final class TouchControlsState {

    public enum Action {
        ATTACK, ACTION, POTION, SHOOT, SLASH, MENU, INVENTORY, MAP,
        DODGE, SKILL1, SKILL2, SKILL3, SKILL4, SKILLS
    }

    public interface Listener {
        void onDirectionChanged(boolean up, boolean down, boolean left, boolean right);

        void onButtonDown(Action action);

        void onButtonUp(Action action);
    }

    public static final int DIR_NONE = 0;
    public static final int DIR_UP = 1;
    public static final int DIR_DOWN = 2;
    public static final int DIR_LEFT = 3;
    public static final int DIR_RIGHT = 4;

    private Listener listener;

    // Geometrie in Pixeln
    private float dpadCx, dpadCy, dpadRadius;
    private float attackCx, attackCy, attackRadius;
    private float actionCx, actionCy, actionRadius;
    private float potionCx, potionCy, potionRadius;
    private float shootCx, shootCy, shootRadius;
    private float slashCx, slashCy, slashRadius;
    private float menuLeft, menuTop, menuRight, menuBottom;
    private float inventoryLeft, inventoryTop, inventoryRight, inventoryBottom;
    private float mapLeft, mapTop, mapRight, mapBottom;

    private float dodgeCx, dodgeCy, extraRadius;
    private final float[] skillCx = new float[4];
    private float skillCy;
    private float skillsLeft, skillsRight;
    /** Fertigkeitsknöpfe erscheinen erst, wenn die Fertigkeit gelernt ist. */
    private final boolean[] skillShown = new boolean[4];

    private int dpadPointerId = -1;
    private int direction = DIR_NONE;
    private final Map<Integer, Action> buttonPointers = new HashMap<>();

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void configure(int width, int height, float safeLeft, float safeRight,
                          float safeTop, float safeBottom, float density) {
        float dp = density;
        float margin = 12f * dp;
        float availableH = Math.max(1f, height - safeTop - safeBottom);
        float availableW = Math.max(1f, width - safeLeft - safeRight);

        float r = Math.min(78f * dp, availableH * 0.25f);
        r = Math.max(r, Math.min(48f * dp, availableH * 0.25f));
        dpadRadius = r;
        dpadCx = safeLeft + margin + dpadRadius;
        dpadCy = height - safeBottom - margin - dpadRadius;

        float attackR = Math.min(46f * dp, availableH * 0.16f);
        float smallR = Math.min(32f * dp, availableH * 0.11f);
        attackRadius = attackR;
        actionRadius = smallR;
        potionRadius = smallR;

        attackCx = width - safeRight - margin - attackRadius;
        attackCy = height - safeBottom - margin - attackRadius;

        actionCx = attackCx;
        actionCy = Math.max(safeTop + margin + actionRadius,
                attackCy - attackRadius - actionRadius - 8f * dp);

        potionCx = attackCx - attackRadius - potionRadius - 8f * dp;
        potionCy = attackCy;

        shootRadius = smallR;
        shootCx = potionCx;
        shootCy = actionCy;

        slashRadius = smallR;
        slashCx = potionCx - potionRadius - slashRadius - 8f * dp;
        slashCy = potionCy;

        float menuW = Math.min(56f * dp, availableW * 0.22f);
        float menuH = 48f * dp;
        menuRight = width - safeRight - margin;
        menuTop = safeTop + margin;
        menuLeft = menuRight - menuW;
        menuBottom = menuTop + menuH;
        inventoryRight = menuLeft - 8f * dp;
        inventoryLeft = inventoryRight - menuW;
        inventoryTop = menuTop;
        inventoryBottom = menuBottom;
        mapRight = inventoryLeft - 8f * dp;
        mapLeft = mapRight - menuW;
        mapTop = menuTop;
        mapBottom = menuBottom;
        skillsRight = mapLeft - 8f * dp;
        skillsLeft = skillsRight - menuW;

        extraRadius = smallR;
        dodgeCx = slashCx;
        dodgeCy = shootCy;
        skillCx[0] = slashCx;
        skillCx[1] = potionCx;
        skillCx[2] = attackCx;
        skillCx[3] = slashCx - 2f * smallR - 8f * dp;
        skillCy = actionCy - 2f * smallR - 8f * dp;
    }

    /** Setzt das Steuerkreuz innerhalb der Safe-Insets, unabhängig von der Randverankerung. */
    void placeDpad(int height, float safeLeft, float safeBottom, float density) {
        float margin = 12f * density;
        dpadCx = safeLeft + margin + dpadRadius;
        dpadCy = height - safeBottom - margin - dpadRadius;
    }

    /**
     * Wie oben ohne Safe-Insets; danach rückt jede Reihe nur so weit ein, wie
     * sie selbst mit Kameraausschnitt oder runder Ecke kollidiert.
     */
    void configure(ScreenShape shape, float density) {
        configure(shape.width, shape.height, 0f, 0f, 0f, 0f, density);
        dpadCx += shape.inwardShift(true, density, circle(dpadCx, dpadCy, dpadRadius));

        float corner = UiStyle.RADIUS_DP * density;
        float top = shape.inwardShift(false, density,
                new float[]{skillsLeft, menuTop, skillsRight, menuBottom, corner},
                new float[]{mapLeft, mapTop, mapRight, mapBottom, corner},
                new float[]{inventoryLeft, inventoryTop, inventoryRight, inventoryBottom, corner},
                new float[]{menuLeft, menuTop, menuRight, menuBottom, corner});
        skillsLeft -= top;
        skillsRight -= top;
        mapLeft -= top;
        mapRight -= top;
        inventoryLeft -= top;
        inventoryRight -= top;
        menuLeft -= top;
        menuRight -= top;

        float skillRow = shape.inwardShift(false, density,
                circle(skillCx[0], skillCy, extraRadius), circle(skillCx[1], skillCy, extraRadius),
                circle(skillCx[2], skillCy, extraRadius), circle(skillCx[3], skillCy, extraRadius));
        for (int i = 0; i < skillCx.length; i++) {
            skillCx[i] -= skillRow;
        }

        float middleRow = shape.inwardShift(false, density,
                circle(actionCx, actionCy, actionRadius), circle(shootCx, shootCy, shootRadius),
                circle(dodgeCx, dodgeCy, extraRadius));
        actionCx -= middleRow;
        shootCx -= middleRow;
        dodgeCx -= middleRow;

        float bottomRow = shape.inwardShift(false, density,
                circle(attackCx, attackCy, attackRadius), circle(potionCx, potionCy, potionRadius),
                circle(slashCx, slashCy, slashRadius));
        attackCx -= bottomRow;
        potionCx -= bottomRow;
        slashCx -= bottomRow;
    }

    private static float[] circle(float x, float y, float r) {
        return new float[]{x - r, y - r, x + r, y + r, r};
    }

    public void setSkillShown(int index, boolean shown) {
        skillShown[index] = shown;
    }

    public boolean isShown(Action action) {
        int skill = action.ordinal() - Action.SKILL1.ordinal();
        return skill < 0 || skill >= 4 || skillShown[skill];
    }

    public float getDodgeCx() { return dodgeCx; }
    public float getDodgeCy() { return dodgeCy; }
    public float getExtraRadius() { return extraRadius; }
    public float getSkillCx(int index) { return skillCx[index]; }
    public float getSkillCy() { return skillCy; }
    public float getSkillsLeft() { return skillsLeft; }
    public float getSkillsRight() { return skillsRight; }

    public float getDpadCx() { return dpadCx; }
    public float getDpadCy() { return dpadCy; }
    public float getDpadRadius() { return dpadRadius; }
    public float getAttackCx() { return attackCx; }
    public float getAttackCy() { return attackCy; }
    public float getAttackRadius() { return attackRadius; }
    public float getActionCx() { return actionCx; }
    public float getActionCy() { return actionCy; }
    public float getActionRadius() { return actionRadius; }
    public float getPotionCx() { return potionCx; }
    public float getPotionCy() { return potionCy; }
    public float getPotionRadius() { return potionRadius; }
    public float getShootCx() { return shootCx; }
    public float getShootCy() { return shootCy; }
    public float getShootRadius() { return shootRadius; }
    public float getSlashCx() { return slashCx; }
    public float getSlashCy() { return slashCy; }
    public float getSlashRadius() { return slashRadius; }
    public float getMenuLeft() { return menuLeft; }
    public float getMenuTop() { return menuTop; }
    public float getMenuRight() { return menuRight; }
    public float getMenuBottom() { return menuBottom; }
    public float getInventoryLeft() { return inventoryLeft; }
    public float getInventoryTop() { return inventoryTop; }
    public float getInventoryRight() { return inventoryRight; }
    public float getInventoryBottom() { return inventoryBottom; }

    public float getMapLeft() { return mapLeft; }
    public float getMapTop() { return mapTop; }
    public float getMapRight() { return mapRight; }
    public float getMapBottom() { return mapBottom; }

    /** Linke Kante der oberen rechten Buttongruppe (Karte + Inventar + Menü). */
    public float getTopRightLeft() { return skillsLeft; }

    public int getDirection() {
        return direction;
    }

    public boolean isUp() { return direction == DIR_UP; }
    public boolean isDown() { return direction == DIR_DOWN; }
    public boolean isLeft() { return direction == DIR_LEFT; }
    public boolean isRight() { return direction == DIR_RIGHT; }

    public boolean isDpadActive() {
        return dpadPointerId != -1;
    }

    public boolean isButtonPressed(Action action) {
        return buttonPointers.containsValue(action);
    }

    public boolean onPointerDown(int pointerId, float x, float y) {
        if (dpadPointerId == -1 && isInDpad(x, y)) {
            dpadPointerId = pointerId;
            updateDirection(x, y);
            return true;
        }
        Action action = hitTestButton(x, y);
        if (action != null) {
            buttonPointers.put(pointerId, action);
            if (listener != null) {
                listener.onButtonDown(action);
            }
            return true;
        }
        return false;
    }

    public boolean onPointerMove(int pointerId, float x, float y) {
        if (pointerId == dpadPointerId) {
            return updateDirection(x, y);
        }
        return false;
    }

    public boolean onPointerUp(int pointerId, float x, float y) {
        if (pointerId == dpadPointerId) {
            dpadPointerId = -1;
            setDirection(DIR_NONE);
            return true;
        }
        Action action = buttonPointers.remove(pointerId);
        if (action != null) {
            if (listener != null) {
                listener.onButtonUp(action);
            }
            return true;
        }
        return false;
    }

    public boolean onPointerCancel() {
        boolean changed = dpadPointerId != -1 || direction != DIR_NONE || !buttonPointers.isEmpty();
        dpadPointerId = -1;
        if (direction != DIR_NONE) {
            direction = DIR_NONE;
            notifyDirection();
        }
        for (Action action : buttonPointers.values()) {
            if (listener != null) {
                listener.onButtonUp(action);
            }
        }
        buttonPointers.clear();
        return changed;
    }

    private boolean isInDpad(float x, float y) {
        float dx = x - dpadCx;
        float dy = y - dpadCy;
        float reach = dpadRadius * 1.05f;
        return dx * dx + dy * dy <= reach * reach;
    }

    private boolean updateDirection(float x, float y) {
        float dx = x - dpadCx;
        float dy = y - dpadCy;
        float deadzone = dpadRadius * 0.22f;
        int newDir;
        if (dx * dx + dy * dy < deadzone * deadzone) {
            newDir = DIR_NONE;
        } else if (Math.abs(dx) >= Math.abs(dy)) {
            newDir = dx > 0 ? DIR_RIGHT : DIR_LEFT;
        } else {
            newDir = dy > 0 ? DIR_DOWN : DIR_UP;
        }
        return setDirection(newDir);
    }

    private boolean setDirection(int newDir) {
        if (direction == newDir) {
            return false;
        }
        direction = newDir;
        notifyDirection();
        return true;
    }

    private void notifyDirection() {
        if (listener != null) {
            listener.onDirectionChanged(isUp(), isDown(), isLeft(), isRight());
        }
    }

    public Action hitTestButton(float x, float y) {
        if (x >= mapLeft && x <= mapRight && y >= mapTop && y <= mapBottom) {
            return Action.MAP;
        }
        if (x >= inventoryLeft && x <= inventoryRight && y >= inventoryTop && y <= inventoryBottom) {
            return Action.INVENTORY;
        }
        if (x >= menuLeft && x <= menuRight && y >= menuTop && y <= menuBottom) {
            return Action.MENU;
        }
        if (x >= skillsLeft && x <= skillsRight && y >= menuTop && y <= menuBottom) {
            return Action.SKILLS;
        }
        if (inCircle(x, y, dodgeCx, dodgeCy, extraRadius)) {
            return Action.DODGE;
        }
        for (int i = 0; i < 4; i++) {
            if (skillShown[i] && inCircle(x, y, skillCx[i], skillCy, extraRadius)) {
                return Action.values()[Action.SKILL1.ordinal() + i];
            }
        }
        if (inCircle(x, y, attackCx, attackCy, attackRadius)) {
            return Action.ATTACK;
        }
        if (inCircle(x, y, actionCx, actionCy, actionRadius)) {
            return Action.ACTION;
        }
        if (inCircle(x, y, potionCx, potionCy, potionRadius)) {
            return Action.POTION;
        }
        if (inCircle(x, y, shootCx, shootCy, shootRadius)) {
            return Action.SHOOT;
        }
        if (inCircle(x, y, slashCx, slashCy, slashRadius)) {
            return Action.SLASH;
        }
        return null;
    }

    private static boolean inCircle(float x, float y, float cx, float cy, float r) {
        float dx = x - cx;
        float dy = y - cy;
        return dx * dx + dy * dy <= r * r;
    }
}
