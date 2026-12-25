package com.lpfann.forsakenprison;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;

import Spiel.model.Skill;

/**
 * Ein Knoten: Symbol, Name und Zustandszeile. Aktive Fertigkeiten sitzen in
 * einem runden Doppelring, passive in einem Quadrat. Die vier Zustände
 * unterscheiden sich auch ohne Farbe: Haken (gefüllt), Plus (dicker Rahmen),
 * Schloss (Stufe) und offene Kette (Voraussetzung), dazu der Text.
 */
final class SkillNodeView extends View {

    private final Skill skill;
    private final SkillTreeText.State state;
    private final String[] status;
    private final int accent;
    private final float density;
    private final Path icon;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    SkillNodeView(Context context, Skill skill, SkillTreeText.State state, String[] status,
                  int accent) {
        super(context);
        this.skill = skill;
        this.state = state;
        this.status = status;
        this.accent = accent;
        this.density = context.getResources().getDisplayMetrics().density;
        this.icon = SkillIcons.parse(SkillIcons.path(skill));
        setClickable(true);
        setFocusable(true);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float d = density;
        float w = getWidth();
        float h = getHeight();
        boolean learned = state == SkillTreeText.State.LEARNED;
        boolean learnable = state == SkillTreeText.State.LEARNABLE;
        boolean open = learned || learnable || state == SkillTreeText.State.NO_POINT;

        rect.set(2 * d, 2 * d, w - 2 * d, h - 2 * d);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(learned ? mix(accent, UiStyle.SURFACE, 0.45f)
                : open ? UiStyle.SURFACE : UiStyle.SURFACE_DISABLED);
        canvas.drawRoundRect(rect, 8 * d, 8 * d, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((learned || learnable ? 2.5f : 1.2f) * d);
        paint.setColor(learned ? accent : learnable ? UiStyle.TEXT : UiStyle.BORDER_DIM);
        if (!open) {
            paint.setPathEffect(new DashPathEffect(new float[]{4 * d, 3 * d}, 0));
        }
        canvas.drawRoundRect(rect, 8 * d, 8 * d, paint);
        paint.setPathEffect(null);

        // Auswahl und Tastaturfokus liegen außen um den Zustandsrahmen.
        if (isSelected() || isFocused() || isPressed()) {
            rect.set(d, d, w - d, h - d);
            paint.setStrokeWidth((isFocused() ? 2.5f : 1.5f) * d);
            paint.setColor(isFocused() || isPressed() ? UiStyle.TEXT : UiStyle.GOLD);
            canvas.drawRoundRect(rect, 9 * d, 9 * d, paint);
        }

        float line = 11.5f * d;
        float textBottom = h - 5 * d;
        float statusTop = textBottom - status.length * line;
        float nameTop = statusTop - line;
        float iconArea = nameTop - 4 * d;
        float iconSize = Math.min(iconArea - 4 * d, 30 * d);
        float cx = w / 2f;
        float cy = 4 * d + iconArea / 2f;
        int ink = open ? UiStyle.TEXT : UiStyle.TEXT_MUTED;

        // Rahmen um das Symbol: rund und doppelt = aktiv, eckig = passiv.
        float r = iconSize / 2f + 2 * d;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.4f * d);
        paint.setColor(open ? accent : UiStyle.BORDER_DIM);
        if (skill.isActive()) {
            canvas.drawCircle(cx, cy, r, paint);
            canvas.drawCircle(cx, cy, r + 2.5f * d, paint);
        } else {
            rect.set(cx - r, cy - r, cx + r, cy + r);
            canvas.drawRoundRect(rect, 3 * d, 3 * d, paint);
        }
        float inner = skill.isActive() ? iconSize * 0.72f : iconSize * 0.84f;
        SkillIcons.draw(canvas, icon, cx - inner / 2f, cy - inner / 2f, inner, ink, paint);

        drawBadge(canvas, w - 9 * d, 9 * d, 6.5f * d);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        paint.setColor(ink);
        text(canvas, skill.title, cx, nameTop, line, w - 6 * d);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setColor(learned ? UiStyle.GOLD : learnable ? UiStyle.TEXT : UiStyle.TEXT_MUTED);
        for (int i = 0; i < status.length; i++) {
            text(canvas, status[i], cx, statusTop + i * line, line, w - 6 * d);
        }
    }

    /** Eine Zeile, die sich bei Platzmangel in der Schriftgröße anpasst. */
    private void text(Canvas canvas, String s, float cx, float top, float line, float width) {
        float size = 10f * density;
        paint.setTextSize(size);
        float measured = paint.measureText(s);
        if (measured > width) {
            paint.setTextSize(Math.max(7f * density, size * width / measured));
        }
        canvas.drawText(s, cx, top + line * 0.8f, paint);
    }

    private void drawBadge(Canvas canvas, float x, float y, float r) {
        float d = density;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(state == SkillTreeText.State.LEARNED ? UiStyle.GOLD
                : state == SkillTreeText.State.LEARNABLE ? UiStyle.TEXT : UiStyle.SCREEN_BG);
        canvas.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f * d);
        boolean solid = state == SkillTreeText.State.LEARNED
                || state == SkillTreeText.State.LEARNABLE;
        paint.setColor(solid ? UiStyle.SCREEN_BG : UiStyle.TEXT_MUTED);
        float u = r / 6f;
        if (state == SkillTreeText.State.LEARNED) {
            canvas.drawLine(x - 3 * u, y, x - u, y + 2.5f * u, paint);
            canvas.drawLine(x - u, y + 2.5f * u, x + 3 * u, y - 2.5f * u, paint);
        } else if (state == SkillTreeText.State.LEARNABLE) {
            canvas.drawLine(x - 3.5f * u, y, x + 3.5f * u, y, paint);
            canvas.drawLine(x, y - 3.5f * u, x, y + 3.5f * u, paint);
        } else if (state == SkillTreeText.State.LOCKED_LEVEL) {
            rect.set(x - 3 * u, y - u, x + 3 * u, y + 3.5f * u);
            canvas.drawRect(rect, paint);
            rect.set(x - 2 * u, y - 4 * u, x + 2 * u, y + u);
            canvas.drawArc(rect, 180, 180, false, paint);
        } else if (state == SkillTreeText.State.LOCKED_PREREQUISITE) {
            // Zwei getrennte Kettenglieder.
            rect.set(x - 4.5f * u, y + 0.5f * u, x - 0.5f * u, y + 4.5f * u);
            canvas.drawOval(rect, paint);
            rect.set(x + 0.5f * u, y - 4.5f * u, x + 4.5f * u, y - 0.5f * u);
            canvas.drawOval(rect, paint);
        } else {
            canvas.drawLine(x - 3 * u, y, x + 3 * u, y, paint);
        }
    }

    private static int mix(int a, int b, float share) {
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int ca = (a >> shift) & 0xFF;
            int cb = (b >> shift) & 0xFF;
            result |= Math.round(ca * share + cb * (1 - share)) << shift;
        }
        return result;
    }
}
