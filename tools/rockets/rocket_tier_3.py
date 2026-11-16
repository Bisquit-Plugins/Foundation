#!/usr/bin/env python3
"""The tier 3 rocket: a reused booster with nine engines, landing legs and grid fins, carrying a crew capsule
on its trunk. usage: tools/rockets/rocket_tier_3.py"""
from rocketkit import *
from modelkit import centroid

R = 0.63
BELLS, PLATE, BASE, ENGINE_TOP, CHECKER_TOP = 0.3, 0.58, 0.625, 1.0, 1.3125
STAGE_1_TOP, INTERSTAGE_TOP, STAGE_2_TOP, BAND, TRUNK_TOP = 4.0, 4.625, 5.8125, 6.375, 6.625
HEEL, SHOULDER, NECK, TIP = 6.66, 7.25, 7.62, 7.98
LEGS = (45, 135, 225, 315)
STOWED = 1.67
SEAT = 5.3
ENGINES = [(0.0, 0.0)] + [azimuth_point(22.5 + 45 * k, 0.42, 0)[::2] for k in range(8)]
INTERSTAGE = shade(DARK, -14)

r = Rocket("rocket_tier_3", 3, atlas=256)


# Paint

def noise(n):
    """A fixed pseudo-random 0..1 for an integer."""
    return (n * 2654435761 % 4294967296) / 4294967296


def between(y0, y1, *layers):
    """Layers that apply only between two heights."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        for each in layers:
            c = each(q, c) or c
        return c
    return layer


def tone(d):
    return lambda q, c: shade(c, d)


def rows(*heights, d=-18, dotted=False):
    """Weld lines around the hull; `dotted` makes them rivet rows."""
    def layer(q, c):
        if any(int(q.h * 16) == int(y * 16) for y in heights) and not (dotted and q.x % 2):
            return shade(c, d)
        return None
    return layer


def columns(*azimuths, d=-18):
    """Panel joints running up the hull."""
    return lambda q, c: shade(c, d) if any(abs(q.arc(a)) * 16 < 0.5 for a in azimuths) else None


def panel(azimuth, y0, y1, width, d=-30, fill=-4):
    """An access panel: an outline with the sheet inside a little off the hull's color."""
    def layer(q, c):
        across = abs(q.arc(azimuth)) * 16
        half = width * 8
        if not y0 <= q.h < y1 or across > half:
            return None
        rim = across > half - 1 or (q.h - y0) * 16 < 1 or (y1 - q.h) * 16 <= 1
        return shade(c, d if rim else fill)
    return layer


def soot(q, c):
    """What a flight leaves on a booster: soot over the lower tank, none over the cold upper one, and clean hull
    where the folded legs covered it."""
    if not ENGINE_TOP <= q.h < 2.5:
        return None
    if q.h < STOWED and any(abs(q.arc(a)) < 0.07 + 0.23 * (STOWED - q.h) / 0.85 for a in LEGS):
        return None
    top = 2.25 + 0.12 * math.sin(math.radians(q.a * 3 + 40)) + 0.06 * math.sin(math.radians(q.a * 7)) + 0.1 * noise(q.x * 7 + 3)
    if q.h >= top:
        return None
    depth = top - q.h
    amount = (0.2 if depth < 0.3 else 0.32 if depth < 0.75 else 0.44) + (0.08 if noise(q.x * 13 + 1) > 0.72 else 0)
    return mix(c, SOOT, amount * (0.6 if q.h < CHECKER_TOP else 1))


def solar(q, c):
    """The trunk's back half is covered in solar cells, the front half is its radiator."""
    if 90 <= q.a <= 270:
        edge = abs(q.arc(90)) * 16 < 1 or abs(q.arc(270)) * 16 < 1
        if edge:
            return shade(METAL, -30)
        line = int(q.h * 16) % 3 == 0 or int(q.arc(90) * 16) % 4 == 0
        return shade(DARK, 22 if line else -26)
    line = int(q.h * 16) % 4 == 1 or int((q.arc(0) + 10) * 16) % 5 == 0
    return shade(c, -16 if line else -5)


def hatch(azimuth, y0, y1, width):
    """The capsule's side hatch around its window, standing on the heel ring, with the family's orange handle
    above the glass."""
    def layer(q, c):
        across, half = q.arc(azimuth) * 16, width * 8
        if not y0 <= q.h < y1 or abs(across) > half:
            return None
        if abs(across) > half - 1 or (y1 - q.h) * 16 <= 1:
            return DARK
        if abs(across) < 2 and 1.5 <= (y1 - q.h) * 16 < 2.5:
            return ORANGE
        return shade(c, 4)
    return layer


TICKS = ("#.#.##.#",)
CODE = ("###", "...", "###", "###", "...", "#..", "...", "###", "...", "###", "###", "###", "...", "##.", "...", "###",
        "###", "...", "#.#")
