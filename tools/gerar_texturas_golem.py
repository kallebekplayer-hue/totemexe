#!/usr/bin/env python3
"""Texturas do golem (v4): corpo dourado com pedra e vinhas, olhos verdes, boca com dentes,
camada de sangue, interior da carne, espaco, Terra, feixe do railgun e redemoinho.

O layout do atlas do golem (128x128) precisa bater com GolemRig.java: cada cubo usa o mapeamento
classico do Minecraft (topo, base, direita, frente, esquerda, costas) a partir de (u, v, w, h, d).
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
TEX = os.path.join(ROOT, "assets/nahidwin/textures/entity")
os.makedirs(TEX, exist_ok=True)
random.seed(11)
rng = np.random.default_rng(11)

GOLD = (222, 168, 40)
GOLD_D = (150, 98, 18)
GOLD_L = (255, 222, 105)
STONE = (112, 114, 110)
STONE_D = (78, 80, 78)
VINE = (62, 142, 52)
VINE_D = (36, 98, 34)
WOOD = (96, 62, 30)

# nome: (u, v, w, h, d)  -- identico ao GolemRig.java
CUBES = {
    "skull": (0, 0, 8, 5, 8),
    "jaw": (0, 13, 8, 3, 8),
    "crest": (0, 24, 2, 2, 8),
    "ear": (0, 34, 1, 3, 3),
    "torso": (32, 0, 12, 12, 7),
    "hips": (32, 19, 10, 4, 6),
    "leg": (70, 0, 4, 8, 4),
    "pad": (70, 12, 6, 4, 6),
    "limb": (86, 0, 4, 8, 4),
    "elbow": (86, 12, 5, 5, 5),
    "fist": (102, 0, 6, 6, 6),
    "finger": (102, 12, 2, 4, 2),
}


def faces(c):
    u, v, w, h, d = c
    return {
        "top": (u + d, v, u + d + w, v + d),
        "bottom": (u + d + w, v, u + d + 2 * w, v + d),
        "right": (u, v + d, u + d, v + d + h),
        "front": (u + d, v + d, u + d + w, v + d + h),
        "left": (u + d + w, v + d, u + 2 * d + w, v + d + h),
        "back": (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


def clampc(c):
    return tuple(max(0, min(255, int(x))) for x in c)


def fill(img, rect, base, noise=14, edge=0.78):
    x0, y0, x1, y1 = rect
    for x in range(x0, x1):
        for y in range(y0, y1):
            n = random.randint(-noise, noise)
            c = [v + n for v in base]
            if x == x0 or y == y1 - 1:
                c = [v * edge for v in c]
            elif x == x1 - 1 or y == y0:
                c = [min(255, v * 1.06) for v in c]
            img.putpixel((x, y), clampc(c) + (255,))


def patch(img, rect, color, count, size, noise=10):
    """Manchas (pedra, musgo) dentro de um retangulo."""
    x0, y0, x1, y1 = rect
    for _ in range(count):
        cx, cy = random.randint(x0, x1 - 1), random.randint(y0, y1 - 1)
        for _ in range(size):
            x, y = cx + random.randint(-1, 1), cy + random.randint(-1, 1)
            if x0 <= x < x1 and y0 <= y < y1:
                n = random.randint(-noise, noise)
                img.putpixel((x, y), clampc([v + n for v in color]) + (255,))


def vines(img, rect, count):
    x0, y0, x1, y1 = rect
    for _ in range(count):
        x, y = random.randint(x0, x1 - 1), random.randint(y0, y1 - 1)
        for _ in range(random.randint(3, 8)):
            if x0 <= x < x1 and y0 <= y < y1:
                img.putpixel((x, y), random.choice([VINE, VINE_D, VINE]) + (255,))
            y += random.choice([0, 1, 1])
            x += random.choice([-1, 0, 0, 1])


def build_body():
    body = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    d = ImageDraw.Draw(body)
    for name, c in CUBES.items():
        f = faces(c)
        base = GOLD
        if name in ("hips", "leg", "limb", "elbow"):
            base = (196, 144, 34)
        if name in ("finger",):
            base = (206, 152, 36)
        for fn, r in f.items():
            col = GOLD_L if fn == "top" else (GOLD_D if fn in ("bottom", "right", "back") else base)
            fill(body, r, col if fn in ("top", "bottom") else base, 12)
            if fn in ("right", "back") and name not in ("finger", "ear", "crest"):
                fill(body, r, tuple(int(v * 0.86) for v in base), 12)
        # pedra e vinhas nas partes grandes
        if name in ("torso", "hips", "leg", "limb", "elbow", "pad", "skull", "jaw"):
            for fn, r in f.items():
                if fn in ("top", "bottom"):
                    continue
                patch(body, r, STONE, random.randint(1, 3), random.randint(4, 9))
                patch(body, r, STONE_D, 1, 4)
                if random.random() < 0.8:
                    vines(body, r, random.randint(1, 3))
    # placas douradas no peito com friso escuro (frente do torso)
    tf = faces(CUBES["torso"])["front"]
    x0, y0, x1, y1 = tf
    fill(body, (x0, y0, x1, y1), GOLD, 10)
    d.rectangle([x0, y0, x1 - 1, y1 - 1], outline=GOLD_D + (255,))
    d.rectangle([x0 + 2, y0 + 2, x1 - 3, y1 - 3], outline=GOLD_L + (255,))
    d.line([(x0 + 1, y0 + 8), (x1 - 2, y0 + 8)], fill=GOLD_D + (255,))
    for rx, ry in ((x0 + 1, y0 + 1), (x1 - 2, y0 + 1), (x0 + 1, y1 - 2), (x1 - 2, y1 - 2)):
        body.putpixel((rx, ry), GOLD_L + (255,))
    cx, cy = (x0 + x1) // 2, y0 + 5
    d.ellipse([cx - 2, cy - 2, cx + 1, cy + 1], fill=(40, 150, 80, 255), outline=(20, 70, 40, 255))
    patch(body, (x0 + 6, y0 + 1, x1, y1), STONE, 3, 7)
    vines(body, (x0, y0 + 6, x1, y1), 4)

    # ----- rosto (frente do cranio, 8x5)
    sf = faces(CUBES["skull"])["front"]
    x0, y0, x1, y1 = sf
    fill(body, sf, (204, 150, 34), 9)
    d.line([(x0, y0), (x1 - 1, y0)], fill=GOLD_D + (255,))      # sobrancelha
    for ex in (x0 + 1, x0 + 5):
        d.rectangle([ex, y0 + 1, ex + 1, y0 + 2], fill=(30, 110, 55, 255))
    d.line([(x0 + 1, y0 + 1), (x0 + 2, y0 + 1)], fill=(90, 55, 12, 255))
    d.line([(x0 + 5, y0 + 1), (x0 + 6, y0 + 1)], fill=(90, 55, 12, 255))
    d.line([(x0 + 3, y0 + 2), (x0 + 3, y0 + 4)], fill=GOLD_D + (255,))   # nariz
    d.line([(x0 + 4, y0 + 2), (x0 + 4, y0 + 4)], fill=GOLD_D + (255,))
    patch(body, (x0, y0 + 3, x0 + 3, y1), STONE, 2, 4)

    # ----- mandibula e boca por dentro
    jf = faces(CUBES["jaw"])
    x0, y0, x1, y1 = jf["front"]
    fill(body, jf["front"], (190, 138, 30), 9)
    d.line([(x0, y0), (x1 - 1, y0)], fill=(60, 30, 10, 255))     # linha da boca
    d.point((x0 + 1, y0 + 1), fill=GOLD_D + (255,))
    # interior: topo da mandibula e base do cranio (imagem: cima = frente)
    for rect in (jf["top"], faces(CUBES["skull"])["bottom"]):
        x0, y0, x1, y1 = rect
        fill(body, rect, (92, 14, 22), 10)
        d.rectangle([x0 + 2, y0 + 3, x1 - 3, y1 - 2], fill=(150, 34, 46, 255))   # lingua / palato
        d.line([(x0 + 4, y0 + 3), (x0 + 4, y1 - 2)], fill=(110, 20, 30, 255))
        for tx in range(x0, x1):                                                   # dentes na frente
            if (tx - x0) % 2 == 0:
                d.rectangle([tx, y0, tx, y0 + 1], fill=(238, 232, 210, 255))
            else:
                d.point((tx, y0), fill=(206, 198, 176, 255))
    # dentes laterais
    for rect in (jf["left"], jf["right"]):
        pass
    # ----- crista, orelhas, ombreiras com mais ouro/desgaste
    for name in ("crest", "ear", "pad"):
        for fn, r in faces(CUBES[name]).items():
            fill(body, r, GOLD_L if fn == "top" else GOLD, 10)
    body.save(os.path.join(TEX, "totem.png"))
    return body


def build_eyes():
    eyes = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    d = ImageDraw.Draw(eyes)
    x0, y0, x1, y1 = faces(CUBES["skull"])["front"]
    for ex in (x0 + 1, x0 + 5):
        d.rectangle([ex, y0 + 1, ex + 1, y0 + 2], fill=(120, 255, 150, 255))
        d.point((ex, y0 + 1), fill=(255, 255, 255, 255))
    gx0, gy0, gx1, gy1 = faces(CUBES["torso"])["front"]
    cx, cy = (gx0 + gx1) // 2, gy0 + 5
    d.ellipse([cx - 2, cy - 2, cx + 1, cy + 1], fill=(110, 255, 160, 255))
    d.point((cx, cy), fill=(255, 255, 255, 255))
    # runas verdes nos antebracos e no peito
    for name in ("limb", "elbow"):
        for fn in ("front", "left", "right", "back"):
            r = faces(CUBES[name])[fn]
            for _ in range(2):
                x = random.randint(r[0], r[2] - 1)
                y = random.randint(r[1], r[3] - 2)
                d.line([(x, y), (x, y + 1)], fill=(100, 255, 150, 255))
    # brilho dentro da boca
    for rect in (faces(CUBES["jaw"])["top"], faces(CUBES["skull"])["bottom"]):
        d.rectangle([rect[0] + 3, rect[1] + 3, rect[2] - 4, rect[3] - 3], fill=(120, 20, 30, 120))
    eyes.save(os.path.join(TEX, "totem_eyes.png"))


def build_blood_overlay():
    """Respingos sobre punhos, antebracos, boca e peito. Desenhado com alfa variavel."""
    o = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    d = ImageDraw.Draw(o)
    heavy = {"fist": 0.9, "finger": 1.0, "limb": 0.7, "elbow": 0.5, "jaw": 0.8, "skull": 0.35,
             "torso": 0.25, "pad": 0.3, "hips": 0.1, "leg": 0.08}
    for name, amount in heavy.items():
        for fn, r in faces(CUBES[name]).items():
            x0, y0, x1, y1 = r
            for _ in range(int((x1 - x0) * (y1 - y0) * amount * 0.5)):
                x, y = random.randint(x0, x1 - 1), random.randint(y0, y1 - 1)
                col = random.choice([(120, 4, 8), (150, 8, 12), (90, 2, 6), (170, 14, 16)])
                a = random.randint(170, 245)
                o.putpixel((x, y), col + (a,))
                if random.random() < 0.45:                       # escorrido
                    for k in range(1, random.randint(2, 5)):
                        if y + k < y1:
                            o.putpixel((x, y + k), col + (a - k * 18,))
    o.save(os.path.join(TEX, "totem_blood.png"))


def build_flesh():
    """Corte transversal: musculo vermelho, gordura, osso e tutano."""
    n = 64
    img = Image.new("RGBA", (n, n))
    px = img.load()
    for y in range(n):
        for x in range(n):
            fib = 0.5 + 0.5 * math.sin(x * 0.9 + math.sin(y * 0.4) * 2.0)
            base = np.array([150 + 40 * fib, 14 + 14 * fib, 22 + 12 * fib])
            px[x, y] = tuple(int(max(0, min(255, v + random.randint(-14, 14)))) for v in base) + (255,)
    d = ImageDraw.Draw(img)
    c = n / 2
    d.ellipse([c - 21, c - 21, c + 21, c + 21], fill=(206, 120, 110, 255))       # gordura/periosteo
    d.ellipse([c - 15, c - 15, c + 15, c + 15], fill=(236, 226, 196, 255))       # osso
    d.ellipse([c - 7, c - 7, c + 7, c + 7], fill=(150, 28, 34, 255))             # tutano
    d.ellipse([c - 3, c - 3, c + 3, c + 3], fill=(96, 10, 18, 255))
    for _ in range(90):                                                           # veias e brilho de sangue
        x, y = random.randint(0, n - 1), random.randint(0, n - 1)
        px[x, y] = (110, 0, 8, 255) if random.random() < 0.7 else (214, 40, 40, 255)
    img = img.filter(ImageFilter.GaussianBlur(0.35))
    img.save(os.path.join(TEX, "flesh.png"))


def build_blood_decal():
    n = 128
    a = np.zeros((n, n), np.float32)
    c = n / 2
    yy, xx = np.mgrid[0:n, 0:n]
    ang = np.arctan2(yy - c, xx - c)
    wob = 0.74 + 0.16 * np.sin(ang * 5 + 1.3) + 0.1 * np.sin(ang * 11 + 0.4)
    rad = np.hypot(xx - c, yy - c) / (n * 0.34)
    a = np.clip((wob - rad) * 6, 0, 1)
    for _ in range(46):                                      # gotas ao redor
        ang0 = random.uniform(0, 2 * math.pi)
        dist = random.uniform(0.38, 0.47) * n
        px_, py_ = c + dist * math.cos(ang0), c + dist * math.sin(ang0)
        rr = random.uniform(1.0, 3.8)
        a = np.maximum(a, np.clip(1 - np.hypot(xx - px_, yy - py_) / rr, 0, 1) * 1.4)
        for k in range(random.randint(0, 5)):                # respingo comprido
            qx, qy = px_ + (px_ - c) * 0.05 * k, py_ + (py_ - c) * 0.05 * k
            a = np.maximum(a, np.clip(1 - np.hypot(xx - qx, yy - qy) / (rr * 0.6), 0, 1))
    img = np.zeros((n, n, 4), np.uint8)
    shade = 0.55 + 0.45 * np.random.default_rng(3).random((n, n))
    img[..., 0] = (110 + 60 * shade).astype(np.uint8)
    img[..., 1] = (2 + 8 * shade).astype(np.uint8)
    img[..., 2] = (6 + 10 * shade).astype(np.uint8)
    img[..., 3] = (np.clip(a, 0, 1) * 235).astype(np.uint8)
    Image.fromarray(img, "RGBA").save(os.path.join(TEX, "blood.png"))


def fbm(h, w, octaves, seed, wrap=True):
    r = np.random.default_rng(seed)
    out = np.zeros((h, w), np.float32)
    amp, tot = 1.0, 0.0
    for o in range(octaves):
        gh, gw = 4 * 2 ** o, 8 * 2 ** o
        g = r.random((gh, gw)).astype(np.float32)
        im = Image.fromarray((g * 255).astype(np.uint8))
        im = im.resize((w, h), Image.BICUBIC)
        out += np.asarray(im, np.float32) / 255 * amp
        tot += amp
        amp *= 0.5
    return out / tot


def build_space():
    W, H = 2048, 1024
    img = np.zeros((H, W, 3), np.float32)
    yy, xx = np.mgrid[0:H, 0:W]
    band = np.exp(-(((yy - H / 2 + 120 * np.sin(xx / W * 2 * math.pi)) / 110.0) ** 2))
    neb = fbm(H, W, 6, 5)
    img[..., 0] += band * neb * 0.16
    img[..., 1] += band * neb * 0.10
    img[..., 2] += band * neb * 0.26
    img += 0.012
    stars = np.zeros((H, W), np.float32)
    for _ in range(5200):
        x, y = random.randrange(W), random.randrange(H)
        stars[y, x] = max(stars[y, x], random.random() ** 3)
    glow = Image.fromarray((stars * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.9))
    s = np.asarray(glow, np.float32) / 255 * 3.2 + stars
    tint = np.stack([1 + 0.2 * rng.random((H, W)), 1 + 0 * s, 1 + 0.3 * rng.random((H, W))], -1)
    img += s[..., None] * tint
    Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8), "RGB").save(os.path.join(TEX, "stars.png"))


def build_earth():
    W, H = 1024, 512
    n = fbm(H, W, 6, 21)
    n = (n - n.min()) / (n.max() - n.min())
    land = n > 0.54
    lat = np.abs(np.linspace(-1, 1, H))[:, None] * np.ones((1, W))
    img = np.zeros((H, W, 3), np.float32)
    ocean_deep = np.array([6, 30, 92], np.float32)
    ocean_shallow = np.array([20, 84, 160], np.float32)
    t = np.clip((n - 0.30) / 0.24, 0, 1)[..., None]
    img[:] = ocean_deep * (1 - t) + ocean_shallow * t
    dryness = fbm(H, W, 4, 33)
    green = np.array([42, 112, 48], np.float32)
    desert = np.array([176, 150, 92], np.float32)
    mountain = np.array([110, 98, 86], np.float32)
    lc = green * (1 - dryness[..., None]) + desert * dryness[..., None]
    lc = lc * (1 - np.clip((n - 0.66) / 0.14, 0, 1)[..., None]) + mountain * np.clip((n - 0.66) / 0.14, 0, 1)[..., None]
    img[land] = lc[land]
    ice = np.clip((lat - 0.84) / 0.1, 0, 1)[..., None]
    img = img * (1 - ice) + np.array([236, 244, 250], np.float32) * ice
    clouds = fbm(H, W, 6, 77)
    clouds = np.clip((clouds - 0.52) * 3.2, 0, 1)[..., None]
    img = img * (1 - clouds * 0.82) + np.array([252, 252, 255], np.float32) * clouds * 0.82
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB").save(os.path.join(TEX, "earth.png"))


def build_glow():
    n = 128
    yy, xx = np.mgrid[0:n, 0:n]
    r = np.hypot(xx - 63.5, yy - 63.5) / 63.5
    a = np.clip(1 - r, 0, 1) ** 2.2
    img = np.zeros((n, n, 4), np.uint8)
    img[..., 0] = 255; img[..., 1] = 244; img[..., 2] = 214
    img[..., 3] = (a * 255).astype(np.uint8)
    Image.fromarray(img, "RGBA").save(os.path.join(TEX, "glow.png"))


def build_halo():
    n = 256
    yy, xx = np.mgrid[0:n, 0:n]
    r = np.hypot(xx - 127.5, yy - 127.5) / 127.5
    a = np.exp(-((r - 0.86) / 0.07) ** 2) * 0.9 + np.exp(-((r - 0.86) / 0.18) ** 2) * 0.25
    a = np.where(r > 1, 0, a)
    img = np.zeros((n, n, 4), np.uint8)
    img[..., 0] = 90; img[..., 1] = 170; img[..., 2] = 255
    img[..., 3] = (np.clip(a, 0, 1) * 255).astype(np.uint8)
    Image.fromarray(img, "RGBA").save(os.path.join(TEX, "halo.png"))


def build_railbeam():
    """Coluna do railgun: nucleo quase branco, bordas ciano, estrias que correm na vertical."""
    W, H = 64, 128
    x = np.abs(np.linspace(-1, 1, W))[None, :] * np.ones((H, 1))
    core = np.clip(1 - x ** 3, 0, 1)
    stripes = 0.86 + 0.14 * np.sin(np.linspace(0, 20 * math.pi, H))[:, None] + 0.05 * rng.random((H, W))
    a = np.clip(core * stripes, 0, 1)
    img = np.zeros((H, W, 4), np.uint8)
    img[..., 0] = np.clip(150 + 105 * (1 - x ** 2), 0, 255)
    img[..., 1] = np.clip(236 + 19 * (1 - x ** 2), 0, 255)
    img[..., 2] = np.clip(232 + 23 * (1 - x ** 2), 0, 255)
    img[..., 3] = (a * 255).astype(np.uint8)
    Image.fromarray(img, "RGBA").save(os.path.join(TEX, "railbeam.png"))


def build_vortex():
    n = 256
    yy, xx = np.mgrid[0:n, 0:n]
    dx, dy = (xx - 127.5) / 127.5, (yy - 127.5) / 127.5
    r = np.hypot(dx, dy)
    ang = np.arctan2(dy, dx)
    arms = 0.5 + 0.5 * np.sin(ang * 3 - r * 14)
    streak = 0.5 + 0.5 * np.sin(ang * 9 - r * 30 + fbm(n, n, 3, 8) * 5)
    a = np.clip(arms ** 3 * 0.85 + streak ** 6 * 0.5, 0, 1) * np.clip(1 - r, 0, 1) ** 0.6 * np.clip(r * 6, 0, 1)
    img = np.zeros((n, n, 4), np.uint8)
    img[..., 0] = np.clip(150 + 105 * a, 0, 255)
    img[..., 1] = 255
    img[..., 2] = np.clip(150 + 80 * a, 0, 255)
    img[..., 3] = (np.clip(a, 0, 1) * 255).astype(np.uint8)
    Image.fromarray(img, "RGBA").save(os.path.join(TEX, "vortex.png"))


if __name__ == "__main__":
    build_body()
    build_eyes()
    build_blood_overlay()
    build_flesh()
    build_blood_decal()
    build_space()
    build_earth()
    build_glow()
    build_halo()
    build_railbeam()
    build_vortex()
    print("texturas do golem geradas em", TEX)
