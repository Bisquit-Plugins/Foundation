#!/usr/bin/env python3
"""The tier 2 rocket, after the R-7 Soyuz: four conical boosters leaning on a core that widens to its shoulder,
a lattice interstage, a short ribbed upper stage and a long fairing: a wide lower section with the folded grid
fins, a step down to a narrower one, a pointed nose and the escape tower. usage: tools/rockets/rocket_tier_2.py"""
from rocketkit import *

r = Rocket("rocket_tier_2", 2, atlas=256)

PX = 1 / 16
BOOSTERS = DIAGONALS = (45, 135, 225, 315)
STAGE_R, FAIRING_R, NECK_R, BOOSTER_R = 0.565, 0.6366, 0.48, 0.398
# Heights of the upper half: the stage, its orange band, the ring that carries the fairing, the fairing's
# separation joint, its shoulder, the narrow section, the nose and the tower.
STAGE_BASE, BAND, STAGE_TOP, FAIRING_BASE, JOINT = 3.75, 4.125, 4.375, 4.5, 5.4375
SHOULDER, NECK, NOSE, APEX, TIP = 6.125, 6.25, 6.5, 7.0625, 7.74
SEAT, MARK, FIN_BASE = 4.2, 4.9375, 5.25
CRATE_Y = (JOINT + SHOULDER) / 2
CORE = [(0.25, 0.335), (0.4, 0.36), (0.6875, 0.36), (1.0, 0.36), (2.0, 0.455), (3.0625, 0.555), (3.125, 0.585),
        (3.25, 0.585), (3.4375, STAGE_R)]
STAGE = [(STAGE_BASE, STAGE_R), (STAGE_TOP, STAGE_R)]
FAIRING = [(STAGE_TOP + PX, 0.58), (FAIRING_BASE, FAIRING_R), (JOINT, FAIRING_R), (SHOULDER, FAIRING_R), (NECK, NECK_R),
           (NOSE, 0.46), (6.6875, 0.34), (6.875, 0.205), (APEX, 0.065)]


def taper(y):
    """Radius of a booster's cone."""
    return BOOSTER_R - 0.368 * (y - 1.0) / 2.25


BOOSTER = [(0.25, 0.37), (0.4, BOOSTER_R), (0.6875, BOOSTER_R), (1.0, BOOSTER_R)] \
    + [(y, taper(y)) for y in (1.5, 2.0, 2.5, 2.875, 3.125, 3.25)]


def lean(a):
    """The axis of the booster at azimuth `a` as (x, z) at a height: it leans in toward its tip."""
    return lambda y: azimuth_point(a, 0.86 - 0.075 * (y - 0.3), 0)[::2]


# Paint layers.

def pitch(q):
    """Height of one texel row of the texel's surface."""
    s = q.s
    if not hasattr(s, "pitch"):
        s.pitch = abs(s.world(0, 0)[1] - s.world(0, 1)[1]) or 1 / s.density
    return s.pitch


def seam(*heights, depth=-20):
    """Panel seams around the hull, one texel row each."""
    return lambda q, c: shade(c, depth) if any(abs(q.h - y) < pitch(q) / 2 for y in heights) else None


def split(azimuths, y0, y1, depth=-20):
    """Panel seams up the hull at `azimuths` between two heights."""
    return lambda q, c: shade(c, depth) if y0 <= q.h < y1 and any(abs(q.arc(a)) * 16 < 0.5 for a in azimuths) else None


def rivets(*heights, depth=-14):
    """Rows of rivets around the hull."""
    return lambda q, c: (shade(c, depth) if any(abs(q.h - y) < pitch(q) / 2 for y in heights)
                         and math.floor(q.arc(0) * 16) % 2 == 0 else None)


