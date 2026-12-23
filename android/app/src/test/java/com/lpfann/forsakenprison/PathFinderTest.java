package com.lpfann.forsakenprison;

import org.junit.Test;

import Spiel.model.PathFinder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class PathFinderTest {

    private static char[][] openMap(int width, int height) {
        char[][] map = new char[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                map[y][x] = ' ';
            }
        }
        return map;
    }

    private static int followPath(char[][] map, int fromX, int fromY, int toX, int toY) {
        int x = fromX;
        int y = fromY;
        int steps = 0;
        while (!(x == toX && y == toY)) {
            int[] step = PathFinder.nextStep(map, x, y, toX, toY);
            assertNotNull("Pfad endete vorzeitig bei " + x + "," + y, step);
            assertTrue("Schritt muss 4-Richtungs-Einheit sein",
                    Math.abs(step[0]) + Math.abs(step[1]) == 1);
            x += step[0];
            y += step[1];
            steps++;
            if (!(x == toX && y == toY)) {
                assertEquals("Pfad darf keine Wand betreten", ' ', map[y][x]);
            }
            if (steps > 200) {
                fail("Pfad terminiert nicht");
            }
        }
        return steps;
    }

    @Test
    public void detoursAroundWallToReachTargetBehindIt() {
        char[][] map = openMap(8, 7);
        // Wand mit Lücke nur ganz unten: Ziel liegt hinter der Wand.
        for (int y = 0; y <= 4; y++) {
            map[y][3] = '*';
        }
        int[] first = PathFinder.nextStep(map, 1, 1, 5, 1);
        assertNotNull(first);
        assertArrayEquals(new int[]{0, 1}, first);
        int steps = followPath(map, 1, 1, 5, 1);
        assertTrue("Umweg muss länger als direkte Distanz sein", steps > 8);
    }

    @Test
    public void returnsNullWhenTargetIsUnreachable() {
        char[][] map = openMap(7, 5);
        for (int y = 0; y < map.length; y++) {
            map[y][3] = '*';
        }
        assertNull(PathFinder.nextStep(map, 1, 2, 5, 2));
        assertNull(PathFinder.nextStep(map, 5, 2, 1, 2));
    }

    @Test
    public void adjacentGoalIsReturnedEvenWithPlayerIcon() {
        char[][] map = openMap(5, 5);
        map[3][2] = 'P';
        assertArrayEquals(new int[]{0, 1}, PathFinder.nextStep(map, 2, 2, 2, 3));
        assertArrayEquals(new int[]{-1, 0}, PathFinder.nextStep(map, 2, 2, 1, 2));
        assertArrayEquals(new int[]{0, -1}, PathFinder.nextStep(map, 2, 2, 2, 1));
        assertArrayEquals(new int[]{1, 0}, PathFinder.nextStep(map, 2, 2, 3, 2));
    }

    @Test
    public void doorsChestsAndOccupantsBlockThePath() {
        char[][] map = openMap(5, 3);
        for (int x = 0; x < 5; x++) {
            map[0][x] = '*';
            map[2][x] = '*';
        }
        // Nur der mittlere Gang ist begehbar; Blocker liegt zwischen Start und Ziel.
        map[1][2] = 'D';
        assertNull(PathFinder.nextStep(map, 0, 1, 4, 1));
        map[1][2] = 'C';
        assertNull(PathFinder.nextStep(map, 0, 1, 4, 1));
        map[1][2] = 'O';
        assertNull(PathFinder.nextStep(map, 0, 1, 4, 1));
        // Offene Tür / freies Feld ist begehbar.
        map[1][2] = ' ';
        assertArrayEquals(new int[]{1, 0}, PathFinder.nextStep(map, 0, 1, 4, 1));
        // Das Ziel selbst darf ein Icon tragen.
        map[1][4] = 'P';
        assertArrayEquals(new int[]{1, 0}, PathFinder.nextStep(map, 0, 1, 4, 1));
    }

    @Test
    public void outOfBoundsAndSameTileReturnNull() {
        char[][] map = openMap(4, 4);
        assertNull(PathFinder.nextStep(map, 0, 0, 0, 0));
        assertNull(PathFinder.nextStep(map, -1, 0, 2, 2));
        assertNull(PathFinder.nextStep(map, 0, 0, 4, 2));
        assertNull(PathFinder.nextStep(map, 0, 0, 2, 4));
        assertNull(PathFinder.nextStep(null, 0, 0, 1, 1));
    }

    @Test
    public void searchIsDeterministic() {
        char[][] map = openMap(9, 9);
        for (int y = 0; y < 9; y++) {
            map[y][4] = '*';
        }
        map[8][4] = ' ';
        int[] a = PathFinder.nextStep(map, 2, 4, 6, 4);
        int[] b = PathFinder.nextStep(map, 2, 4, 6, 4);
        assertNotNull(a);
        assertArrayEquals(a, b);
    }

    @Test
    public void lineOfSightIsBlockedByWallsAndClosedDoors() {
        char[][] map = openMap(9, 5);
        map[1][1] = 'S';
        map[1][6] = 'P';
        assertTrue(PathFinder.hasLineOfSight(map, 1, 1, 6, 1));

        map[1][4] = '*';
        assertFalse(PathFinder.hasLineOfSight(map, 1, 1, 6, 1));
        map[1][4] = 'D';
        assertFalse(PathFinder.hasLineOfSight(map, 1, 1, 6, 1));
        map[1][4] = ' ';
        assertTrue(PathFinder.hasLineOfSight(map, 1, 1, 6, 1));

        map[1][4] = 'C';
        assertFalse(PathFinder.hasLineOfSight(map, 1, 1, 6, 1));
    }

    @Test
    public void lineOfSightHandlesDiagonalsBoundsAndSameTile() {
        char[][] map = openMap(7, 7);
        assertTrue(PathFinder.hasLineOfSight(map, 1, 1, 4, 4));
        map[2][2] = '*';
        assertFalse(PathFinder.hasLineOfSight(map, 1, 1, 4, 4));
        map[2][2] = ' ';
        map[3][3] = 'D';
        assertFalse(PathFinder.hasLineOfSight(map, 1, 1, 4, 4));

        assertTrue(PathFinder.hasLineOfSight(map, 2, 2, 2, 2));
        assertFalse(PathFinder.hasLineOfSight(map, 2, 2, 7, 2));
        assertFalse(PathFinder.hasLineOfSight(map, -1, 2, 2, 2));
        assertFalse(PathFinder.hasLineOfSight(null, 0, 0, 1, 1));
    }
}
