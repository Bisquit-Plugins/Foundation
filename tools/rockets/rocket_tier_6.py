#!/usr/bin/env python3
"""The tier 6 rocket: a stainless two-stage stack after Starship on its Super Heavy booster.
usage: tools/rockets/rocket_tier_6.py

From the ground up: thirty-three bells under a dark engine section, the booster with four chines low and four
grid fins high, the vented hot-stage ring, and the ship with two aft flaps, two forward flaps and an ogive
nose. The ship's back half (azimuth 90 through 180 to 270) and the backs of its flaps carry the heat shield.
Heights that carry markings are multiples of 1/16 so paint lands on whole texels.
"""
from rocketkit import *
from modelkit import centroid

r = Rocket("rocket_tier_6", 6)

R = 1.05
SKIRT, AFT, CHECK = 0.25, 0.875, 1.1875
STAGE, SHIP, NOSE = 7.125, 7.5, 10.25
TIP = NOSE + 2.42
MARK = 6.34375
SEAT = 8.2
TILE0, TILE1 = 88.5, 271.5
COPPER = (150, 92, 58)
TILE, GROUT = (30, 31, 35), (52, 54, 60)


def h01(*keys):
    """A repeatable number in 0..1 for a tuple of integers."""
    v = 2166136261
    for k in keys:
        v = ((v ^ (int(k) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    v ^= v >> 15
    v = v * 2246822519 & 0xFFFFFFFF
    v ^= v >> 13
    return v / 4294967296


def shielded(q):
    return q.h >= SHIP and (q.a - TILE0) % 360 <= TILE1 - TILE0


def turned(layer, degrees):
    """`layer` turned around the hull, to keep its edges off texel centers."""
    def wrapped(q, c):
        a = q.a
        q.a = (a + degrees) % 360
        try:
            return layer(q, c)
        finally:
            q.a = a
    return wrapped


def ring_of(q):
    """The barrel ring a texel is in and its texel row inside that ring, counted from the weld below."""
    rows = (q.h - (0.125 if q.h < STAGE else 0.0)) * 16
    return math.floor(rows / 8), math.floor(rows) % 8


def sheets(q, c):
    """Stainless barrel rings: each ring and each sheet in it has its own sheen, brightening up to the weld
    above it, and the bright sheets reflect a little more sky."""
    ring, row = ring_of(q)
    count = 5 if q.h < STAGE else 7
    sector = 360 / count
    turn = (q.a + h01(ring, 7) * 360) % 360
    sheet, across = int(turn // sector), turn % sector / sector
    tone = (h01(ring, 1) - 0.5) * 20 + (h01(ring, sheet, 2) - 0.5) * 14
    tone += (across - 0.5) * (h01(ring, sheet, 5) - 0.5) * 34 + (row - 4) * 1.8
    tone += (h01(ring, int(q.a * q.r * q.s.density * math.pi / 360), 6) - 0.5) * 6
    if math.radians(turn % sector) * q.r * q.s.density < 1:
        tone -= 16
    if row == 0:
        tone -= 30
    elif row == 1:
        tone += 4
    tone -= 6 if q.h < STAGE else 0
    return (max(0, min(255, int(c[0] + tone))), max(0, min(255, int(c[1] + tone))), max(0, min(255, int(c[2] + tone * 1.2))))


def frost(y0, y1, strength):
    """A ragged band of frost on a cold tank."""
    def layer(q, c):
        ragged = (h01(int(q.a // 5), 11) - 0.5) * 0.22 + (h01(int(q.a // 19), 12) - 0.5) * 0.3
        lo, hi = y0 + ragged, y1 + ragged * 0.5
        if not lo < q.h < hi:
            return None
        edge = min(q.h - lo, hi - q.h)
        return mix(c, WHITE, min(1.0, strength * min(1.0, edge / 0.15) * (0.85 + 0.3 * q.rng.random())))
    return layer


def heat(y0, y1, strength):
    """Heat tint: soot and a bronze cast strongest at `y0`, gone at `y1`, in streaks."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        t = (1 - (q.h - y0) / (y1 - y0)) ** 1.5 * (0.65 + 0.7 * h01(int(q.a * q.r * 0.3), 5))
        return mix(mix(c, COPPER, min(0.3, 0.3 * t)), SOOT, min(0.8, strength * t))
    return layer


def shield(q, c):
    """Wear on the heat shield: every tile its own black, and a few paler replacements."""
    if not shielded(q):
        return None
    d = q.s.density
    row, column = int(q.h * d), int(q.arc(TILE0) * d)
    if row % 4 == 0 or column % 4 == 0:
        return None
    k = h01(row // 4, column // 4, 3)
    batch = int(h01(row // 24, 8) * 10) - 5
    return (78, 80, 88) if k < 0.012 else shade(c, int(k * 12) - 6 + batch)


def hatch(q, c):
    """The hatch leaf inside the door outline: a lighter sheet with two hinges."""
    across = q.arc(0) * q.s.density
    if not (8.3125 <= q.h < 9.1875 and abs(across) < 4):
        return None
    return DARK if across < -2 and int((q.h - 8.3125) * 16) in (2, 3, 10, 11) else shade(STEEL, 14)


def front_band(y0, y1):
    stripe = accent(y0, y1)
    return lambda q, c: None if shielded(q) else stripe(q, c)


def flap_layer(outlines):
    """Paint of a flap from its (distance, height) outline: tiles on the back, ribbed steel panels on the front
    with a bright leading edge."""
    def layer(q, c):
        d = q.s.density
        outline = next(o for o in outlines if min(p[1] for p in o) - 0.1 <= q.h <= max(p[1] for p in o) + 0.1)
        near = min(_segment(q.r, q.h, a, b) for a, b in zip(outline, outline[1:])) * d
        row, column = int(q.h * d), int(q.r * d)
        if q.p[2] > 0:
            c = GROUT if row % 4 == 0 or column % 4 == 0 else shade(TILE, int(h01(row // 4, column // 4, 9) * 12) - 6)
            return shade(c, -26) if near < 1 else c
        c = shade(c, (h01(row // 8, column // 5, 4) - 0.5) * 18 - 10)
        if column % 5 == 0 or row % 8 == 0:
            c = shade(c, -18)
        return shade(c, -34) if near < 1 else shade(c, 16) if near < 2 else c
    return layer


def knuckles(q, c):
    """A hinge in segments."""
    return shade(c, -40) if int(q.h * q.s.density) % 6 == 0 else None


def shrouds(q, c):
    """The engine section: a cover panel over every outer engine under a metal ring."""
    if q.h >= 0.8125:
        return shade(METAL, -30)
    if q.x % 5 == 0 or q.x == q.s.w - 1:
        return shade(c, -14)
    top = 0.75 - (0.0625 if q.x % 5 in (1, 4) else 0)
    return shade(c, 22 if q.h < top else 2)


def _segment(x, y, a, b):
    ax, ay, bx, by = *a, *b
    t = max(0.0, min(1.0, ((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2)))
    return math.hypot(x - ax - (bx - ax) * t, y - ay - (by - ay) * t)


def vent(s, x, y, rng):
    """The hot-stage ring: a wall of vertical slots between two flanges."""
    if 0 < y < s.h - 1 and x < s.w - 1 and x % 5 in (1, 2, 3):
        return (0, 0, 0, 0)
    return shade(METAL, (-34 if y in (0, s.h - 1) else -10) + rng.randint(-4, 4))


ENGINES = ([(0.17, 60 + 120 * k) for k in range(3)] + [(0.52, 18 + 36 * k) for k in range(10)]
           + [(0.9, 9 + 18 * k) for k in range(20)])


def plate(s, x, y, rng):
    """The heat shield over the engines: blanket squares, mounting rings and a collar around every bell."""
    p = s.world(x, y)
    radius = math.hypot(p[0], p[2])
    c = shade(DARK, 6 if (x // 3 + y // 3) % 2 else -6)
    if abs(radius - 0.34) < 0.04 or abs(radius - 0.9) < 0.035 or abs(radius - 0.52) < 0.035:
        c = shade(METAL, -40)
    if any(math.dist((p[0], p[2]), azimuth_point(az, er, 0)[::2]) < 0.1 for er, az in ENGINES):
        c = shade(METAL, -14)
    return shade(c, rng.randint(-5, 5))


YELLOW = (236, 178, 34)
INK = shade(STEEL, -78)
MARKS = {"k": DARK, "m": METAL, "o": ORANGE, "y": YELLOW, "b": BLACK, "#": INK}
# A quick-disconnect plate between hazard stripes, a rescue arrow, and stencil lines.
PLATE = (
    "yb.kkkkkkk.yb",
    "by.kmmkmmk.by",
    "yb.kmmkmmk.yb",
    "by.kkkkkok.by",
    "yb.kmkmkkk.yb",
    "by.kkkkkkk.by",
)
ARROW = ("..o..", "...o.", "ooooo", "...o.", "..o..")
STENCIL = ("##.#.###", "........", "#.###.##", "........", "###.#.#.")


def frame(azimuth, y0, y1, width, line=shade(STEEL, -52)):
    """The outline of a panel `width` texels wide between two heights."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        d = q.s.density
        across = q.arc(azimuth) * d + width / 2
        if not 0 <= across < width:
            return None
        return line if across < 1 or across >= width - 1 or (q.h - y0) * d < 1 or (y1 - q.h) * d <= 1 else None
    return layer


def stiffened(y0, y1):
    """A structural band between two tanks: darker, with closely spaced stringers and a rivet row at each edge."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        d = q.s.density
        if (q.h - y0) * d < 1 or (y1 - q.h) * d <= 1:
            return shade(c, -34 if q.x % 2 else -8)
        return shade(c, -24 if q.x % 3 == 0 and q.x < q.s.w - 1 else -10)
    return layer


def stringers(y0, y1):
    """Faint vertical stringers under the skin of a reinforced section."""
    return lambda q, c: shade(c, -11) if y0 <= q.h < y1 and q.x % 3 == 0 and q.x < q.s.w - 1 else None


def antenna(azimuth, y):
    """A flat antenna tile, four texels square."""
    def layer(q, c):
        across, up = q.arc(azimuth) * q.s.density + 2, (q.h - y) * q.s.density + 2
        if not (0 <= across < 4 and 0 <= up < 4):
            return None
        return METAL if 1 <= across < 3 and 1 <= up < 3 else DARK
    return layer


def vented(azimuth, y, length=0.45):
    """A small vent with a streak of frost running down from it."""
    def layer(q, c):
        d = q.s.density
        across, down = q.arc(azimuth) * d + 1, (y - q.h) * d
        if not 0 <= across < 2 or not -1 <= down < length * d:
            return None
        return BLACK if down < 0 else mix(c, WHITE, 0.6 * (1 - down / (length * d)))
    return layer


AFT_FLAP = [(0.98, 7.5625), (1.62, 7.5625), (1.7, 7.66), (1.7, 8.4375), (0.98, 9.3125)]
FORE_FLAP = [(0.98, 10.375), (1.5, 10.375), (1.5, 10.75), (0.76, 11.5)]

r.materials.update({
    "steel": paint(
        STEEL, sheets,
        frost(1.9, 4.25, 0.5), frost(4.7, 5.5, 0.45),
        stiffened(4.3125, 4.625), stringers(5.625, 7.0625),
        antenna(-60, 9.125), antenna(-56.25, 7.8125), antenna(112.5, 5.125), antenna(292.5, 5.125),
        heat(CHECK, 2.4, 0.6), heat(SHIP, 7.9, 0.3),
        band(7.0625, STAGE, shade(STEEL, -60)),
        vented(337.5, 4.25), vented(200, 5.5, 0.3), vented(30, 11.6, 0.3), vented(-30, 11.6, 0.3),
        stamp(PLATE, 0, 1.6875, MARKS), stamp(PLATE, 22.5, 7.8125, MARKS),
        crate(-34.4, 8.65625) if CARGO else stamp(ARROW, -31, 8.71875, MARKS), stamp(STENCIL, 30, 8.71875, MARKS),
        stamp(STENCIL, 67.5, 2.21875, MARKS), stamp(STENCIL, 247.5, 2.21875, MARKS),
        frame(90, 1.5, 2.0, 9), frame(270, 1.5, 2.0, 9), frame(0, 10.75, 11.0, 14),
        tiles(TILE0, TILE1, SHIP, 99), shield,
        front_band(10.0, NOSE),
        turned(checker(AFT, AFT + 0.3, sectors=16), 1.0),
        numeral(6, 0, MARK, scale=3), numeral(6, 180, MARK, scale=3),
        emblem(90, MARK), emblem(270, MARK),
        hatch, door(0, 8.3125, 9.1875, 0.55),
        band(NOSE + 2.3, 99, shade(DARK, 10)),
        seams=0, sectors=0, soot=0, noise=3),
    "aft": paint(DARK, shrouds, seams=0, sectors=0),
    "chine": paint(mix(STEEL, DARK, 0.2), heat(CHECK, 2.4, 0.6), seams=0.5, sectors=0, soot=0, outline=-26),
    "flap": paint(STEEL, flap_layer([AFT_FLAP, FORE_FLAP]), seams=0, sectors=0, soot=0, outline=0),
    "hinge": paint(shade(STEEL, -22), tiles(TILE0, TILE1, SHIP, 99), knuckles, seams=0, sectors=0, soot=0, outline=0),
    "raceway": paint(shade(METAL, -24), seams=0.5, sectors=0, soot=0, outline=0),
    "lattice": lambda s, x, y, rng: shade(DARK if x % 3 == 0 else (104, 108, 116), rng.randint(-4, 4) - 14 * y),
    "collar": lambda s, x, y, rng: shade(METAL, rng.randint(-4, 4) - (34 if x % 4 == 0 else 16)),
    "vent": vent,
    "plate": plate,
})

# Booster
booster = [(AFT, R), (STAGE, R)]
r.body([(SKIRT, R), (AFT, R)], "aft")
r.body(booster, "steel")
r.face("body", "plate", [azimuth_point(360 * k / 16, R, 0.4) for k in range(16)], center=(0, 1, 0))
r.revolve("body", [(0.34, 0.7), (0.4, 0.68)], "metal", 16, inside=True)
r.revolve("body", [(0.34, 0.7), (0.34, 0.74)], "metal", 16)
r.revolve("body", [(0.34, 0.74), (0.4, 0.76)], "metal", 16)
r.revolve("body", [(0.36, 0.33), (0.4, 0.36)], "metal", 6, caps=("metal", None))
for k in range(20):
    place = radial(18 * k)
    r.placed_box("body", (0.75, 0.35, -0.02), (1.02, 0.41, 0.02), "metal", place, {"+y": None})
    if k % 2 == 0:
        r.placed_box("body", (0.3, 0.35, -0.02), (0.69, 0.41, 0.02), "metal", place, {"+y": None})
for distance, azimuth in ENGINES:
    x, _, z = azimuth_point(azimuth, distance, 0)
    r.nozzle(x, z, 0.42, 0.0, 0.05, 0.125, n=8, flame=False)
r.flame(0, 0, 0, 0.3)
for k in range(6):
    x, _, z = azimuth_point(60 * k, 0.68, 0)
    r.flame(x, 0, z, 0.3)


def chine(azimuth, y0, y1, ramp=0.3, out=1.22, base=0.17, top=0.07):
    """A long strake on the hull with ramped ends."""
    place = radial(azimuth)
    for side in (-1, 1):
        low, high = place((0.99, y0 + ramp, side * base)), place((0.99, y1 - ramp, side * base))
        t0, t1 = place((out, y0 + ramp, side * top)), place((out, y1 - ramp, side * top))
        r.face("body", "chine", [low, t0, t1, high])
        r.face("body", "chine", [place((1.0, y0, side * top)), t0, low])
        r.face("body", "chine", [place((1.0, y1, side * top)), t1, high])
    for a, b in ((y0 + ramp, y1 - ramp), (y0, y0 + ramp), (y1 - ramp, y1)):
        xa, xb = (1.0 if a == y0 else out), (1.0 if b == y1 else out)
        r.face("body", "chine", [place((xa, a, -top)), place((xa, a, top)), place((xb, b, top)), place((xb, b, -top))])


def grid_fin(azimuth, y, thick=0.14, reach=0.625, width=0.8125):
    """A lattice fin lying flat, held by a bracket on the hull."""
    place = radial(azimuth)
    along, out = sub(place((0, 0, 1)), place((0, 0, 0))), sub(place((1, 0, 0)), place((0, 0, 0)))
    x0, x1, w = 1.07, 1.07 + reach, width / 2
    for level in (y - thick / 2, y + thick / 2):
        r.face("body", "grid", [place((x0, level, -w)), place((x1, level, -w)), place((x1, level, w)), place((x0, level, w))],
               right=along, up=out)
    for a, b in (((x0, -w), (x1, -w)), ((x1, -w), (x1, w)), ((x1, w), (x0, w)), ((x0, w), (x0, -w))):
        r.face("body", "lattice", [place((a[0], y - thick / 2, a[1])), place((b[0], y - thick / 2, b[1])),
                                place((b[0], y + thick / 2, b[1])), place((a[0], y + thick / 2, a[1]))])
    r.placed_box("body", (0.98, y - 0.14, -0.2), (1.09, y + 0.14, 0.2), "dark", place)
    r.tube("body", place((1.02, y - 0.4, 0)), place((1.5, y - 0.05, 0)), 0.035, "dark", 4)


for azimuth in (45, 135, 225, 315):
    chine(azimuth, 1.3, 3.7)
    grid_fin(azimuth, 6.6)


def raceway(azimuth, y0, y1):
    """A cable cover up the hull between two junction boxes. The hull stands farther out on a corner of its
    sixteen sides (a multiple of 22.5) than in the middle of one."""
    place = radial(azimuth)
    out = 1.095 if azimuth % 22.5 == 0 else 1.075
    r.placed_box("body", (1.0, y0, -0.05), (out, y1, 0.05), "raceway", place)
    for y in (y0, y1):
        r.placed_box("body", (1.0, y - 0.07, -0.09), (out + 0.025, y + 0.07, 0.09), "dark", place)


raceway(168.75, 1.4, 5.55)
raceway(22.5, 2.1, 4.47)
for azimuth in (90, 270):
    r.tube("body", azimuth_point(azimuth, 1.0, 6.95), azimuth_point(azimuth, 1.2, 6.95), 0.05, "metal", 6, caps=(None, "metal"))
for k in range(8):
    r.placed_box("body", (1.0, SKIRT, -0.07), (1.1, 0.44, 0.07), "metal", radial(22.5 + 45 * k))

# Hot-stage ring
r.body([(STAGE, R), (SHIP, R)], "vent")
r.body([(STAGE, 0.93), (SHIP, 0.8)], "black")
for y in (STAGE, SHIP):
    r.body([(y - 0.04, R), (y - 0.04, R + 0.035), (y + 0.04, R + 0.035), (y + 0.04, R)], "collar")
r.face("body", "dark", [azimuth_point(360 * k / 16, R, STAGE) for k in range(16)])

# Ship
barrel = [(SHIP, R), (NOSE, R)]
rho = (R * R + 2.45 ** 2) / (2 * R)
nose = [(NOSE + o, math.sqrt(rho * rho - o * o) + R - rho) for o in (0, 0.4, 0.8, 1.2, 1.55, 1.85, 2.1, 2.3)]
nose += [(NOSE + 2.38, 0.07), (TIP, 0.0)]
r.body(barrel, "steel", caps=("dark", None))
r.body(nose, "steel")
glazing = [(SHIP, R - 0.03), (NOSE, R - 0.03)]
r.porthole(0, SEAT + 1.55, 0.2, glazing)
for azimuth in (-33.75, 33.75):
    r.porthole(azimuth, SEAT + 1.55, 0.13, glazing)


def flap(outline, azimuth, root=0.12, tip=0.05):
    """A flap in the plane through the axis, thick at the hull and thin at its outer edge."""
    place = radial(azimuth)
    far = max(x for x, _ in outline)
    half = lambda x: (root + (tip - root) * (x - 0.98) / (far - 0.98)) / 2
    front = [place((x, y, -half(x))) for x, y in outline]
    back = [place((x, y, half(x))) for x, y in outline]
    middle = centroid(front + back)
    r.face("body", "flap", front, middle)
    r.face("body", "flap", back, middle)
    for i in range(len(outline) - 1):
        r.face("body", "flap", [front[i], front[i + 1], back[i + 1], back[i]], middle)


for azimuth in (90, 270):
    flap(AFT_FLAP, azimuth)
    flap(FORE_FLAP, azimuth)
    r.tube("body", azimuth_point(azimuth, 1.03, 7.55), azimuth_point(azimuth, 1.03, 9.3), 0.1, "hinge", 8, caps=("hinge", "hinge"))
    for (y0, y1) in ((10.36, 10.95), (10.95, 11.52)):
        r.tube("body", azimuth_point(azimuth, hull_at(nose, y0)[0] - 0.02, y0),
               azimuth_point(azimuth, hull_at(nose, y1)[0] - 0.02, y1), 0.07, "hinge", 6, caps=("hinge", "hinge"))
raceway(56.25, 7.7, 9.3)

r.tube("body", (0, TIP - 0.03, 0), (0, TIP + 0.12, 0), 0.02, "dark", 4)
r.beacon((0, TIP + 0.16, 0))

r.finish(seat=(0, SEAT, 0), hitbox=(2.1, round(TIP, 2)))
