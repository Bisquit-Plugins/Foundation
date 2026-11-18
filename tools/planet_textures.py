#!/usr/bin/env python3
"""Generates the 32x32 planet and moon textures in textures/gui/celestialbodies from their 8 to 16 pixel originals.

Each body keeps the colors and layout of its 1.12 texture: the original is resampled through a noise warp, which
turns its pixel grid into organic shapes, then gets fine detail, relief lit from the upper left and the surface
features of its kind (craters, bands, coastlines and clouds, cracks, calderas), and is cut down to a small palette
so it stays pixel art. Originals are read from the
reference mods through asset_map.json, so a rerun writes the same files.

usage: tools/planet_textures.py [name ...] [--preview]
Names are paths under celestialbodies without .png (`earth`, `sol/moons/io`); none means every body.
--preview also writes build/preview/planets.png, the old and new texture of each body side by side.
"""
import math
import random
import sys
from dataclasses import dataclass, field

from PIL import Image, ImageDraw

from assetlib import ASSETS, ROOT, SOURCES, asset_map

SIZE = 32
SCALE = SIZE / 64  # feature sizes below are in pixels of a 64 pixel texture
COLORS = 20
FOLDER = "textures/gui/celestialbodies/"


@dataclass
class Body:
    kind: str = "rock"  # rock, gas or terra
    seed: int = 1
    warp: float = 1.0  # warp strength in original pixels
    detail: float = .18  # fine albedo variation
    relief: float = 1.0  # strength of the lighting on the height field
    craters: int = 0
    crater_size: float = 1.0
    fresh: float = 0.0  # how much brighter crater floors and ejecta are than the ground
    cracks: int = 0
    crack_color: tuple = (120, 70, 40)
    spots: int = 0
    clouds: float = 0.0  # cloud cover, 0 to 1
    axis: str = "y"  # gas: the axis the bands change along
    swirl: float = 1.0  # gas: how far bands wander
    disc: bool = False  # keep the original's round outline and shade it as a ball
    cells: int = 0  # the original's real resolution when it is pixel art stored larger
    blend: float = .3  # gas: how much of the original's own shapes show over its bands
    spot_color: tuple = (35, 22, 15)
    tint: tuple = (1.0, 1.0, 1.0)
    extra: dict = field(default_factory=dict)


ROCK = dict(craters=40)
ICE = dict(detail=.1, relief=.6, craters=18, fresh=.25)

