package com.lpfann.forsakenprison;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.widget.FrameLayout;

import java.util.HashMap;
import java.util.Map;

import Spiel.model.Skill;
import Spiel.model.Entities.Player;

/** Die drei Pfadspalten mit Köpfen, Verbindungslinien und Knoten. */
final class SkillTreeView extends FrameLayout {

    /** Akzentfarben in der Reihenfolge von {@link Skill.Branch}. */
    static final int[] ACCENTS = {0xFFE0664F, 0xFF7CC46A, 0xFF5AB4E0};

    private final SkillTreeLayout layout;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float density;
    private final Path[] branchIcons = new Path[ACCENTS.length];
    private final String[] headings = new String[ACCENTS.length];
    private final boolean[] learned = new boolean[Skill.values().length];
    private final Map<Skill, SkillNodeView> nodes = new HashMap<>();

    SkillTreeView(Context context, SkillTreeLayout layout, Player player) {
        super(context);
        this.layout = layout;
        this.density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        for (Skill.Branch b : Skill.Branch.values()) {
            branchIcons[b.ordinal()] = SkillIcons.parse(SkillIcons.path(b));
            headings[b.ordinal()] = b.title + "  " + SkillTreeText.spent(player, b) + "/"
                    + SkillTreeText.size(b);
        }
        for (Skill s : Skill.values()) {
            learned[s.ordinal()] = player.hasSkill(s);
            SkillNodeView node = new SkillNodeView(context, s, SkillTreeText.state(player, s),
                    SkillTreeText.status(player, s), ACCENTS[s.branch.ordinal()]);
            node.setContentDescription(SkillTreeText.contentDescription(player, s));
            SkillTreeLayout.Box box = layout.nodes.get(s);
            LayoutParams lp = new LayoutParams(px(box.width), px(box.height));
            lp.leftMargin = px(box.x);
            lp.topMargin = px(box.y);
            addView(node, lp);
            nodes.put(s, node);
        }
    }

    SkillNodeView node(Skill s) {
        return nodes.get(s);
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (int c = 0; c < layout.columns.length; c++) {
            drawColumn(canvas, c);
        }
        // Gelernte Linien zuletzt, damit sie obenauf leuchten.
        for (int pass = 0; pass < 2; pass++) {
            for (Skill s : Skill.values()) {
                Skill before = s.prerequisite();
                if (before != null && learned[s.ordinal()] == (pass == 1)) {
                    drawLink(canvas, before, s);
                }
            }
        }
    }

    private void drawColumn(Canvas canvas, int c) {
        SkillTreeLayout.Box box = layout.columns[c];
        rect.set(px(box.x), 0, px(box.x + box.width), px(box.height));
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(UiStyle.PANEL);
        canvas.drawRoundRect(rect, px(10), px(10), paint);
        paint.setColor(ACCENTS[c]);
        canvas.drawRect(px(box.x + 10), 0, px(box.x + box.width - 10), px(3), paint);

        paint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        paint.setTextSize(px(15));
        paint.setTextAlign(Paint.Align.LEFT);
        float icon = px(20);
        float width = icon + px(6) + paint.measureText(headings[c]);
        float left = px(box.centerX()) - width / 2f;
        canvas.drawText(headings[c], left + icon + px(6), px(22), paint);
        SkillIcons.draw(canvas, branchIcons[c], left, px(7), icon, ACCENTS[c], paint);
    }

    private void drawLink(Canvas canvas, Skill from, Skill to) {
        SkillTreeLayout.Box a = layout.nodes.get(from);
        SkillTreeLayout.Box b = layout.nodes.get(to);
        boolean lit = learned[to.ordinal()];
        boolean ready = learned[from.ordinal()];
        float mid = px((a.bottom() + b.y) / 2f);
        path.reset();
        path.moveTo(px(a.centerX()), px(a.bottom()));
        path.lineTo(px(a.centerX()), mid);
        path.lineTo(px(b.centerX()), mid);
        path.lineTo(px(b.centerX()), px(b.y));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(px(lit ? 3.5f : 1.5f));
        paint.setColor(lit ? UiStyle.GOLD : ready ? UiStyle.TEXT_MUTED : UiStyle.BORDER_DIM);
        paint.setPathEffect(lit || ready ? null
                : new DashPathEffect(new float[]{px(4), px(3)}, 0));
        canvas.drawPath(path, paint);
        paint.setPathEffect(null);
    }
}