PLUG = ("dddd", "dmmd", "dmmd", "dddd")

r.materials["hull"] = paint(
    WHITE,
    # First stage
    between(ENGINE_TOP, STAGE_1_TOP,
            between(1.75, 2.5, tone(-4)), between(3.25, STAGE_1_TOP, tone(-3)),
            rows(1.75, 3.25), rows(2.5, d=-26), rows(2.4375, 3.9375, dotted=True, d=-14),
            panel(0, 2.75, 3.1875, 0.4, d=-46, fill=-7), stamp(("o", "o"), 348.5, 2.97, {"o": ORANGE}),
            stamp(TICKS, 0, 2.65, {"#": DARK}),
            panel(90, 1.5, 1.8125, 0.3, fill=-60), stamp(PLUG, 90, 1.66, {"d": DARK, "m": METAL}),
            *[stamp(CODE[::1 - k % 2 * 2], a, 3.2, {"#": DARK}) for k, a in enumerate(LEGS)]),
    checker(ENGINE_TOP, CHECKER_TOP),
    soot,
    # Interstage
    band(STAGE_1_TOP, INTERSTAGE_TOP, INTERSTAGE),
    between(STAGE_1_TOP, INTERSTAGE_TOP,
            rows(STAGE_1_TOP + 0.07, INTERSTAGE_TOP - 0.1, dotted=True, d=26),
            columns(*[22.5 + 45 * k for k in range(8)], d=12),
            panel(0, 4.19, 4.5, 0.32, d=22, fill=6),
            stamp(TICKS, 180, 4.3, {"#": METAL})),
    # Second stage
    between(INTERSTAGE_TOP, STAGE_2_TOP,
            tone(5),
            rows(INTERSTAGE_TOP + 0.1, STAGE_2_TOP - 0.1, dotted=True, d=-14),
            columns(45, 135, 225, 315, d=-14),
            numeral(3, 0, 5.2), numeral(3, 180, 5.2),
            emblem(90, 5.2), emblem(270, 5.2)),
    # Trunk
    between(STAGE_2_TOP, BAND, solar, rows(STAGE_2_TOP, d=-40)),
    accent(BAND, TRUNK_TOP),
    *(crate(a, 6.03125) for a in ((0, 180) if CARGO else ())),
    # Capsule
    between(HEEL, SHOULDER,
            tone(7),
            columns(*[22.5 + 45 * k for k in range(8)], d=-12),
            panel(180, 6.78, 7.16, 0.42, d=-24),
            hatch(0, HEEL, 7.23, 0.56)),
    between(SHOULDER, NECK,
            tone(3),
            rows(SHOULDER, d=-26), rows(NECK - 0.04, dotted=True, d=-20),
            *[stamp(("##",), a, 7.44, {"#": DARK}) for a in (22.5, 157.5, 202.5, 337.5)]),
    between(NECK, TIP + 1, rows(NECK, d=-30)),
    seams=0, sectors=0, soot=0,
)


def skirt_plates(q, c):
    if q.h < BASE + 0.07:
        c = mix(c, (150, 92, 58), 0.3)
    if int(q.h * 16) in (10, 15) and q.x % 2 == 0:
        return shade(c, 22)
    if any(abs(q.arc(45 * k)) * 16 < 0.5 for k in range(8)):
        return shade(c, -14)
    return c


r.materials["skirt"] = paint(DARK, skirt_plates, seams=0, sectors=0, soot=1.05)


def shield(s, x, y, rng):
    """The heat shield under the engine section: a blanket around every engine and the webs between them."""
    p = s.world(x, y)
    d = math.hypot(p[0], p[2])
    a = math.degrees(math.atan2(-p[0], -p[2])) % 45
    c = shade(DARK, -20)
    if d > 0.5:
        c = shade(DARK, 6)
    elif d > 0.2 and min(a, 45 - a) < 4:
        c = shade(DARK, 2)
    for ex, ez in ENGINES:
        e = math.hypot(p[0] - ex, p[2] - ez)
        if e < 0.2:
            c = shade(METAL, -70) if e > 0.13 else BLACK
    return shade(c, rng.randint(-5, 5))


r.materials["shield"] = shield


def leg(s, x, y, rng):
    """Carbon shell of a landing leg: ribs across it and a darker rim."""
    c = shade(DARK, -12)
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        c = shade(c, -16)
    elif y % 4 == 2:
        c = shade(c, 16)
    return shade(c, rng.randint(-4, 4))


def raceway(s, x, y, rng):
    c = shade(DARK, -10)
    if y % 8 == 3:
        c = shade(METAL, -40)
    return shade(c, rng.randint(-4, 4))


def fairing(s, x, y, rng):
    edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
    return shade(WHITE, (-26 if edge else 2) + rng.randint(-4, 4))


