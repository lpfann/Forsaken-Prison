package com.lpfann.forsakenprison;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Zeichnet eine {@link MapSnapshot}, auf den erkundeten Ausschnitt skaliert. */
final class DungeonMapView extends View {

    private static final int WALL = 0xFF8A7F94;
    private static final int FLOOR = 0xFF3A3342;
    private static final int FRONTIER = 0xFF35E0D0;
    private static final int DOOR = 0xFFB75916;

    /** Kacheln Mindestausschnitt, damit kleine Gebiete nicht riesig werden. */
    private static final int MIN_SPAN = 12;

    enum Legend {
        HERO("Du"), FRONTIER_EDGE("Unerkundet"), DOOR_CLOSED("Tür"), DOOR_OPENED("Offene Tür"),
        STAIRS("Treppe"), KEY("Schlüssel"), CHEST("Truhe"), MERCHANT("Händler"),
        BOSS_ROOM("Bossraum"), BOSS("Boss"), MINI_BOSS("Zwischenboss");

        final String label;

        Legend(String label) {
            this.label = label;
        }

        String label(boolean keyFound) {
            return keyFound && this == KEY ? label + " gefunden" : label;
        }
    }

    private final MapSnapshot map;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    DungeonMapView(Context context, MapSnapshot map) {
        super(context);
        this.map = map;
        setContentDescription("Karte der erkundeten Bereiche");
    }

    /** Nur Entwickler-Modus: angetippte Kachel. */
    interface TileListener {
        void onTile(int x, int y);
    }

    private TileListener tileListener;
    private float tileSize, tileOriginX, tileOriginY;

