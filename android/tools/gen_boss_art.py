#!/usr/bin/env python3
"""Erzeugt die Pixelgrafiken der Bosse und der Bosstruhe in src/resources.

Aufruf (aus dem Repo): python3 android/tools/gen_boss_art.py
Je Boss vier Bilder zu 64x64: zwei zum Stehen/Gehen, zwei zum Angreifen.
"""
import os

from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'resources')
SIZE = 64
LINE = (24, 16, 20, 255)


def rect(d, x0, y0, x1, y1, color):
    d.rectangle([x0, y0, x1, y1], fill=color)


def poly(d, points, color):
    d.polygon(points, fill=color)


def outline(img):
    """Dunkler Rand um die Figur, wie bei den übrigen Sprites."""
    alpha = img.split()[3].load()
    out = img.copy()
    px = out.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if alpha[x, y] == 0 and any(
                    0 <= x + a < w and 0 <= y + b < h and alpha[x + a, y + b] > 0
                    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = LINE
    return out


def jailer(d, bob, attack):
    skin, skin_s = (196, 140, 112, 255), (150, 98, 80, 255)
    iron, iron_h = (92, 96, 108, 255), (150, 156, 170, 255)
    leather, hood = (104, 66, 40, 255), (52, 40, 48, 255)
    y = bob
    rect(d, 20, 50, 28, 61, hood)
    rect(d, 36, 50, 44, 61, hood)
    rect(d, 18, 59, 29, 62, iron)
    rect(d, 35, 59, 46, 62, iron)
    poly(d, [(16, 24 + y), (48, 24 + y), (44, 52), (20, 52)], skin)
    rect(d, 22, 36 + y, 42, 53, leather)
    rect(d, 20, 42 + y, 44, 45 + y, iron)
    for x in (23, 29, 35, 41):
        rect(d, x, 43 + y, x + 1, 44 + y, iron_h)
    poly(d, [(18, 24 + y), (26, 24 + y), (40, 40 + y), (34, 42 + y)], leather)
    rect(d, 23, 8 + y, 41, 25 + y, hood)
    poly(d, [(23, 8 + y), (32, 2 + y), (41, 8 + y)], hood)
    rect(d, 26, 15 + y, 38, 23 + y, skin_s)
    rect(d, 28, 16 + y, 30, 17 + y, (255, 90, 40, 255))
    rect(d, 34, 16 + y, 36, 17 + y, (255, 90, 40, 255))
    rect(d, 28, 21 + y, 36, 21 + y, LINE)
    for x0 in (8, 46):
        rect(d, x0, 23 + y, x0 + 10, 30 + y, iron)
        rect(d, x0 + 2, 23 + y, x0 + 8, 24 + y, iron_h)
    lift = -14 if attack else 0
    rect(d, 8, 30 + y, 15, 43 + y, skin)
    rect(d, 49, 30 + y + lift, 56, 43 + y + lift, skin)
    rect(d, 7, 43 + y, 16, 48 + y, skin_s)
    rect(d, 48, 43 + y + lift, 57, 48 + y + lift, skin_s)
    # Kette mit Eisenkugel
    hx, hy = 52, 49 + y + lift
    links = [(hx, hy), (hx + 2, hy + 4), (hx + 3, hy + 8)]
    if attack:
        links = [(hx, hy), (hx + 4, hy + 4), (hx + 5, hy + 9)]
    for i, (x, yy) in enumerate(links):
        rect(d, x, yy, x + 2, yy + 3, iron_h if i % 2 == 0 else iron)
    bx, by = links[-1][0] - 3, links[-1][1] + 3
    d.ellipse([bx, by, bx + 9, by + 9], fill=iron)
    rect(d, bx + 2, by + 2, bx + 3, by + 3, iron_h)
    # Schlüsselbund
    d.ellipse([22, 46 + y, 27, 51 + y], outline=(230, 190, 70, 255))
    rect(d, 24, 51 + y, 25, 56 + y, (230, 190, 70, 255))


def queen(d, bob, attack):
    bone, bone_s = (226, 218, 196, 255), (164, 154, 134, 255)
    robe, robe_h = (74, 36, 96, 255), (128, 70, 156, 255)
    gold, glow = (236, 196, 72, 255), (110, 240, 170, 255)
    y = bob
    poly(d, [(24, 30 + y), (40, 30 + y), (52, 62), (12, 62)], robe)
    for x in (18, 27, 36, 45):
        poly(d, [(x, 62), (x + 3, 55), (x + 6, 62)], (0, 0, 0, 0))
    poly(d, [(29, 36 + y), (35, 36 + y), (40, 60), (24, 60)], robe_h)
    rect(d, 24, 26 + y, 40, 40 + y, robe)
    for r in (29, 32, 35):
        rect(d, 27, r + y, 37, r + y, bone)
    rect(d, 31, 27 + y, 32, 40 + y, bone_s)
    poly(d, [(14, 24 + y), (26, 26 + y), (24, 33 + y)], robe_h)
    poly(d, [(50, 24 + y), (38, 26 + y), (40, 33 + y)], robe_h)
    d.ellipse([23, 9 + y, 41, 26 + y], fill=bone)
    rect(d, 27, 22 + y, 37, 27 + y, bone)
    rect(d, 26, 16 + y, 30, 20 + y, LINE)
    rect(d, 34, 16 + y, 38, 20 + y, LINE)
    rect(d, 27, 17 + y, 28, 18 + y, glow)
    rect(d, 36, 17 + y, 37, 18 + y, glow)
    for x in (28, 31, 34):
        rect(d, x, 25 + y, x, 27 + y, LINE)
    rect(d, 23, 9 + y, 41, 12 + y, gold)
    for x in (23, 31, 39):
        poly(d, [(x, 9 + y), (x + 1, 2 + y), (x + 2, 9 + y)], gold)
    rect(d, 31, 9 + y, 33, 11 + y, (220, 60, 80, 255))
    lift = -12 if attack else 0
    d.line([(24, 30 + y), (13, 37 + y + lift)], fill=bone, width=3)
    rect(d, 11, 36 + y + lift, 14, 40 + y + lift, bone_s)
    d.line([(40, 30 + y), (50, 38 + y)], fill=bone, width=3)
    rect(d, 51, 14 + y, 53, 58, (96, 70, 44, 255))
    d.ellipse([47, 7 + y, 57, 17 + y], fill=bone)
    rect(d, 49, 11 + y, 50, 12 + y, LINE)
    rect(d, 54, 11 + y, 55, 12 + y, LINE)
    if attack:
        for gx, gy in ((10, 24), (6, 32), (18, 20), (52, 3), (58, 20), (45, 5)):
            rect(d, gx, gy + y, gx + 2, gy + 2 + y, glow)


def guardian(d, bob, attack):
    steel, steel_d, steel_h = (86, 98, 122, 255), (48, 54, 74, 255), (158, 174, 200, 255)
    cape, ember = (132, 30, 36, 255), (255, 120, 40, 255)
    y = bob
    poly(d, [(18, 22 + y), (46, 22 + y), (56, 58), (8, 58)], cape)
    rect(d, 21, 46, 29, 61, steel_d)
    rect(d, 35, 46, 43, 61, steel_d)
    rect(d, 19, 58, 30, 62, steel)
    rect(d, 34, 58, 45, 62, steel)
    poly(d, [(19, 24 + y), (45, 24 + y), (40, 48 + y), (24, 48 + y)], steel)
    rect(d, 24, 46 + y, 40, 50 + y, steel_d)
    rect(d, 30, 30 + y, 34, 38 + y, ember)
    rect(d, 31, 27 + y, 33, 41 + y, ember)
    rect(d, 21, 26 + y, 23, 36 + y, steel_h)
    rect(d, 24, 8 + y, 40, 24 + y, steel)
    rect(d, 26, 8 + y, 29, 22 + y, steel_h)
    rect(d, 26, 15 + y, 38, 17 + y, LINE)
    rect(d, 28, 16 + y, 30, 16 + y, ember)
    rect(d, 34, 16 + y, 36, 16 + y, ember)
    poly(d, [(24, 10 + y), (14, 1 + y), (20, 14 + y)], steel_h)
    poly(d, [(40, 10 + y), (50, 1 + y), (44, 14 + y)], steel_h)
    for x0 in (10, 42):
        d.ellipse([x0, 20 + y, x0 + 12, 32 + y], fill=steel_d)
        rect(d, x0 + 3, 22 + y, x0 + 8, 23 + y, steel_h)
    rect(d, 11, 30 + y, 17, 44 + y, steel)
    rect(d, 47, 30 + y, 53, 42 + y, steel)
    # Turmschild links, Großschwert rechts
    poly(d, [(3, 32 + y), (19, 32 + y), (19, 48 + y), (11, 56 + y), (3, 48 + y)], steel_d)
    rect(d, 10, 35 + y, 12, 50 + y, ember)
    rect(d, 6, 39 + y, 16, 41 + y, ember)
    if attack:
        poly(d, [(49, 40 + y), (60, 2), (63, 4), (55, 42 + y)], steel_h)
        d.line([(46, 37 + y), (60, 44 + y)], fill=(230, 190, 70, 255), width=3)
    else:
        rect(d, 53, 40 + y, 57, 61, steel_h)
        rect(d, 55, 40 + y, 55, 59, steel)
        rect(d, 49, 38 + y, 61, 40 + y, (230, 190, 70, 255))
        rect(d, 54, 32 + y, 56, 38 + y, (96, 70, 44, 255))


def sheet(draw, name):
    frames = Image.new('RGBA', (SIZE * 4, SIZE), (0, 0, 0, 0))
    for i, (bob, attack) in enumerate(((0, False), (1, False), (-1, True), (1, True))):
        frame = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
        draw(ImageDraw.Draw(frame), bob, attack)
        frames.paste(outline(frame), (i * SIZE, 0))
    frames.save(os.path.join(OUT, name))


def chest():
    """Zwei Bilder zu 32x32: verschlossen mit Siegel, geöffnet."""
    wood, wood_d = (110, 36, 48, 255), (70, 20, 32, 255)
    gold, gold_h = (222, 170, 52, 255), (255, 226, 128, 255)
    img = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    for i in range(2):
        frame = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(frame)
        rect(d, 4, 17, 27, 28, wood)
        rect(d, 4, 26, 27, 28, wood_d)
        if i == 0:
            rect(d, 4, 10, 27, 16, wood)
            rect(d, 6, 8, 25, 10, wood)
            rect(d, 4, 16, 27, 17, gold)
            rect(d, 13, 14, 18, 21, gold_h)
            rect(d, 15, 17, 16, 19, LINE)
        else:
            rect(d, 4, 4, 27, 10, wood_d)
            rect(d, 4, 4, 27, 5, gold)
            rect(d, 6, 13, 25, 18, (40, 16, 20, 255))
            for x, y in ((8, 16), (12, 14), (17, 15), (21, 16), (15, 17)):
                rect(d, x, y, x + 3, y + 2, gold_h)
        for x in (4, 9, 22, 26):
            rect(d, x, 8 if i == 0 and 6 <= x <= 25 else 17, x + 1, 28, gold)
        img.paste(outline(frame), (i * 32, 0))
    img.save(os.path.join(OUT, 'boss-chest.png'))


if __name__ == '__main__':
    sheet(jailer, 'boss-jailer.png')
    sheet(queen, 'boss-queen.png')
    sheet(guardian, 'boss-guardian.png')
    chest()
