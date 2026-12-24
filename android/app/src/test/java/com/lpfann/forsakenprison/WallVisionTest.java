package com.lpfann.forsakenprison;

import org.junit.Test;

import java.util.Arrays;

import Spiel.model.Vision;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Sicht auf Wandkacheln (zweiter Pass in {@link Vision#computeFog}). */
public class WallVisionTest {

    /** Raum x 3..23, y 6..12 in massivem Fels. */
    private static char[][] room() {
        char[][] map = new char[24][30];
        for (char[] row : map) {
            Arrays.fill(row, '*');
        }
        for (int y = 6; y <= 12; y++) {
            for (int x = 3; x <= 23; x++) {
                map[y][x] = ' ';
            }
        }
        return map;
    }

    /** Wie {@link #room()}, zusätzlich Nachbarraum x 8..18, y 2..4 nördlich. */
    private static char[][] twoRooms() {
        char[][] map = room();
        for (int y = 2; y <= 4; y++) {
            for (int x = 8; x <= 18; x++) {
                map[y][x] = ' ';
            }
        }
        return map;
    }

    private static boolean[][] fog(char[][] map, int x, int y) {
        boolean[][] out = new boolean[map.length][map[0].length];
        Vision.computeFog(map, x, y, out);
        return out;
    }

    private static void assertNorthWallVisible(int heroX, int heroY) {
        boolean[][] fog = fog(room(), heroX, heroY);
        for (int x = 3; x <= 23; x++) {
            int dx = x - heroX;
            int dy = 5 - heroY;
            if (dx * dx + dy * dy > Vision.RADIUS * Vision.RADIUS) {
                assertTrue("Ausserhalb des Radius: x=" + x, fog[5][x]);
            } else {
                assertFalse("Wandkachel x=" + x + " vom Helden " + heroX + "," + heroY,
                        fog[5][x]);
            }
        }
    }

    @Test
    public void heroNextToStraightWallSeesWholeWallBothSides() {
        assertNorthWallVisible(13, 6);
        assertNorthWallVisible(4, 6);
    }

    @Test
    public void heroFourRowsAwaySeesWholeWall() {
        assertNorthWallVisible(13, 10);
    }

    @Test
    public void neighbouringRoomBehindWallStaysHidden() {
        boolean[][] fog = fog(twoRooms(), 13, 6);
        for (int x = 7; x <= 19; x++) {
            assertTrue("Rueckwand des Nachbarraums x=" + x, fog[1][x]);
        }
        for (int y = 2; y <= 4; y++) {
            for (int x = 8; x <= 18; x++) {
                assertTrue("Boden im Nachbarraum " + x + "," + y, fog[y][x]);
            }
            assertTrue("Seitenwand links " + y, fog[y][7]);
            assertTrue("Seitenwand rechts " + y, fog[y][19]);
        }
    }

    @Test
    public void roomCornersAreVisible() {
        boolean[][] fog = fog(room(), 10, 9);
        assertFalse(fog[5][2]);
        assertFalse(fog[13][2]);
        assertFalse(fog[5][24]);
        assertFalse(fog[13][24]);
    }

    @Test
    public void closedDoorInWallVisibleButRoomBehindHidden() {
        char[][] map = twoRooms();
        map[5][17] = 'D';
        boolean[][] fog = fog(map, 13, 6);
        assertFalse("Tuer schraeg in der Wand sichtbar", fog[5][17]);
        for (int x = 8; x <= 18; x++) {
            assertTrue("Raum hinter der Tuer " + x, fog[4][x]);
        }
    }
}
