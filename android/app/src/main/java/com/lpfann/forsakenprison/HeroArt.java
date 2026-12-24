package com.lpfann.forsakenprison;

import android.graphics.LightingColorFilter;
import android.graphics.Paint;

/** Gemeinsame Zeichenmittel der Helden-Ebenen (Spielfeld und Ausrüstungsfigur). */
final class HeroArt {

    private HeroArt() {
    }

    static String asset(HeroLayers.Layer layer, boolean attack) {
        return "hero/" + layer.file + (attack ? "-attack.png" : "-walk.png");
    }

    /** Färbt die Graustufen-Ebene in der Farbe der Rüstungsstufe. */
    static Paint tintPaint(int tier) {
        Paint p = new Paint();
        p.setFilterBitmap(false);
        p.setAntiAlias(false);
        p.setDither(false);
        p.setColorFilter(new LightingColorFilter(
                ArmorVisual.highlightColor(tier) & 0x00FFFFFF, 0));
        return p;
    }
}
