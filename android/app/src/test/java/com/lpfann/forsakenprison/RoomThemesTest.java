package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

public class RoomThemesTest {

    /** {x1, y1, width, height} with shared walls, like the dungeon tree. */
    private static List<int[]> rooms(int n) {
        List<int[]> rooms = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            rooms.add(new int[]{i * 6, 0, 6, 6});
        }
        return rooms;
    }

    @Test
    public void themesCoverOnlyRoomInteriorsAndVary() {
        RoomThemes.Theme[][] grid = RoomThemes.assign(rooms(7), 3, 43, 7);
        Set<RoomThemes.Theme> seen = new HashSet<>();
        for (int i = 0; i < 7; i++) {
            seen.add(grid[3][i * 6 + 3]);
            assertNull(grid[0][i * 6 + 3]);
            assertNull(grid[3][i * 6]);
        }
        assertEquals(RoomThemes.Theme.values().length, seen.size());
    }

    @Test
    public void assignmentIsDeterministic() {
        RoomThemes.Theme[][] a = RoomThemes.assign(rooms(5), 2, 31, 7);
        RoomThemes.Theme[][] b = RoomThemes.assign(rooms(5), 2, 31, 7);
        for (int y = 0; y < a.length; y++) {
            assertArrayEquals(a[y], b[y]);
        }
    }

    @Test
    public void consecutiveLevelsAndThemesHaveDistinctColours() {
        for (int level = 1; level < 30; level++) {
            assertNotEquals(RoomThemes.floorColor(level), RoomThemes.floorColor(level + 1));
            assertNotEquals(RoomThemes.wallColor(level), RoomThemes.wallColor(level + 1));
        }
        Set<Integer> floors = new HashSet<>();
        for (RoomThemes.Theme t : RoomThemes.Theme.values()) {
            floors.add(t.floor);
        }
        assertEquals(RoomThemes.Theme.values().length, floors.size());
    }
}
