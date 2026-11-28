#!/usr/bin/env python3
"""The tier 1 Mars lander: the tier 1 rocket's upper stage set down on Mars. The white instrument section, now the
crew cabin with its hatch and porthole, wears the checker ring, the orange band and the dark shingled capsule on
its clamp ring; the booster's four fins have shrunk to stubs that carry the landing legs, a Mercury retro pack with
three motors and a descent engine hangs under the heat shield, and the escape tower is now a short orange antenna
tripod.
usage: tools/landers/lander_t1.py"""
from landerkit import *
from rocketkit import RED, numeral, wrap
from modelkit import centroid

PX = 1 / 16
# 76 texels around, so markings centered on the front, back and sides fall on whole texels.
TEXELS = 76
R = TEXELS / (2 * math.pi * 16)
HALF = 360 / TEXELS / 2
SKIRT, TAIL, CHECK, BAND, CLAMP, SHIELD, CONE, NECK, CAN = (v * PX for v in (5, 7, 10, 15, 32, 36, 37, 47, 50))
TOP = 52 * PX
EYE, MARK = 25 * PX, 24.5 * PX
LEGS = (45, 135, 225, 315)
RACEWAY, VENT = 213.75, 146.25
SEAT = 0.5
HATCH = (-7, 7, 18, 32)

m = Lander("lander_t1", "Mercury Lander")


def col(q):
    """Texels around the hull from the front, 0 to TEXELS to the right."""
    return q.a * TEXELS / 360


def row(q):
    return q.h * 16


def front(q):
    """Texels from the front, negative to the left."""
    return (col(q) + TEXELS / 2) % TEXELS - TEXELS / 2


def bitmap(rows, x, y, colors):
    """A bitmap whose lower left texel is column `x` from the front and row `y`."""
    def layer(q, c):
        i, j = math.floor(front(q) - x), len(rows) - 1 - math.floor(row(q) - y)
        return colors.get(rows[j][i]) if 0 <= j < len(rows) and 0 <= i < len(rows[0]) else None
    return layer


def plain(color, noise=4):
    return lambda s, x, y, rng: shade(color, rng.randint(-noise, noise))


def loft(a, b, ra, rb, material, n=6, caps=(None, None), group="body"):
    axis = norm(sub(b, a))
    side = norm(cross(axis, (0, 1, 0) if abs(axis[1]) < 0.9 else (1, 0, 0)))
    other = cross(axis, side)
    rings = [[add(p, add(mul(side, math.cos(2 * math.pi * k / n) * radius), mul(other, math.sin(2 * math.pi * k / n) * radius)))
              for k in range(n)] for p, radius in ((a, ra), (b, rb))]
    m.solid(group, rings, material, caps)


def collar(y0, y1, inner, outer, material, n=16):
    m.revolve("body", [(y0, inner), (y0, outer), (y1, outer), (y1, inner)], material, n)


def wedge(outline, azimuth, root, tip, material):
    """A fin plate thinning from half-thickness `root` at its innermost point to `tip` at its outermost."""
    place = radial(azimuth)
    x0, x1 = min(x for x, _ in outline), max(x for x, _ in outline)
    half = lambda x: root + (tip - root) * (x - x0) / (x1 - x0)
    near = [place((x, y, -half(x))) for x, y in outline]
    far = [place((x, y, half(x))) for x, y in outline]
    center = centroid(near + far)
    m.face("body", material, near, center)
    m.face("body", material, far, center)
    for i in range(len(outline)):
        j = (i + 1) % len(outline)
        m.face("body", material, [near[i], near[j], far[j], far[i]], center)


# Paint layers

