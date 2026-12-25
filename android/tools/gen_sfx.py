#!/usr/bin/env python3
"""Synthetisiert die Soundeffekte nach android/app/src/main/assets/sfx.

Aufruf (aus dem Repo): python3 android/tools/gen_sfx.py
Nur prüfen (Spitzenpegel unter -6 dBFS): python3 android/tools/gen_sfx.py --check
Nur Standardbibliothek; die Ausgabe ist reproduzierbar.
"""
import array
import math
import os
import random
import sys
import wave
import zlib

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                   '..', 'app', 'src', 'main', 'assets', 'sfx')
RATE = 22050
PEAK = 10 ** (-8 / 20)    # Zielpegel
LIMIT = 10 ** (-6 / 20)   # Obergrenze der Prüfung


def env(t, dur, attack, decay):
    """Weicher Einsatz, exponentielles Abklingen, ausgeblendetes Ende."""
    a = 0.5 - 0.5 * math.cos(math.pi * min(1.0, t / attack))
    r = min(1.0, max(0.0, dur - t) / min(0.03, dur / 3))
    return a * r * math.exp(-t / decay)


def tone(freq, dur, amp=1.0, attack=0.006, decay=0.1, end=None, at=0.0, vib=0.0):
    """Sinuston, optional von freq nach end gleitend."""
    out = [0.0] * int(at * RATE)
    phase = 0.0
    for i in range(int(dur * RATE)):
        t = i / RATE
        f = freq if end is None else freq * (end / freq) ** (t / dur)
        phase += 2 * math.pi * f * (1 + vib * math.sin(2 * math.pi * 7 * t)) / RATE
        out.append(amp * env(t, dur, attack, decay) * math.sin(phase))
    return out


def noise(rng, dur, amp=1.0, low=2000, high=100, attack=0.006, decay=0.05,
          end=None, at=0.0):
    """Bandbegrenztes Rauschen; die obere Grenze kann von low nach end gleiten."""
    out = [0.0] * int(at * RATE)
    a = b = slow = 0.0
    hk = 1 - math.exp(-2 * math.pi * high / RATE)
    for i in range(int(dur * RATE)):
        t = i / RATE
        cut = low if end is None else low * (end / low) ** (t / dur)
        k = 1 - math.exp(-2 * math.pi * cut / RATE)
        a += k * (rng.uniform(-1, 1) - a)
        b += k * (a - b)
        slow += hk * (b - slow)
        out.append(amp * env(t, dur, attack, decay) * (b - slow) * 2.5)
    return out


def mix(*parts):
    out = [0.0] * max(len(p) for p in parts)
    for p in parts:
        for i, v in enumerate(p):
            out[i] += v
    return out


def later(seconds, signal, gain=1.0):
    return [0.0] * int(seconds * RATE) + [v * gain for v in signal]


def chord(freqs, step_s, dur, decay):
    """Glockige Töne nacheinander."""
    return mix(*[mix(tone(f, dur, 1.0, decay=decay, at=i * step_s),
                     tone(f * 2.01, dur, 0.2, decay=decay / 2, at=i * step_s))
                 for i, f in enumerate(freqs)])


def step(biome, r):
    p = r.uniform(0.85, 1.15)
    if biome == 'kerker':
        return mix(noise(r, 0.09, 1, 900 * p, 80, decay=0.022),
                   tone(95 * p, 0.09, 0.5, decay=0.025))
    if biome == 'hoehlen':
        s = mix(noise(r, 0.08, 1, 700 * p, 80, decay=0.022),
                tone(80 * p, 0.08, 0.5, decay=0.025))
        return mix(s, later(0.09, s, 0.25))
    if biome == 'katakomben':
        return mix(noise(r, 0.05, 0.8, 2600 * p, 500, decay=0.014),
                   noise(r, 0.05, 0.6, 2000 * p, 400, decay=0.012, at=r.uniform(0.025, 0.04)))
    if biome == 'hallen':
        return mix(noise(r, 0.16, 1, 2400 * p, 300, attack=0.012, decay=0.045, end=700),
                   tone(380 * p, 0.07, 0.35, decay=0.025, end=620 * p, at=0.03))
    if biome == 'garten':
        return mix(noise(r, 0.13, 1, 3200 * p, 900, attack=0.025, decay=0.04),
                   noise(r, 0.08, 0.5, 600 * p, 100, decay=0.025))
    if biome == 'schmiede':
        return mix(noise(r, 0.08, 1, 1100 * p, 100, decay=0.02),
                   tone(720 * p, 0.17, 0.1, decay=0.045),
                   tone(1130 * p, 0.14, 0.05, decay=0.035))
    return mix(*[noise(r, 0.03, r.uniform(0.5, 1), 4000 * p, 1200, attack=0.004,
                       decay=0.01, at=i * 0.022) for i in range(4)])


