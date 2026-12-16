#!/usr/bin/env python3
"""Gera as texturas (Pillow) e os sons (numpy + ffmpeg) originais do mod."""
import math, os, random, subprocess, tempfile, wave
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
TEX = os.path.join(ROOT, "assets/nahidwin/textures/entity")
SND = os.path.join(ROOT, "assets/nahidwin/sounds")
os.makedirs(TEX, exist_ok=True)
os.makedirs(SND, exist_ok=True)
random.seed(7)

GOLD, DARK, LIGHT = (232, 180, 48), (150, 100, 20), (255, 226, 110)

def shade(img, x, y, w, h, base):
    for i in range(x, x + w):
        for j in range(y, y + h):
            n = random.randint(-14, 14)
            c = tuple(max(0, min(255, v + n)) for v in base)
            if i == x or j == y + h - 1:
                c = tuple(int(v * 0.75) for v in c)
            img.putpixel((i, j), c + (255,))

def box(img, u, v, w, h, d, base):
    """Pinta o layout UV de um cubo do Minecraft."""
    shade(img, u + d, v, w, d, LIGHT)
    shade(img, u + d + w, v, w, d, DARK)
    shade(img, u, v + d, d, h, DARK)
    shade(img, u + d, v + d, w, h, base)
    shade(img, u + d + w, v + d, d, h, DARK)
    shade(img, u + 2 * d + w, v + d, w, h, base)

body = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
box(body, 0, 0, 10, 8, 6, GOLD)    # cabeca
box(body, 0, 16, 6, 10, 4, GOLD)   # corpo
box(body, 24, 16, 3, 8, 3, GOLD)   # bracos
box(body, 0, 32, 8, 2, 4, LIGHT)   # coroa
box(body, 0, 40, 8, 3, 4, DARK)    # base
d = ImageDraw.Draw(body)
# rosto: frente da cabeca vai de (6,6) a (15,13)
for x0 in (7, 13):
    d.rectangle([x0, 9, x0 + 1, 10], fill=(30, 110, 60, 255))
d.line([(7, 8), (9, 8)], fill=(90, 55, 10, 255))
d.line([(12, 7), (14, 8)], fill=(90, 55, 10, 255))
d.line([(9, 12), (12, 12)], fill=(80, 45, 10, 255))
d.point((13, 11), fill=(80, 45, 10, 255))  # sorriso de canto
# gema no peito (frente do corpo: (4,20) a (9,29))
d.rectangle([6, 22, 7, 24], fill=(60, 220, 130, 255))
body.save(os.path.join(TEX, "totem.png"))

eyes = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(eyes)
for x0 in (7, 13):
    d.rectangle([x0, 9, x0 + 1, 10], fill=(150, 255, 230, 255))
    d.point((x0, 9), fill=(255, 255, 255, 255))
d.rectangle([6, 22, 7, 24], fill=(120, 255, 180, 255))
eyes.save(os.path.join(TEX, "totem_eyes.png"))

def circle(d, c, r, color, width):
    d.ellipse([c - r, c - r, c + r, c + r], outline=color, width=width)

def star(d, c, r, n, step, color, width, phase=0.0):
    pts = [(c + r * math.cos(phase + 2 * math.pi * i / n), c + r * math.sin(phase + 2 * math.pi * i / n)) for i in range(n)]
    for i in range(n):
        d.line([pts[i], pts[(i + step) % n]], fill=color, width=width)

sig = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
d = ImageDraw.Draw(sig)
circle(d, 128, 124, (255, 214, 74, 255), 6)
circle(d, 128, 108, (255, 255, 220, 230), 3)
star(d, 128, 108, 7, 3, (255, 190, 40, 240), 4, -math.pi / 2)
circle(d, 128, 46, (255, 110, 40, 230), 4)
for i in range(32):
    a = 2 * math.pi * i / 32
    d.line([(128 + 111 * math.cos(a), 128 + 111 * math.sin(a)), (128 + (121 if i % 4 else 126) * math.cos(a + .05), 128 + (121 if i % 4 else 126) * math.sin(a + .05))], fill=(255, 240, 180, 255), width=4)
d.line([(128, 90), (128, 166)], fill=(255, 255, 255, 255), width=8)
d.line([(104, 112), (152, 112)], fill=(255, 255, 255, 255), width=8)
sig.save(os.path.join(TEX, "sigil.png"))

mark = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
d = ImageDraw.Draw(mark)
circle(d, 64, 40, (255, 120, 30, 200), 3)
for i in range(11):
    a = 2 * math.pi * i / 11 + random.random() * .3
    x, y = 64.0, 64.0
    for _ in range(6):
        a += random.uniform(-.45, .45)
        nx, ny = x + 10 * math.cos(a), y + 10 * math.sin(a)
        d.line([(x, y), (nx, ny)], fill=(255, 200, 70, 220), width=2)
        x, y = nx, ny
mark.save(os.path.join(TEX, "mark.png"))

yy, xx = np.mgrid[0:128, 0:128]
r = np.hypot(xx - 63.5, yy - 63.5) / 63.5
ring = np.zeros((128, 128, 4), np.uint8)
ring[..., 0] = 255; ring[..., 1] = 225; ring[..., 2] = 130
ring[..., 3] = (np.clip(1 - np.abs(r - 0.88) / 0.11, 0, 1) * 255).astype(np.uint8)
Image.fromarray(ring, "RGBA").save(os.path.join(TEX, "ring.png"))

