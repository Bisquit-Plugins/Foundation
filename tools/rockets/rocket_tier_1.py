#!/usr/bin/env python3
"""The tier 1 rocket, after Mercury-Redstone: a constant-diameter booster on four swept fins with jet vanes and
air rudders, the dark shingled capsule on its clamp ring and the orange escape tower.
usage: tools/rockets/rocket_tier_1.py"""
from rocketkit import *
from modelkit import centroid

PX = 1 / 16
# The hull is exactly 60 texels around, so markings centered on the front, back and sides fall on whole texels.
R = 60 / (2 * math.pi * 16)
HALF = math.degrees(PX / 2 / R)
SKIRT, TAIL, CHECK, JOINT, BAND, TOP = 5 * PX, 13 * PX, 18 * PX, 35 * PX, 47 * PX, 51 * PX
CLAMP, SHIELD, CONE, NECK, CAN = 51 * PX, 52 * PX, 62 * PX, 65 * PX, 67 * PX
SEAT = 1.0
EYE = 41 * PX
MARK = 27 * PX
FINS = (45, 135, 225, 315)
RACEWAY, VENT = 213.75, 146.25

r = Rocket("rocket_tier_1", 1, atlas=256)


def plain(color, noise=4):
    return lambda s, x, y, rng: shade(color, rng.randint(-noise, noise))


def loft(a, b, ra, rb, material, n=6, caps=(None, None), group="body"):
    """A cone or cylinder between two points, for canted nozzles and pipes that change width."""
    axis = norm(sub(b, a))
    side = norm(cross(axis, (0, 1, 0) if abs(axis[1]) < 0.9 else (1, 0, 0)))
    other = cross(axis, side)
    rings = [[add(p, add(mul(side, math.cos(2 * math.pi * k / n) * radius), mul(other, math.sin(2 * math.pi * k / n) * radius)))
              for k in range(n)] for p, radius in ((a, ra), (b, rb))]
    r.solid(group, rings, material, caps)


def collar(y0, y1, inner, outer, material, n=16):
    """A ring standing out from the hull."""
    r.revolve("body", [(y0, inner), (y0, outer), (y1, outer), (y1, inner)], material, n)


def wedge(outline, azimuth, root, tip, material):
    """A fin plate that thins from half-thickness `root` at its innermost point to `tip` at its outermost."""
    place = radial(azimuth)
    x0, x1 = min(x for x, _ in outline), max(x for x, _ in outline)
    half = lambda x: root + (tip - root) * (x - x0) / (x1 - x0)
    front = [place((x, y, -half(x))) for x, y in outline]
    back = [place((x, y, half(x))) for x, y in outline]
    center = centroid(front + back)
    r.face("body", material, front, center)
    r.face("body", material, back, center)
    for i in range(len(outline)):
        j = (i + 1) % len(outline)
        r.face("body", material, [front[i], front[j], back[j], back[i]], center)


# Paint layers. Heights are whole texels (PX) and distances around the hull are texels from the front, six
# degrees each.

def col(q):
    """Texels around the hull from the front, 0 to 60 to the right."""
    return q.a / 6


def row(q):
    return q.h * 16


def box(q, x0, x1, y0, y1):
    return x0 <= col(q) < x1 and y0 <= row(q) < y1


def frame(q, x0, x1, y0, y1):
    """Whether the texel is on the one texel border of a box."""
    return box(q, x0, x1, y0, y1) and not box(q, x0 + 1, x1 - 1, y0 + 1, y1 - 1)


def bitmap(rows, x, y, colors):
    """A bitmap whose lower left texel is column `x` from the front and row `y`."""
    def layer(q, c):
        i, j = math.floor(col(q) - x), len(rows) - 1 - math.floor(row(q) - y)
        return colors.get(rows[j][i]) if 0 <= j < len(rows) and 0 <= i < len(rows[0]) else None
    return layer


