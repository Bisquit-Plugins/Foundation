#!/usr/bin/env python3
"""Mars lander after the tier 2 rocket's upper stage: the ribbed stage becomes a descent stage with a four-chamber
retro engine, verniers and four legs on the boosters' diagonals; the fairing, cut down to crew height, keeps its
numeral, emblems, hatch and porthole, its grid fins swing out as airbrakes, and an antenna mast replaces the
escape tower. usage: tools/landers/lander_t2.py"""
from landerkit import *
from rocketkit import RED, SOOT, numeral, stamp, accent, hull_at

m = Lander("lander_t2", "Fairing Lander")

PX = 1 / 16
DIAGONALS = (45, 135, 225, 315)
STAGE_R, FAIRING_R, NECK_R = 0.79, 0.89, 0.67
SHIELD, BAND, STAGE_TOP, FAIRING_BASE = 0.375, 0.6875, 0.9375, 1.0625
JOINT, SHOULDER, NECK, NOSE, APEX = 2.0, 2.625, 2.75, 2.9375, 3.4375
MARK, PORT_Y, HINGE = 1.5, 2.3125, 1.9375
FAIRING = [(STAGE_TOP + PX, 0.82), (FAIRING_BASE, FAIRING_R), (JOINT, FAIRING_R), (SHOULDER, FAIRING_R), (NECK, NECK_R),
           (NOSE, 0.645), (3.125, 0.5), (3.3125, 0.29), (APEX, 0.09)]


def pitch(q):
    s = q.s
    if not hasattr(s, "pitch"):
        s.pitch = abs(s.world(0, 0)[1] - s.world(0, 1)[1]) or 1 / s.density
    return s.pitch


def seam(*heights, depth=-20):
    return lambda q, c: shade(c, depth) if any(abs(q.h - y) < pitch(q) / 2 for y in heights) else None


def split(azimuths, y0, y1, depth=-20):
    return lambda q, c: shade(c, depth) if y0 <= q.h < y1 and any(abs(q.arc(a)) * 16 < 0.5 for a in azimuths) else None


def rivets(*heights, depth=-14):
    return lambda q, c: (shade(c, depth) if any(abs(q.h - y) < pitch(q) / 2 for y in heights)
                         and math.floor(q.arc(0) * 16) % 2 == 0 else None)