def hatch(q, c):
    """The crew hatch around the porthole: a dark frame, two hinges, an orange handle and a lighter door."""
    x0, x1, y0, y1 = HATCH
    x, y = front(q), row(q)
    if not (x0 <= x < x1 and y0 <= y < y1):
        return None
    if x0 + 1 <= x < x1 - 1 and y0 + 1 <= y < y1 - 1:
        return shade(c, 8)
    if x >= x1 - 1 and 24 <= y < 26:
        return ORANGE
    if x < x0 + 1 and (20 <= y < 22 or 28 <= y < 30):
        return METAL
    return DARK


def cabin(q, c):
    """The cabin's small marks: black roll panels at the top of each side, rivet lines under the band and a
    service panel low on the back."""
    x, y = col(q), row(q)
    if 29 <= y < 32 and (13 <= x < 25 or 51 <= x < 63):
        return BLACK
    if 31 <= y < 32 and int(x) % 2:
        return shade(c, -20)
    return None


def tail_marks(q, c):
    """The engine section: a scorched lower edge, an orange and black dash ring and rivets under the joint."""
    y = row(q)
    if y < 6.5:
        return mix(c, (150, 92, 58), 0.4)
    if 7 <= y < 8:
        return ORANGE if int(col(q) / 2) % 2 else BLACK
    if y >= 9:
        return shade(c, 22) if int(col(q)) % 2 else None
    return None


