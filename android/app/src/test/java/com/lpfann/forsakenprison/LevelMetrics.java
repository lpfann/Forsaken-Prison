package com.lpfann.forsakenprison;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import Spiel.model.DungeonGenerator;
import Spiel.model.MainModel;
import Spiel.model.Room;
import Spiel.model.Entities.Chest;
import Spiel.model.Entities.Key;
import Spiel.model.Entities.Monster;
import Spiel.model.Entities.NPC;
import Spiel.model.Entities.Player;
import Spiel.model.Entities.Stairs;

/**
 * Testhilfen zur Bewertung eines Levels: Laufwege, Rundwege, ASCII-Ausgabe.
 * Nutzt nur die alte öffentliche API, damit dieselben Messungen auch gegen den
 * früheren Generator laufen können.
 */
final class LevelMetrics {

    static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private LevelMetrics() {
    }

    /** BFS-Distanzen; nur Wände blockieren (Türen und Objekte sind passierbar). */
    static int[][] distances(char[][] map, int sx, int sy, boolean[][] blocked) {
        int[][] dist = new int[map.length][map[0].length];
        for (int[] row : dist) {
            Arrays.fill(row, -1);
        }
        int[] queue = new int[map.length * map[0].length];
        int head = 0;
        int tail = 0;
        dist[sy][sx] = 0;
        queue[tail++] = sy * map[0].length + sx;
        while (head < tail) {
            int cx = queue[head] % map[0].length;
            int cy = queue[head++] / map[0].length;
            for (int[] d : DIRS) {
                int x = cx + d[0];
                int y = cy + d[1];
                if (y < 0 || y >= map.length || x < 0 || x >= map[0].length
                        || dist[y][x] >= 0 || map[y][x] == '*'
                        || (blocked != null && blocked[y][x])) {
                    continue;
                }
                dist[y][x] = dist[cy][cx] + 1;
                queue[tail++] = y * map[0].length + x;
            }
        }
        return dist;
    }

    /** Begehbare Kacheln im Inneren der Raum-Bounding-Box. */
    static List<int[]> interior(char[][] map, Room r) {
        List<int[]> result = new ArrayList<>();
        for (int y = r.getY1() + 1; y < r.getY1() + r.getHoehe(); y++) {
            for (int x = r.getX1() + 1; x < r.getX1() + r.getBreite(); x++) {
                if (map[y][x] != '*' && map[y][x] != 'D') {
                    result.add(new int[]{x, y});
                }
            }
        }
        return result;
    }

