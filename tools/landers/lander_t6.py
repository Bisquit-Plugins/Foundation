#!/usr/bin/env python3
"""Mars lander after the tier 6 ship on the Spire layout: a tall steel cylinder with an ogive nose that stands
on three swept delta fins.

Dressed as the tier 6 ship: brushed steel barrel in welded rings, black heat shield tiles over the back
(azimuth 140 through 180 to 220) and on the back fin, the checker ring over the skirt, the orange band under
the nose, the hatch and three portholes at the front, the 6 and the emblem on the sides, and two forward
canards shaped like the ship's forward flaps on hinges. Three bells under the base glow while landing; flood
lights sit low on the skirt and navigation lamps on the canard tips.
"""
from landerkit import *
from modelkit import centroid
from rocketkit import Rocket, hull_at, stamp, numeral, accent, SOOT

R = 0.62
BASE, NOSE = 0.3125, 2.5
TIP = NOSE + 1.375
SEAT = 0.5
TILE0, TILE1 = 140, 220
COPPER = (150, 92, 58)
TILE, GROUT = (30, 31, 35), (52, 54, 60)
INK = shade(STEEL, -78)
MARKS = {"k": DARK, "m": METAL, "o": ORANGE, "y": YELLOW, "b": BLACK, "#": INK}
PLATE = (
    "yb.kkkkkkk.yb",
    "by.kmmkmmk.by",
    "yb.kmmkmmk.yb",
    "by.kkkkkok.by",
)
ARROW = ("..o..", "...o.", "ooooo", "...o.", "..o..")
STENCIL = ("##.#.###", "........", "#.###.##", "........", "###.#.#.")