def hatch(q, c):
    """The square hatch around the porthole: a dark frame with two hinges and an orange handle, and a lighter door."""
    x, y = (col(q) + 30) % 60 - 30, row(q)
    if not (-6 <= x < 6 and 35 <= y < 47):
        return None
    if -5 <= x < 5 and 36 <= y < 46:
        return shade(c, 8)
    if x >= 5 and 40 <= y < 42:
        return ORANGE
    if x < -5 and (37 <= y < 39 or 43 <= y < 45):
        return METAL
    return DARK


def instruments(q, c):
    """The instrument section under the capsule: a cooler white, the booster's black roll panels on both sides
    and a service panel on the back."""
    if not 35 <= row(q) < 47:
        return None
    if box(q, 9, 22, 35, 47) or box(q, 38, 51, 35, 47):
        return shade(METAL, -24) if box(q, 14, 17, 40, 42) or box(q, 43, 46, 40, 42) else BLACK
    c = shade(c, -8)
    if CARGO and box(q, 26, 34, 37, 45):
        return c
    if frame(q, 26, 34, 37, 45):
        return shade(c, -34)
    if box(q, 27, 33, 38, 44):
        return RED if box(q, 28, 29, 40, 42) else shade(c, -30) if row(q) % 2 < 1 and box(q, 30, 32, 39, 43) else shade(c, 5)
    if row(q) < 36 and int(col(q)) % 2:
        return shade(c, -22)
    return c


def tank(q, c):
    """Small marks in the gaps between the tank's big markings: a fill port with its stencil, a rivet line."""
    if box(q, 53, 54, 21, 35) and int(row(q)) % 2:
        return shade(c, -24)
    if 19 <= row(q) < 20:
        return shade(c, -14)
    return None


