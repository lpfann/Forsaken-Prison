package com.lpfann.forsakenprison;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TouchControlsStateTest {

    private TouchControlsState state;
    private List<TouchControlsState.Action> downActions;
    private List<TouchControlsState.Action> upActions;

    @Before
    public void setUp() {
        state = new TouchControlsState();
        state.configure(1000, 600, 0, 0, 0, 0, 2f);
        downActions = new ArrayList<>();
        upActions = new ArrayList<>();
        state.setListener(new TouchControlsState.Listener() {
            @Override
            public void onDirectionChanged(boolean up, boolean down, boolean left, boolean right) {
            }

            @Override
            public void onButtonDown(TouchControlsState.Action action) {
                downActions.add(action);
            }

            @Override
            public void onButtonUp(TouchControlsState.Action action) {
                upActions.add(action);
            }
        });
    }

    @Test
    public void dpadPressSetsExactlyOneDirection() {
        assertTrue(state.onPointerDown(1, state.getDpadCx(), state.getDpadCy() - state.getDpadRadius() * 0.6f));
        assertTrue(state.isUp());
        assertFalse(state.isDown());
        assertFalse(state.isLeft());
        assertFalse(state.isRight());
        assertEquals(TouchControlsState.DIR_UP, state.getDirection());
    }

    @Test
    public void slidingSwitchesDirectionAndClearsOld() {
        float cx = state.getDpadCx();
        float cy = state.getDpadCy();
        float r = state.getDpadRadius();
        state.onPointerDown(1, cx, cy - r * 0.6f);
        assertTrue(state.isUp());

        state.onPointerMove(1, cx + r * 0.6f, cy);
        assertTrue(state.isRight());
        assertFalse(state.isUp());
        assertFalse(state.isDown());
        assertFalse(state.isLeft());

        state.onPointerMove(1, cx, cy + r * 0.6f);
        assertTrue(state.isDown());
        assertFalse(state.isRight());

        state.onPointerMove(1, cx - r * 0.6f, cy);
        assertTrue(state.isLeft());
        assertFalse(state.isDown());

        // Zurück in die Deadzone: keine Richtung
        state.onPointerMove(1, cx, cy);
        assertEquals(TouchControlsState.DIR_NONE, state.getDirection());
    }

    @Test
    public void releaseClearsAllDirections() {
        float cx = state.getDpadCx();
        float cy = state.getDpadCy();
        float r = state.getDpadRadius();
        state.onPointerDown(7, cx + r * 0.6f, cy);
        assertTrue(state.isRight());
        state.onPointerUp(7, cx + r * 0.6f, cy);
        assertFalse(state.isUp());
        assertFalse(state.isDown());
        assertFalse(state.isLeft());
        assertFalse(state.isRight());
        assertFalse(state.isDpadActive());
    }

    @Test
    public void secondPointerDoesNotDisturbDpadFinger() {
        float cx = state.getDpadCx();
        float cy = state.getDpadCy();
        float r = state.getDpadRadius();
        state.onPointerDown(1, cx, cy - r * 0.6f);
        assertTrue(state.isUp());

        // Zweiter Finger tippt Angriff
        state.onPointerDown(2, state.getAttackCx(), state.getAttackCy());
        assertTrue(state.isUp());
        assertEquals(1, downActions.size());
        assertEquals(TouchControlsState.Action.ATTACK, downActions.get(0));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.ATTACK));

        // Zweiter Finger bewegt sich (Slide) - D-Pad bleibt unberührt
        state.onPointerMove(2, state.getAttackCx() + 10, state.getAttackCy() + 10);
        assertTrue(state.isUp());

        state.onPointerUp(2, state.getAttackCx(), state.getAttackCy());
        assertTrue(state.isUp());
        assertFalse(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertEquals(1, upActions.size());

        // D-Pad-Finger weiter bewegen funktioniert noch
        state.onPointerMove(1, cx + r * 0.6f, cy);
        assertTrue(state.isRight());
        assertFalse(state.isUp());
    }

    @Test
    public void simultaneousAttackTapWhileHoldingDirectionKeepsMovement() {
        state.onPointerDown(1, state.getDpadCx() + state.getDpadRadius() * 0.6f, state.getDpadCy());
        assertTrue(state.isRight());
        state.onPointerDown(2, state.getAttackCx(), state.getAttackCy());
        assertTrue(state.isRight());
        assertTrue(downActions.contains(TouchControlsState.Action.ATTACK));
        state.onPointerUp(2, state.getAttackCx(), state.getAttackCy());
        assertTrue(state.isRight());
        assertFalse(state.isUp());
        assertFalse(state.isDown());
        assertFalse(state.isLeft());
    }

    @Test
    public void hitRegionsMapToCorrectActions() {
        assertEquals(TouchControlsState.Action.ATTACK,
                state.hitTestButton(state.getAttackCx(), state.getAttackCy()));
        assertEquals(TouchControlsState.Action.ACTION,
                state.hitTestButton(state.getActionCx(), state.getActionCy()));
        assertEquals(TouchControlsState.Action.POTION,
                state.hitTestButton(state.getPotionCx(), state.getPotionCy()));
        assertEquals(TouchControlsState.Action.MENU,
                state.hitTestButton((state.getMenuLeft() + state.getMenuRight()) / 2f,
                        (state.getMenuTop() + state.getMenuBottom()) / 2f));
        assertNull(state.hitTestButton(state.getDpadCx(), state.getDpadCy()));
        assertNull(state.hitTestButton(0, 0));

        state.onPointerDown(10, state.getActionCx(), state.getActionCy());
        state.onPointerDown(11, state.getPotionCx(), state.getPotionCy());
        state.onPointerDown(12, (state.getMenuLeft() + state.getMenuRight()) / 2f,
                (state.getMenuTop() + state.getMenuBottom()) / 2f);
        assertEquals(3, downActions.size());
        assertTrue(downActions.contains(TouchControlsState.Action.ACTION));
        assertTrue(downActions.contains(TouchControlsState.Action.POTION));
        assertTrue(downActions.contains(TouchControlsState.Action.MENU));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.MENU));
    }

    @Test
    public void inventoryButtonSitsLeftOfMenuWithoutOverlap() {
        assertEquals(state.getLightLeft(), state.getTopRightLeft(), 0.001f);
        assertEquals(state.getMenuLeft() - 8f * 2f, state.getInventoryRight(), 0.001f);
        assertTrue(state.getInventoryLeft() < state.getInventoryRight());
        assertTrue(state.getInventoryRight() < state.getMenuLeft());
        assertEquals(state.getMenuTop(), state.getInventoryTop(), 0.001f);
        assertEquals(state.getMenuBottom(), state.getInventoryBottom(), 0.001f);

        float invCx = (state.getInventoryLeft() + state.getInventoryRight()) / 2f;
        float invCy = (state.getInventoryTop() + state.getInventoryBottom()) / 2f;
        assertEquals(TouchControlsState.Action.INVENTORY, state.hitTestButton(invCx, invCy));
        assertNull(state.hitTestButton((state.getInventoryRight() + state.getMenuLeft()) / 2f, invCy));

        state.onPointerDown(20, invCx, invCy);
        assertEquals(1, downActions.size());
        assertEquals(TouchControlsState.Action.INVENTORY, downActions.get(0));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.INVENTORY));
        state.onPointerUp(20, invCx, invCy);
        assertFalse(state.isButtonPressed(TouchControlsState.Action.INVENTORY));
        assertEquals(TouchControlsState.Action.INVENTORY, upActions.get(0));
    }

    @Test
    public void lightButtonSitsLeftOfInventoryWithGapAndToggles() {
        assertEquals(state.getInventoryLeft() - 8f * 2f, state.getLightRight(), 0.001f);
        assertEquals(state.getLightRight() - state.getLightLeft(),
                state.getInventoryRight() - state.getInventoryLeft(), 0.001f);
        assertTrue(state.getLightLeft() < state.getLightRight());
        assertTrue(state.getLightRight() < state.getInventoryLeft());
        assertEquals(state.getMenuTop(), state.getLightTop(), 0.001f);
        assertEquals(state.getMenuBottom(), state.getLightBottom(), 0.001f);

        float cx = (state.getLightLeft() + state.getLightRight()) / 2f;
        float cy = (state.getLightTop() + state.getLightBottom()) / 2f;
        assertEquals(TouchControlsState.Action.LIGHT, state.hitTestButton(cx, cy));
        assertNull(state.hitTestButton((state.getLightRight() + state.getInventoryLeft()) / 2f, cy));

        state.onPointerDown(21, cx, cy);
        assertEquals(1, downActions.size());
        assertEquals(TouchControlsState.Action.LIGHT, downActions.get(0));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.LIGHT));
        state.onPointerUp(21, cx, cy);
        assertFalse(state.isButtonPressed(TouchControlsState.Action.LIGHT));
        assertEquals(TouchControlsState.Action.LIGHT, upActions.get(0));
    }

    @Test
    public void topRightGroupFitsWithoutOverlapAcrossDeviceViewports() {
        // {Breite, Höhe, Dichte, safeLeft, safeTop, safeRight, safeBottom}
        float[][] viewports = {
                {2400f, 1080f, 2.625f, 128f, 63f, 0f, 84f},
                {1920f, 1080f, 2.625f, 0f, 0f, 0f, 0f},
                {1280f, 720f, 2f, 0f, 0f, 0f, 0f}
        };
        for (float[] vp : viewports) {
            TouchControlsState s = new TouchControlsState();
            s.configure((int) vp[0], (int) vp[1], vp[3], vp[5], vp[4], vp[6], vp[2]);
            float dp = vp[2];
            float w = vp[0];
            float h = vp[1];
            assertTrue("Licht links außerhalb", s.getLightLeft() > 0f);
            assertTrue("Gruppe rechts außerhalb", s.getMenuRight() <= w - vp[5] + 0.01f);
            assertEquals(s.getLightTop(), s.getMenuTop(), 0.01f);
            assertEquals(s.getLightBottom(), s.getMenuBottom(), 0.01f);
            assertEquals(8f * dp, s.getInventoryLeft() - s.getLightRight(), 0.01f);
            assertEquals(8f * dp, s.getMenuLeft() - s.getInventoryRight(), 0.01f);
            float wLight = s.getLightRight() - s.getLightLeft();
            float wInv = s.getInventoryRight() - s.getInventoryLeft();
            float wMenu = s.getMenuRight() - s.getMenuLeft();
            assertTrue(wLight > 40f * dp);
            assertEquals(wLight, wInv, 0.01f);
            assertEquals(wInv, wMenu, 0.01f);
            // Gruppen-Hitmittelpunkte dürfen sich nicht überlappen
            float cy = (s.getLightTop() + s.getLightBottom()) / 2f;
            assertEquals(TouchControlsState.Action.LIGHT,
                    s.hitTestButton((s.getLightLeft() + s.getLightRight()) / 2f, cy));
            assertEquals(TouchControlsState.Action.INVENTORY,
                    s.hitTestButton((s.getInventoryLeft() + s.getInventoryRight()) / 2f, cy));
            assertEquals(TouchControlsState.Action.MENU,
                    s.hitTestButton((s.getMenuLeft() + s.getMenuRight()) / 2f, cy));
            // Oben rechts weit oberhalb des D-Pads
            assertTrue(s.getLightBottom() < s.getDpadCy() - s.getDpadRadius());
            // HUD-/Log-Breite bleibt nutzbar (linker Rand + Mindestbreite)
            assertTrue(s.getTopRightLeft() >= 200f * dp);
            assertTrue(s.getMenuLeft() >= 2f * dp);
            assertTrue(h > s.getMenuBottom());
        }
    }

    @Test
    public void shootButtonSitsAbovePotionLeftOfActionWithoutOverlap() {
        assertEquals(state.getPotionCx(), state.getShootCx(), 0.001f);
        assertEquals(state.getActionCy(), state.getShootCy(), 0.001f);
        assertEquals(state.getActionRadius(), state.getShootRadius(), 0.001f);
        assertEquals(state.getPotionRadius(), state.getShootRadius(), 0.001f);
        assertEquals(TouchControlsState.Action.SHOOT,
                state.hitTestButton(state.getShootCx(), state.getShootCy()));

        // 2x2-Cluster unten rechts: vier Kreise dürfen sich nicht überlappen.
        float[][] circles = {
                {state.getAttackCx(), state.getAttackCy(), state.getAttackRadius()},
                {state.getActionCx(), state.getActionCy(), state.getActionRadius()},
                {state.getPotionCx(), state.getPotionCy(), state.getPotionRadius()},
                {state.getShootCx(), state.getShootCy(), state.getShootRadius()}
        };
        for (int i = 0; i < circles.length; i++) {
            for (int j = i + 1; j < circles.length; j++) {
                float dx = circles[i][0] - circles[j][0];
                float dy = circles[i][1] - circles[j][1];
                double dist = Math.sqrt(dx * dx + dy * dy);
                assertTrue("Kreise " + i + "/" + j + " überlappen",
                        dist > circles[i][2] + circles[j][2]);
            }
        }
    }

    @Test
    public void shootButtonGeometryStaysDisjointAcrossViewports() {
        int[][] viewports = {
                {1000, 600, 2},
                {1280, 720, 2},
                {2400, 1080, 3},
                {640, 360, 1}
        };
        for (int[] vp : viewports) {
            TouchControlsState s = new TouchControlsState();
            s.configure(vp[0], vp[1], 0, 0, 0, 0, vp[2]);
            assertEquals(TouchControlsState.Action.SHOOT,
                    s.hitTestButton(s.getShootCx(), s.getShootCy()));
            assertEquals(TouchControlsState.Action.ACTION,
                    s.hitTestButton(s.getActionCx(), s.getActionCy()));
            assertEquals(TouchControlsState.Action.POTION,
                    s.hitTestButton(s.getPotionCx(), s.getPotionCy()));
            assertEquals(TouchControlsState.Action.ATTACK,
                    s.hitTestButton(s.getAttackCx(), s.getAttackCy()));
            assertTrue(s.getShootCx() < s.getActionCx());
            assertTrue(s.getShootCy() < s.getPotionCy());
        }
    }

    @Test
    public void shootButtonPressTriggersShootActionAndReleaseClears() {
        state.onPointerDown(30, state.getShootCx(), state.getShootCy());
        assertEquals(1, downActions.size());
        assertEquals(TouchControlsState.Action.SHOOT, downActions.get(0));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.SHOOT));
        state.onPointerUp(30, state.getShootCx(), state.getShootCy());
        assertFalse(state.isButtonPressed(TouchControlsState.Action.SHOOT));
        assertEquals(TouchControlsState.Action.SHOOT, upActions.get(0));
    }

    @Test
    public void holdingAttackStaysPressedAcrossMovesAndOtherPointersUntilRelease() {
        state.onPointerDown(40, state.getAttackCx(), state.getAttackCy());
        assertEquals(1, downActions.size());
        assertEquals(TouchControlsState.Action.ATTACK, downActions.get(0));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.ATTACK));

        // Finger gleitet über dem Button: Press-Zustand bleibt, kein neues Down.
        state.onPointerMove(40, state.getAttackCx() + 12, state.getAttackCy() - 8);
        assertTrue(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertEquals(1, downActions.size());
        assertTrue(upActions.isEmpty());

        // Andere Finger (D-Pad + Schuss) stören den gehaltenen Angriff nicht.
        state.onPointerDown(41, state.getDpadCx(), state.getDpadCy() - state.getDpadRadius() * 0.6f);
        state.onPointerDown(42, state.getShootCx(), state.getShootCy());
        assertTrue(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.SHOOT));
        int attackDowns = 0;
        for (TouchControlsState.Action a : downActions) {
            if (a == TouchControlsState.Action.ATTACK) {
                attackDowns++;
            }
        }
        assertEquals(1, attackDowns);
        assertTrue(upActions.isEmpty());

        state.onPointerUp(42, state.getShootCx(), state.getShootCy());
        state.onPointerUp(41, state.getDpadCx(), state.getDpadCy());
        assertTrue(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertTrue(upActions.contains(TouchControlsState.Action.SHOOT));
        assertEquals(TouchControlsState.DIR_NONE, state.getDirection());

        state.onPointerUp(40, state.getAttackCx(), state.getAttackCy());
        assertFalse(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertEquals(TouchControlsState.Action.ATTACK, upActions.get(upActions.size() - 1));
        assertEquals(2, downActions.size());
    }

    @Test
    public void quickAttackTapStillProducesSingleDownAndUp() {
        state.onPointerDown(43, state.getAttackCx(), state.getAttackCy());
        assertTrue(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        state.onPointerUp(43, state.getAttackCx(), state.getAttackCy());
        assertFalse(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertEquals(1, downActions.size());
        assertEquals(TouchControlsState.Action.ATTACK, downActions.get(0));
        assertEquals(1, upActions.size());
        assertEquals(TouchControlsState.Action.ATTACK, upActions.get(0));
    }

    @Test
    public void cancellingHeldAttackClearsPressedStateAndNotifiesOnce() {
        state.onPointerDown(44, state.getAttackCx(), state.getAttackCy());
        state.onPointerMove(44, state.getAttackCx() + 5, state.getAttackCy());
        assertTrue(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertTrue(state.onPointerCancel());
        assertFalse(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertEquals(1, upActions.size());
        assertEquals(TouchControlsState.Action.ATTACK, upActions.get(0));
    }

    @Test
    public void cancelClearsEverythingAndNotifiesButtonUp() {
        state.onPointerDown(1, state.getDpadCx(), state.getDpadCy() - state.getDpadRadius() * 0.6f);
        state.onPointerDown(2, state.getAttackCx(), state.getAttackCy());
        assertTrue(state.onPointerCancel());
        assertEquals(TouchControlsState.DIR_NONE, state.getDirection());
        assertFalse(state.isDpadActive());
        assertFalse(state.isButtonPressed(TouchControlsState.Action.ATTACK));
        assertEquals(1, upActions.size());
        assertEquals(TouchControlsState.Action.ATTACK, upActions.get(0));
    }

    @Test
    public void slashButtonIsDistinctAndPressReleaseWorks() {
        assertEquals(TouchControlsState.Action.SLASH,
                state.hitTestButton(state.getSlashCx(), state.getSlashCy()));
        assertTrue(state.getSlashCx() < state.getPotionCx());
        assertEquals(state.getPotionCy(), state.getSlashCy(), 0.001f);
        assertEquals(state.getPotionRadius(), state.getSlashRadius(), 0.001f);

        state.onPointerDown(50, state.getSlashCx(), state.getSlashCy());
        assertEquals(1, downActions.size());
        assertEquals(TouchControlsState.Action.SLASH, downActions.get(0));
        assertTrue(state.isButtonPressed(TouchControlsState.Action.SLASH));
        assertFalse(state.isButtonPressed(TouchControlsState.Action.ATTACK));

        state.onPointerUp(50, state.getSlashCx(), state.getSlashCy());
        assertFalse(state.isButtonPressed(TouchControlsState.Action.SLASH));
        assertEquals(TouchControlsState.Action.SLASH, upActions.get(0));
    }

    @Test
    public void slashButtonGeometryStaysDisjointAcrossViewports() {
        int[][] viewports = {
                {1000, 600, 2},
                {1280, 720, 2},
                {2400, 1080, 3},
                {640, 360, 1}
        };
        for (int[] vp : viewports) {
            TouchControlsState s = new TouchControlsState();
            s.configure(vp[0], vp[1], 0, 0, 0, 0, vp[2]);
            assertEquals(TouchControlsState.Action.SLASH,
                    s.hitTestButton(s.getSlashCx(), s.getSlashCy()));
            assertEquals(TouchControlsState.Action.SHOOT,
                    s.hitTestButton(s.getShootCx(), s.getShootCy()));
            assertEquals(TouchControlsState.Action.POTION,
                    s.hitTestButton(s.getPotionCx(), s.getPotionCy()));

            float[][] circles = {
                    {s.getAttackCx(), s.getAttackCy(), s.getAttackRadius()},
                    {s.getActionCx(), s.getActionCy(), s.getActionRadius()},
                    {s.getPotionCx(), s.getPotionCy(), s.getPotionRadius()},
                    {s.getShootCx(), s.getShootCy(), s.getShootRadius()},
                    {s.getSlashCx(), s.getSlashCy(), s.getSlashRadius()}
            };
            for (int i = 0; i < circles.length; i++) {
                for (int j = i + 1; j < circles.length; j++) {
                    float dx = circles[i][0] - circles[j][0];
                    float dy = circles[i][1] - circles[j][1];
                    double distance = Math.sqrt(dx * dx + dy * dy);
                    assertTrue("Aktionskreise " + i + "/" + j + " ueberlappen",
                            distance > circles[i][2] + circles[j][2]);
                }
            }
            float dpadDx = s.getSlashCx() - s.getDpadCx();
            float dpadDy = s.getSlashCy() - s.getDpadCy();
            assertTrue(Math.sqrt(dpadDx * dpadDx + dpadDy * dpadDy)
                    > s.getSlashRadius() + s.getDpadRadius());
        }
    }
}