def h01(*keys):
    v = 2166136261
    for k in keys:
        v = ((v ^ (int(k) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    v ^= v >> 15
    v = v * 2246822519 & 0xFFFFFFFF
    v ^= v >> 13
    return v / 4294967296


def shielded(q):
    return q.h >= BASE and (q.a - TILE0) % 360 <= TILE1 - TILE0


def sheets(q, c):
    """Stainless barrel rings half a block high, each sheet with its own sheen, as on the tier 6 hull."""
    rows = q.h * 16
    ring, row = math.floor(rows / 8), math.floor(rows) % 8
    sector = 360 / 7
    turn = (q.a + h01(ring, 7) * 360) % 360
    sheet, across = int(turn // sector), turn % sector / sector
    tone = (h01(ring, 1) - 0.5) * 20 + (h01(ring, sheet, 2) - 0.5) * 14
    tone += (across - 0.5) * (h01(ring, sheet, 5) - 0.5) * 34 + (row - 4) * 1.8
    tone += (h01(ring, int(q.a * q.r * q.s.density * math.pi / 360), 6) - 0.5) * 6
    if math.radians(turn % sector) * q.r * q.s.density < 1:
        tone -= 16
    tone += -30 if row == 0 else 4 if row == 1 else 0
    return (max(0, min(255, int(c[0] + tone))), max(0, min(255, int(c[1] + tone))), max(0, min(255, int(c[2] + tone * 1.2))))


def heat(y0, y1, strength):
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        t = (1 - (q.h - y0) / (y1 - y0)) ** 1.5 * (0.65 + 0.7 * h01(int(q.a * q.r * 0.3), 5))
        return mix(mix(c, COPPER, min(0.3, 0.3 * t)), SOOT, min(0.8, strength * t))
    return layer


def tiled(q, c):
    """The heat shield: black tiles in grout, every tile its own black and a few paler replacements."""
    if not shielded(q):
        return None
    d = q.s.density
    row, column = int(q.h * d), int(q.arc(TILE0) * d)
    if row % 4 == 0 or column % 4 == 0:
        return GROUT
    k = h01(row // 4, column // 4, 3)
    batch = int(h01(row // 24, 8) * 10) - 5
    return (78, 80, 88) if k < 0.012 else shade(TILE, int(k * 12) - 6 + batch)


def hatch(y0, y1, half):
    """The hatch leaf inside the door outline: a lighter sheet with two hinges on its left."""
    def layer(q, c):
        across = q.arc(0) * q.s.density
        if not (y0 <= q.h < y1 and abs(across) < half):
            return None
        row = int((q.h - y0) * 16)
        return DARK if across < -half + 2 and row in (2, 3, 10, 11) else shade(STEEL, 14)
    return layer


def front_band(y0, y1):
    stripe = accent(y0, y1)
    return lambda q, c: None if shielded(q) else stripe(q, c)


def antenna(azimuth, y):
    def layer(q, c):
        across, up = q.arc(azimuth) * q.s.density + 2, (q.h - y) * q.s.density + 2
        if not (0 <= across < 4 and 0 <= up < 4):
            return None
        return METAL if 1 <= across < 3 and 1 <= up < 3 else DARK
    return layer


def vented(azimuth, y, length=0.3):
    def layer(q, c):
        d = q.s.density
        across, down = q.arc(azimuth) * d + 1, (y - q.h) * d
        if not 0 <= across < 2 or not -1 <= down < length * d:
            return None
        return BLACK if down < 0 else mix(c, WHITE, 0.6 * (1 - down / (length * d)))
    return layer


def _segment(x, y, a, b):
    ax, ay, bx, by = *a, *b
    t = max(0.0, min(1.0, ((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2)))
    return math.hypot(x - ax - (bx - ax) * t, y - ay - (by - ay) * t)


def flap_layer(outlines):
    """Tiles on the back of a flap, ribbed steel panels on the front with a bright leading edge."""
    def layer(q, c):
        d = q.s.density
        outline = next(o for o in outlines if min(p[1] for p in o) - 0.1 <= q.h <= max(p[1] for p in o) + 0.1)
        near = min(_segment(q.r, q.h, a, b) for a, b in zip(outline, outline[1:])) * d
        row, column = int(q.h * d), int(q.r * d)
        if shielded(q) or (q.p[2] > 0 and q.h > NOSE):
            c = GROUT if row % 4 == 0 or column % 4 == 0 else shade(TILE, int(h01(row // 4, column // 4, 9) * 12) - 6)
            return shade(c, -26) if near < 1 else c
        c = shade(c, (h01(row // 8, column // 5, 4) - 0.5) * 18 - 10)
        if column % 5 == 0 or row % 8 == 0:
            c = shade(c, -18)
        return shade(c, -34) if near < 1 else shade(c, 16) if near < 2 else c
    return layer


def knuckles(q, c):
    return shade(c, -40) if int(q.h * q.s.density) % 5 == 0 else None


def underside(s, x, y, rng):
    """The aft dome under the engines: blanket squares and a collar around every bell."""
    p = s.world(x, y)
    c = shade(DARK, 6 if (x // 3 + y // 3) % 2 else -6)
    radius = math.hypot(p[0], p[2])
    if abs(radius - 0.5) < 0.025:
        c = shade(METAL, -40)
    if any(math.dist((p[0], p[2]), azimuth_point(a, 0.3, 0)[::2]) < 0.17 for a in (0, 120, 240)):
        c = shade(METAL, -14)
    return shade(c, rng.randint(-5, 5))


class Ship(Lander):
    cargo = False
    porthole = Rocket.porthole
    _holed = Rocket._holed

    def __init__(self):
        super().__init__("lander_t6", "Dustjumper")
        self.holes, self.plates = [], []

    def finish(self):
        self.materials = {name: painter if name in ("glass", "burn", "beacon", "light", "green", "port")
                          else self._holed(painter) for name, painter in self.materials.items()}
        super().finish()


m = Ship()

barrel = [(BASE, R), (NOSE, R)]
length = TIP - NOSE - 0.05
rho = (R * R + length ** 2) / (2 * R)
NOSE_PROFILE = [(NOSE + o, math.sqrt(rho * rho - o * o) + R - rho) for o in (0, 0.25, 0.5, 0.75, 0.95, 1.1, 1.22)]
NOSE_PROFILE += [(TIP - 0.05, 0.05), (TIP, 0.0)]
ROOT = lambda y: hull_at(NOSE_PROFILE, y)[0] - 0.02
F0, F1 = NOSE + 0.125, NOSE + 0.6875
CANARD = [(ROOT(F0), F0), (0.98, F0), (0.98, F0 + 0.22), (ROOT(F1), F1)]
FIN = [(R - 0.05, BASE - 0.01), (R - 0.02, 1.625), (1.36, 0.0), (1.06, 0.0)]

m.materials.update({
    "steel": paint(
        STEEL, sheets,
        heat(BASE, 0.8, 0.35),
        antenna(-45, 2.625), antenna(-22.5, 0.8125), vented(30, NOSE + 0.5), vented(-30, NOSE + 0.5),
        stamp(ARROW, -36, 1.0625, MARKS), stamp(STENCIL, 180, 2.0, {"#": shade(TILE, 40)}),
        checker(BASE, BASE + 0.1875, sectors=16),
        tiled,
        front_band(NOSE - 0.1875, NOSE),
        numeral(6, 270, 1.875), emblem(95, 1.9375),
        hatch(0.625, 1.5, 4), door(0, 0.625, 1.5, 0.55),
        band(TIP - 0.1, 99, shade(DARK, 10)),
        seams=0, sectors=0, soot=0, noise=3),
    "flap": paint(STEEL, flap_layer([FIN, CANARD]), heat(0, 0.7, 0.4), seams=0, sectors=0, soot=0, outline=0),
    "hinge": paint(shade(STEEL, -22), knuckles, seams=0, sectors=0, soot=0, outline=0),
    "underside": underside,
    "light": FAMILY["light"],
})

# Hull: aft skirt, barrel, nose
m.revolve("body", [(BASE - 0.05, R - 0.04), (BASE, R)], "dark", 16)
m.face("body", "underside", [azimuth_point(360 * k / 16, R - 0.04, BASE - 0.05) for k in range(16)], center=(0, 1, 0))
m.revolve("body", barrel, "steel", 16)
m.revolve("body", NOSE_PROFILE, "steel", 16)

# Portholes at the pilot's head, as on the ship
glazing = [(BASE, R - 0.02), (NOSE, R - 0.02)]
m.porthole(0, 2.0, 0.13, glazing)
for azimuth in (-33.75, 33.75):
    m.porthole(azimuth, 2.0, 0.085, glazing)


def plate(outline, azimuth, root, tip):
    """A plate in the plane through the axis, `root` thick at the hull and `tip` at its far edge."""
    place = radial(azimuth)
    near, far = min(x for x, _ in outline), max(x for x, _ in outline)
    half = lambda x: (root + (tip - root) * (x - near) / (far - near)) / 2
    front = [place((x, y, -half(x))) for x, y in outline]
    back = [place((x, y, half(x))) for x, y in outline]
    middle = centroid(front + back)
    m.face("body", "flap", front, middle)
    m.face("body", "flap", back, middle)
    for i in range(len(outline)):
        j = (i + 1) % len(outline)
        m.face("body", "flap", [front[i], front[j], back[j], back[i]], middle)


# Three swept delta fins as the landing gear, hinged to the barrel, with footpads
for azimuth in (60, 180, 300):
    plate(FIN, azimuth, 0.1, 0.06)
    m.tube("body", azimuth_point(azimuth, R + 0.015, BASE + 0.04), azimuth_point(azimuth, R + 0.015, 1.58), 0.05, "hinge", 8,
           caps=("hinge", "hinge"))
    m.revolve("body", [(0.0, 0.15), (0.05, 0.15), (0.1, 0.07)], "dark", 8, azimuth_point(azimuth, 1.21, 0)[::2],
              caps=("dark", None))

# Forward canards after the ship's forward flaps
for azimuth in (90, 270):
    plate(CANARD, azimuth, 0.07, 0.035)
    m.tube("body", azimuth_point(azimuth, ROOT(F0) + 0.02, F0 + 0.02), azimuth_point(azimuth, ROOT(F1) + 0.02, F1 - 0.02),
           0.045, "hinge", 6, caps=("hinge", "hinge"))
    m.lamp(azimuth_point(azimuth, 0.99, F0 + 0.11), 0.05, "beacon" if azimuth == 270 else "green")

# Main engines: three sea-level bells under the base
for azimuth in (0, 120, 240):
    x, _, z = azimuth_point(azimuth, 0.3, 0)
    m.nozzle(x, z, BASE - 0.05, 0.05, 0.06, 0.15, n=12)

# Flood lights low on the skirt between the fins
for azimuth in (0, 120, 240):
    m.lamp(azimuth_point(azimuth, R + 0.02, BASE + 0.03), 0.06, "light")

# Tip: dark nose cap, mast and beacon
m.tube("body", (0, TIP - 0.02, 0), (0, TIP + 0.08, 0), 0.015, "dark", 4)
m.lamp((0, TIP + 0.11, 0), 0.07, "beacon")

m.finish()
