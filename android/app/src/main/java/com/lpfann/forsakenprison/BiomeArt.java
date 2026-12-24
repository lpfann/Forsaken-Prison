package com.lpfann.forsakenprison;

import Spiel.model.Biome;
import Spiel.model.Terrain;

/**
 * Im Code erzeugte 16x16-Pixelkacheln der Gebiete. Rein (nur ARGB-Arrays) und
 * deterministisch; GameView backt daraus die Ebene in das Cache-Bitmap.
 */
final class BiomeArt {

    static final int SIZE = 16;
    static final int FLOOR_VARIANTS = 4;
    static final int WALL_VARIANTS = 3;

    private BiomeArt() {
    }

    /** Dunkelheit über der Szene, je Gebiet eigene Farbe und Stärke. */
    static int ambient(Biome biome) {
        switch (biome) {
            case HOEHLEN:
                return 0xE2040305;
            case KATAKOMBEN:
                return 0xB4100818;
            case HALLEN:
                return 0x9C041826;
            case GARTEN:
                return 0x80081608;
            case SCHMIEDE:
                return 0x9E220A02;
            case EISGRUFT:
                return 0x8A0C1C38;
            default:
                return 0xA6070A14;
        }
    }

    static int[] floor(Biome biome, int variant) {
        int[] p = new int[SIZE * SIZE];
        int seed = biome.ordinal() * 31 + variant;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int n = noise(x, y, seed);
                int c;
                switch (biome) {
                    case HOEHLEN:
                        c = shade(0x5A4636, noise(x / 3, y / 3, seed) % 28 - 14 + n % 10 - 5);
                        break;
                    case KATAKOMBEN:
                        c = x % 8 == 0 || y % 8 == 0 ? rgb(0x2C2832)
                                : shade(0x58505E, n % 12 - 6);
                        break;
                    case HALLEN:
                        c = y % 8 == 0 || (x + (y / 8) * 4) % 16 == 0 ? rgb(0x1F3A40)
                                : shade(0x3D6468, n % 10 - 5);
                        break;
                    case GARTEN:
                        c = shade(noise(x / 4, y / 4, seed) % 3 == 0 ? 0x4C3E28 : 0x34582A,
                                n % 18 - 9);
                        if (n % 23 == 0) {
                            c = rgb(0x6A9440);
                        }
                        break;
                    case SCHMIEDE:
                        c = x == 0 || y == 0 ? rgb(0x1A1414)
                                : (x == 2 || x == 13) && (y == 2 || y == 13) ? rgb(0x8A7468)
                                : shade(0x443836, n % 8 - 4);
                        break;
                    case EISGRUFT:
                        c = x == 0 || y == 0 ? rgb(0x7890AC)
                                : shade(0x9CB4CC, n % 10 - 5);
                        break;
                    default:
                        c = shade(0x55524C, n % 10 - 5);
                }
                p[y * SIZE + x] = c;
            }
        }
        return p;
    }

    static int[] wall(Biome biome, int variant) {
        int[] p = new int[SIZE * SIZE];
        int seed = biome.ordinal() * 47 + variant + 100;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int n = noise(x, y, seed);
                int c;
                switch (biome) {
                    case HOEHLEN:
                        c = shade(noise((x + y / 2) / 4, y / 3, seed) % 2 == 0 ? 0x3A2C22 : 0x261C18,
                                n % 16 - 8);
                        break;
                    case KATAKOMBEN:
                        // Gestapelte Schädel in Nischen.
                        int u = (x + (y / 8) * 4) % 8;
                        int v = y % 8;
                        boolean skull = u >= 2 && u <= 5 && v >= 2 && v <= 5;
                        boolean eye = v == 3 && (u == 3 || u == 5);
                        c = eye ? rgb(0x181018) : skull ? shade(0xA89C88, n % 12 - 6)
                                : shade(0x2E2434, n % 8 - 4);
                        break;
                    case HALLEN:
                        c = y % 5 == 0 || (x + (y / 5) * 6) % 11 == 0 ? rgb(0x0C1C24)
                                : shade(y > 10 && n % 3 == 0 ? 0x2E5A3C : 0x254450, n % 12 - 6);
                        break;
                    case GARTEN:
                        c = shade(noise(x / 2, y / 2, seed) % 2 == 0 ? 0x2A5A22 : 0x163A16,
                                n % 22 - 11);
                        break;
                    case SCHMIEDE:
                        c = y % 5 == 0 || (x + (y / 5) * 4) % 8 == 0
                                ? rgb(n % 5 == 0 ? 0xC8501C : 0x1C0C08)
                                : shade(0x5C241C, n % 10 - 5);
                        break;
                    case EISGRUFT:
                        c = y % 8 == 0 || (x + (y / 8) * 8) % 16 == 0 ? rgb(0xD8ECF8)
                                : shade((x + y) % 11 < 2 ? 0x8CB4D8 : 0x4C6C96, n % 8 - 4);
                        break;
                    default:
                        c = shade(0x33312D, n % 10 - 5);
                }
                p[y * SIZE + x] = c;
            }
        }
        return p;
    }

    /** Gefahrenkachel; Eis, Wurzeln und Runen lassen den Boden durchscheinen. */
    static int[] hazard(char terrain, int variant) {
        int[] p = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int n = noise(x, y, terrain * 7 + variant);
                int c = 0;
                if (terrain == Terrain.WATER) {
                    c = (y * 2 + x / 3 + variant * 3) % 11 == 0 && n % 3 != 0
                            ? 0xE078B8D8 : 0xD0000000 | (shade(0x1C5078, n % 8 - 4) & 0xFFFFFF);
                } else if (terrain == Terrain.LAVA) {
                    int blob = noise((x + variant) / 4, y / 4, 9) % 4;
                    c = blob == 0 ? shade(0x3A1008, n % 10 - 5)
                            : blob == 1 ? shade(0xFFB020, n % 30 - 15) : shade(0xE04810, n % 24 - 12);
                } else if (terrain == Terrain.ICE) {
                    c = (x + y + variant * 5) % 13 < 2 ? 0xD0F4FCFF : 0x8860C8F0;
                } else if (terrain == Terrain.ROOT) {
                    boolean vine = Math.abs(y - 4 - (x * (variant + 1) / 3) % 9) <= 1
                            || Math.abs(x - 11 + (y / 3) % 3) <= 0;
                    c = vine ? (n % 6 == 0 ? 0xFF98C050 : 0xFF5A3A18) : 0;
                } else if (terrain == Terrain.RUNE) {
                    int dx = x * 2 - 15;
                    int dy = y * 2 - 15;
                    int d = dx * dx + dy * dy;
                    boolean ring = d > 90 && d < 150;
                    boolean glyph = d <= 90 && (x == 7 || y == x || (variant % 2 == 0 && y == 6));
                    c = ring || glyph ? 0xE0C060FF : 0;
                } else if (terrain == Terrain.SPIKE) {
                    // Lochplatte: in Ruhe nur die Löcher sichtbar.
                    boolean plate = x >= 1 && x <= 14 && y >= 1 && y <= 14;
                    boolean hole = x % 4 >= 2 && x % 4 <= 3 && y % 4 >= 2 && y % 4 <= 3;
                    c = !plate ? 0 : hole ? 0xFF08080A : 0x80808890;
                }
                p[y * SIZE + x] = c;
            }
        }
        return p;
    }

    /** Vorwarnung (rote Spitzen) oder ausgefahrene Stacheln. */
    static int[] spikes(boolean up) {
        int[] p = new int[SIZE * SIZE];
        for (int ty = 0; ty < 3; ty++) {
            for (int tx = 0; tx < 3; tx++) {
                int x = 2 + tx * 4;
                int y = 2 + ty * 4;
                if (!up) {
                    p[y * SIZE + x] = 0xFFFF5030;
                    p[y * SIZE + x + 1] = 0xFFFF9040;
                    continue;
                }
                for (int row = -2; row <= 1; row++) {
                    p[(y + row) * SIZE + x] = row == -2 ? 0xFFFFFFFF : 0xFFC0C8D0;
                    if (row >= 0) {
                        p[(y + row) * SIZE + x + 1] = 0xFF687078;
                    }
                }
            }
        }
        return p;
    }

    /** Bodendeko, sonst transparent; der Kerker nutzt seine eigenen Requisiten. */
    static int[] decor(Biome biome, int variant) {
        String[] art;
        int main;
        int light;
        switch (biome) {
            case HOEHLEN:
                art = variant == 0 ? new String[]{"..##..", ".#++#.", "######", "..++..", "..++.."}
                        : new String[]{"..##....", ".####.##", "########"};
                main = variant == 0 ? 0xFF48C0A8 : 0xFF2A201A;
                light = 0xFFC8F0E0;
                break;
            case KATAKOMBEN:
                art = variant == 0 ? new String[]{".####.", "#+##+#", "######", ".#..#."}
                        : new String[]{"##....##", ".######.", "##....##"};
                main = 0xFFC0B49C;
                light = 0xFF201820;
                break;
            case HALLEN:
                art = variant == 0 ? new String[]{"#...#.", "##.##.", ".#.#..", ".###.."}
                        : new String[]{".####.", "#++###", ".####."};
                main = 0xFF2E7A50;
                light = 0xFF70B888;
                break;
            case GARTEN:
                art = variant == 0 ? new String[]{".#.#.", "#+#+#", ".###.", "..#.."}
                        : new String[]{"#..#..#", "#.##.##", "#######"};
                main = variant == 0 ? 0xFFD05888 : 0xFF78A848;
                light = 0xFFFFE060;
                break;
            case SCHMIEDE:
                art = variant == 0 ? new String[]{"######", ".####.", "..##..", ".####."}
                        : new String[]{"..#+..", ".##+#.", "######"};
                main = variant == 0 ? 0xFF181418 : 0xFF281410;
                light = 0xFFFF8020;
                break;
            case EISGRUFT:
                art = variant == 0 ? new String[]{"..+...", ".+#..+", ".##.+#", "###.##"}
                        : new String[]{"+.#.+", ".###.", "##+##", ".###.", "+.#.+"};
                main = 0xFF88C8F0;
                light = 0xFFFFFFFF;
                break;
            default:
                return new int[SIZE * SIZE];
        }
        int[] p = new int[SIZE * SIZE];
        int left = (SIZE - art[0].length()) / 2;
        int top = (SIZE - art.length) / 2;
        for (int y = 0; y < art.length; y++) {
            for (int x = 0; x < art[y].length(); x++) {
                char c = art[y].charAt(x);
                if (c != '.') {
                    p[(top + y) * SIZE + left + x] = c == '#' ? main : light;
                }
            }
        }
        return p;
    }

    private static int noise(int x, int y, int seed) {
        return (DungeonDecor.hash(x, y, seed) >>> 1) % 10007;
    }

    private static int rgb(int color) {
        return 0xFF000000 | color;
    }

    private static int shade(int color, int delta) {
        int r = Math.max(0, Math.min(255, ((color >> 16) & 255) + delta));
        int g = Math.max(0, Math.min(255, ((color >> 8) & 255) + delta));
        int b = Math.max(0, Math.min(255, (color & 255) + delta));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