def ribs(y0, y1, depth=12):
    """Corrugated skin: every other texel column in shadow."""
    return lambda q, c: shade(c, -depth if q.x % 2 else depth // 3) if y0 <= q.h < y1 else None


def patchwork(y0, y1, height, sectors, offset=0.0, amount=5):
    """Panels `height` tall in `sectors` columns, each a slightly different shade."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        cell = int((q.h - y0) / height) * 31 + int((q.a - offset) % 360 // (360 / sectors)) * 17
        return shade(c, cell * 7 % (2 * amount + 1) - amount)
    return layer


def plate(azimuth, y0, y1, width, depth=-24, fill=None):
    """An access panel: a rectangle with a darker outline."""
    def layer(q, c):
        across = abs(q.arc(azimuth))
        if not y0 <= q.h < y1 or across > width / 2:
            return None
        edge = across > width / 2 - 1 / 16 or q.h - y0 < pitch(q) or y1 - q.h <= pitch(q)
        return shade(fill or c, depth) if edge else fill
    return layer


def hatch(azimuth, y0, y1, width, color):
    """The kit's `door` with its handle on the frame, for a hatch whose middle is a porthole."""
    frame = door(azimuth, y0, y1, width, color)

    def layer(q, c):
        out = frame(q, c)
        return ORANGE if out == color and q.arc(azimuth) > 0 and abs(q.h - (y0 + y1) / 2) < 1.5 * PX else out
    return layer


def scorch(y0, y1, color=SOOT, strength=0.7):
    """Heat discoloration, strongest at `y0` and gone at `y1`, in streaks."""
    def layer(q, c):
        if not min(y0, y1) <= q.h < max(y0, y1):
            return None
        streak = 0.6 + (int(q.a // 6) * 37 % 11) / 27
        return mix(c, color, min(1.0, (1 - (q.h - y0) / (y1 - y0)) ** 1.5 * strength * streak))
    return layer


def _lattice_fin(s, x, y, rng):
    """A folded grid fin: a frame around a diagonal lattice."""
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        return shade(METAL, rng.randint(-4, 4) - 24)
    return shade(METAL, rng.randint(-4, 4) - 50) if (x + y) % 2 == 0 else (0, 0, 0, 0)


def _shield(q, c):
    """A heat shield plate: rings, radial ribs and bolts around the engine's axis."""
    ring = int(q.r * 16)
    if ring % 3 == 2:
        c = shade(c, 22)
    if abs(q.a % 45 - 22.5) < 5:
        c = mix(c, METAL, 0.6)
    return mix(c, (150, 92, 58), 0.3) if ring < 2 else c


DASHES = ("##.#.###", "........", "#.###.#.")
ARROW = (".#.", "###")
PORT = (".mm.", "mddm", "mddm", ".mm.")
INK = shade(WHITE, -90)


def booster_paint(a):
    return paint(
        shade(WHITE, -6),
        patchwork(1.0, 2.8125, 0.5, 6, a + 30, 7),
        seam(1.5, 2.5, depth=-30), split([a + 30 + 60 * k for k in range(6)], 1.0, 2.8125, -20),
        band(1.9375, 2.0625, DARK), rivets(1.96875, 2.03125, depth=30),
        plate(a - 40, 1.125, 1.4375, 0.2), plate(a + 180, 1.2, 1.6, 0.25),
        stamp(DASHES, a - 40, 1.71875, {"#": INK}),
        stamp(ARROW, a, 1.21875, {"#": RED}),
        scorch(1.0, 1.4, strength=0.25),
        checker(0.6875, 1.0, sectors=12), seam(1.0, depth=-60),
        band(2.8125, 2.875, DARK), band(2.875, 3.5, ORANGE), seam(3.125, depth=-24),
        seams=0, sectors=0, soot=0)


r.materials.update({
    "core": paint(
        shade(WHITE, -30),
        patchwork(1.0, 3.0625, 0.75, 8, 22.5, 4),
        seam(1.75, 2.5, 3.0625), split([11.25 + 22.5 * k for k in range(16)], 1.0, 3.0625, -12),
        plate(0, 2.25, 2.75, 0.3), stamp(DASHES, 0, 2.90625, {"#": INK}), stamp(ARROW, 0, 2.125, {"#": RED}),
        plate(180, 2.25, 2.75, 0.3), stamp(DASHES, 180, 2.90625, {"#": INK}),
        scorch(1.0, 1.4, strength=0.25),
        checker(0.6875, 1.0, sectors=12), seam(1.0, depth=-60),
        band(3.0625, 3.5, DARK), scorch(3.4375, 3.3, (150, 92, 58), 0.45), rivets(3.34375, depth=24),
        seams=0, sectors=0, soot=0),
    "stage": paint(
        shade(WHITE, -16),
        ribs(STAGE_BASE + PX, BAND),
        band(STAGE_BASE, STAGE_BASE + PX, DARK), scorch(STAGE_BASE + PX, 4.0, strength=0.35),
        stamp(PORT, 62, 3.96875, {"m": shade(METAL, -20), "d": BLACK}), stamp(PORT, 242, 3.96875, {"m": shade(METAL, -20), "d": BLACK}),
        accent(BAND, STAGE_TOP), seam(BAND, depth=-40),
        seams=0, sectors=0, soot=0),
    "fairing": paint(
        shade(WHITE, 4),
        seam(FAIRING_BASE, depth=-30), rivets(FAIRING_BASE + 1.5 * PX),
        split((38, 142, 218, 322), FAIRING_BASE, JOINT, -18),
        numeral(2, 0, MARK), numeral(2, 180, MARK), emblem(90, MARK), emblem(270, MARK),
        band(JOINT, SHOULDER, WHITE), seam(JOINT, depth=-40), rivets(JOINT - 1.5 * PX, JOINT + 1.5 * PX),
        split((90, 270), JOINT + PX, NOSE, -34), split((90, 270), NOSE, APEX, -20),
        stamp(DASHES, 164, 5.78, {"#": INK}), stamp(ARROW, 196, 5.6, {"#": RED}),
        *((crate(90, CRATE_Y), crate(270, CRATE_Y)) if CARGO else
          (stamp(DASHES, 100, 5.78, {"#": INK}), stamp(DASHES, 260, 5.78, {"#": INK}),
           stamp(ARROW, 80, 5.6, {"#": RED}), stamp(ARROW, 280, 5.6, {"#": RED}))),
        hatch(0, JOINT, SHOULDER - PX, 0.5625, shade(WHITE, -70)),
        seam(SHOULDER, depth=-36), seam(NECK, depth=-30), band(NECK, NOSE, shade(WHITE, -8)),
        split((0, 45, 135, 180, 225, 315), NECK + PX, NOSE, -16), rivets(NECK + 1.5 * PX, NOSE - 1.5 * PX),
        seam(NOSE, depth=-36), seam(6.6875, 6.875, depth=-26), split((0, 180), NOSE + PX, APEX, -12),
        rivets(NOSE + 1.5 * PX, depth=-16),
        band(APEX - 1.5 * PX, APEX + 1, DARK),
        seams=0, sectors=0, soot=0),
    "skirt": paint(DARK, seam(0.40625, depth=30), rivets(0.59375, depth=30), scorch(0.25, 0.6, (150, 92, 58), 0.6),
                   seams=0, sectors=0, soot=0),
    "shield": paint(shade(DARK, -8), _shield, seams=0, sectors=0, soot=0, outline=0),
    "raceway": paint(shade(METAL, -30), seams=0.25, sectors=0, soot=0),
    "fin": paint(shade(WHITE, -6), beyond(1.29, ORANGE), seams=0, sectors=0, soot=0),
    "tower": paint(WHITE, seams=0, sectors=0, soot=0),
    "lattice_fin": _lattice_fin,
    "frame": flat(shade(METAL, -24), shade(METAL, -24)),
    **{f"booster{a}": booster_paint(a) for a in BOOSTERS},
})


# Geometry helpers.

def leaning(profile, material, at, n=12):
    """`Model.revolve` around an axis that leans: `at(y)` is where the axis passes through height `y`."""
    materials = material if isinstance(material, (list, tuple)) else [material] * (len(profile) - 1)
    for ((y0, r0), (y1, r1)), mat in zip(zip(profile, profile[1:]), materials):
        slant = math.hypot(y1 - y0, r1 - r0)
        nr, ny = (y1 - y0) / slant, (r0 - r1) / slant

        def point(u, t, y0=y0, r0=r0, y1=y1, r1=r1):
            y = y1 + (y0 - y1) * t
            return azimuth_point(180 + 360 * u, r1 + (r0 - r1) * t, y, at(y))

        polys, uvs, normals = [], [], []
        for k in range(n):
            corners = [(k / n, 1), ((k + 1) / n, 1), ((k + 1) / n, 0), (k / n, 0)]
            polys.append([point(u, t) for u, t in corners])
            uvs.append(corners)
            normals.append([norm(add(mul(sub(azimuth_point(180 + 360 * u, 1, 0), (0, 0, 0)), nr), (0, ny, 0)))
                            for u, t in corners])
        s = r.surface("body", mat, polys, strip=(2 * math.pi * max(r0, r1), slant), normals=normals)
        s.uvs, s.frame, s.axis = uvs, point, at((y0 + y1) / 2)


def rod(a, b, ra, rb, material, n=6, caps=(None, None)):
    """`Model.tube` with a different radius at each end."""
    axis = norm(sub(b, a))
    side = norm(cross(axis, (0, 1, 0) if abs(axis[1]) < 0.9 else (1, 0, 0)))
    other = cross(axis, side)
    rings = [[add(p, add(mul(side, math.cos(2 * math.pi * k / n) * q), mul(other, math.sin(2 * math.pi * k / n) * q)))
              for k in range(n)] for p, q in ((a, ra), (b, rb))]
    r.solid("body", rings, material, caps)


def collar(y0, y1, inner, outer, material, n=16, center=(0.0, 0.0)):
    """A ring standing out from a hull of radius `inner`."""
    r.revolve("body", [(y0, inner), (y0, outer), (y1, outer), (y1, inner)], material, n, center)


def duct(a, heights, radius, width, depth, material, at=lambda y: (0.0, 0.0)):
    """A raceway up a hull at azimuth `a` through `heights`, following the hull's `radius(y)`."""
    rings = []
    for y in heights:
        place, q = radial(a, at(y)), radius(y)
        rings.append([place((q - 0.03, y, -width / 2)), place((q + depth, y, -width / 2)),
                      place((q + depth, y, width / 2)), place((q - 0.03, y, width / 2))])
    r.solid("body", rings, [material, material, material, None], caps=(material, material))


def disc(center, y, radius, n, material):
    """A plate closing a hull from below, painted around its own axis."""
    r.face("body", material, [azimuth_point(-360 * k / n, radius, y, center) for k in range(n)]).axis = center


def engine(center, shield, mouth, spread, verniers, glow):
    """A four-chamber engine under a heat shield at height `shield`: bells joined to a turbine exhaust in their
    middle, and vernier bells at the azimuths `verniers`."""
    cx, cz = center
    r.revolve("body", [(shield - 0.2, 0.035), (shield - 0.16, 0.055), (shield, 0.055)], "dark", 6, center, ("dark", None))
    for k in range(4):
        x, y, z = azimuth_point(45 + 90 * k, spread, 0, center)
        r.nozzle(x, z, shield + 0.02, 0.0, 0.045, mouth, 8, flame=False)
        r.revolve("body", [(shield - 0.07, 0.045), (shield - 0.05, 0.075), (shield, 0.075)], "metal", 8, (x, z))
        r.tube("body", (cx, shield - 0.11, cz), (x, shield - 0.11, z), 0.022, "metal", 4)
    for a in verniers:
        x, y, z = azimuth_point(a, spread + 0.13, 0, center)
        r.nozzle(x, z, shield + 0.02, 0.14, 0.02, 0.045, 6, flame=False)
    r.flame(cx, 0.0, cz, glow)


def idle_nozzle(x, z, top, exit, throat, mouth, n):
    """A kit nozzle without its glow: the upper stage engine stays dark while the rocket flies as one stack."""
    start = len(r.surfaces)
    r.nozzle(x, z, top, exit, throat, mouth, n, flame=False)
    r.surfaces[start:] = [s for s in r.surfaces[start:] if s.group != "burn"]


# Core stage.
r.body(CORE, ["skirt", "skirt", "core", "core", "core", "core", "core", "core"])
disc((0.0, 0.0), 0.4, 0.36, 16, "shield")
engine((0.0, 0.0), 0.4, 0.125, 0.18, (0, 90, 180, 270), 0.3)
collar(3.1, 3.27, 0.57, 0.61, "metal")
for a in (90, 270):
    duct(a, (1.03, 2.0, 3.05), lambda y: hull_at(CORE, y)[0] * math.cos(math.radians(11.25)), 0.09, 0.04, "raceway")

# Lattice interstage, with the core's tank dome and the upper stage engine inside.
for k in range(16):
    low, high = (k + k % 2) * 22.5, (k + 1 - k % 2) * 22.5
    r.tube("body", azimuth_point(low, STAGE_R - 0.012, 3.44), azimuth_point(high, STAGE_R - 0.012, 3.75), 0.024, "metal", 4)
collar(3.42, 3.46, STAGE_R - 0.02, STAGE_R + 0.025, "dark")
collar(3.73, 3.77, STAGE_R - 0.02, STAGE_R + 0.025, "dark")
r.body([(3.44, 0.55), (3.5, 0.34), (3.525, 0.0)], "dark")
r.body([(3.65, 0.34), (3.75, 0.34)], "dark", caps=("dark", None))
for k in range(4):
    x, y, z = azimuth_point(45 + 90 * k, 0.2, 0)
    idle_nozzle(x, z, 3.78, 3.55, 0.035, 0.11, 8)
    x, y, z = azimuth_point(90 * k, 0.42, 0)
    idle_nozzle(x, z, 3.78, 3.62, 0.015, 0.04, 6)

# Upper stage and the ring that carries the fairing.
r.body(STAGE, "stage", caps=("dark", None))
for a in BOOSTERS:
    r.tube("body", azimuth_point(a, STAGE_R - 0.02, 3.86), azimuth_point(a, 0.8, 3.68), 0.014, "dark", 4, (None, "dark"))
collar(STAGE_TOP, STAGE_TOP + PX, STAGE_R - 0.02, 0.605, "metal")
for a in (90, 270):
    duct(a, (STAGE_BASE + 0.03, STAGE_TOP - 0.01), lambda y: STAGE_R * math.cos(math.radians(11.25)), 0.09, 0.045, "raceway")

# Fairing.
r.body(FAIRING, "fairing", caps=(None, "dark"))
r.porthole(0, SEAT + 1.55, 0.15, FAIRING)
r.placed_box("body", (0.6, JOINT + 0.02, -0.06), (0.68, SHOULDER - 0.02, 0.06), "raceway", radial(180))
r.placed_box("body", (0.6, 5.6875, -0.1), (0.7, 5.875, 0.1), "metal", radial(180))


def grid_fin(a):
    """A grid fin folded down against the fairing: a lattice panel in a frame, hanging from a hinge under the
    shoulder and latched at its free end."""
    place = radial(a)
    x, y0, y1, half = 0.672, FIN_BASE, SHOULDER - PX, 2.5 * PX
    r.face("body", "lattice_fin", [place((x, y0, -half)), place((x, y0, half)), place((x, y1, half)), place((x, y1, -half))])
    for z in (-half, half):
        r.placed_box("body", (x - 0.02, y0, z - 0.015), (x + 0.02, y1, z + 0.015), "frame", place)
    for y in (y0, y1):
        r.placed_box("body", (x - 0.02, y - 0.015, -half), (x + 0.02, y + 0.015, half), "frame", place)
    r.tube("body", place((x, y1 + 0.03, -half - 0.02)), place((x, y1 + 0.03, half + 0.02)), 0.024, "metal", 5, ("metal", "metal"))
    for z in (-0.09, 0.09):
        r.placed_box("body", (0.58, y1 - 0.01, z - 0.025), (x + 0.02, y1 + 0.06, z + 0.025), "dark", place)
    r.placed_box("body", (0.58, y0 - 0.03, -0.03), (x + 0.035, y0 + 0.05, 0.03), "metal", place)


for a in DIAGONALS:
    grid_fin(a)
for a in (90, 270):
    for y in (JOINT + 0.08, SHOULDER - 0.2, NECK + 0.09):
        out = hull_at(FAIRING, y)[0]
        r.placed_box("body", (out - 0.04, y, -0.045), (out + 0.03, y + 0.07, 0.045), "metal", radial(a))
for y in (JOINT + 2 * PX, SHOULDER - 3.5 * PX):
    r.placed_box("body", (0.6, y, -0.035), (0.655, y + 0.09, 0.035), "metal", radial(-27.5))

# Escape tower: a skirt over the nose, the ring of main nozzles under an orange collar, the motor, the small
# upper nozzles and the tip.
RING, UPPER = APEX + 0.15, TIP - 0.2
r.revolve("body", [(APEX - 0.06, 0.13), (APEX + 0.02, 0.06), (APEX + 0.06, 0.042), (RING, 0.042)], "dark", 8)
r.revolve("body", [(RING, 0.042), (RING + 0.015, 0.085), (RING + 0.07, 0.085), (RING + 0.095, 0.052)], "accent", 8)
r.revolve("body", [(RING + 0.095, 0.052), (UPPER, 0.052)], "tower", 8)
r.revolve("body", [(UPPER, 0.052), (UPPER + 0.01, 0.07), (UPPER + 0.045, 0.07), (UPPER + 0.055, 0.052)], "dark", 8)
r.revolve("body", [(UPPER + 0.055, 0.052), (UPPER + 0.11, 0.045), (TIP, 0.014)], "tower", 8, caps=(None, "tower"))
for k in range(8):
    rod(azimuth_point(45 * k, 0.06, RING + 0.03), azimuth_point(45 * k, 0.14, RING - 0.07), 0.012, 0.032, "dark", 4)
for k in range(4):
    rod(azimuth_point(45 + 90 * k, 0.055, UPPER + 0.025), azimuth_point(45 + 90 * k, 0.1, UPPER - 0.03), 0.01, 0.02, "dark", 4)
r.beacon((0, TIP + 0.02, 0), 0.08)

# Boosters.
for a in BOOSTERS:
    at, hull = lean(a), f"booster{a}"
    leaning(BOOSTER, ["skirt", "skirt"] + [hull] * 7, at)
    base = at(0.4)
    disc(base, 0.4, BOOSTER_R, 12, "shield")
    engine(base, 0.4, 0.14, 0.2, (a - 13, a + 13), 0.32)
    r.fins([(0.34, 0.27), (0.49, 0.27), (0.49, 0.5), (0.3, 1.1)], (a,), 0.06, "fin", base)
    collar(0.97, 1.03, BOOSTER_R - 0.02, BOOSTER_R + 0.02, "metal", 12, at(1.0))
    duct(a + 40, (1.04, 2.78), taper, 0.07, 0.035, "raceway", at)
    r.tube("body", azimuth_point(a - 75, taper(1.1) + 0.03, 1.1, at(1.1)), azimuth_point(a - 75, taper(2.6) + 0.03, 2.6, at(2.6)),
           0.02, "metal", 4)
    r.revolve("body", [(3.2, 0.0), (3.225, 0.045), (3.275, 0.045), (3.3, 0.0)], "metal", 6, at(3.25))
    r.placed_box("body", (0.55, 3.12, -0.07), (0.66, 3.22, 0.07), "dark", radial(a))
    for side in (-1, 1):
        r.tube("body", azimuth_point(a + side * 30, 0.34, 0.55), azimuth_point(a + 180 - side * 60, 0.37, 0.8, at(0.8)),
               0.025, "dark", 4)

r.finish(seat=(0, SEAT, 0), hitbox=(1.3, APEX))
