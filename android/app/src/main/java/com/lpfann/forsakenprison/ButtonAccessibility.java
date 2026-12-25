package com.lpfann.forsakenprison;

import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

/**
 * Virtuelle Bedienungshilfen-Knoten fuer die auf den Canvas gezeichneten
 * Buttons; liefert deren contentDescription.
 */
final class ButtonAccessibility extends AccessibilityNodeProvider {

    private final GameView view;
    private final TouchControlsState touch;
    private int hovered = -1;

    ButtonAccessibility(GameView view, TouchControlsState touch) {
        this.view = view;
        this.touch = touch;
    }

    static String description(TouchControlsState.Action action) {
        switch (action) {
            case ATTACK:
                return "Angriff";
            case SHOOT:
                return "Schuss";
            case ACTION:
                return "Aktion";
            case POTION:
                return "Trank";
            case SLASH:
                return "Feger";
            case INVENTORY:
                return "Inventar";
            case MAP:
                return "Karte";
            case DODGE:
                return "Ausweichrolle";
            case SKILL1:
                return "Wirbelschlag";
            case SKILL2:
                return "Pfeilhagel";
            case SKILL3:
                return "Heilige Barriere";
            case SKILL4:
                return "Fächerschuss";
            case SKILLS:
                return "Fertigkeiten";
            default:
                return "Menü";
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public AccessibilityNodeInfo createAccessibilityNodeInfo(int virtualId) {
        TouchControlsState.Action[] actions = TouchControlsState.Action.values();
        if (virtualId == View.NO_ID) {
            AccessibilityNodeInfo host = AccessibilityNodeInfo.obtain(view);
            view.onInitializeAccessibilityNodeInfo(host);
            for (int i = 0; i < actions.length; i++) {
                host.addChild(view, i);
            }
            return host;
        }
        if (virtualId < 0 || virtualId >= actions.length) {
            return null;
        }
        TouchControlsState.Action action = actions[virtualId];
        AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain(view, virtualId);
        node.setPackageName(view.getContext().getPackageName());
        node.setClassName("android.widget.Button");
        node.setParent(view);
        node.setContentDescription(description(action));
        Rect bounds = bounds(action);
        node.setBoundsInParent(bounds);
        int[] origin = new int[2];
        view.getLocationOnScreen(origin);
        bounds.offset(origin[0], origin[1]);
        node.setBoundsInScreen(bounds);
        node.setVisibleToUser(view.isShown() && touch.isShown(action));
        node.setEnabled(true);
        node.setClickable(true);
        node.addAction(AccessibilityNodeInfo.ACTION_CLICK);
        return node;
    }

    @Override
    public boolean performAction(int virtualId, int action, Bundle arguments) {
        TouchControlsState.Action[] actions = TouchControlsState.Action.values();
        if (action != AccessibilityNodeInfo.ACTION_CLICK
                || virtualId < 0 || virtualId >= actions.length) {
            return false;
        }
        view.performButtonClick(actions[virtualId]);
        return true;
    }

    boolean onHover(MotionEvent event) {
        AccessibilityManager manager = (AccessibilityManager) view.getContext()
                .getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (manager == null || !manager.isTouchExplorationEnabled()) {
            return false;
        }
        TouchControlsState.Action hit = event.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT
                ? null : touch.hitTestButton(event.getX(), event.getY());
        int id = hit == null ? -1 : hit.ordinal();
        if (id != hovered) {
            send(hovered, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT);
            send(id, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER);
            hovered = id;
        }
        return id >= 0;
    }

    @SuppressWarnings("deprecation")
    private void send(int virtualId, int type) {
        if (virtualId < 0 || view.getParent() == null) {
            return;
        }
        AccessibilityEvent event = AccessibilityEvent.obtain(type);
        event.setPackageName(view.getContext().getPackageName());
        event.setSource(view, virtualId);
        event.setContentDescription(description(TouchControlsState.Action.values()[virtualId]));
        view.getParent().requestSendAccessibilityEvent(view, event);
    }

    private Rect bounds(TouchControlsState.Action action) {
        switch (action) {
            case ATTACK:
                return circle(touch.getAttackCx(), touch.getAttackCy(), touch.getAttackRadius());
            case SHOOT:
                return circle(touch.getShootCx(), touch.getShootCy(), touch.getShootRadius());
            case ACTION:
                return circle(touch.getActionCx(), touch.getActionCy(), touch.getActionRadius());
            case POTION:
                return circle(touch.getPotionCx(), touch.getPotionCy(), touch.getPotionRadius());
            case SLASH:
                return circle(touch.getSlashCx(), touch.getSlashCy(), touch.getSlashRadius());
            case INVENTORY:
                return new Rect((int) touch.getInventoryLeft(), (int) touch.getInventoryTop(),
                        (int) touch.getInventoryRight(), (int) touch.getInventoryBottom());
            case MAP:
                return new Rect((int) touch.getMapLeft(), (int) touch.getMapTop(),
                        (int) touch.getMapRight(), (int) touch.getMapBottom());
            case DODGE:
                return circle(touch.getDodgeCx(), touch.getDodgeCy(), touch.getExtraRadius());
            case SKILL1:
            case SKILL2:
            case SKILL3:
            case SKILL4:
                return circle(touch.getSkillCx(action.ordinal()
                                - TouchControlsState.Action.SKILL1.ordinal()),
                        touch.getSkillCy(), touch.getExtraRadius());
            case SKILLS:
                return new Rect((int) touch.getSkillsLeft(), (int) touch.getMenuTop(),
                        (int) touch.getSkillsRight(), (int) touch.getMenuBottom());
            default:
                return new Rect((int) touch.getMenuLeft(), (int) touch.getMenuTop(),
                        (int) touch.getMenuRight(), (int) touch.getMenuBottom());
        }
    }

    private static Rect circle(float x, float y, float r) {
        return new Rect((int) (x - r), (int) (y - r), (int) (x + r), (int) (y + r));
    }
}
