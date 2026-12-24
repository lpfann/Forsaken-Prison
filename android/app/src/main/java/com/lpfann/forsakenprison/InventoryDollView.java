package com.lpfann.forsakenprison;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Zeichnet den Spieler als Paper-Doll auf einem dunklen Podest mit
 * Rüstungs-Tönung (ArmorVisual). Der Sprite ist bereits auf den sichtbaren
 * Frame-0-Inhalt zugeschnitten und wird ohne Filter (nearest neighbour)
 * scharf skaliert.
 */
final class InventoryDollView extends View {

    private static final int COLOR_BACKDROP_TOP = UiStyle.SURFACE;
    private static final int COLOR_BACKDROP_BOTTOM = UiStyle.SCREEN_BG;
    private static final int COLOR_GOLD = UiStyle.BORDER;
    private static final int COLOR_GOLD_BRIGHT = UiStyle.GOLD;
    private static final int COLOR_PEDESTAL = UiStyle.BORDER_DIM;

    private Bitmap sprite;
    private int tier = ArmorVisual.TIER_NONE;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spritePaint = new Paint();
    private final Paint tintPaint = new Paint();
    private final RectF rect = new RectF();
    private final Rect src = new Rect();
    private final RectF dst = new RectF();

    InventoryDollView(Context context) {
        super(context);
        spritePaint.setFilterBitmap(false);
        spritePaint.setAntiAlias(false);
        spritePaint.setDither(false);
        tintPaint.setFilterBitmap(false);
        tintPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        strokePaint.setStyle(Paint.Style.STROKE);
    }

    void setSprite(Bitmap sprite) {
        this.sprite = sprite;
        invalidate();
    }

    void setDollTier(int tier) {
        this.tier = Math.max(ArmorVisual.TIER_NONE, Math.min(ArmorVisual.MAX_TIER, tier));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float radius = dp(10f);
        rect.set(0, 0, w, h);

        // Dunkler, warmer Backdrop mit Vignette.
        fillPaint.setShader(new android.graphics.LinearGradient(0, 0, 0, h,
                COLOR_BACKDROP_TOP, COLOR_BACKDROP_BOTTOM, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, fillPaint);
        fillPaint.setShader(new RadialGradient(w / 2f, h * 0.46f,
                Math.max(w, h) * 0.72f,
                new int[]{0x664C3822, 0x221C140D, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, fillPaint);
        fillPaint.setShader(null);

        // Goldene Einfassung.
        strokePaint.setStrokeWidth(Math.max(1f, dp(1.2f)));
        strokePaint.setColor(COLOR_GOLD);
        canvas.drawRoundRect(rect.left + strokePaint.getStrokeWidth() / 2f,
                rect.top + strokePaint.getStrokeWidth() / 2f,
                rect.right - strokePaint.getStrokeWidth() / 2f,
                rect.bottom - strokePaint.getStrokeWidth() / 2f,
                radius, radius, strokePaint);

        // Podest + Kontaktschatten.
        float pedestalH = Math.max(dp(8f), h * 0.13f);
        float pedestalW = w * 0.72f;
        float cx = w / 2f;
        float pedestalCenterY = h - pedestalH * 0.72f;
        fillPaint.setColor(0x88000000);
        rect.set(cx - pedestalW * 0.46f, pedestalCenterY - pedestalH * 0.35f,
                cx + pedestalW * 0.46f, pedestalCenterY + pedestalH * 0.32f);
        canvas.drawOval(rect, fillPaint);
        fillPaint.setShader(new RadialGradient(cx, pedestalCenterY,
                pedestalW * 0.55f,
                new int[]{0xFF4A3622, COLOR_PEDESTAL, 0xFF1B130C},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        rect.set(cx - pedestalW / 2f, pedestalCenterY - pedestalH / 2f,
                cx + pedestalW / 2f, pedestalCenterY + pedestalH / 2f);
        canvas.drawOval(rect, fillPaint);
        fillPaint.setShader(null);
        strokePaint.setStrokeWidth(Math.max(1f, dp(1.2f)));
        strokePaint.setColor(COLOR_GOLD_BRIGHT);
        canvas.drawOval(rect, strokePaint);

        if (tier != ArmorVisual.TIER_NONE) {
            int glow = ArmorVisual.midColor(tier);
            fillPaint.setColor((glow & 0x00FFFFFF) | 0x44000000);
            float glowW = w * 0.46f;
            rect.set(cx - glowW / 2f, h * 0.12f, cx + glowW / 2f, pedestalCenterY);
            canvas.drawOval(rect, fillPaint);
        }

        if (sprite == null || sprite.isRecycled() || sprite.getWidth() <= 0
                || sprite.getHeight() <= 0) {
            return;
        }

        float padTop = dp(2f);
        float padBottom = pedestalH * 0.55f + dp(1f);
        float availableH = Math.max(1f, h - padTop - padBottom);
        float aspect = sprite.getWidth() / (float) sprite.getHeight();
        float drawH = availableH;
        float drawW = drawH * aspect;
        float maxW = w - dp(8f);
        if (drawW > maxW) {
            drawW = maxW;
            drawH = drawW / aspect;
        }
        float left = cx - drawW / 2f;
        float top = h - padBottom - drawH;
        src.set(0, 0, sprite.getWidth(), sprite.getHeight());
        dst.set(left, top, left + drawW, top + drawH);

        int save = canvas.saveLayer(dst, null);
        spritePaint.setAlpha(255);
        canvas.drawBitmap(sprite, src, dst, spritePaint);
        if (tier != ArmorVisual.TIER_NONE) {
            // Rüstungs-Tönung nur auf den undurchsichtigen Sprite-Pixeln.
            int tint = ArmorVisual.highlightColor(tier);
            tintPaint.setColor((tint & 0x00FFFFFF) | 0x66000000);
            canvas.drawRect(dst, tintPaint);
        }
        canvas.restoreToCount(save);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