def shingles(q, c):
    """The capsule's corrugated shingles, the three retro pack straps over the lower edge and a small window."""
    for a in (60, 180, 300):
        if abs(q.arc(a)) * 16 < 0.8 and row(q) < 40.5:
            return shade(METAL, -50)
    x = q.arc(0) * 16
    if -3 <= x < 3 and 40.5 <= row(q) < 45.5:
        if abs(x + 0.5) > 2 or not 41.5 <= row(q) < 44.5:
            return shade(DARK, 26)
        return (52, 96, 140) if abs(x + 0.5) < 1 and 42.5 <= row(q) else shade(c, 4)
    if q.y == q.s.h - 1:
        return mix(c, (150, 92, 58), 0.5)
    if q.y % 3 == 0:
        return shade(c, -14)
    return shade(c, 9 if (q.x + q.y // 3) % 2 else -3)


def shield_marks(q, c):
    """The heat shield: ribs, a bolt circle and a bright flange round the retro pack."""
    if q.r < 0.56:
        return None
    if abs(wrap(q.a % 45 - 22.5)) * math.radians(1) * q.r * 16 < 0.6:
        return shade(c, 26)
    if q.r > 0.62 and q.x % 2:
        return shade(METAL, -20)
    return None


def pack_marks(q, c):
    """The retro pack's underside: a ring of bolts and the three motor mounts."""
    if abs(q.r - 0.48) < 0.03 and q.x % 3 == 0:
        return shade(METAL, -10)
    return None


def fin_marks(q, c):
    if q.r > R + 0.13:
        return ORANGE
    if R + 0.04 < q.r < R + 0.07 and int(row(q)) % 2:
        return shade(c, -26)
    return None


# Materials

m.materials["hull"] = paint(
    WHITE,
    cabin,
    checker(CHECK, BAND),
    band(BAND - PX, BAND, shade(METAL, -40)),
    band(CLAMP, CLAMP + 4 * PX, ORANGE), band(CLAMP, CLAMP + PX, shade(ORANGE, -34)),
    numeral(1, 180, 24 * PX),
    emblem(90 + HALF, MARK), emblem(270 - HALF, MARK),
    bitmap(("mmm", "mrm", "mmm"), 9, 16, {"m": shade(METAL, -20), "r": RED}),
    bitmap(("dd.", "...", "ddd"), 9, 20, {"d": shade(WHITE, -40)}),
    bitmap(("d.d", "ddd"), -12, 17, {"d": shade(WHITE, -40)}),
    hatch,
    seams=0, sectors=0, soot=0.9,
)
m.materials["fin"] = paint(WHITE, fin_marks, seams=0, sectors=0)
m.materials["tail"] = paint(DARK, tail_marks, seams=0, sectors=0, soot=0.45)
m.materials["heat"] = paint(shade(DARK, -14), shield_marks, seams=0, sectors=0, soot=0)
m.materials["pack"] = paint(mix(BLACK, DARK, 0.4), pack_marks, seams=0, sectors=0, soot=0, noise=3)
m.materials["capsule"] = paint(mix(BLACK, DARK, 0.5), shingles, seams=0, sectors=0, soot=0, noise=3)
m.materials["neck"] = paint(mix(BLACK, DARK, 0.5), lambda q, c: shade(c, 16) if q.y % 2 == 0 else None,
                            seams=0, sectors=0, soot=0, noise=3)
m.materials["can"] = paint(shade(DARK, 16), lambda q, c: shade(c, -30) if q.y == 0 else None, seams=0, sectors=0, soot=0, noise=3)
m.materials["raceway"] = paint(shade(STEEL, 8), lambda q, c: shade(c, -50) if int(row(q)) % 8 == 0 else None,
                               seams=0, sectors=0, outline=-24, soot=0)
m.materials["tower"] = plain(ORANGE)
m.materials["rod"] = plain(METAL)
m.materials["pipe"] = plain(shade(METAL, -40))
m.materials["carbon"] = plain(BLACK)
m.materials["dish"] = plain(shade(WHITE, -12))

# Descent: the retro pack of three motors and the throttled descent engine under the heat shield.

m.revolve("body", [(SKIRT, 0.0), (SKIRT, 0.7)], "heat")
m.revolve("body", [(SKIRT - 0.05, 0.53), (SKIRT, 0.53)], "pack", 16, caps=("pack", None))
m.nozzle(0, 0, SKIRT - 0.05, 0.1, 0.09, 0.2, 12)
for a in (60, 180, 300):
    x, _, z = azimuth_point(a, 0.38, 0)
    m.nozzle(x, z, SKIRT - 0.05, 0.15, 0.045, 0.1, 8)
    m.tube("body", azimuth_point(a + 30, 0.5, SKIRT - 0.03), azimuth_point(a + 30, 0.68, SKIRT - 0.005), 0.02, "rod", 4)

# Hull: engine section, checker and cabin, band, clamp ring, the shingled capsule, the neck with its thrusters and
# the antenna can.

m.revolve("body", [(SKIRT, 0.7), (TAIL, R), (CHECK, R)], "tail")
collar(CHECK - PX, CHECK, R - 0.03, R + 0.03, "metal")
m.revolve("body", [(CHECK, R), (CLAMP + 4 * PX, R)], "hull")
collar(BAND - PX, BAND, R - 0.03, R + 0.015, "metal")
collar(SHIELD, CONE, R - 0.03, R + 0.03, "metal")
for a in (60, 180, 300):
    m.placed_box("body", (R - 0.04, SHIELD - 0.04, -0.06), (R + 0.06, CONE + 0.05, 0.06), "dark", radial(a))
m.revolve("body", [(CONE, R - 0.017), (NECK, 0.34)], "capsule")
collar(NECK - 0.015, NECK + 0.02, 0.32, 0.37, "metal", 12)
m.revolve("body", [(NECK, 0.34), (CAN, 0.34)], "neck", 12)
for a in (0, 90, 180, 270):
    m.placed_box("body", (0.31, NECK + 0.06, -0.04), (0.38, NECK + 0.14, 0.04), "pipe", radial(a))
m.revolve("body", [(CAN, 0.34), (TOP, 0.25)], "can", 12, caps=(None, "dark"))

# Porthole: a hole through the cabin wall with a metal rim and a pane behind it.

HOLE = (azimuth_point(0, R, EYE), 0.19)
pane = [add(azimuth_point(0, R - 0.03, EYE), (math.cos(2 * math.pi * k / 12) * 0.27, math.sin(2 * math.pi * k / 12) * 0.27, 0))
        for k in range(12)]
m.face("glass", "glass", pane, (0, EYE, 0))

hull = m.materials["hull"]


def holed(s, x, y, rng):
    p = s.world(x, y)
    if p is not None:
        distance = math.dist(p, HOLE[0])
        if distance < HOLE[1]:
            return (0, 0, 0, 0)
        if distance < HOLE[1] + 0.08:
            return shade(METAL, -34 if distance > HOLE[1] + 0.05 else rng.randint(-4, 4))
    return hull(s, x, y, rng)


m.materials["hull"] = holed

# Raceway and vent line up the back.

m.extrude("body", [(R - 0.04, 0.68), (R + 0.06, 0.74), (R + 0.06, 1.9), (R - 0.04, 1.96)], 0.09, radial(RACEWAY), "raceway")
m.tube("body", azimuth_point(VENT, R + 0.02, 0.75), azimuth_point(VENT, R + 0.02, 1.9), 0.018, "rod", 4, ("rod", "rod"))
for y in (0.85, 1.35, 1.8):
    m.placed_box("body", (R - 0.03, y - 0.03, -0.035), (R + 0.05, y + 0.03, 0.035), "dark", radial(VENT))

# Legs: the booster fins shrunk to stubs on the engine section, each hinging a shock strut braced by a V of rods
# down to a footpad.

for a in LEGS:
    wedge([(R - 0.03, SKIRT + 0.02), (R + 0.17, SKIRT + 0.1), (R + 0.17, 0.72), (R - 0.03, 1.05)], a, 0.05, 0.03, "fin")
    hip = azimuth_point(a, R + 0.12, 0.62)
    foot = azimuth_point(a, 1.42, 0.13)
    knee = add(hip, mul(sub(foot, hip), 0.5))
    m.tube("body", hip, foot, 0.042, "dark", 6)
    m.tube("body", hip, add(hip, mul(sub(foot, hip), 0.32)), 0.062, "metal", 6, ("metal", "metal"))
    for side in (-1, 1):
        m.tube("body", azimuth_point(a + side * 22, 0.66, SKIRT + 0.01), knee, 0.022, "rod", 4)
    m.revolve("body", [(0.0, 0.17), (0.035, 0.18), (0.065, 0.13), (0.11, 0.05)], ["dark", "accent", "dark"], 10,
              (foot[0], foot[2]), caps=("dark", "dark"))
    m.lamp(azimuth_point(a, R + 0.18, 0.86), 0.055, "beacon" if a < 180 else "green")

# Landing lamps on the engine section, front and back.

for a in (0, 180):
    p = azimuth_point(a, R + 0.01, 0.42)
    m.placed_box("body", (R - 0.02, 0.36, -0.09), (R + 0.04, 0.48, 0.09), "dark", radial(a))
    m.placed_box("lights", (R + 0.04, 0.38, -0.07), (R + 0.045, 0.46, 0.07), "light", radial(a))

# Antenna tripod where the escape tower stood: three orange legs with a ring, a dish and the beacon.

TRI = (60, 180, 300)
foot_r, head_r, rise = 0.19, 0.06, 0.15


def tri(a, t):
    return azimuth_point(a, foot_r + (head_r - foot_r) * t, TOP - 0.01 + rise * t)


for k, a in enumerate(TRI):
    b = TRI[(k + 1) % 3]
    m.tube("body", tri(a, 0), tri(a, 1), 0.02, "tower", 4)
    m.tube("body", tri(a, 0.45), tri(b, 0.45), 0.015, "tower", 4)
    m.tube("body", tri(a, 0.05), tri(b, 0.45), 0.013, "tower", 4)
head = TOP + rise
m.revolve("body", [(head - 0.02, 0.08), (head + 0.03, 0.08)], "dark", 8, caps=("dark", "dark"))
m.revolve("body", [(head + 0.03, 0.03), (head + 0.05, 0.13), (head + 0.07, 0.18)], "dish", 10, caps=(None, "dish"))
m.lamp((0, head + 0.1, 0), 0.06)

m.finish()