    void setTileListener(TileListener listener) {
        tileListener = listener;
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent event) {
        if (tileListener == null || tileSize <= 0f) {
            return super.onTouchEvent(event);
        }
        if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
            tileListener.onTile((int) Math.floor((event.getX() - tileOriginX) / tileSize),
                    (int) Math.floor((event.getY() - tileOriginY) / tileSize));
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int minX = map.width;
        int minY = map.height;
        int maxX = -1;
        int maxY = -1;
        for (int y = 0; y < map.height; y++) {
            for (int x = 0; x < map.width; x++) {
                if (map.cell(x, y) != MapSnapshot.UNKNOWN) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < 0) {
            return;
        }
        float spanX = Math.max(MIN_SPAN, maxX - minX + 3);
        float spanY = Math.max(MIN_SPAN, maxY - minY + 3);
        float tile = Math.min(getWidth() / spanX, getHeight() / spanY);
        float originX = getWidth() / 2f - (minX + maxX + 1) / 2f * tile;
        float originY = getHeight() / 2f - (minY + maxY + 1) / 2f * tile;
        tileSize = tile;
        tileOriginX = originX;
        tileOriginY = originY;

        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                byte c = map.cell(x, y);
                if (c == MapSnapshot.UNKNOWN) {
                    continue;
                }
                float l = originX + x * tile;
                float t = originY + y * tile;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(c == MapSnapshot.WALL ? WALL : FLOOR);
                canvas.drawRect(l, t, l + tile + 0.5f, t + tile + 0.5f, paint);
                if (map.isFrontier(x, y)) {
                    drawSymbol(canvas, paint, Legend.FRONTIER_EDGE, l, t, tile);
                }
                if (c == MapSnapshot.DOOR) {
                    drawSymbol(canvas, paint, Legend.DOOR_CLOSED, l, t, tile);
                } else if (c == MapSnapshot.DOOR_OPEN) {
                    drawSymbol(canvas, paint, Legend.DOOR_OPENED, l, t, tile);
                }
            }
        }
        // Große Ringe über allen Kacheln, damit offene Wege auf dem Handy auffallen.
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                if (!map.isFrontier(x, y)) {
                    continue;
                }
                float cx = originX + (x + 0.5f) * tile;
                float cy = originY + (y + 0.5f) * tile;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor((FRONTIER & 0x00FFFFFF) | 0x44000000);
                canvas.drawCircle(cx, cy, tile * 1.25f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(3f, tile * 0.22f));
                paint.setColor(FRONTIER);
                canvas.drawCircle(cx, cy, tile * 1.25f, paint);
            }
        }
        // Held zuletzt, damit kein anderes Symbol ihn verdeckt.
        for (MapSnapshot.Marker m : map.markers) {
            Legend symbol;
            switch (m.type) {
                case HERO:
                    symbol = Legend.HERO;
                    break;
                case STAIRS:
                    symbol = Legend.STAIRS;
                    break;
                case KEY:
                    symbol = Legend.KEY;
                    break;
                case MERCHANT:
                    symbol = Legend.MERCHANT;
                    break;
                case BOSS_ROOM:
                    symbol = Legend.BOSS_ROOM;
                    break;
                case BOSS:
                    symbol = Legend.BOSS;
                    break;
                case MINI_BOSS:
                    symbol = Legend.MINI_BOSS;
                    break;
                default:
                    symbol = Legend.CHEST;
                    break;
            }
            // Symbole dürfen etwas größer als eine Kachel sein.
            float size = tile * 1.3f;
            drawSymbol(canvas, paint, symbol, originX + (m.x + 0.5f) * tile - size / 2f,
                    originY + (m.y + 0.5f) * tile - size / 2f, size);
            if (m.type == MapSnapshot.Type.CHEST_OPEN) {
                // Geleerte Truhen abgedunkelt.
                paint.setColor(0xAA17131A);
                canvas.drawRect(originX + m.x * tile, originY + m.y * tile,
                        originX + (m.x + 1) * tile, originY + (m.y + 1) * tile, paint);
            }
        }
    }

    private static void drawSymbol(Canvas c, Paint p, Legend symbol, float l, float t, float s) {
        float cx = l + s / 2f;
        float cy = t + s / 2f;
        p.setStyle(Paint.Style.FILL);
        switch (symbol) {
            case HERO:
                p.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, s * 0.45f, p);
                p.setColor(0xFFE0454F);
                c.drawCircle(cx, cy, s * 0.3f, p);
                break;
            case FRONTIER_EDGE:
                p.setColor(FRONTIER);
                c.drawRect(l + s * 0.08f, t + s * 0.08f, l + s * 0.92f, t + s * 0.92f, p);
                break;
            case DOOR_CLOSED:
                p.setColor(DOOR);
                c.drawRect(l + s * 0.2f, t + s * 0.2f, l + s * 0.8f, t + s * 0.8f, p);
                break;
            case DOOR_OPENED:
                p.setColor(DOOR);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, s * 0.14f));
                c.drawRect(l + s * 0.2f, t + s * 0.2f, l + s * 0.8f, t + s * 0.8f, p);
                break;
            case STAIRS:
                p.setColor(0xFFB9E7FF);
                for (int i = 0; i < 3; i++) {
                    c.drawRect(l + s * (0.1f + 0.27f * i), t + s * (0.65f - 0.27f * i),
                            l + s * (0.37f + 0.27f * i), t + s * 0.9f, p);
                }
                break;
            case KEY:
                p.setColor(0xFFFFD35A);
                c.drawCircle(l + s * 0.3f, cy, s * 0.22f, p);
                c.drawRect(cx - s * 0.05f, cy - s * 0.08f, l + s * 0.92f, cy + s * 0.08f, p);
                c.drawRect(l + s * 0.72f, cy, l + s * 0.88f, cy + s * 0.28f, p);
                break;
            case CHEST:
                p.setColor(0xFF8B4A1F);
                c.drawRect(l + s * 0.12f, t + s * 0.25f, l + s * 0.88f, t + s * 0.82f, p);
                p.setColor(0xFFFFD35A);
                c.drawRect(l + s * 0.12f, t + s * 0.42f, l + s * 0.88f, t + s * 0.52f, p);
                break;
            case MERCHANT:
                p.setColor(0xFF6FD35A);
                c.drawCircle(cx, cy, s * 0.4f, p);
                p.setColor(0xFF17131A);
                c.drawCircle(cx, cy, s * 0.14f, p);
                break;
            case BOSS_ROOM:
                p.setColor(0xFFC82838);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(2f, s * 0.16f));
                c.drawRect(l + s * 0.08f, t + s * 0.08f, l + s * 0.92f, t + s * 0.92f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, s * 0.14f, p);
                break;
            case BOSS:
            case MINI_BOSS:
                // Raute: rot für den Boss, violett für den Zwischenboss.
                p.setColor(symbol == Legend.BOSS ? 0xFFFF3040 : 0xFFC060FF);
                float r = s * (symbol == Legend.BOSS ? 0.55f : 0.42f);
                c.save();
                c.rotate(45f, cx, cy);
                c.drawRect(cx - r * 0.7f, cy - r * 0.7f, cx + r * 0.7f, cy + r * 0.7f, p);
                c.restore();
                break;
            default:
                break;
        }
    }

    /** Farbfeld der Legende, gezeichnet wie auf der Karte. */
    static final class Swatch extends View {
        private final Legend symbol;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Swatch(Context context, Legend symbol) {
            super(context);
            this.symbol = symbol;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            drawSymbol(canvas, paint, symbol, 0f, 0f, Math.min(getWidth(), getHeight()));
        }
    }
}