def ribs(y0, y1, depth=12):
    return lambda q, c: shade(c, -depth if q.x % 2 else depth // 3) if y0 <= q.h < y1 else None


def scorch(y0, y1, color=SOOT, strength=0.7):
    def layer(q, c):
        if not min(y0, y1) <= q.h < max(y0, y1):
            return None
        streak = 0.6 + (int(q.a // 6) * 37 % 11) / 27
        return mix(c, color, min(1.0, (1 - (q.h - y0) / (y1 - y0)) ** 1.5 * strength * streak))
    return layer


def hatch(azimuth, y0, y1, width, color):
    frame = door(azimuth, y0, y1, width, color)

    def layer(q, c):
        out = frame(q, c)
        return ORANGE if out == color and q.arc(azimuth) > 0 and abs(q.h - (y0 + y1) / 2) < 1.5 * PX else out
    return layer


def lattice_fin(s, x, y, rng):
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        return shade(METAL, rng.randint(-4, 4) - 24)
    return shade(METAL, rng.randint(-4, 4) - 50) if (x + y) % 2 == 0 else (0, 0, 0, 0)


def engine_plate(q, c):
    ring = int(q.r * 16)
    if ring % 3 == 2:
        c = shade(c, 22)
    if abs(q.a % 45 - 22.5) < 5:
        c = mix(c, METAL, 0.6)
    return mix(c, (150, 92, 58), 0.3) if ring < 2 else c


HOLES = []


def holed(painter):
    """Cuts the portholes out of a hull material and rims them in metal."""
    def painted(s, x, y, rng):
        p = s.world(x, y)
        if p is not None:
            for at, radius in HOLES:
                distance = math.dist(p, at)
                if distance < radius:
                    return (0, 0, 0, 0)
                if distance < radius + 0.1:
                    return shade(METAL, -34 if distance > radius + 0.05 else rng.randint(-4, 4))
        return painter(s, x, y, rng)
    return painted


def porthole(azimuth, y, radius):
    r, (nr, ny) = hull_at(FAIRING, y)
    out = sub(azimuth_point(azimuth, 1, 0), (0, 0, 0))
    normal = norm(add(mul(out, nr), (0, ny, 0)))
    at = azimuth_point(azimuth, r, y)
    HOLES.append((at, radius))
    along = cross((0, 1, 0), out)
    up = cross(normal, along)
    middle = sub(at, mul(normal, r - math.sqrt(r * r - radius * radius) + 0.02))
    pane = [add(middle, add(mul(along, math.cos(2 * math.pi * k / 12) * (radius + 0.08)),
                            mul(up, math.sin(2 * math.pi * k / 12) * (radius + 0.08)))) for k in range(12)]
    m.face("glass", "glass", pane, sub(middle, normal))


DASHES = ("##.#.###", "........", "#.###.#.")
ARROW = (".#.", "###")
PORT = (".mm.", "mddm", "mddm", ".mm.")
INK = shade(WHITE, -90)

m.materials.update({
    "stage": paint(
        shade(WHITE, -16),
        ribs(SHIELD + PX, BAND, 20),
        band(SHIELD, SHIELD + PX, DARK), scorch(SHIELD + PX, 0.6, strength=0.45),
        *(stamp(PORT, a, 0.5625, {"m": shade(METAL, -20), "d": BLACK}) for a in (90, 270)),
        accent(BAND, STAGE_TOP), seam(BAND, depth=-40),
        seams=0, sectors=0, soot=0),
    "fairing": holed(paint(
        shade(WHITE, 4),
        seam(FAIRING_BASE, depth=-30), rivets(FAIRING_BASE + 1.5 * PX),
        split((22, 68, 112, 158, 202, 248, 292, 338), FAIRING_BASE, JOINT, -18),
        numeral(2, 0, MARK), numeral(2, 180, MARK), emblem(90, MARK), emblem(270, MARK),
        seam(JOINT, depth=-40), rivets(JOINT - 1.5 * PX, JOINT + 1.5 * PX),
        split((90, 270), JOINT + PX, NOSE, -34), split((90, 270), NOSE, APEX, -20),
        stamp(DASHES, 164, 2.1875, {"#": INK}), stamp(ARROW, 196, 2.5, {"#": RED}),
        stamp(DASHES, 120, 2.1875, {"#": INK}), stamp(DASHES, 240, 2.1875, {"#": INK}),
        stamp(ARROW, 100, 2.5, {"#": RED}), stamp(ARROW, 260, 2.5, {"#": RED}),
        hatch(0, JOINT + PX, SHOULDER - PX, 0.6875, shade(WHITE, -70)),
        seam(SHOULDER, depth=-36), seam(NECK, depth=-30), band(NECK, NOSE, shade(WHITE, -8)),
        split((0, 45, 135, 180, 225, 315), NECK + PX, NOSE, -16), rivets(NECK + 1.5 * PX, NOSE - 1.5 * PX),
        seam(NOSE, depth=-36), seam(3.125, 3.3125, depth=-26), split((0, 180), NOSE + PX, APEX, -12),
        rivets(NOSE + 1.5 * PX, depth=-16),
        band(APEX - 1.5 * PX, APEX + 1, DARK),
        seams=0, sectors=0, soot=0)),
    "engine_plate": paint(shade(DARK, -8), engine_plate, seams=0, sectors=0, soot=0, outline=0),
    "raceway": paint(shade(METAL, -30), seams=0.25, sectors=0, soot=0),
    "lattice_fin": lattice_fin,
    "frame": flat(shade(METAL, -24), shade(METAL, -24)),
    "mast": paint(WHITE, seams=0, sectors=0, soot=0),
    "pad": paint(shade(METAL, -40), seams=0, sectors=0, soot=0),
    "light": FAMILY["light"],
})


def collar(y0, y1, inner, outer, material, n=16):
    m.revolve("body", [(y0, inner), (y0, outer), (y1, outer), (y1, inner)], material, n)


def duct(a, y0, y1, radius, width, depth, material):
    place = radial(a)
    m.placed_box("body", (radius - 0.03, y0, -width / 2), (radius + depth, y1, width / 2), material, place)


# Descent stage: ribbed skin, the orange band and the ring that carries the cabin.
m.revolve("body", [(SHIELD, STAGE_R), (STAGE_TOP, STAGE_R)], "stage", 16)
m.face("body", "engine_plate", [azimuth_point(-360 * k / 16, STAGE_R, SHIELD) for k in range(16)]).axis = (0.0, 0.0)
collar(STAGE_TOP, STAGE_TOP + PX, STAGE_R - 0.03, 0.85, "metal")
collar(SHIELD - 0.03, SHIELD + 0.02, STAGE_R - 0.03, STAGE_R + 0.03, "dark")
for a in (90, 270):
    duct(a, SHIELD + 0.03, STAGE_TOP - 0.01, STAGE_R * math.cos(math.radians(11.25)), 0.11, 0.05, "raceway")

# Retro engine: four chambers around a turbine exhaust, and verniers on the cardinal azimuths.
m.revolve("body", [(SHIELD - 0.2, 0.04), (SHIELD - 0.15, 0.065), (SHIELD, 0.065)], "dark", 6, caps=("dark", None))
for a in DIAGONALS:
    x, _, z = azimuth_point(a, 0.25, 0)
    m.nozzle(x, z, SHIELD + 0.01, 0.12, 0.05, 0.14, 10)
    m.revolve("body", [(SHIELD - 0.08, 0.05), (SHIELD - 0.05, 0.085), (SHIELD, 0.085)], "metal", 8, (x, z))
    m.tube("body", (0, SHIELD - 0.12, 0), (x, SHIELD - 0.12, z), 0.025, "metal", 4)
for a in (0, 90, 180, 270):
    x, _, z = azimuth_point(a, 0.56, 0)
    m.nozzle(x, z, SHIELD + 0.01, 0.2, 0.025, 0.06, 6)

# Landing legs on the diagonals: a hinge block, a shock absorber sleeve over the strut, side braces and a pad.
for a in DIAGONALS:
    hip = azimuth_point(a, STAGE_R + 0.04, 0.78)
    foot = azimuth_point(a, 1.62, 0.13)
    knee = tuple(h + (f - h) * 0.5 for h, f in zip(hip, foot))
    m.placed_box("body", (STAGE_R - 0.02, 0.72, -0.08), (STAGE_R + 0.09, 0.86, 0.08), "dark", radial(a))
    sleeve = tuple(h + (f - h) * 0.42 for h, f in zip(hip, foot))
    m.tube("body", hip, sleeve, 0.075, "dark", 8, (None, "dark"))
    m.tube("body", sleeve, foot, 0.05, "metal", 8)
    m.revolve("body", [(sleeve[1] - 0.04, 0.085), (sleeve[1], 0.085)], "accent", 8, (sleeve[0], sleeve[2]), caps=("accent", "accent"))
    for side in (-1, 1):
        m.tube("body", azimuth_point(a + side * 22, STAGE_R - 0.02, SHIELD + 0.04), knee, 0.032, "dark", 5)
    m.revolve("body", [(0.0, 0.22), (0.05, 0.22), (0.1, 0.13), (0.15, 0.06)], "pad", 10, (foot[0], foot[2]),
              caps=("dark", "dark"))
    m.lamp(azimuth_point(a + 22.5, 0.83, STAGE_TOP - 0.06), 0.06, "light")

# Cabin: the fairing cut down to crew height, with the hatch and porthole in front and two side windows.
m.revolve("body", FAIRING, "fairing", 16, caps=(None, "dark"))
porthole(0, PORT_Y, 0.17)
for a in (60, 300):
    porthole(a, PORT_Y, 0.11)
m.placed_box("body", (FAIRING_R - 0.03, JOINT + 0.02, -0.07), (FAIRING_R + 0.05, SHOULDER - 0.02, 0.07), "raceway", radial(180))
m.placed_box("body", (FAIRING_R - 0.03, 2.2, -0.13), (FAIRING_R + 0.08, 2.42, 0.13), "metal", radial(180))
for a in (90, 270):
    for y in (JOINT + 0.08, SHOULDER - 0.2, NECK + 0.09):
        out = hull_at(FAIRING, y)[0]
        m.placed_box("body", (out - 0.04, y, -0.05), (out + 0.035, y + 0.08, 0.05), "metal", radial(a))


def grid_fin(a, tilt=72):
    """A grid fin swung out from under its hinge on the cabin to stand off the hull as an airbrake, held by an
    actuator from below."""
    t = math.radians(tilt)
    s, c = math.sin(t), math.cos(t)
    base = radial(a)
    hinge_r = FAIRING_R + 0.04

    def place(p):
        u, v, w = p
        return base((hinge_r + u * s + v * c, HINGE - u * c + v * s, w))

    u0, u1, half = 0.06, 0.6, 0.19
    corners = [place((u0, 0, -half)), place((u1, 0, -half)), place((u1, 0, half)), place((u0, 0, half))]
    m.face("body", "lattice_fin", corners)
    m.face("body", "lattice_fin", corners[::-1])
    for w in (-half, half):
        m.placed_box("body", (u0, -0.02, w - 0.018), (u1, 0.02, w + 0.018), "frame", place)
    for u in (u0, u1):
        m.placed_box("body", (u - 0.018, -0.02, -half), (u + 0.018, 0.02, half), "frame", place)
    m.placed_box("body", (u0 - 0.02, -0.022, -0.012), (u1 + 0.02, 0.022, 0.012), "frame", place)
    m.tube("body", place((0.02, 0, -half - 0.03)), place((0.02, 0, half + 0.03)), 0.028, "metal", 6, ("metal", "metal"))
    for w in (-0.12, 0.12):
        m.placed_box("body", (FAIRING_R - 0.03, HINGE - 0.03, w - 0.03), (hinge_r + 0.03, HINGE + 0.05, w + 0.03), "dark", base)
    m.tube("body", base((FAIRING_R, HINGE - 0.42, 0)), place((0.34, -0.025, 0)), 0.026, "dark", 5)
    m.placed_box("body", (FAIRING_R - 0.03, HINGE - 0.46, -0.04), (FAIRING_R + 0.04, HINGE - 0.38, 0.04), "metal", base)
    return place((u1 + 0.04, 0, 0))


for a in DIAGONALS:
    tip = grid_fin(a)
    m.lamp(tip, 0.06, "green" if a in (45, 135) else "beacon")

# Antenna mast where the escape tower stood: a skirt over the nose, an orange collar, a crossbar with two whips
# and the beacon on top.
MAST = APEX + 0.09
m.revolve("body", [(APEX - 0.06, 0.13), (APEX + 0.02, 0.07), (MAST, 0.05)], "dark", 8)
m.revolve("body", [(MAST, 0.05), (MAST + 0.015, 0.075), (MAST + 0.06, 0.075), (MAST + 0.075, 0.035)], "accent", 8)
m.revolve("body", [(MAST + 0.075, 0.035), (3.7, 0.022)], "mast", 6, caps=(None, "mast"))
m.tube("body", (-0.16, MAST + 0.12, 0), (0.16, MAST + 0.12, 0), 0.016, "dark", 4, ("dark", "dark"))
for x in (-0.16, 0.16):
    m.tube("body", (x, MAST + 0.12, 0), (x * 1.3, MAST + 0.26, 0), 0.01, "metal", 4, (None, "metal"))
m.lamp((0, 3.73, 0), 0.08)

m.finish()