BODIES = {
    "earth": Body("terra", 3, clouds=.45, cells=12, warp=.8),
    "moon": Body(seed=4, detail=.12, relief=.6, craters=55, crater_size=1.1, fresh=.1, tint=(.92, .92, .92)),
    "mars": Body(seed=5, warp=1.2, detail=.14, craters=22, relief=.8),
    "venus": Body("gas", 6, swirl=2.5, detail=.06, relief=.3, blend=.55, warp=1.6),
    "mercury": Body(seed=7, craters=70, crater_size=.9, fresh=.2),
    "sol/mercury": Body(seed=7, craters=70, crater_size=.9, fresh=.2),
    "jupiter": Body("gas", 8, swirl=1.2, spots=1, spot_color=(190, 95, 60)),
    "sol/jupiter": Body("gas", 8, swirl=1.2, spots=1, spot_color=(190, 95, 60)),
    "saturn": Body("gas", 9, swirl=.6, detail=.05),
    "sol/saturn": Body("gas", 9, swirl=.6, detail=.05),
    "uranus": Body("gas", 10, axis="x", swirl=.4, detail=.04),
    "sol/uranus": Body("gas", 10, axis="x", swirl=.4, detail=.04),
    "neptune": Body("gas", 11, swirl=1.0, detail=.06, spots=1, spot_color=(20, 30, 90)),
    "sol/neptune": Body("gas", 11, swirl=1.0, detail=.06, spots=1, spot_color=(20, 30, 90)),
    "io": Body(seed=12, detail=.14, relief=.5, spots=9),
    "sol/moons/io": Body(seed=12, detail=.14, relief=.5, spots=9),
    "europa": Body(seed=13, detail=.08, relief=.4, cracks=14, craters=4, crack_color=(150, 90, 55)),
    "sol/moons/europa": Body(seed=13, detail=.08, relief=.4, cracks=14, craters=4, crack_color=(150, 90, 55)),
    "ganymede": Body(seed=14, craters=30, fresh=.35, cracks=6, crack_color=(95, 85, 75)),
    "sol/moons/ganymede": Body(seed=14, craters=30, fresh=.35, cracks=6, crack_color=(95, 85, 75)),
    "callisto": Body(seed=15, craters=60, crater_size=.9, fresh=.45),
    "sol/moons/callisto": Body(seed=15, craters=60, crater_size=.9, fresh=.45),
    "sol/moons/titan": Body("gas", 16, swirl=.5, detail=.04, relief=.2, clouds=.15),
    "sol/moons/enceladus": Body(seed=17, cracks=10, crack_color=(120, 200, 215), **ICE),
    "sol/moons/mimas": Body(seed=18, craters=35, extra={"big_crater": (.32, .4, .2)}),
    "sol/moons/tethys": Body(seed=19, **ICE),
    "sol/moons/dione": Body(seed=20, cracks=5, crack_color=(225, 225, 225), **ICE),
    "sol/moons/rheya": Body(seed=21, **ROCK, fresh=.3),
    "sol/moons/iapetus": Body(seed=22, craters=30),
    "sol/moons/miranda": Body(seed=23, craters=20, cracks=8, crack_color=(60, 50, 45)),
    "sol/moons/ariel": Body(seed=24, craters=30, cracks=4, crack_color=(70, 60, 55)),
    "sol/moons/umbriel": Body(seed=25, craters=45, relief=.8),
    "sol/moons/titania": Body(seed=26, craters=35, cracks=3, crack_color=(60, 45, 40)),
    "sol/moons/oberon": Body(seed=27, craters=45),
    "sol/moons/triton": Body(seed=28, detail=.12, relief=.5, craters=8, spots=0, cracks=6, crack_color=(70, 70, 80)),
    "sol/moons/proteus": Body(seed=29, craters=40, relief=1.2),
    "sol/moons/charon": Body(seed=30, craters=30),
    "sol/pluto": Body(seed=31, detail=.12, relief=.6, craters=14),
    "sol/ceres": Body(seed=32, craters=35, disc=True),
    "sol/kuiperbelt": Body(seed=33, craters=14, disc=True),
    "asteroid": Body(seed=34, craters=14, disc=True),
    "eris": Body(seed=35, detail=.12, relief=.6, craters=16),
    "makemake": Body(seed=36, detail=.12, relief=.6, craters=10),
    "deedee": Body(seed=37, craters=25),
    "proxima/proxima_b": Body(seed=40, detail=.14, craters=10, relief=.7),
    "proxima/proxima_c": Body("gas", 41, swirl=1.4, detail=.08),
    "proxima/proxima_d": Body(seed=42, craters=30),
    "barnards/barnarda_b": Body("gas", 43, swirl=1.0),
    "barnards/barnarda_c": Body("terra", 44, clouds=.25),
    "barnards/barnarda_d": Body(seed=45, craters=14, disc=True),
    "barnards/barnarda_e": Body("gas", 46, axis="x", swirl=1.6),
    "barnards/moons/barnarda_b1": Body(seed=47, craters=14, disc=True),
    "barnards/moons/barnarda_c1": Body(seed=48, detail=.06, relief=.5, cracks=10, crack_color=(150, 160, 210), craters=6),
    "barnards/moons/barnarda_c2": Body(seed=49, detail=.15, relief=.8, craters=12, cracks=8, crack_color=(200, 120, 255)),
    "tauceti/tauceti_e": Body(seed=50, craters=12, relief=.7),
    "tauceti/tauceti_f": Body("terra", 51, clouds=.35),
    "tauceti/tauceti_g": Body(seed=52, craters=25),
    "tauceti/tauceti_h": Body(seed=53, craters=25),
}


class Noise:
    """Smooth value noise on an integer lattice, with fractal sums of it."""

    def __init__(self, seed):
        rng = random.Random(seed)
        self.table = [rng.random() for _ in range(1024)]
        self.perm = list(range(1024))
        rng.shuffle(self.perm)

    def lattice(self, x, y):
        return self.table[self.perm[(self.perm[x & 1023] + y) & 1023]]

    def value(self, x, y):
        x0, y0 = math.floor(x), math.floor(y)
        fx, fy = x - x0, y - y0
        sx, sy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        top = self.lattice(x0, y0) + (self.lattice(x0 + 1, y0) - self.lattice(x0, y0)) * sx
        bottom = self.lattice(x0, y0 + 1) + (self.lattice(x0 + 1, y0 + 1) - self.lattice(x0, y0 + 1)) * sx
        return top + (bottom - top) * sy

    def fbm(self, x, y, octaves=4):
        total, amplitude, norm = 0.0, 1.0, 0.0
        for i in range(octaves):
            total += self.value(x + i * 17.3, y - i * 9.1) * amplitude
            norm += amplitude
            x, y, amplitude = x * 2.03, y * 2.03, amplitude * .5
        return total / norm


