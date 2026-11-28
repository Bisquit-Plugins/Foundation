#!/usr/bin/env python3
"""Shared kit of the landers, one per rocket tier: materials and the Lander model class.

Entity space: one unit is one block, the ground is y 0, the front is -z. Groups: `body`, `glass` (translucent),
`lights` (full bright) and `burn` (engine glow, drawn while descending).
"""
import math
import os
import sys

TOOLS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
sys.path.insert(0, TOOLS)
sys.path.insert(0, os.path.join(TOOLS, "rockets"))
import modelkit  # noqa: E402

from modelkit import Model, add, azimuth_point, cross, mix, mul, norm, shade, sub  # noqa: E402
from rocketkit import (BLACK, DARK, FAMILY, METAL, ORANGE, WHITE, YELLOW, STEEL, _brushed, band, checker,  # noqa: E402
                       door, emblem, flat, hazard, ogive, paint, radial, stripe, tiles)

GOLD, RUST, SAND, TAN = (214, 168, 64), (150, 70, 44), (196, 128, 82), (206, 178, 128)


def _r(s, x, y):
    return math.hypot(x - (s.w - 1) / 2, y - (s.h - 1) / 2) / (min(s.w, s.h) / 2)


def foil(s, x, y, rng):
    """Crinkled gold insulation blanket."""
    wave = math.sin(x * 1.3 + math.sin(y * 0.7) * 2) + math.sin(y * 1.1 + x * 0.4)
    c = shade(GOLD, int(wave * 14) + rng.randint(-8, 8))
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        c = shade(c, -40)
    return c


def port(s, x, y, rng):
    """An opaque round window with a metal rim, for flat discs."""
    r = _r(s, x, y)
    if r > 1.0:
        return (0, 0, 0, 0)
    if r > 0.78:
        return shade(METAL, -20 if r > 0.9 else 0)
    c = mix((110, 170, 210), (24, 44, 80), y / max(1, s.h))
    return mix(c, (225, 240, 250), 0.4) if (x + y) % 7 < 1 else c


def shield(s, x, y, rng):
    """Charred ablative heat shield in hexagonal cells."""
    q = (x / 3.0, y / 2.6)
    row = int(q[1])
    col = int(q[0] + (0.5 if row % 2 else 0))
    edge = (q[1] % 1) < 0.25 or ((q[0] + (0.5 if row % 2 else 0)) % 1) < 0.18
    base = mix((70, 46, 36), (30, 26, 26), ((col * 7 + row * 3) % 5) / 5)
    return shade((22, 20, 20) if edge else base, rng.randint(-5, 5))


def solar(s, x, y, rng):
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        return shade((196, 200, 206), rng.randint(-4, 4))
    if (x - 1) % 6 == 0 or (y - 1) % 6 == 0:
        return (150, 160, 182)
    return shade(mix((34, 62, 150), (20, 36, 104), ((x % 6) + (y % 6)) / 12), rng.randint(-6, 6))


def fabric(base):
    """Inflated woven fabric: soft quilting lines."""
    def painter(s, x, y, rng):
        c = base
        if y % 6 == 0 or x % 10 == 0:
            c = shade(c, -26)
        return shade(c, rng.randint(-6, 6))
    return painter


def glass(s, x, y, rng):
    c = mix((140, 200, 235), (50, 90, 140), y / max(1, s.h))
    if (x + y) % 11 < 2:
        c = mix(c, (230, 245, 255), 0.4)
    return c + (110,)


def grille(s, x, y, rng):
    edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
    return shade((48, 50, 54) if edge or y % 2 else (22, 23, 26), rng.randint(-3, 3))


BASE = dict(FAMILY)
BASE.update({
    "foil": foil, "port": port, "shield": shield, "solar": solar, "glass": glass, "grille": grille,
    "rust": paint(RUST, seams=0.5, sectors=6, soot=0.6),
    "plain": paint(WHITE, seams=0, sectors=0, soot=0),
    "steel": paint(STEEL, _brushed, seams=0.5, sectors=8, soot=0.6),
    "orange": flat(ORANGE),
    "green": lambda s, x, y, rng: (90, 255, 120),
})


class Lander(Model):
    def __init__(self, number, title):
        super().__init__(number if isinstance(number, str) else f"lander_{number}", "landerkit", atlas=512)
        self.title = title
        self.materials = dict(BASE)

    def leg(self, a, hip_r, hip_y, foot_r, strut_y=None, radius=0.06, pad=0.2, center=(0.0, 0.0)):
        """A landing leg at azimuth `a`: a main strut from the hip down to a footpad, and a brace."""
        hip = azimuth_point(a, hip_r, hip_y, center)
        foot = azimuth_point(a, foot_r, 0.12, center)
        self.tube("body", hip, foot, radius, "metal", 6)
        if strut_y is not None:
            knee = azimuth_point(a, hip_r + (foot_r - hip_r) * 0.55, hip_y + (0.12 - hip_y) * 0.55, center)
            self.tube("body", azimuth_point(a, hip_r * 0.8, strut_y, center), knee, radius * 0.7, "dark", 6)
        self.revolve("body", [(0.0, pad), (0.06, pad), (0.12, pad * 0.45)], "dark", 8, (foot[0], foot[2]), caps=("dark", None))

    def nozzle(self, x, z, top, exit, throat, mouth, n=10):
        length = top - exit
        profile = [(exit + length * (1 - t), throat + (mouth - throat) * math.sqrt(t)) for t in (1.0, 0.55, 0.2, 0.0)]
        self.revolve("body", profile, "nozzle", n, (x, z))
        self.face("body", "dark", [azimuth_point(-360 * k / n, throat, top, (x, z)) for k in range(n)])
        glow = [azimuth_point(-360 * k / n, mouth * 0.9, exit + length * 0.15, (x, z)) for k in range(n)]
        self.face("burn", "burn", glow, right=(1, 0, 0), up=(0, 0, 1))

    def window(self, at, normal, radius, n=12):
        """An opaque round window disc on a hull, facing `normal`."""
        normal = norm(normal)
        along = norm(cross((0, 1, 0), normal)) if abs(normal[1]) < 0.95 else (1, 0, 0)
        up = cross(normal, along)
        middle = add(at, mul(normal, 0.03))
        pts = [add(middle, add(mul(along, math.cos(2 * math.pi * k / n) * radius), mul(up, math.sin(2 * math.pi * k / n) * radius)))
               for k in range(n)]
        self.face("body", "port", pts, sub(middle, normal), right=along, up=up)

    def radial_window(self, a, r, y, radius, lean=0.0):
        out = sub(azimuth_point(a, 1, 0), (0, 0, 0))
        self.window(azimuth_point(a, r, y), add(out, (0, lean, 0)), radius)

    def lamp(self, at, size=0.07, material="beacon"):
        h = size / 2
        self.box("lights", sub(at, (h, h, h)), add(at, (h, h, h)), material)

    def finish(self):
        self.pack()
        self.paint(self.materials)
        self.write()
        lo, hi = self.bounds()
        print(f"{self.name}: {self.title}, {len(self.surfaces)} surfaces, {self.vertices} vertices, "
              f"size {hi[0] - lo[0]:.2f} x {hi[1] - lo[1]:.2f} x {hi[2] - lo[2]:.2f}")