def shingles(q, c):
    """The capsule's corrugated shingles: rows of plates, each with ribs, staggered from row to row; the three
    retro pack straps come up over its lower edge and a small hatch with a window sits on the front."""
    for a in (60, 180, 300):
        if abs(q.arc(a)) * 16 < 0.8 and row(q) < 55.5:
            return shade(METAL, -50)
    x = (col(q) + 30) % 60 - 30
    if -3 <= x < 3 and 55.5 <= row(q) < 60.5:
        if abs(x + 0.5) > 2 or not 56.5 <= row(q) < 59.5:
            return shade(DARK, 26)
        return (52, 96, 140) if not CARGO and abs(x + 0.5) < 1 and 57.5 <= row(q) else shade(c, 4)
    if q.y == q.s.h - 1:
        return mix(c, (150, 92, 58), 0.5)
    if q.y % 3 == 0:
        return shade(c, -14)
    return shade(c, 9 if (q.x + q.y // 3) % 2 else -3)


def tail_marks(q, c):
    """The engine section: a scorched lower edge, rivets under the joint ring and a service panel between each
    pair of fins."""
    if row(q) < 7:
        return mix(c, (150, 92, 58), 0.4)
    if row(q) < 8:
        return ORANGE if int(col(q) / 2) % 2 else BLACK
    if row(q) >= 11:
        return shade(c, 22) if int(col(q)) % 2 else None
    x = col(q) % 15
    if (x < 3 or x >= 12) and 7.5 <= row(q) < 10.5:
        edge = not (x < 2 or x >= 13) or not 8.5 <= row(q) < 9.5
        return shade(c, 24) if edge else shade(c, 8)
    return None


def fin_marks(q, c):
    """An orange tip, a skin seam behind the leading edge and rivets along the root."""
    if q.r > 0.93:
        return ORANGE
    lead = ((q.r - 0.55) * 0.9 + (q.h - 1.3) * 0.53) / math.hypot(0.9, 0.53) * 16
    if -3 <= lead < -2:
        return shade(c, -20)
    if 0.62 < q.r < 0.68 and int(row(q)) % 2 and lead < -3:
        return shade(c, -26)
    if 0.75 < q.r < 0.8125 and lead < -3 or 6 <= row(q) < 7 and q.r > 0.68:
        return shade(c, -14)
    return None


def shield_marks(q, c):
    """The heat shield around the bell: ribs, a bolt circle and a bright flange at the bell."""
    if q.r < 0.3:
        return shade(METAL, -30)
    if abs(wrap(q.a % 45 - 22.5)) * math.radians(1) * q.r * 16 < 0.6:
        return shade(c, 26)
    if q.r > 0.5 and q.x % 2:
        return shade(METAL, -20)
    return None


# Materials

r.materials["hull"] = paint(
    WHITE,
    tank, instruments,
    checker(TAIL, CHECK),
    accent(BAND, TOP), band(BAND, BAND + PX, shade(ORANGE, -34)),
    numeral(1, 0, MARK), numeral(1, 180, MARK),
    emblem(90 + HALF, MARK), emblem(270 - HALF, MARK),
    bitmap(("mmm", "mrm", "mmm"), 5, 22, {"m": shade(METAL, -20), "r": RED}),
    bitmap(("dd.", "...", "ddd"), 5, 26, {"d": shade(WHITE, -40)}),
    hatch,
    *((crate(HALF, EYE + PX / 2), crate(180 - HALF, EYE + PX / 2)) if CARGO else ()),
    seams=0, sectors=0,
)
r.materials["fin"] = paint(WHITE, fin_marks, seams=0, sectors=0)
r.materials["tail"] = paint(DARK, tail_marks, seams=0, sectors=0, soot=0.55)
r.materials["shield"] = paint(shade(DARK, -14), shield_marks, seams=0, sectors=0, soot=0)
r.materials["capsule"] = paint(mix(BLACK, DARK, 0.5), shingles, seams=0, sectors=0, soot=0, noise=3)
r.materials["neck"] = paint(mix(BLACK, DARK, 0.5), lambda q, c: shade(c, 16) if q.y % 2 == 0 else None,
                            seams=0, sectors=0, soot=0, noise=3)
r.materials["raceway"] = paint(shade(STEEL, 8), lambda q, c: shade(c, -50) if int(row(q)) % 8 == 0 else None,
                               seams=0, sectors=0, outline=-24)
r.materials["can"] = paint(shade(DARK, 16), lambda q, c: shade(c, -30) if q.y == 0 else None, seams=0, sectors=0, soot=0, noise=3)
r.materials["tower"] = plain(ORANGE)
r.materials["motor"] = lambda s, x, y, rng: shade(DARK if y == 0 else ORANGE, rng.randint(-4, 4))
r.materials["tip"] = plain(WHITE)
r.materials["rod"] = plain(METAL)
r.materials["pipe"] = plain(shade(METAL, -40))
r.materials["carbon"] = plain(BLACK)

# Engine: the bell hangs through a recessed heat shield, braced by four struts, with the fuel manifold around
# its mouth and the turbine exhaust beside it.

r.nozzle(0, 0, 0.46, 0.06, 0.12, 0.34)
r.revolve("body", [(0.4, 0.18), (0.4, 0.6)], "shield")
r.revolve("body", [(0.085, 0.31), (0.11, 0.375), (0.14, 0.3)], "pipe", 12)
for a in (0, 90, 180, 270):
    r.tube("body", azimuth_point(a, 0.5, 0.41), azimuth_point(a, 0.25, 0.27), 0.018, "rod", 4)
loft(azimuth_point(22.5, 0.46, 0.42), azimuth_point(22.5, 0.46, 0.12), 0.05, 0.05, "pipe", 6, (None, "carbon"))
for a in (202.5, 247.5):
    r.tube("body", azimuth_point(a, 0.35, 0.12), azimuth_point(a, 0.44, 0.41), 0.02, "rod", 4)

# Booster

tail = [(SKIRT, 0.55), (7 * PX, R), (TAIL, R)]
tank = [(TAIL, R), (TOP, R)]
r.body(tail, "tail")
collar(12 * PX, TAIL, 0.57, 0.62, "metal")
r.body(tank)
if not CARGO:
    r.porthole(0, EYE, 0.17, tank)
collar(34 * PX, JOINT, 0.57, R + 0.015, "metal")

for a in FINS:
    wedge([(0.55, 0.0), (1.08, 0.0), (1.08, 0.4), (0.55, 1.3)], a, 0.055, 0.03, "fin")
    r.extrude("body", [(1.05, 0.0), (1.2, 0.0), (1.2, 0.16), (1.05, 0.3)], 0.08, radial(a), "dark")
    r.extrude("body", [(0.17, 0.0), (0.34, 0.0), (0.36, 0.055), (0.2, 0.055)], 0.035, radial(a), "carbon")
    r.tube("body", azimuth_point(a, 0.3, 0.03), azimuth_point(a, 0.57, 0.03), 0.02, "rod", 4)

r.extrude("body", [(0.55, 0.5), (0.65, 0.57), (0.65, 2.83), (0.55, 2.9)], 0.09, radial(RACEWAY), "raceway")
r.tube("body", azimuth_point(VENT, R + 0.015, 1.3), azimuth_point(VENT, R + 0.015, 2.75), 0.018, "rod", 4, ("rod", "rod"))
for y in (1.36, 2.02, 2.68):
    r.placed_box("body", (0.55, y - 0.03, -0.035), (R + 0.045, y + 0.03, 0.035), "dark", radial(VENT))
r.placed_box("body", (0.55, 0.49, -0.09), (R + 0.035, 0.7, 0.09), "metal", radial(270))

# Capsule: adapter, clamp ring with its three bolt fairings, the shingled cone, the recovery neck with its
# thrusters and the antenna can.

collar(CLAMP, SHIELD, 0.57, 0.625, "metal")
for a in (60, 180, 300):
    r.placed_box("body", (0.56, CLAMP - 0.04, -0.05), (0.655, SHIELD + 0.05, 0.05), "dark", radial(a))
r.body([(SHIELD, 0.58), (CONE, 0.27)], "capsule")
collar(CONE - 0.015, CONE + 0.02, 0.25, 0.295, "metal", 12)
r.body([(CONE, 0.27), (NECK, 0.27)], "neck", n=12)
for a in (0, 90, 180, 270):
    r.placed_box("body", (0.24, CONE + 0.05, -0.035), (0.3, CONE + 0.12, 0.035), "pipe", radial(a))
r.body([(NECK, 0.27), (CAN, 0.2)], "can", n=12, caps=(None, "dark"))

# Escape tower: three lattice legs on a base ring, the motor with its three canted nozzles, and the nose.

LEGS = (60, 180, 300)
foot, head = (CAN - 0.02, 0.18), (CAN + 0.47, 0.07)


def leg(a, t):
    return azimuth_point(a, foot[1] + (head[1] - foot[1]) * t, foot[0] + (head[0] - foot[0]) * t)


collar(CAN - 0.02, CAN + 0.015, 0.15, 0.215, "tower", 12)
for k, a in enumerate(LEGS):
    b = LEGS[(k + 1) % 3]
    r.tube("body", leg(a, 0), leg(a, 1), 0.02, "tower", 4)
    for t in (0.06, 0.38, 0.7):
        r.tube("body", leg(a, t), leg(b, t), 0.016, "tower", 4)
    r.tube("body", leg(a, 0.06), leg(b, 0.38), 0.014, "tower", 4)
    r.tube("body", leg(b, 0.38), leg(a, 0.7), 0.014, "tower", 4)
    loft(azimuth_point(a + 60, 0.04, head[0] + 0.07), azimuth_point(a + 60, 0.14, head[0] - 0.03), 0.03, 0.05, "pipe", 6, (None, "carbon"))
motor = head[0] + 0.33
r.revolve("body", [(head[0] - 0.02, 0.1), (head[0] + 0.03, 0.1)], "dark", 8, caps=("dark", "dark"))
r.revolve("body", [(head[0] + 0.03, 0.085), (motor, 0.085)], "motor", 8)
r.revolve("body", [(motor, 0.085), (motor + 0.06, 0.06), (motor + 0.12, 0.02)], "tip", 8, caps=(None, "tip"))
r.beacon((0, motor + 0.15, 0), 0.07)

r.finish(seat=(0, SEAT, 0), hitbox=(1.2, CAN))
