#!/usr/bin/env python3
"""Rüstungs-Ebenen des Helden aus seinen eigenen Sprite-Pixeln erzeugen.

Jede Ebene hat exakt das Raster der Grundsheets (64x64 je Bild) und wird im Spiel
ohne Versatz darübergelegt; eingefärbt wird zur Laufzeit (Multiply). So sitzt
jedes Teil in jedem Lauf- und Angriffsbild auf dem richtigen Körperteil und das
Gesicht bleibt frei.

  python3 gen_hero_armor.py                      # Ebenen nach assets/hero/
  python3 gen_hero_armor.py --contact /tmp/x.png # zusätzlich Kontaktbogen
"""
import argparse
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', '..', 'src', 'resources')
OUT = os.path.join(HERE, '..', 'app', 'src', 'main', 'assets', 'hero')
SHEETS = {'walk': 'new-player.png', 'attack': 'new-player-attack.png'}
SLOTS = ['shoes', 'body', 'gloves', 'helmet', 'shield']
UP, LEFT, DOWN, RIGHT = range(4)

# Muss zu HeroLayers.drawOrder passen (HeroLayersTest prüft das).
ORDER = {
    'UP': ['shield', 'base', 'shoes', 'body', 'gloves', 'helmet'],
    'LEFT': ['base', 'shoes', 'body', 'gloves', 'helmet', 'shield'],
    'DOWN': ['base', 'shoes', 'body', 'gloves', 'helmet', 'shield'],
    'RIGHT': ['base', 'shoes', 'body', 'gloves', 'helmet', 'shield'],
}
# Wie ArmorVisual.HIGHLIGHT_COLORS (Leder, Eisen, Stahl, Gold).
TIERS = [(0xD6, 0xA4, 0x5C), (0x9F, 0xB6, 0xCC), (0xE8, 0xF1, 0xFA), (0xFF, 0xE5, 0x8A)]
# Schildmitte relativ zu Hutmitte/-oberkante, je Richtung.
SHIELD_AT = {UP: (-13, 29), LEFT: (-9, 31), DOWN: (13, 30), RIGHT: (9, 31)}


def lum(p):
    return (p[0] * 30 + p[1] * 59 + p[2] * 11) // 100


def skin(p):
    r, g, b = p[:3]
    return r > 170 and g > 105 and b > 80 and r - b > 40 and r - g > 25


def anchor(frame):
    """Oberkante und Mitte des Huts."""
    px = frame.load()
    for y in range(64):
        xs = [x for x in range(64) if px[x, y][3] > 128]
        if len(xs) >= 6:
            top = y
            break
    xs = [x for y in range(top, top + 9) for x in range(12, 52) if px[x, y][3] > 128]
    return top, (min(xs) + max(xs) + 1) // 2


def slot_of(p, dx, rel, direction):
    """Körperteil eines Pixels; None = bleibt wie im Grundbild."""
    if p[3] < 128 or lum(p) < 40:
        return None
    hat_end = 18 if direction == UP else 13
    if rel <= hat_end:
        return None if skin(p) or abs(dx) > 17 else 'helmet'
    center = 8 if direction in (UP, DOWN) else 6
    if skin(p):
        return 'gloves' if 25 <= rel <= 37 else None
    if 26 <= rel <= 34 and center < abs(dx) <= 17:
        return 'gloves'
    if 19 <= rel <= 34 and abs(dx) <= 16:
        return 'body'
    if rel >= 38 and abs(dx) <= 16:
        return 'shoes'
    return None


def shield_art():
    """Schild als Graustufen mit dunklem Rand, 13x16."""
    src = Image.open(os.path.join(RES, 'shield.png')).convert('RGBA')
    src = src.crop(src.getbbox()).resize((11, 14), Image.NEAREST)
    art = Image.new('RGBA', (13, 16), (0, 0, 0, 0))
    a, s = art.load(), src.load()
    for y in range(14):
        for x in range(11):
            if s[x, y][3] > 128:
                v = min(255, lum(s[x, y]) + 90)
                a[x + 1, y + 1] = (v, v, v, 255)
    edge = [(x, y) for y in range(16) for x in range(13)
            if a[x, y][3] == 0 and any(
                0 <= x + i < 13 and 0 <= y + j < 16 and a[x + i, y + j][3] and a[x + i, y + j][0] > 30
                for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for x, y in edge:
        a[x, y] = (24, 18, 14, 255)
    return art


def layers(sheet):
    base = Image.open(os.path.join(RES, sheet)).convert('RGBA')
    out = {s: Image.new('RGBA', base.size, (0, 0, 0, 0)) for s in SLOTS}
    shield = shield_art()
    for row in range(4):
        for col in range(base.width // 64):
            ox, oy = col * 64, row * 64
            frame = base.crop((ox, oy, ox + 64, oy + 64))
            top, cx = anchor(frame)
            px = frame.load()
            for y in range(64):
                for x in range(64):
                    slot = slot_of(px[x, y], x - cx, y - top, row)
                    if slot:
                        # Hände sind Haut: heller Ton, damit die Farbe trägt.
                        v = min(255, lum(px[x, y]) * 13 // 10 + 35)
                        out[slot].putpixel((ox + x, oy + y), (v, v, v, 255))
            dx, dy = SHIELD_AT[row]
            out['shield'].alpha_composite(shield, (ox + cx + dx - 6, oy + top + dy - 8))
    return base, out


def tint(img, rgb):
    bands = img.split()
    mul = [bands[i].point(lambda v, c=rgb[i]: v * c // 255) for i in range(3)]
    return Image.merge('RGBA', mul + [bands[3]])


def contact(path, made):
    """Zeilen: ohne Rüstung, vier Stufen; Spalten: Richtungen x Lauf/Angriff."""
    shots = [('walk', 0), ('walk', 3), ('attack', 3), ('attack', 5)]
    cw, ch, z = 64, 64, 3
    sheet = Image.new('RGBA', (cw * len(shots) * 4, ch * 5), (58, 66, 62, 255))
    for t in range(5):
        for d, name in enumerate(['UP', 'LEFT', 'DOWN', 'RIGHT']):
            for i, (kind, col) in enumerate(shots):
                base, lay = made[kind]
                box = (col * 64, d * 64, col * 64 + 64, d * 64 + 64)
                at = ((d * len(shots) + i) * cw, t * ch)
                for layer in ORDER[name]:
                    if layer == 'base':
                        sheet.alpha_composite(base.crop(box), at)
                    elif t:
                        sheet.alpha_composite(tint(lay[layer].crop(box), TIERS[t - 1]), at)
    sheet.resize((sheet.width * z, sheet.height * z), Image.NEAREST).save(path)
    print('Kontaktbogen:', path)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--contact', help='PNG-Ziel für den Kontaktbogen')
    args = ap.parse_args()
    os.makedirs(OUT, exist_ok=True)
    made = {}
    for kind, sheet in SHEETS.items():
        base, out = layers(sheet)
        made[kind] = (base, out)
        for slot, img in out.items():
            img.save(os.path.join(OUT, '%s-%s.png' % (slot, kind)), optimize=True)
    if args.contact:
        contact(args.contact, made)


if __name__ == '__main__':
    main()
