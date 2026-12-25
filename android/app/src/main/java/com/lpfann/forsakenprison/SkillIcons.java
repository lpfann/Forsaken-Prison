package com.lpfann.forsakenprison;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import Spiel.model.Skill;

/**
 * Selbst gezeichnete Symbole in einem 24er-Raster. Befehle wie bei SVG:
 * {@code M x y}, {@code L x y}, {@code Q cx cy x y}, {@code Z} und zusätzlich
 * {@code O cx cy r} für einen Kreis.
 */
final class SkillIcons {

    private SkillIcons() {
    }

    static String path(Skill.Branch branch) {
        switch (branch) {
            case KAEMPFER:
                return "M5 4 L19 18 M19 4 L5 18 M14 19 L19 14 M10 19 L5 14";
            case JAEGER:
                return "M6 3 Q19 12 6 21 L6 3 M3 12 L21 12 M18 9 L21 12 L18 15";
            default:
                return "M12 3 L20 6 L19 14 Q17 19 12 21 Q7 19 5 14 L4 6 Z";
        }
    }

    static String path(Skill skill) {
        switch (skill) {
            case KRAFT: // Faust
                return "M6 11 L6 7 L10 7 L10 5 L14 5 L14 7 L18 7 L18 15 L15 20 L9 20 L6 15 Z "
                        + "M10 7 L10 12 M14 7 L14 12 M6 12 L13 12";
            case SCHWERE_HIEBE: // Hammer
                return "M4 7 L13 3 L17 9 L8 13 Z M12 11 L19 21";
            case PRAEZISION: // Zielkreis
                return "O12 12 8 O12 12 3 M12 1 L12 6 M12 18 L12 23 M1 12 L6 12 M18 12 L23 12";
            case WIRBELSCHLAG: // Wirbel
                return "M12 12 Q16 12 15 15 Q12 19 8 15 Q5 9 11 6 Q19 4 20 13 Q19 22 9 21 "
                        + "M9 21 L13 18 M9 21 L12 23";
            case BLUTRAUSCH: // Tropfen
                return "M12 3 Q19 12 19 15 Q19 21 12 21 Q5 21 5 15 Q5 12 12 3 Z M9 15 L15 15 "
                        + "M12 12 L12 18";
            case HINRICHTEN: // Schädel
                return "M5 11 Q5 3 12 3 Q19 3 19 11 L19 15 L16 16 L16 21 L8 21 L8 16 L5 15 Z "
                        + "O9 11 2 O15 11 2 M12 17 L12 21";
            case BERSERKER: // Krone
                return "M4 19 L3 7 L8 12 L12 4 L16 12 L21 7 L20 19 Z M4 22 L20 22";
            case SCHARFSCHUETZE: // Pfeil
                return "M4 20 L19 5 M11 5 L19 5 L19 13 M4 20 L4 15 M4 20 L9 20";
            case DURCHSCHLAG: // Pfeil durch Schild
                return "M2 12 L22 12 M18 8 L22 12 L18 16 M9 4 L9 9 M9 15 L9 20 M13 4 L13 9 "
                        + "M13 15 L13 20 M9 4 L13 4 M9 20 L13 20";
            case ABPRALLER: // Zickzack
                return "M3 4 L12 19 L20 6 M14 7 L20 6 L20 12 M2 21 L22 21";
            case FAECHERSCHUSS: // Fächer
                return "M12 21 L12 3 M12 21 L4 6 M12 21 L20 6 M9 6 L12 3 L15 6 M4 11 L4 6 L9 7 "
                        + "M15 7 L20 6 L20 11";
            case FLINKE_FUESSE: // Stiefel mit Tempostrichen
                return "M11 4 L17 4 L17 14 L22 17 L22 20 L11 20 Z M2 8 L8 8 M3 12 L8 12 M2 16 L8 16";
            case JAEGERAUGE: // Auge
                return "M2 12 Q12 2 22 12 Q12 22 2 12 Z O12 12 3";
            case PFEILHAGEL: // Regen aus Pfeilen
                return "M6 3 L6 17 M3 14 L6 17 L9 14 M12 7 L12 21 M9 18 L12 21 L15 18 M18 3 L18 17 "
                        + "M15 14 L18 17 L21 14";
            case SPARSAM: // Kristall
                return "M12 2 L19 9 L12 22 L5 9 Z M5 9 L19 9 M9 9 L12 22 L15 9";
            case ZAEHIGKEIT: // Herz
                return "M12 21 Q3 14 3 8 Q4 3 9 4 Q11 5 12 7 Q13 5 15 4 Q20 3 21 8 Q21 14 12 21 Z";
            case DICKE_HAUT: // Brustpanzer
                return "M5 4 L9 3 Q12 7 15 3 L19 4 L21 10 L18 11 L17 21 L7 21 L6 11 L3 10 Z";
            case DORNEN: // Stachelkranz
                return "M12 1 L14 8 L20 4 L16 10 L23 12 L16 14 L20 20 L14 16 L12 23 L10 16 L4 20 "
                        + "L8 14 L1 12 L8 10 L4 4 L10 8 Z";
            case MEDITATION: // Sitzende Gestalt
                return "O12 6 3 M12 10 L12 16 M12 11 L6 15 M12 11 L18 15 M3 20 Q12 13 21 20 Z";
            case BARRIERE: // Schild mit Stern
                return "M12 2 L20 5 L19 14 Q17 19 12 22 Q7 19 5 14 L4 5 Z M12 7 L12 15 M8 11 L16 11";
            case ALCHEMIE: // Kolben
                return "M9 3 L15 3 M10 3 L10 9 L4 19 Q4 21 6 21 L18 21 Q20 21 20 19 L14 9 L14 3 "
                        + "M7 15 L17 15";
            case VERGELTUNG: // Blitz
                return "M14 2 L5 14 L11 14 L9 22 L19 9 L13 9 Z";
            default:
                throw new IllegalStateException("Kein Symbol für " + skill);
        }
    }

    static Path parse(String commands) {
        Path path = new Path();
        String[] parts = commands.replaceAll("([MLQZO])", " $1 ").trim().split("\\s+");
        int i = 0;
        while (i < parts.length) {
            char c = parts[i++].charAt(0);
            if (c == 'M') {
                path.moveTo(f(parts[i++]), f(parts[i++]));
            } else if (c == 'L') {
                path.lineTo(f(parts[i++]), f(parts[i++]));
            } else if (c == 'Q') {
                path.quadTo(f(parts[i++]), f(parts[i++]), f(parts[i++]), f(parts[i++]));
            } else if (c == 'O') {
                path.addCircle(f(parts[i++]), f(parts[i++]), f(parts[i++]), Path.Direction.CW);
            } else {
                path.close();
            }
        }
        return path;
    }

    private static float f(String s) {
        return Float.parseFloat(s);
    }

    /** Zeichnet das Symbol in ein Quadrat der Kantenlänge {@code size}. */
    static void draw(Canvas canvas, Path path, float left, float top, float size, int color,
                     Paint paint) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setPathEffect(null);
        paint.setColor(color);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.save();
        canvas.translate(left, top);
        canvas.scale(size / 24f, size / 24f);
        canvas.drawPath(path, paint);
        canvas.restore();
    }
}
