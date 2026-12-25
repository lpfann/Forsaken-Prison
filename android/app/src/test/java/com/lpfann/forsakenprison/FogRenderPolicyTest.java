package com.lpfann.forsakenprison;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FogRenderPolicyTest {

    private static boolean[][] row(boolean a, boolean b, boolean c) {
        return new boolean[][]{{a, b, c}};
    }

    @Test
    public void fogStatesDistinguishVisibleRememberedAndUnseen() {
        boolean[][] current = row(false, true, true);
        boolean[][] unseen = row(false, false, true);

        assertEquals(FogRenderPolicy.VISIBLE,
                FogRenderPolicy.stateAt(current, unseen, 0, 0));
        assertEquals(FogRenderPolicy.REMEMBERED,
                FogRenderPolicy.stateAt(current, unseen, 1, 0));
        assertEquals(FogRenderPolicy.UNSEEN,
                FogRenderPolicy.stateAt(current, unseen, 2, 0));
        assertEquals("Ausserhalb der Karte bleibt unbekannt", FogRenderPolicy.UNSEEN,
                FogRenderPolicy.stateAt(current, unseen, 3, 0));
    }

    @Test
    public void dynamicEntitiesAreDrawnOnlyInCurrentVisibilityExceptHero() {
        boolean[][] current = row(false, true, true);
        boolean[][] unseen = row(false, false, true);
        String[] types = {"Ork", "Skelett", "EvilMonk", "Chest", "Door", "Stairs",
                "Key", "Heart", "Coin", "Corpse", "Arrow"};

        for (String type : types) {
            assertTrue(type + " ist in aktueller Sicht sichtbar",
                    FogRenderPolicy.shouldDrawEntity(current, type, 0, 0));
            assertFalse(type + " verschwindet in erinnertem Gebiet",
                    FogRenderPolicy.shouldDrawEntity(current, type, 1, 0));
            assertFalse(type + " verschwindet in unbekanntem Gebiet",
                    FogRenderPolicy.shouldDrawEntity(current, type, 2, 0));
        }
        assertTrue("Held bleibt auch bei fehlerhaftem Fog sichtbar",
                FogRenderPolicy.shouldDrawEntity(current, "Player", 2, 0));
        assertTrue("Held bleibt ohne Fog-Snapshot sichtbar",
                FogRenderPolicy.shouldDrawEntity(null, "Player", 2, 0));
        assertFalse(FogRenderPolicy.shouldDrawEntity(null, "Ork", 0, 0));
        assertEquals("Explorationsdaten aendern keine aktuelle Entity-Sicht", FogRenderPolicy.REMEMBERED,
                FogRenderPolicy.stateAt(current, unseen, 1, 0));
    }

    @Test
    public void effectsAndProjectilesRequireCurrentVisibility() {
        boolean[][] current = row(false, true, true);

        assertTrue(FogRenderPolicy.shouldDrawEffect(current, 0, 0));
        assertFalse("Keine Effekte in erinnerten oder unbekannten Kacheln",
                FogRenderPolicy.shouldDrawEffect(current, 1, 0));
        assertFalse(FogRenderPolicy.shouldDrawEffect(current, 2, 0));
        assertFalse(FogRenderPolicy.shouldDrawEffect(null, 0, 0));
    }

    @Test
    public void entitiesAndEffectsShowWhenTheirBoxReachesIntoTheViewPolygon() {
        char[][] map = new char[6][12];
        for (char[] line : map) {
            java.util.Arrays.fill(line, '*');
        }
        for (int x = 1; x <= 10; x++) {
            map[2][x] = ' ';
        }
        VisibilityPolygon view = new VisibilityPolygon();
        view.compute(map, 1.5f, 2.5f, 16f);
        boolean[][] hidden = new boolean[6][12];
        for (boolean[] line : hidden) {
            java.util.Arrays.fill(line, true);
        }
        assertTrue(FogRenderPolicy.shouldDrawEntity(hidden, view, "Ork", 5 * 32 + 7, 2 * 32, 32));
        assertFalse(FogRenderPolicy.shouldDrawEntity(hidden, view, "Ork", 5 * 32, 4 * 32, 32));
        assertTrue(FogRenderPolicy.shouldDrawEntity(hidden, view, "Player", 5 * 32, 4 * 32, 32));
        assertTrue(FogRenderPolicy.shouldDrawEffect(hidden, view, 5 * 32 + 7, 2 * 32, 32));
        assertFalse(FogRenderPolicy.shouldDrawEffect(hidden, null, 5 * 32, 2 * 32, 32));
    }

    @Test
    public void unseenIsOpaqueAndRememberedArchitectureIsDimmedNotBlank() {
        assertEquals("UNSEEN muss vollstaendig deckend sein", 255,
                (FogRenderPolicy.UNSEEN_COLOR >>> 24) & 0xFF);
        assertTrue(FogRenderPolicy.REMEMBERED_RED_SCALE > 0f);
        assertTrue(FogRenderPolicy.REMEMBERED_GREEN_SCALE > 0f);
        assertTrue(FogRenderPolicy.REMEMBERED_BLUE_SCALE > 0f);
        assertTrue(FogRenderPolicy.REMEMBERED_RED_SCALE < 0.6f);
        assertTrue(FogRenderPolicy.REMEMBERED_GREEN_SCALE < 0.6f);
        assertTrue(FogRenderPolicy.REMEMBERED_BLUE_SCALE < 0.6f);
    }
}
