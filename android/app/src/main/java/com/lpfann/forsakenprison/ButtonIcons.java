package com.lpfann.forsakenprison;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * Vektor-Icons der Spielbuttons. Gezeichnet in einem Raster von -10..10 um den
 * Mittelpunkt; die Groesse wird ueber die Canvas-Transformation gesetzt.
 */
final class ButtonIcons {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    ButtonIcons() {
        fill.setStyle(Paint.Style.FILL);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    /** @param size Kantenlaenge des Icons in Pixeln */
    void draw(Canvas canvas, TouchControlsState.Action action, float cx, float cy, float size) {
        fill.setColor(UiStyle.TEXT);
        line.setColor(UiStyle.TEXT);
        line.setStrokeWidth(1.8f);
        canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(size / 20f, size / 20f);
        switch (action) {
            case ATTACK:
                sword(canvas);
                break;
            case SHOOT:
                bow(canvas);
                break;
            case ACTION:
                hand(canvas);
                break;
            case POTION:
                flask(canvas);
                break;
            case SLASH:
                sweep(canvas);
                break;
            case INVENTORY:
                backpack(canvas);
                break;
            case MAP:
                foldedMap(canvas);
                break;
            case DODGE:
                line.setStrokeWidth(2.4f);
                canvas.drawArc(-7f, -7f, 7f, 7f, 40f, 280f, false, line);
                canvas.drawLine(5.5f, -4.5f, 9f, -6f, line);
                canvas.drawLine(5.5f, -4.5f, 3f, -8f, line);
                fill.setColor(UiStyle.GOLD);
                canvas.drawCircle(0f, 0f, 2.5f, fill);
                break;
            case SKILL1:
                line.setStrokeWidth(2.6f);
                for (int i = 0; i < 3; i++) {
                    canvas.drawArc(-8f, -8f, 8f, 8f, i * 120f, 80f, false, line);
                }
                fill.setColor(UiStyle.GOLD);
                canvas.drawCircle(0f, 0f, 3f, fill);
                break;
            case SKILL2:
                for (int i = -1; i <= 1; i++) {
                    float ax = i * 5.5f;
                    float ay = i == 0 ? 2f : -1f;
                    canvas.drawLine(ax, ay - 9f, ax, ay + 5f, line);
                    canvas.drawLine(ax, ay + 6f, ax - 2.5f, ay + 2f, line);
                    canvas.drawLine(ax, ay + 6f, ax + 2.5f, ay + 2f, line);
                }
                break;
            case SKILL3:
                path.rewind();
                path.moveTo(0f, -9f);
                path.lineTo(8f, -6f);
                path.quadTo(7f, 5f, 0f, 9f);
                path.quadTo(-7f, 5f, -8f, -6f);
                path.close();
                canvas.drawPath(path, line);
                fill.setColor(UiStyle.GOLD);
                canvas.drawRect(-1.2f, -5f, 1.2f, 5f, fill);
                canvas.drawRect(-4f, -2.5f, 4f, -0.2f, fill);
                break;
            case SKILL4:
                for (int i = -2; i <= 2; i++) {
                    double angle = Math.toRadians(i * 24 - 90);
                    float ex = (float) Math.cos(angle) * 15f;
                    float ey = (float) Math.sin(angle) * 15f + 7f;
                    canvas.drawLine(0f, 7f, ex, ey, line);
                    fill.setColor(UiStyle.GOLD);
                    canvas.drawCircle(ex, ey, 1.6f, fill);
                }
                break;
            case SKILLS:
                path.rewind();
                for (int i = 0; i < 10; i++) {
                    double angle = Math.PI * (i / 5.0 - 0.5);
                    float radius = (i & 1) == 0 ? 9.5f : 4f;
                    float px = (float) Math.cos(angle) * radius;
                    float py = (float) Math.sin(angle) * radius;
                    if (i == 0) {
                        path.moveTo(px, py);
                    } else {
                        path.lineTo(px, py);
                    }
                }
                path.close();
                fill.setColor(UiStyle.GOLD);
                canvas.drawPath(path, fill);
                break;
            case MENU:
                line.setStrokeWidth(2.4f);
                canvas.drawLine(-7f, -5f, 7f, -5f, line);
                canvas.drawLine(-7f, 0f, 7f, 0f, line);
                canvas.drawLine(-7f, 5f, 7f, 5f, line);
                break;
            default:
                break;
        }
        canvas.restore();
    }

