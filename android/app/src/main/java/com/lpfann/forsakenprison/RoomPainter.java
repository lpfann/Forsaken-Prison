package com.lpfann.forsakenprison;

import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * Tönung und Raumdeko, nur beim Aufbau der Dungeon-Bitmap. Deko ist flach am
 * Boden (groß und blass, nie wie Beute) oder hängt an der Wand.
 */
final class RoomPainter {

    private static final float FLOOR_CHANCE = 0.09f;
    private static final float WALL_CHANCE = 0.42f;

    private final Canvas canvas;
    private final int size;
    private final Paint paint = new Paint();
    private int left;
    private int top;

    RoomPainter(Canvas canvas, int size) {
        this.canvas = canvas;
        this.size = size;
    }

    /** Level-Farbe und Raumfarbe über alle Kacheln. */
    void tint(char[][] map, RoomThemes.Theme[][] themes, int level) {
        for (int y = 0; y < map.length; y++) {
            for (int x = 0; x < map[y].length; x++) {
                boolean wall = map[y][x] == '*' && !DungeonDecor.isPillar(map, x, y);
                // Wände übernehmen das Thema des Raums, dem ihre Front zugewandt ist.
                RoomThemes.Theme theme = themeAt(themes, x, wall ? y + 1 : y);
                if (wall && theme == null) {
                    theme = themeAt(themes, x, y - 1);
                }
                origin(x, y);
                box(0, 0, 40, 40, wall ? RoomThemes.wallColor(level) : RoomThemes.floorColor(level));
                if (theme != null) {
                    box(0, 0, 40, 40, wall ? theme.wall : theme.floor);
                }
            }
        }
    }

    /** @param taken Wandkacheln mit Fackel oder Wand-Prop, je {@code y * breite + x} */
    void decorate(char[][] map, RoomThemes.Theme[][] themes, java.util.Set<Integer> taken) {
        for (int y = 0; y < map.length; y++) {
            for (int x = 0; x < map[y].length; x++) {
                origin(x, y);
                if (map[y][x] == '*') {
                    RoomThemes.Theme theme = themeAt(themes, x, y + 1);
                    if (theme != null && !DungeonDecor.isPillar(map, x, y)
                            && !taken.contains(y * map[y].length + x)
                            && DungeonDecor.hash01(x, y, 700) < WALL_CHANCE) {
                        wall(theme, x, y);
                    }
                } else if (map[y][x] != 'D') {
                    RoomThemes.Theme theme = themeAt(themes, x, y);
                    if (theme != null && DungeonDecor.hash01(x, y, 701) < FLOOR_CHANCE) {
                        floor(theme, x, y);
                    }
                }
            }
        }
    }

    private void wall(RoomThemes.Theme theme, int x, int y) {
        switch (theme) {
            case CELLS: // Kette mit Ring
                for (int v = 6; v < 30; v += 5) {
                    box(17, v, 4, 4, 0xFF8C96A4);
                    box(18, v + 1, 2, 2, 0xFF303440);
                }
                box(14, 30, 10, 2, 0xFF8C96A4);
                box(14, 32, 2, 4, 0xFF8C96A4);
                box(22, 32, 2, 4, 0xFF8C96A4);
                break;
            case ARMORY: // gekreuzte Klingen hinter einem Schild
                for (int i = 0; i < 24; i += 2) {
                    box(8 + i, 8 + i, 3, 3, 0xFFC8D0DA);
                    box(30 - i, 8 + i, 3, 3, 0xFFC8D0DA);
                }
                box(13, 13, 14, 12, 0xFFA82820);
                box(16, 25, 8, 4, 0xFFA82820);
                box(19, 15, 2, 12, 0xFFE7C27A);
                break;
            case LIBRARY: { // Bücherregal
                box(3, 5, 34, 30, 0xFF3A2414);
                int[] books = {0xFFB8403A, 0xFF3A7AB8, 0xFF4A9A50, 0xFFD0A040, 0xFF8A50A8};
                for (int shelf = 0; shelf < 2; shelf++) {
                    for (int k = 0; k < 7; k++) {
                        int h = 9 + (DungeonDecor.hash(x + k, y, 710 + shelf) & 3);
                        box(5 + k * 4, 19 + shelf * 14 - h, 3, h,
                                books[(DungeonDecor.hash(x, y + k, 720 + shelf) >>> 1) % 5]);
                    }
                    box(3, 19 + shelf * 14, 34, 2, 0xFF7A5030);
                }
                break;
            }
            case CRYPT: // Nische mit Schädel
                box(10, 8, 20, 24, 0xFF14101C);
                box(13, 6, 14, 2, 0xFF14101C);
                box(14, 17, 12, 9, 0xFFD8D0C0);
                box(17, 26, 6, 4, 0xFFD8D0C0);
                box(16, 20, 3, 3, 0xFF14101C);
                box(21, 20, 3, 3, 0xFF14101C);
                break;
            case MOSS_CAVE: // Ranken und Leuchtpilze
                for (int k = 0; k < 4; k++) {
                    int len = 10 + (DungeonDecor.hash(x + k, y, 730) & 15);
                    box(4 + k * 9, 0, 3, len, 0xFF3E8A34);
                    box(2 + k * 9, len - 3, 7, 4, 0xFF5CB848);
                }
                box(9, 30, 7, 3, 0xFF60F0D0);
                box(11, 33, 3, 3, 0xFFB0E8D8);
                box(27, 27, 5, 3, 0xFF60F0D0);
                box(28, 30, 3, 4, 0xFFB0E8D8);
                break;
            case TORTURE: // Fesseln und Blutspur
                box(8, 10, 8, 4, 0xFF70707C);
                box(24, 10, 8, 4, 0xFF70707C);
                box(11, 3, 2, 7, 0xFF70707C);
                box(27, 3, 2, 7, 0xFF70707C);
                box(10, 14, 4, 14, 0xB0901018);
                box(11, 28, 2, 8, 0x90901018);
                box(27, 14, 3, 8, 0x90901018);
                break;
            case TREASURY: // Banner
                box(9, 4, 22, 3, 0xFFE7C27A);
                box(12, 7, 16, 22, 0xFF8A1830);
                box(12, 29, 6, 5, 0xFF8A1830);
                box(22, 29, 6, 5, 0xFF8A1830);
                box(17, 12, 6, 10, 0xFFE7C27A);
                box(15, 15, 10, 4, 0xFFE7C27A);
                break;
            default:
                break;
        }
    }