x = np.abs(np.linspace(-1, 1, 32))
beam = np.zeros((64, 32, 4), np.uint8)
beam[..., 0] = 255
beam[..., 1] = (255 - 100 * x).astype(np.uint8)
beam[..., 2] = (230 * (1 - x) ** 1.5).astype(np.uint8)
stripes = 0.85 + 0.15 * np.sin(np.linspace(0, 8 * math.pi, 64))[:, None]
beam[..., 3] = (255 * (1 - x) ** 0.8 * stripes).astype(np.uint8)
Image.fromarray(beam, "RGBA").save(os.path.join(TEX, "beam.png"))

hand = Image.new("RGBA", (32, 32))
for i in range(32):
    for j in range(32):
        n = random.randint(-30, 30)
        hand.putpixel((i, j), (90 + n, 225 + n // 2, 215 + n // 2, 190))
hand.save(os.path.join(TEX, "hand.png"))

logo = Image.new("RGBA", (128, 128), (14, 8, 20, 255))
logo.alpha_composite(sig.resize((128, 128)))
logo.alpha_composite(body.crop((6, 6, 16, 14)).resize((50, 40), Image.NEAREST), (39, 44))
logo.save(os.path.join(ROOT, "nahidwin_logo.png"))

# ------------------------------------------------------------------ sons
SR = 44100
rng = np.random.default_rng(7)

def t(sec): return np.arange(int(SR * sec)) / SR

def sweep(f0, f1, sec):
    f = np.geomspace(f0, f1, int(SR * sec))
    return np.sin(2 * np.pi * np.cumsum(f) / SR)

def noise(sec, smooth=1):
    n = rng.uniform(-1, 1, int(SR * sec))
    return np.convolve(n, np.ones(smooth) / smooth, "same") if smooth > 1 else n

def decay(sig, k): return sig * np.exp(-k * np.arange(len(sig)) / SR)

def chord(freqs, sec, k):
    return decay(sum(np.sin(2 * np.pi * f * t(sec)) for f in freqs) / len(freqs), k)

def seq(*parts): return np.concatenate(parts)

def mix(*parts):
    out = np.zeros(max(len(p) for p in parts))
    for p in parts: out[:len(p)] += p
    return out

def save(name, sig):
    fade = int(SR * 0.01)
    sig = sig.copy()
    sig[:fade] *= np.linspace(0, 1, fade); sig[-fade:] *= np.linspace(1, 0, fade)
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * 0.85
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        path = f.name
    with wave.open(path, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-c:a", "libvorbis", "-q:a", "4",
                    os.path.join(SND, name + ".ogg")], check=True)
    os.remove(path)

save("awaken", mix(sweep(40, 220, 2.2) * np.linspace(0, 1, int(SR * 2.2)), noise(2.2, 40) * np.linspace(0, 1.5, int(SR * 2.2)),
                   seq(np.zeros(int(SR * 1.6)), chord([220, 277, 330, 440], 1.4, 2))))
save("eyes", mix(chord([1320, 1760, 2640], 0.9, 4), sweep(600, 2400, 0.3) * 0.4))
save("shockwave", mix(decay(sweep(180, 30, 1.2), 2.5), decay(noise(1.2, 25), 4) * 2))
save("crush", seq(sweep(90, 500, 0.7) * np.linspace(0, 1, int(SR * 0.7)), decay(mix(sweep(140, 35, 0.6), noise(0.6, 8)), 5)))
save("judgment", seq(chord([261, 329, 392, 523], 1.5, 0.6), decay(mix(noise(0.9, 4), sweep(120, 30, 0.9) * 1.5), 4)))
save("rupture", decay(mix(noise(1.6, 60) * 4, sweep(70, 25, 1.6), noise(1.6, 3) * (rng.random(int(SR * 1.6)) > 0.92)), 1.8))
save("grasp", mix(sweep(300, 70, 1.4) * (0.6 + 0.4 * np.sin(2 * np.pi * 11 * t(1.4))), noise(1.4, 15)) * np.linspace(1, 0.2, int(SR * 1.4)))
save("rage", np.tanh(3 * mix(sweep(55, 165, 1.5), sweep(58, 180, 1.5), noise(1.5, 30) * 2)) * np.linspace(0.3, 1, int(SR * 1.5)))
save("final_charge", mix(sweep(60, 900, 2.5), sweep(90, 1350, 2.5) * 0.5) * np.linspace(0, 1, int(SR * 2.5)) ** 2)
save("final_blast", mix(decay(sweep(110, 20, 3.0), 1.0) * 1.5, decay(noise(3.0, 12), 1.8) * 3, chord([130, 196, 261, 392], 3.0, 1.2)))
save("attack", decay(mix(sweep(900, 150, 0.25), noise(0.25, 3)), 12))
save("annoyed", seq(decay(sweep(220, 180, 0.18), 3), np.zeros(int(SR * 0.05)), decay(sweep(180, 120, 0.3), 3)))
save("victory", seq(*[chord([f, f * 2], 0.14, 6) for f in (523, 659, 784)], chord([1046, 1318, 1568], 0.9, 3)))
save("taunt", seq(*[decay(sweep(f, f * 1.25, 0.13), 5) for f in (330, 294, 392)]))