def pod(s, x, y, rng):
    """A thruster pod: a fairing with the thruster ports in its outer face."""
    p = s.world(x, y)
    edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
    if not edge and 6.75 < p[1] < 6.94 and dot(s.n, norm((p[0], 0, p[2]))) > 0.8:
        return shade(BLACK, rng.randint(0, 6))
    return fairing(s, x, y, rng)


r.materials.update(leg=leg, raceway=raceway, pod=pod, fairing=fairing,
                   ring=paint(METAL, seams=0, sectors=0, soot=0),
                   piston=paint(shade(METAL, 24), seams=0, sectors=0, soot=0, outline=-40))


# Geometry

def plate(outline, y, thickness, azimuth, material, edge):
    """A horizontal plate standing out from the hull at `azimuth`: `outline` lists convex (distance from the
    axis, offset along the hull) points. Its texture runs along those two directions."""
    place = radial(azimuth)
    out, along = sub(place((1, 0, 0)), place((0, 0, 0))), sub(place((0, 0, 1)), place((0, 0, 0)))
    top = [place((x, y + thickness / 2, z)) for x, z in outline]
    bottom = [place((x, y - thickness / 2, z)) for x, z in outline]
    center = centroid(top + bottom)
    r.face("body", material, top, center, right=out, up=along)
    r.face("body", material, bottom, center, right=out, up=along)
    for i in range(len(outline)):
        j = (i + 1) % len(outline)
        r.face("body", edge, [top[i], top[j], bottom[j], bottom[i]], center)


def loft(sections, place, materials, caps=(None, None)):
    """`Model.solid` through rings of local points moved by `place`."""
    r.solid("body", [[place(p) for p in ring] for ring in sections], materials, caps)


def collar(y, height, radius, material="ring", bevel=0.015):
    """A ring standing proud of the hull."""
    r.body([(y - height / 2 - bevel, R), (y - height / 2, radius), (y + height / 2, radius), (y + height / 2 + bevel, R)], material)


# Stack
skirt = [(PLATE, R - 0.05), (BASE, R + 0.008), (ENGINE_TOP, R + 0.008)]
stage_1 = [(ENGINE_TOP, R), (STAGE_1_TOP, R)]
interstage = [(STAGE_1_TOP, R), (INTERSTAGE_TOP, R)]
stage_2 = [(INTERSTAGE_TOP, R), (STAGE_2_TOP, R)]
trunk = [(STAGE_2_TOP, R), (TRUNK_TOP, R)]
capsule = [(TRUNK_TOP, R), (HEEL, 0.69), (SHOULDER, 0.555), (NECK, 0.36)]
nose = ogive(NECK, TIP, 0.36, steps=4)

r.body(skirt, "skirt", caps=("shield", None))
r.body(stage_1)
r.body(interstage)
r.body(stage_2)
r.body(trunk)
r.body(capsule, ["dark", "hull", "hull"])
r.body(nose)
collar(INTERSTAGE_TOP, 0.05, R + 0.022)
collar(STAGE_2_TOP, 0.03, R + 0.014, "dark")

# Capsule
r.porthole(0, SEAT + 1.55, 0.11, capsule)
r.porthole(90, 6.9, 0.08, capsule)
r.porthole(270, 6.9, 0.08, capsule)
for a in LEGS:
    loft([[(0.655, 6.69, -0.125), (0.79, 6.69, -0.095), (0.79, 6.69, 0.095), (0.655, 6.69, 0.125)],
          [(0.595, 6.98, -0.115), (0.705, 6.98, -0.085), (0.705, 6.98, 0.085), (0.595, 6.98, 0.115)],
          [(0.54, 7.22, -0.07), (0.575, 7.22, -0.04), (0.575, 7.22, 0.04), (0.54, 7.22, 0.07)]],
         radial(a), ["pod", "pod", "pod", None], ("dark", "pod"))
r.placed_box("body", (0.58, BAND + 0.07, -0.08), (0.7, 6.8, 0.08), "fairing", radial(180))
r.placed_box("body", (0.33, NECK - 0.07, -0.06), (0.4, NECK + 0.05, 0.06), "dark", radial(180))
r.fins([(0.6, 5.86), (0.8, 5.86), (0.8, 5.98), (0.6, 6.32)], LEGS, 0.05, "fairing")

# Engines
for x, z in ENGINES:
    r.nozzle(x, z, PLATE + 0.03, BELLS, 0.05, 0.155, n=10, flame=False)
r.flame(0, BELLS, 0, 0.5)
for k in range(8):
    r.extrude("body", [(0.19, PLATE + 0.02), (0.6, PLATE + 0.02), (0.6, PLATE - 0.07), (0.19, PLATE - 0.05)], 0.03,
              radial(45 * k), "dark")
    x, _, z = azimuth_point(22.5 + 45 * k + 17, 0.535, 0)
    r.tube("body", (x, PLATE + 0.02, z), (x, BELLS + 0.07, z), 0.022, "metal", 5, ("dark", "dark"))
