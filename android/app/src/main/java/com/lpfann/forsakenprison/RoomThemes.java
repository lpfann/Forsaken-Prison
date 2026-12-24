package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Android-freie Raumthemen und Level-Farben. Alles wird aus Level und
 * Raumlage abgeleitet, also nichts gespeichert.
 */
final class RoomThemes {

    /** Farben sind ARGB; das Alpha gibt die Stärke der Tönung an. */
    enum Theme {
        CELLS(0x385A7390, 0x305A6E8C),
        ARMORY(0x44A0522D, 0x389A4A30),
        LIBRARY(0x4A7A4A1E, 0x40805028),
        CRYPT(0x446A5AA8, 0x40584A90),
        MOSS_CAVE(0x4A2F8F3A, 0x443C7A30),
        TORTURE(0x46A01C22, 0x40801820),
        TREASURY(0x42D8A820, 0x38B08818);

        final int floor;
        final int wall;

        Theme(int floor, int wall) {
            this.floor = floor;
            this.wall = wall;
        }
    }

    private static final int[] LEVEL_FLOORS = {
            0x2C3C6EC8, 0x302E9E68, 0x30B0602C, 0x307C48B8, 0x301E98A8, 0x30A83C50};
    private static final int[] LEVEL_WALLS = {
            0x484A78C0, 0x48408A58, 0x48A86830, 0x487050A8, 0x48288890, 0x48984050};

    private RoomThemes() {
    }

    static int floorColor(int level) {
        return LEVEL_FLOORS[Math.floorMod(level - 1, LEVEL_FLOORS.length)];
    }

    static int wallColor(int level) {
        return LEVEL_WALLS[Math.floorMod(level - 1, LEVEL_WALLS.length)];
    }

    /**
     * @param rooms je Raum {x1, y1, breite, hoehe}; die Ränder sind Wände
     * @return Thema je Kachel im Rauminneren, sonst {@code null}
     */
    static Theme[][] assign(List<int[]> rooms, int level, int width, int height) {
        int seed = level;
        for (int[] r : rooms) {
            seed = 31 * seed + Arrays.hashCode(r);
        }
        List<Theme> order = new ArrayList<>(Arrays.asList(Theme.values()));
        Collections.shuffle(order, new Random(seed));
        Theme[][] grid = new Theme[height][width];
        for (int i = 0; i < rooms.size(); i++) {
            int[] r = rooms.get(i);
            Theme theme = order.get(i % order.size());
            for (int y = Math.max(0, r[1] + 1); y < Math.min(height, r[1] + r[3]); y++) {
                for (int x = Math.max(0, r[0] + 1); x < Math.min(width, r[0] + r[2]); x++) {
                    grid[y][x] = theme;
                }
            }
        }
        return grid;
    }
}