def effect(name, r):
    if name == 'swing':
        return noise(r, 0.17, 1, 500, 200, attack=0.05, decay=0.07, end=3200)
    if name == 'hit':
        return mix(noise(r, 0.1, 0.8, 1600, 120, decay=0.025),
                   tone(170, 0.13, 0.8, decay=0.04, end=80))
    if name == 'crit':
        return mix(noise(r, 0.12, 0.8, 2400, 150, decay=0.03),
                   tone(160, 0.15, 0.8, decay=0.05, end=65),
                   tone(880, 0.26, 0.3, decay=0.08, at=0.02),
                   tone(1320, 0.24, 0.18, decay=0.07, at=0.04))
    if name == 'bow_shot':
        return mix(tone(260, 0.16, 0.8, decay=0.04, end=150, vib=0.03),
                   noise(r, 0.17, 0.5, 2800, 700, attack=0.02, decay=0.05, end=900))
    if name == 'bow_hit':
        return mix(noise(r, 0.07, 1, 1300, 200, decay=0.016),
                   tone(240, 0.1, 0.5, decay=0.025, end=180))
    if name == 'bounce':
        return tone(520, 0.14, 1, decay=0.05, end=880)
    if name == 'skill':
        return mix(tone(330, 0.4, 0.6, attack=0.08, decay=0.2, end=660, vib=0.01),
                   tone(495, 0.4, 0.35, attack=0.12, decay=0.2, end=990),
                   noise(r, 0.35, 0.25, 800, 300, attack=0.1, decay=0.15, end=3500))
    if name == 'dodge':
        return noise(r, 0.2, 1, 2200, 250, attack=0.06, decay=0.08, end=500)
    if name == 'hurt':
        return mix(tone(220, 0.2, 1, decay=0.06, end=105),
                   tone(330, 0.16, 0.25, decay=0.05, end=160),
                   noise(r, 0.1, 0.4, 900, 100, decay=0.03))
    if name == 'windup':
        return mix(tone(130, 0.28, 0.9, attack=0.14, decay=0.5, end=210, vib=0.02),
                   noise(r, 0.28, 0.3, 500, 100, attack=0.18, decay=0.4, end=1100))
    if name == 'enemy_death':
        return mix(tone(300, 0.36, 0.7, attack=0.012, decay=0.13, end=70, vib=0.04),
                   noise(r, 0.34, 0.6, 1500, 80, attack=0.02, decay=0.1, end=250))
    if name == 'boss':
        return mix(tone(73.4, 1.25, 1, attack=0.2, decay=0.8, vib=0.008),
                   tone(110, 1.25, 0.6, attack=0.3, decay=0.8),
                   tone(155.6, 1.1, 0.35, attack=0.4, decay=0.7, at=0.1),
                   noise(r, 1.2, 0.35, 250, 40, attack=0.3, decay=0.6))
    if name == 'coin':
        return mix(tone(1568, 0.1, 0.7, attack=0.004, decay=0.035),
                   tone(2093, 0.15, 0.7, attack=0.004, decay=0.05, at=0.055))
    if name == 'pickup':
        return chord([659, 988], 0.08, 0.17, 0.07)
    if name == 'key':
        return chord([1175, 1480, 1760], 0.07, 0.34, 0.13)
    if name == 'chest':
        return mix(noise(r, 0.2, 0.8, 500, 80, attack=0.03, decay=0.08, end=1200),
                   later(0.14, chord([523, 659, 784], 0.06, 0.25, 0.1), 0.45))
    if name == 'door':
        return mix(noise(r, 0.32, 1, 350, 60, attack=0.08, decay=0.2, end=800),
                   tone(90, 0.16, 0.6, decay=0.05, at=0.22))
    if name == 'stairs':
        return mix(*[mix(noise(r, 0.1, 1 - i * 0.18, 900 - i * 140, 80, decay=0.025, at=i * 0.16),
                         tone(120 - i * 14, 0.12, 0.6 - i * 0.1, decay=0.035, at=i * 0.16))
                     for i in range(4)])
    if name == 'level_up':
        return chord([523, 659, 784, 1047], 0.11, 0.45, 0.18)
    if name == 'buy':
        return mix(chord([1319, 1760], 0.09, 0.18, 0.06),
                   noise(r, 0.08, 0.2, 3000, 800, decay=0.02))
    if name == 'tap':
        return mix(tone(620, 0.045, 1, attack=0.004, decay=0.012),
                   noise(r, 0.03, 0.2, 1800, 400, decay=0.008))
    if name == 'low_health':
        return mix(*[tone(f, 0.22, a, attack=0.02, decay=0.08, end=f * 0.75, at=t)
                     for f, a, t in ((110, 1.0, 0.0), (98, 0.7, 0.26))])
    raise ValueError(name)


SINGLE = ['swing', 'hit', 'crit', 'bow_shot', 'bow_hit', 'bounce', 'skill', 'dodge', 'hurt',
          'windup', 'enemy_death', 'boss', 'coin', 'pickup', 'key', 'chest', 'door', 'stairs',
          'level_up', 'buy', 'tap', 'low_health']
BIOMES = ['kerker', 'hoehlen', 'katakomben', 'hallen', 'garten', 'schmiede', 'eisgruft']


def write(name, signal):
    scale = PEAK * 32767 / max(abs(v) for v in signal)
    data = array.array('h', (int(v * scale) for v in signal))
    if sys.byteorder == 'big':
        data.byteswap()
    with wave.open(os.path.join(OUT, name + '.wav'), 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data.tobytes())


def check():
    bad, total = 0, 0
    files = sorted(f for f in os.listdir(OUT) if f.endswith('.wav'))
    for f in files:
        path = os.path.join(OUT, f)
        total += os.path.getsize(path)
        with wave.open(path, 'rb') as w:
            data = array.array('h', w.readframes(w.getnframes()))
        if sys.byteorder == 'big':
            data.byteswap()
        peak = max(map(abs, data)) / 32768
        if peak >= LIMIT:
            print('ZU LAUT %s: %.1f dBFS' % (f, 20 * math.log10(peak)))
            bad += 1
    print('%d Dateien, %d KB, %d zu laut' % (len(files), total // 1024, bad))
    return 1 if bad or not files else 0


def main():
    if '--check' not in sys.argv:
        os.makedirs(OUT, exist_ok=True)
        for biome in BIOMES:
            for i in range(1, 4):
                name = 'step_%s_%d' % (biome, i)
                write(name, step(biome, random.Random(zlib.crc32(name.encode()))))
        for name in SINGLE:
            write(name, effect(name, random.Random(zlib.crc32(name.encode()))))
    return check()


if __name__ == '__main__':
    sys.exit(main())