r.revolve("body", [(PLATE - 0.05, 0.2), (PLATE + 0.02, 0.2)], "dark", 8)

# Legs
for a in LEGS:
    place = radial(a)
    loft([[(0.53, 0.82, -0.3), (0.53, 0.82, 0.3), (0.53, 0.68, 0.3), (0.53, 0.68, -0.3)],
          [(1.27, 0.22, -0.07), (1.27, 0.22, 0.07), (1.27, 0.1, 0.07), (1.27, 0.1, -0.07)]], place, "leg", (None, "leg"))
    for side in (-1, 1):
        loft([[(0.53, 0.89, 0.24 * side), (0.53, 0.89, 0.31 * side), (0.53, 0.8, 0.31 * side), (0.53, 0.8, 0.24 * side)],
              [(1.27, 0.28, 0.03 * side), (1.27, 0.28, 0.08 * side), (1.27, 0.2, 0.08 * side), (1.27, 0.2, 0.03 * side)]],
             place, "dark", (None, "dark"))
        r.placed_box("body", (0.5, 0.66, 0.26 * side - 0.05), (0.61, 0.9, 0.26 * side + 0.05), "metal", place)
    foot = place((1.3, 0, 0))
    r.revolve("body", [(0.0, 0.125), (0.05, 0.14), (0.11, 0.07)], "metal", 8, (foot[0], foot[2]), ("metal", "metal"))
    top, end = (0.6, 1.62, 0), (1.22, 0.24, 0)
    stops = [0.0, 0.42, 0.74, 1.0]
    for (t0, t1), radius, material in zip(zip(stops, stops[1:]), (0.07, 0.054, 0.04), ("dark", "metal", "piston")):
        r.tube("body", place(add(top, mul(sub(end, top), t0))), place(add(top, mul(sub(end, top), t1))), radius,
               material, 6, (material, material))
    r.placed_box("body", (0.58, 1.52, -0.08), (0.7, 1.72, 0.08), "dark", place)
    r.placed_box("body", (0.6, 1.7, -0.04), (0.665, 1.94, 0.04), "dark", place)
for a in (0, 90, 180, 270):
    r.placed_box("body", (0.6, BASE + 0.01, -0.07), (0.69, BASE + 0.16, 0.07), "metal", radial(a))

# Grid fins
for a in LEGS:
    place, y, half = radial(a), INTERSTAGE_TOP - 0.2, 0.21875
    plate([(0.7, -half), (1.23, -half), (1.325, -0.12), (1.325, 0.12), (1.23, half), (0.7, half)], y, 0.1, a, "grid", "dark")
    for x in (0.919, 1.106):
        r.face("body", "dark", [place((x, y + dy, z)) for dy, z in ((-0.045, -half), (-0.045, half), (0.045, half), (0.045, -half))])
    r.face("body", "dark", [place((x, y + dy, 0)) for dy, x in ((-0.045, 0.7), (-0.045, 1.32), (0.045, 1.32), (0.045, 0.7))])
    r.placed_box("body", (0.6, INTERSTAGE_TOP - 0.3, -0.11), (0.71, INTERSTAGE_TOP - 0.14, 0.11), "dark", radial(a),
                 {"+x": "hazard"})
for a in (90, 270):
    r.placed_box("body", (0.6, 4.3, -0.07), (0.68, 4.45, 0.07), "metal", radial(a))

# Lines up the hull
r.placed_box("body", (0.6, ENGINE_TOP - 0.1, -0.045), (0.675, STAGE_1_TOP + 0.06, 0.045), "raceway", radial(180))
r.tube("body", azimuth_point(166, R + 0.02, ENGINE_TOP + 0.4), azimuth_point(166, R + 0.02, STAGE_1_TOP - 0.15), 0.02, "metal", 4,
       ("dark", "dark"))

r.placed_box("body", (0.6, INTERSTAGE_TOP + 0.06, -0.03), (0.66, STAGE_2_TOP - 0.05, 0.03), "raceway", radial(217.5))

r.placed_box("body", (0.6, 5.58, -0.04), (0.67, 5.7, 0.04), "dark", radial(315))
r.placed_box("body", (0.6, 3.74, -0.06), (0.67, 3.86, 0.06), "metal", radial(112.5), {"+x": "dark"})

r.tube("body", (0, TIP - 0.03, 0), (0, TIP + 0.04, 0), 0.02, "dark", 4)
r.beacon((0, TIP + 0.08, 0))

print(sum(len(s.polys) for s in r.surfaces), "faces")
r.finish(seat=(0, SEAT, 0), hitbox=(1.3, 8.0))
