package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;

import Spiel.model.Entities.Stairs;
import Spiel.model.MainModel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MapSnapshotTest {
    // In "seen" bedeutet '.' erkundet.
    private static MapSnapshot build(String[] map, String[] seen) {
        char[][] cells = new char[map.length][];
        boolean[][] unseen = new boolean[map.length][];
        for (int y = 0; y < map.length; y++) {
            cells[y] = map[y].toCharArray();
            unseen[y] = new boolean[cells[y].length];
            for (int x = 0; x < cells[y].length; x++) {
                unseen[y][x] = seen[y].charAt(x) != '.';
            }
        }
        return MapSnapshot.terrain(cells, unseen);
    }

    @Test
    public void legendSaysWhenTheKeyIsAlreadyOwned() {
        MainModel model = new MainModel();
        assertFalse(MapSnapshot.of(model).keyFound);
        model.getDungeon().getStairs().setLocked(false);
        assertTrue(MapSnapshot.of(model).keyFound);
        assertEquals("Schlüssel", DungeonMapView.Legend.KEY.label(false));
        assertEquals("Schlüssel gefunden", DungeonMapView.Legend.KEY.label(true));
        assertEquals("Treppe", DungeonMapView.Legend.STAIRS.label(true));
    }

    @Test
    public void unexploredTerrainStaysUnknown() {
        MapSnapshot s = build(new String[]{"*** ", "* D "}, new String[]{"..  ", "..  "});
        assertEquals(MapSnapshot.WALL, s.cell(0, 0));
        assertEquals(MapSnapshot.FLOOR, s.cell(1, 1));
        assertEquals(MapSnapshot.UNKNOWN, s.cell(2, 1));
        assertEquals(MapSnapshot.UNKNOWN, s.cell(3, 0));
    }

    @Test
    public void closedDoorAndOpenPassageIntoTheUnknownAreFrontier() {
        MapSnapshot s = build(new String[]{"*****", "*  D ", "*    "},
                new String[]{".... ", ".... ", "...  "});
        assertTrue(s.isFrontier(3, 1));
        assertTrue(s.isFrontier(2, 2));
        assertFalse(s.isFrontier(1, 1));
        assertFalse("Wände sind nie Rand", s.isFrontier(3, 0));
        assertFalse("Unbekanntes ist nie Rand", s.isFrontier(4, 1));
    }

    @Test
    public void doorWithBothSidesExploredIsNotFrontier() {
        MapSnapshot s = build(new String[]{"***", " D ", "***"},
                new String[]{"...", "...", "..."});
        assertEquals(MapSnapshot.DOOR, s.cell(1, 1));
        assertFalse(s.isFrontier(1, 1));
    }

    @Test
    public void markersOnlyAppearOnExploredTiles() {
        MainModel model = new MainModel();
        Stairs stairs = model.getDungeon().getStairs();
        int x = stairs.getX() / 40;
        int y = stairs.getY() / 40;
        for (boolean[] row : model.getUnseenFogofwar()) {
            Arrays.fill(row, true);
        }
        for (MapSnapshot.Marker m : MapSnapshot.of(model).markers) {
            assertEquals(MapSnapshot.Type.HERO, m.type);
        }
        model.getUnseenFogofwar()[y][x] = false;
        boolean found = false;
        for (MapSnapshot.Marker m : MapSnapshot.of(model).markers) {
            found |= m.type == MapSnapshot.Type.STAIRS && m.x == x && m.y == y;
        }
        assertTrue(found);
    }
}