class Source:
    """The original texture, sampled smoothly in its own pixel units."""

    def __init__(self, image):
        self.w, self.h = image.size
        scale = 16
        self.scale = scale
        self.big = image.convert("RGBA").resize((self.w * scale, self.h * scale), Image.BICUBIC)
        self.px = self.big.load()

    def at(self, x, y):
        bx = min(max(int(x * self.scale), 0), self.w * self.scale - 1)
        by = min(max(int(y * self.scale), 0), self.h * self.scale - 1)
        return self.px[bx, by]


def original(name):
    key = next(k for k, v in asset_map().items() if v == FOLDER + name + ".png")
    namespace, _, path = key.partition(":")
    return Image.open(SOURCES[namespace][0] / path).convert("RGBA")


def clamp(v, lo=0, hi=255):
    return lo if v < lo else hi if v > hi else v


def mix(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


def smoothstep(lo, hi, v):
    t = min(max((v - lo) / (hi - lo), 0.0), 1.0)
    return t * t * (3 - 2 * t)


def luma(c):
    return .299 * c[0] + .587 * c[1] + .114 * c[2]


def craters(body, rng):
    """Crater rims and bowls as (x, y, radius) in output pixels, many small and few large."""
    found = []
    for _ in range(int(body.craters * .45)):
        r = max((1.2 + 7 * rng.random() ** 3) * body.crater_size * SCALE, 1.6)
        found.append((rng.uniform(0, SIZE), rng.uniform(0, SIZE), r))
    if "big_crater" in body.extra:
        u, v, r = body.extra["big_crater"]
        found.append((u * SIZE, v * SIZE, r * SIZE))
    return found


def crater_light(dx, dy, r):
    """Brightness factor of a crater at offset (dx, dy) from its center, lit from the upper left like the relief:
    the inner wall on the light's side is in shadow, the opposite wall and the outer rim facing the light are lit."""
    d = math.hypot(dx, dy) / r
    toward = -(dx + dy) / (math.sqrt(2) * r)
    if d < 1:
        return 1 - .1 - .35 * toward
    if d < 1.45:
        return 1 + .14 * toward * (1.45 - d) / .45
    return 1


def cracks(body, rng):
    """Long, gently curving lines as lists of points, for lineae and canyons."""
    lines = []
    for _ in range(body.cracks):
        x, y, angle = rng.uniform(0, SIZE), rng.uniform(0, SIZE), rng.uniform(0, math.tau)
        points = [(x, y)]
        for _ in range(rng.randint(14, 40)):
            angle += rng.gauss(0, .18)
            x, y = x + math.cos(angle) * 1.6 * SCALE, y + math.sin(angle) * 1.6 * SCALE
            points.append((x, y))
        lines.append(points)
    return lines


def separate(src, is_a):
    """Two copies of `src` where pixels failing (or passing) `is_a` are filled from their neighbors."""

    def fill(keep):
        w, h = src.size
        px = src.load()
        known = {(x, y): px[x, y] for x in range(w) for y in range(h) if keep(px[x, y])}
        if not known:
            return src.copy()
        while len(known) < w * h:
            grown = {}
            for x in range(w):
                for y in range(h):
                    if (x, y) in known:
                        continue
                    near = [known[n] for n in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)) if n in known]
                    if near:
                        grown[x, y] = tuple(sum(c[i] for c in near) // len(near) for i in range(4))
            known.update(grown)
        out = Image.new("RGBA", (w, h))
        for (x, y), c in known.items():
            out.putpixel((x, y), c)
        return out

    return fill(is_a), fill(lambda c: not is_a(c))


def water(c):
    return c[2] > max(c[0], c[1]) + 12


def generate(name, body):
    src_image = original(name)
    if body.cells:
        src_image = src_image.resize((body.cells, body.cells), Image.BOX)
    src = Source(src_image)
    rng = random.Random(body.seed)
    noise, warp_x, warp_y, clouds_noise = (Noise(body.seed * 4 + i) for i in range(4))
    sx, sy = src.w / SIZE, src.h / SIZE
    found_craters = craters(body, rng)
    found_cracks = cracks(body, rng)
    spot_size = (4.5 * SCALE, 6.5 * SCALE) if body.kind == "gas" else (1.2, 3.0)
    margin = 10 * SCALE
    spots = [(rng.uniform(margin, SIZE - margin), rng.uniform(margin, SIZE - margin), rng.uniform(*spot_size)) for _ in range(body.spots)]

    if body.kind == "terra":
        land_src, sea_src = (Source(img) for img in separate(src_image, lambda c: not water(c)))
        wet = src_image.copy()
        wet.putdata([(255, 255, 255, 255) if water(c) else (0, 0, 0, 255) for c in src_image.getdata()])
        wet_src = Source(wet)
    if body.kind == "gas":
        if body.axis == "y":
            profile = [tuple(sum(src_image.getpixel((x, y))[i] for x in range(src.w)) / src.w for i in range(4)) for y in range(src.h)]
        else:
            profile = [tuple(sum(src_image.getpixel((x, y))[i] for y in range(src.h)) / src.h for i in range(4)) for x in range(src.w)]

    def band(t):
        t = min(max(t - .5, 0), len(profile) - 1.001)
        i = int(t)
        return mix(profile[i], profile[i + 1], t - i)

    height = [[0.0] * SIZE for _ in range(SIZE)]
    color = [[(0, 0, 0, 0)] * SIZE for _ in range(SIZE)]
    for y in range(SIZE):
        for x in range(SIZE):
            u, v = (x + .5) / SIZE, (y + .5) / SIZE
            wx = (warp_x.fbm(u * 5, v * 5) - .5) * 2 * body.warp
            wy = (warp_y.fbm(u * 5, v * 5) - .5) * 2 * body.warp
            ox, oy = (x + .5) * sx + wx, (y + .5) * sy + wy
            fine = noise.fbm(u * 10, v * 10, 3)
            h = fine * .4
            if body.kind == "gas":
                along, across = (v, u) if body.axis == "y" else (u, v)
                count = src.h if body.axis == "y" else src.w
                wave = ((warp_x.fbm(across * 3, along * 5, 4) - .5) * 1.4 + (warp_y.fbm(across * 9, along * 14, 3) - .5) * .7) * body.swirl
                streak = noise.fbm(across * 5 + wave, along * 22, 3)
                c = band(along * count + wave)
                c = mix(c, src.at(ox, oy), body.blend)
                c = tuple(ch * (1 + (streak - .5) * body.detail * 2.5) for ch in c[:3]) + (255,)
                h = streak * .3
            elif body.kind == "terra":
                wetness = luma(wet_src.at(ox, oy)) / 255 + (noise.fbm(u * 7, v * 7, 3) - .5) * .5
                if wetness < .5:
                    c = land_src.at(ox, oy)
                    c = tuple(ch * (1 + (fine - .5) * .5) for ch in c[:3]) + (255,)
                    h = fine * 1.6
                else:
                    deep = smoothstep(.5, .9, wetness)
                    c = sea_src.at(ox, oy)
                    c = mix(mix(c, (120, 190, 230, 255), .35), mix(c, (10, 30, 90, 255), .35), deep)
                    c = tuple(ch * (1 + (fine - .5) * .12) for ch in c[:3]) + (255,)
                    h = 0
            else:
                c = src.at(ox, oy)
                c = tuple(ch * (1 + (fine - .5) * body.detail * 2.5) for ch in c[:3]) + (c[3],)
            for cx, cy, r in found_craters:
                d = math.hypot(x + .5 - cx, y + .5 - cy) / r
                if d < 1.45:
                    light = crater_light(x + .5 - cx, y + .5 - cy, r)
                    c = tuple(ch * light for ch in c[:3]) + (c[3],)
                    if body.fresh and d < 1.4:
                        c = mix(c, (255, 255, 255, c[3]), body.fresh * (1 - d / 1.4) * (1.4 if r < 3 * SCALE else 1))
            height[y][x] = h
            color[y][x] = c

    out = Image.new("RGBA", (SIZE, SIZE))
    px = out.load()
    light = (-1 / math.sqrt(2), -1 / math.sqrt(2))
    for y in range(SIZE):
        for x in range(SIZE):
            gx = height[y][min(x + 1, SIZE - 1)] - height[y][max(x - 1, 0)]
            gy = height[min(y + 1, SIZE - 1)][x] - height[max(y - 1, 0)][x]
            shade = min(max(1 - body.relief * .5 * (gx * light[0] + gy * light[1]), .6), 1.4)
            c = color[y][x]
            px[x, y] = tuple(clamp(int(ch * shade * t)) for ch, t in zip(c[:3], body.tint)) + (int(c[3]),)

    if found_cracks:
        layer = Image.new("RGBA", (SIZE * 4, SIZE * 4))
        draw = ImageDraw.Draw(layer)
        for line in found_cracks:
            draw.line([(px_ * 4, py_ * 4) for px_, py_ in line], fill=body.crack_color + (150,), width=3, joint="curve")
        layer = layer.resize((SIZE, SIZE), Image.LANCZOS)
        out = Image.alpha_composite(out, mask_alpha(layer, out))

    for cx, cy, r in spots:
        dark = body.spot_color
        ring = (230, 110, 30) if body.kind != "gas" else (230, 240, 255)
        for y in range(SIZE):
            for x in range(SIZE):
                d = math.hypot(x + .5 - cx, (y + .5 - cy) * (1.6 if body.kind == "gas" else 1)) / r
                if d < 2.2:
                    c = px[x, y]
                    if body.kind == "gas":
                        c = mix(c, ring + (255,), smoothstep(1.6, 1.1, d) * .2)
                        c = mix(c, dark + (255,), smoothstep(1.1, .3, d) * .75)
                    else:
                        c = mix(c, ring + (255,), smoothstep(2.2, 1.2, d) * .55)
                        c = mix(c, dark + (255,), smoothstep(.7, .3, d))
                    px[x, y] = tuple(int(ch) for ch in c[:3]) + (px[x, y][3],)

    if body.clouds:
        cover = Image.new("RGBA", (SIZE, SIZE))
        cp = cover.load()
        for y in range(SIZE):
            for x in range(SIZE):
                u, v = (x + .5) / SIZE, (y + .5) / SIZE
                swirl = warp_y.fbm(u * 3, v * 3, 3) * 2.5
                n = clouds_noise.fbm(u * 5 + swirl, v * 5 - swirl * .6, 3)
                a = smoothstep(1 - body.clouds * .9, 1 - body.clouds * .9 + .08, n)
                if a > 0:
                    cp[x, y] = (245, 248, 252, int(255 * a))
        shadow = Image.new("RGBA", (SIZE, SIZE))
        shadow.putdata([(0, 0, 0, a // 3) for *_, a in cover.getdata()])
        out = Image.alpha_composite(out, mask_alpha(shadow.transform((SIZE, SIZE), Image.AFFINE, (1, 0, -1, 0, 1, -1)), out))
        out = Image.alpha_composite(out, mask_alpha(cover, out))

    if body.disc:
        out = disc(out, src)
    alpha = out.getchannel("A")
    out = out.convert("RGB").quantize(COLORS, Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).convert("RGBA")
    out.putalpha(alpha)
    return out


def mask_alpha(layer, base):
    """`layer` limited to where `base` is opaque, so overlays never paint outside a round body."""
    alphas = [min(a, b) for (*_, a), (*_, b) in zip(layer.getdata(), base.getdata())]
    layer = layer.copy()
    layer.putalpha(Image.new("L", layer.size))
    layer.putalpha(Image.frombytes("L", layer.size, bytes(alphas)))
    return layer


def disc(image, src):
    """Gives a round body its original outline, smoothed, and darkens it toward the lower right edge like a lit ball."""
    px = image.load()
    edge = Noise(99)
    for y in range(SIZE):
        for x in range(SIZE):
            ox, oy = (x + .5) / SIZE * src.w, (y + .5) / SIZE * src.h
            a = src.at(ox, oy)[3] / 255 + (edge.fbm(x / (6 * SCALE), y / (6 * SCALE)) - .5) * .3
            dx, dy = (x + .5) / SIZE - .44, (y + .5) / SIZE - .44
            lit = 1.15 - math.hypot(dx, dy) * 1.1
            c = px[x, y]
            px[x, y] = tuple(clamp(int(ch * lit)) for ch in c[:3]) + (255 if a > .5 else 0,)
    return image


def preview(names, made):
    tile = 128
    cols = 8
    rows = (len(names) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * (tile * 2 + 12), rows * (tile + 18)), (24, 24, 28, 255))
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        x, y = (i % cols) * (tile * 2 + 12), (i // cols) * (tile + 18)
        old = original(name).resize((tile, tile), Image.NEAREST)
        new = made[name].resize((tile, tile), Image.NEAREST)
        sheet.alpha_composite(old, (x, y))
        sheet.alpha_composite(new, (x + tile, y))
        draw.text((x, y + tile + 3), name.split("/")[-1], fill=(220, 220, 220, 255))
    path = ROOT / "build/preview/planets.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)
    print(path)


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    names = args or list(BODIES)
    made = {}
    for name in names:
        made[name] = generate(name, BODIES[name])
        made[name].save(ASSETS / (FOLDER + name + ".png"))
    if "--preview" in sys.argv:
        preview(names, made)


if __name__ == "__main__":
    main()