    private void floor(RoomThemes.Theme theme, int x, int y) {
        switch (theme) {
            case CELLS: // Strichliste in den Stein geritzt
                for (int k = 0; k < 4; k++) {
                    box(10 + k * 5, 14, 2, 12, 0x60101418);
                }
                box(7, 19, 25, 2, 0x60101418);
                break;
            case ARMORY: // genietete Bodenplatte
                box(3, 3, 34, 34, 0x28000000);
                for (int k = 0; k < 4; k++) {
                    box(k % 2 == 0 ? 6 : 32, k < 2 ? 6 : 32, 2, 2, 0x70C0B0A0);
                }
                break;
            case LIBRARY: // lose Seiten, flach und blass
                box(6, 9, 13, 16, 0x48E8DCC0);
                box(20, 20, 14, 11, 0x38E8DCC0);
                for (int v = 12; v < 24; v += 3) {
                    box(8, v, 9, 1, 0x60302418);
                }
                break;
            case CRYPT: // Grabplatte
                box(9, 2, 22, 36, 0x50181028);
                box(11, 4, 18, 32, 0x30C0B8E0);
                box(19, 9, 2, 16, 0x70181028);
                box(14, 13, 12, 2, 0x70181028);
                break;
            case MOSS_CAVE: // Moosteppich
                box(4, 12, 30, 18, 0x584CA838);
                box(10, 6, 18, 30, 0x484CA838);
                box(14, 15, 9, 8, 0x5080D050);
                break;
            case TORTURE: // Blutfleck
                box(9, 13, 22, 15, 0x60700008);
                box(14, 9, 12, 23, 0x60700008);
                box(31, 30, 4, 3, 0x60700008);
                box(5, 7, 3, 3, 0x60700008);
                break;
            case TREASURY: // eingelegtes Goldornament
                for (int i = 0; i < 14; i += 2) {
                    box(19 - i, 5 + i, 2, 2, 0x80F0C848);
                    box(19 + i, 5 + i, 2, 2, 0x80F0C848);
                    box(19 - i, 31 - i, 2, 2, 0x80F0C848);
                    box(19 + i, 31 - i, 2, 2, 0x80F0C848);
                }
                break;
            default:
                break;
        }
    }

    private static RoomThemes.Theme themeAt(RoomThemes.Theme[][] themes, int x, int y) {
        return themes != null && y >= 0 && y < themes.length && x >= 0 && x < themes[y].length
                ? themes[y][x] : null;
    }

    private void origin(int x, int y) {
        left = x * size;
        top = y * size;
    }

    /** Rechteck in Koordinaten eines 40er-Rasters je Kachel. */
    private void box(int u, int v, int w, int h, int color) {
        paint.setColor(color);
        canvas.drawRect(left + u * size / 40, top + v * size / 40,
                left + (u + w) * size / 40, top + (v + h) * size / 40, paint);
    }
}