    private void sword(Canvas c) {
        c.save();
        c.rotate(45f);
        path.rewind();
        path.moveTo(0f, -10f);
        path.lineTo(2.2f, -7f);
        path.lineTo(1.8f, 3f);
        path.lineTo(-1.8f, 3f);
        path.lineTo(-2.2f, -7f);
        path.close();
        c.drawPath(path, fill);
        fill.setColor(UiStyle.GOLD);
        c.drawRect(-5f, 3f, 5f, 5f, fill);
        c.drawRect(-1.2f, 5f, 1.2f, 8.5f, fill);
        c.drawCircle(0f, 9f, 1.7f, fill);
        c.restore();
    }

    private void bow(Canvas c) {
        line.setColor(UiStyle.GOLD);
        path.rewind();
        path.moveTo(-3f, -9f);
        path.quadTo(12f, 0f, -3f, 9f);
        c.drawPath(path, line);
        line.setColor(UiStyle.TEXT);
        line.setStrokeWidth(1f);
        c.drawLine(-3f, -9f, -3f, 9f, line);
        line.setStrokeWidth(1.6f);
        c.drawLine(-8f, 0f, 7f, 0f, line);
        path.rewind();
        path.moveTo(10f, 0f);
        path.lineTo(5.5f, -3f);
        path.lineTo(5.5f, 3f);
        path.close();
        c.drawPath(path, fill);
        c.drawLine(-8f, 0f, -10f, -2.5f, line);
        c.drawLine(-8f, 0f, -10f, 2.5f, line);
    }

    private void hand(Canvas c) {
        line.setStrokeWidth(2.6f);
        c.drawLine(-4f, 1f, -4f, -6f, line);
        c.drawLine(-0.8f, 1f, -0.8f, -8.5f, line);
        c.drawLine(2.4f, 1f, 2.4f, -7.5f, line);
        c.drawLine(5.6f, 2f, 5.6f, -4.5f, line);
        c.drawLine(-5f, 5f, -8f, 0f, line);
        c.drawRoundRect(-5.3f, -0.5f, 6.9f, 9f, 4f, 4f, fill);
    }

    private void flask(Canvas c) {
        fill.setColor(0xFFE0454F);
        c.drawCircle(0f, 3f, 6f, fill);
        c.drawCircle(0f, 3f, 6.5f, line);
        c.drawLine(-2.4f, -3f, -2.4f, -7f, line);
        c.drawLine(2.4f, -3f, 2.4f, -7f, line);
        fill.setColor(UiStyle.GOLD);
        c.drawRect(-3.4f, -10f, 3.4f, -7f, fill);
        fill.setColor(0x99FFFFFF);
        c.drawCircle(-2.5f, 1.5f, 1.4f, fill);
    }

    private void sweep(Canvas c) {
        line.setStrokeWidth(3.4f);
        c.drawArc(-9f, -7f, 9f, 11f, 200f, 140f, false, line);
        line.setStrokeWidth(2f);
        line.setColor(UiStyle.GOLD);
        c.drawArc(-6f, -2f, 6f, 10f, 205f, 130f, false, line);
        c.drawArc(-3f, 3f, 3f, 9f, 210f, 120f, false, line);
    }

    private void foldedMap(Canvas c) {
        path.rewind();
        path.moveTo(-9f, -6f);
        path.lineTo(-3f, -8.5f);
        path.lineTo(3f, -6f);
        path.lineTo(9f, -8.5f);
        path.lineTo(9f, 6f);
        path.lineTo(3f, 8.5f);
        path.lineTo(-3f, 6f);
        path.lineTo(-9f, 8.5f);
        path.close();
        c.drawPath(path, line);
        c.drawLine(-3f, -8.5f, -3f, 6f, line);
        c.drawLine(3f, -6f, 3f, 8.5f, line);
        fill.setColor(UiStyle.GOLD);
        c.drawCircle(5.8f, -1f, 1.8f, fill);
    }

    private void backpack(Canvas c) {
        c.drawArc(-4f, -10f, 4f, -3f, 180f, 180f, false, line);
        c.drawRoundRect(-7.5f, -6.5f, 7.5f, 9f, 4f, 4f, line);
        c.drawLine(-7.5f, 0f, 7.5f, 0f, line);
        fill.setColor(UiStyle.GOLD);
        c.drawRect(-2f, -1.5f, 2f, 2.5f, fill);
        c.drawRoundRect(-4f, 3.5f, 4f, 7f, 1f, 1f, line);
    }
}