    /**
     * Ein Raum liegt auf einem Rundweg, wenn zwei seiner Ausgänge auch ohne den
     * Raum selbst miteinander verbunden sind.
     */
    static boolean onCycle(char[][] map, Room r) {
        boolean[][] blocked = new boolean[map.length][map[0].length];
        List<int[]> inner = interior(map, r);
        for (int[] t : inner) {
            blocked[t[1]][t[0]] = true;
        }
        List<int[]> exits = new ArrayList<>();
        for (int[] t : inner) {
            for (int[] d : DIRS) {
                int x = t[0] + d[0];
                int y = t[1] + d[1];
                if (map[y][x] != '*' && !blocked[y][x]) {
                    exits.add(new int[]{x, y});
                }
            }
        }
        for (int i = 0; i < exits.size(); i++) {
            int[][] dist = distances(map, exits.get(i)[0], exits.get(i)[1], blocked);
            for (int j = i + 1; j < exits.size(); j++) {
                int[] a = exits.get(i);
                int[] b = exits.get(j);
                // Nebeneinanderliegende Kacheln eines breiten Durchgangs zählen nicht.
                if (Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) > 2 && dist[b[1]][b[0]] >= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Kennzahlen eines Levels; mehrere Level werden über {@link #add} gemittelt. */
    static final class Stats {
        double roomDistance;
        double stairKeyDistance;
        double onCycle;
        double rooms;
        double floor;
        double doors;
        double monsters;
        double chests;
        double solidWall;
        int count;

        void add(MainModel model, DungeonGenerator dungeon, Random random) {
            char[][] map = model.map;
            List<Room> list = new ArrayList<>();
            for (Object o : dungeon.getRooms()) {
                list.add((Room) o);
            }
            List<int[]> centers = new ArrayList<>();
            int cyc = 0;
            for (Room r : list) {
                List<int[]> inner = interior(map, r);
                if (!inner.isEmpty()) {
                    centers.add(inner.get(inner.size() / 2));
                    if (onCycle(map, r)) {
                        cyc++;
                    }
                }
            }
            double sum = 0;
            int pairs = 0;
            for (int i = 0; i < 200 && centers.size() > 1; i++) {
                int[] a = centers.get(random.nextInt(centers.size()));
                int[] b = centers.get(random.nextInt(centers.size()));
                if (a == b) {
                    continue;
                }
                int d = distances(map, a[0], a[1], null)[b[1]][b[0]];
                if (d >= 0) {
                    sum += d;
                    pairs++;
                }
            }
            roomDistance += sum / Math.max(1, pairs);
            onCycle += cyc / (double) Math.max(1, centers.size());
            rooms += centers.size();
            NPC stairs = null;
            NPC key = null;
            for (NPC e : model.getEntities()) {
                if (e instanceof Stairs) {
                    stairs = e;
                } else if (e instanceof Key) {
                    key = e;
                } else if (e instanceof Monster) {
                    monsters++;
                } else if (e instanceof Chest) {
                    chests++;
                }
            }
            if (stairs != null && key != null) {
                stairKeyDistance += Math.max(0, distances(map, stairs.getX() / 40, stairs.getY() / 40, null)
                        [key.getY() / 40][key.getX() / 40]);
            }
            int solid = 0;
            for (int y = 0; y < map.length; y++) {
                for (int x = 0; x < map[0].length; x++) {
                    if (map[y][x] == 'D') {
                        doors++;
                    } else if (map[y][x] != '*') {
                        floor++;
                    } else if (x > 0 && y > 0 && x < map[0].length - 1 && y < map.length - 1) {
                        boolean buried = true;
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                buried &= map[y + dy][x + dx] == '*';
                            }
                        }
                        if (buried) {
                            solid++;
                        }
                    }
                }
            }
            solidWall += solid;
            count++;
        }

        @Override
        public String toString() {
            double n = Math.max(1, count);
            return String.format(java.util.Locale.ROOT,
                    "roomDist=%.1f stairKeyDist=%.1f onCycle=%.0f%% rooms=%.1f floor=%.0f doors=%.1f "
                            + "monsters=%.1f chests=%.1f buriedWall=%.1f",
                    roomDistance / n, stairKeyDistance / n, 100 * onCycle / n, rooms / n, floor / n,
                    doors / n, monsters / n, chests / n, solidWall / n);
        }
    }

    /** ASCII-Bild: {@code # } Wand, {@code +} Tür, S Treppe, K Schlüssel, C Truhe, m Monster, @ Spieler. */
    static String dump(MainModel model) {
        char[][] out = new char[model.map.length][];
        for (int y = 0; y < out.length; y++) {
            out[y] = new char[model.map[y].length];
            for (int x = 0; x < out[y].length; x++) {
                char c = model.map[y][x];
                out[y][x] = c == '*' ? '#' : c == 'D' ? '+' : '.';
            }
        }
        for (NPC e : model.getEntities()) {
            char c = e instanceof Stairs ? 'S' : e instanceof Key ? 'K' : e instanceof Chest ? 'C'
                    : e instanceof Monster ? 'm' : e instanceof Player ? '@' : 0;
            if (c != 0) {
                out[e.getY() / 40][e.getX() / 40] = c;
            }
        }
        StringBuilder sb = new StringBuilder();
        for (char[] row : out) {
            sb.append(row).append('\n');
        }
        return sb.toString();
    }
}
