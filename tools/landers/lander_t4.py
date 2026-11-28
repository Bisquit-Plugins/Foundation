#!/usr/bin/env python3
"""Keystone: the tier 4 rocket's upper stage set down on Mars. The command module rides its service module as on
the rocket; the spacecraft adapter's four panels have opened out like petals around a gold descent stage that
carries the service engine, four descent thrusters and four landing legs. The escape tower is cut down to a
beacon mast. usage: tools/landers/lander_t4.py"""
from landerkit import *
from modelkit import centroid
from rocketkit import EMBLEM, GLYPHS, SOOT, accent, hull_at, stamp

PX = 1 / 16
AXES, DIAGONALS = (0, 90, 180, 270), (45, 135, 225, 315)

DECK, SERVICE, BAND, CAPSULE, APEX = 8 * PX, 15 * PX, 22 * PX, 26 * PX, 39 * PX
R_CORE, RS, RA = 0.92, 1.0, 0.27
HINGE_R, PETAL_LEN, PETAL_TILT, PETAL_BOTTOM, PETAL_TOP, PETAL_THICK = 1.1, 0.74, math.radians(50), 0.6, 0.92, 0.04
SEAT = 0.6

m = Lander("lander_t4", "Keystone")
holes = []


def staves(y0, y1, count, offset=0.0, amount=-16):
    step = 360 / count

    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        off = (q.a - offset) % step
        return shade(c, amount) if math.radians(min(off, step - off)) * q.r * q.s.density < 0.5 else None
    return layer


def panel(azimuth, y0, y1, width, fill=None, line=-30):
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        d = q.s.density
        across, half = abs(q.arc(azimuth)) * d, width / 2 * d
        if across > half:
            return None
        if across > half - 1 or (q.h - y0) * d < 1 or (y1 - q.h) * d <= 1:
            return shade(fill or c, line)
        return fill
    return layer


def brushed(y0, y1):
    return lambda q, c: shade(c, (int(q.a * q.r * 0.9) * 37 % 9) - 4) if y0 <= q.h < y1 else None


def holed(painter):
    """Cuts the portholes out of a hull material and rims them in metal."""
    def painted(s, x, y, rng):
        p = s.world(x, y)
        if p is not None:
            for at, radius in holes:
                distance = math.dist(p, at)
                if distance < radius:
                    return (0, 0, 0, 0)
                if distance < radius + 0.07:
                    return shade(METAL, -34 if distance > radius + 0.04 else rng.randint(-4, 4))
        return painter(s, x, y, rng)
    return painted


def porthole(azimuth, y, radius, profile):
    """A window through the hull: a hole in the paint and a pane of glass just inside it."""
    r, (nr, ny) = hull_at(profile, y)
    out = sub(azimuth_point(azimuth, 1, 0), (0, 0, 0))
    normal = norm(add(mul(out, nr), (0, ny, 0)))
    at = azimuth_point(azimuth, r, y)
    holes.append((at, radius))
    along = cross((0, 1, 0), out)
    up = cross(normal, along)
    middle = sub(at, mul(normal, r - math.sqrt(max(0.0, r * r - radius * radius)) + 0.02))
    pane = [add(middle, add(mul(along, math.cos(2 * math.pi * k / 12) * (radius + 0.07)),
                            mul(up, math.sin(2 * math.pi * k / 12) * (radius + 0.07)))) for k in range(12)]
    m.face("glass", "glass", pane, sub(middle, normal))


def petal_paint(mark):
    """The outer skin of an adapter panel: white with stave seams, a hinge rivet row, soot from the engines and
    the tier numeral or the family emblem."""
    glyph = {"#": DARK} if mark == "numeral" else {"o": ORANGE, "d": DARK}
    bitmap = GLYPHS["4"] if mark == "numeral" else EMBLEM

    def painter(s, x, y, rng):
        c = WHITE
        rows, columns = len(bitmap), len(bitmap[0])
        scale = 1
        col = (x - (s.w - columns * scale) // 2) // scale
        row = (y - (s.h - rows * scale) // 2 + 1) // scale
        if 0 <= row < rows and 0 <= col < columns and bitmap[row][col] in glyph:
            c = glyph[bitmap[row][col]]
        elif x in (s.w // 4, s.w - 1 - s.w // 4) and 1 < y < s.h - 2:
            c = shade(c, -16)
        if y == s.h - 3 and x % 3 == 1:
            c = shade(c, -36)
        c = mix(c, SOOT, max(0.0, (y - s.h * 0.55) / s.h) * (0.9 + rng.random() * 0.4))
        c = shade(c, rng.randint(-5, 4))
        edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
        return shade(c, -30) if edge else c
    return painter


# Paint

hull_layers = [
    band(SERVICE, BAND, STEEL), brushed(SERVICE, BAND),
    *[panel(a, SERVICE + 2 * PX, BAND - PX, 0.6, WHITE) for a in AXES],
    staves(SERVICE, BAND, 8, 22.5, -24),
    accent(BAND, CAPSULE),
    staves(CAPSULE + PX, APEX, 8, 22.5, -10),
    door(0, CAPSULE + 3 * PX, CAPSULE + 12 * PX, 0.7),
    lambda q, c: shade(c, -12) if abs(q.h - (CAPSULE + 0.62)) < PX / 2 else None,
    panel(140, CAPSULE + 0.1, CAPSULE + 0.3, 0.2, DARK), panel(220, CAPSULE + 0.1, CAPSULE + 0.3, 0.2, DARK),
]
m.materials.update({
    "hull": holed(paint(WHITE, *hull_layers, seams=0, sectors=0, soot=0.5)),
    "plain": paint(WHITE, seams=0, sectors=0, soot=0),
    "joint": paint(shade(METAL, -40), seams=0, sectors=0, soot=0),
    "numeral": petal_paint("numeral"),
    "emblem": petal_paint("emblem"),
    "dish": paint(WHITE, seams=0, sectors=0, soot=0, outline=-40),
})


# Service module and command module, as on the rocket

profile = [(SERVICE, RS), (CAPSULE, RS), (APEX, RA)]
m.revolve("body", profile, "hull", 16, caps=("dark", None))
m.revolve("body", [(APEX, RA), (APEX + 0.03, RA - 0.02), (APEX + 0.08, 0.15), (APEX + 0.08, 0.0)], ["plain", "metal", "metal"], 16)
for y in (SERVICE, CAPSULE - PX):
    m.revolve("body", [(y, RS), (y, RS + 0.02), (y + PX, RS + 0.02), (y + PX, RS)], "joint", 16)
porthole(0, CAPSULE + 7.5 * PX, 0.15, profile)
porthole(52, CAPSULE + 6 * PX, 0.1, profile)
porthole(308, CAPSULE + 6 * PX, 0.1, profile)


def quad(azimuth, y):
    """A reaction control quad: a housing with four thrusters in a cross."""
    place = radial(azimuth)
    m.placed_box("body", (RS - 0.03, y - 0.09, -0.08), (RS + 0.06, y + 0.09, 0.08), "metal", place)
    for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m.tube("body", place((RS + 0.065, y + dy * 0.04, dz * 0.04)), place((RS + 0.1, y + dy * 0.15, dz * 0.15)),
               0.035, "dark", 4)


for a in DIAGONALS:
    quad(a, (SERVICE + BAND) / 2 + PX / 2)
m.placed_box("body", (RS - 0.2, BAND + 0.04, -0.1), (RS + 0.07, CAPSULE + 0.12, 0.1), "metal", radial(180))


# Descent stage: the gold core, its hinge flange and the four opened adapter panels

m.revolve("body", [(DECK, R_CORE), (SERVICE, R_CORE)], "foil", 8, caps=("dark", None))
m.revolve("body", [(DECK - 0.04, R_CORE), (DECK - 0.04, HINGE_R + 0.03), (DECK + 0.03, HINGE_R + 0.03),
                   (DECK + 0.03, R_CORE)], ["dark", "dark", "dark"], 16)


def petal(azimuth, mark):
    place = radial(azimuth)
    reach, rise = PETAL_LEN * math.sin(PETAL_TILT), PETAL_LEN * math.cos(PETAL_TILT)
    outer = [place((HINGE_R, DECK, -PETAL_BOTTOM)), place((HINGE_R + reach, DECK + rise, -PETAL_TOP)),
             place((HINGE_R + reach, DECK + rise, PETAL_TOP)), place((HINGE_R, DECK, PETAL_BOTTOM))]
    inward = mul(norm(sub(place((-math.cos(PETAL_TILT), math.sin(PETAL_TILT), 0)), place((0, 0, 0)))), PETAL_THICK)
    inner = [add(p, inward) for p in outer]
    center = centroid(outer + inner)
    m.face("body", mark, outer, center)
    m.face("body", "foil", inner, center)
    for i in range(4):
        j = (i + 1) % 4
        m.face("body", "metal", [outer[i], outer[j], inner[j], inner[i]], center)
    for side in (-1, 1):
        m.tube("body", place((R_CORE - 0.02, SERVICE - 0.1, side * 0.35)),
               place((HINGE_R + reach * 0.55, DECK + rise * 0.55 + 0.03, side * 0.45)), 0.022, "dark", 4)


for a, mark in zip(AXES, ("numeral", "emblem", "numeral", "emblem")):
    petal(a, mark)


# Legs, engines and lights

for a in DIAGONALS:
    m.leg(a, R_CORE, 0.86, 1.5, strut_y=DECK + 0.02, radius=0.055, pad=0.2)
    hip, foot = azimuth_point(a, R_CORE, 0.86), azimuth_point(a, 1.5, 0.12)
    m.tube("body", hip, add(hip, mul(sub(foot, hip), 0.4)), 0.085, "steel", 6)
    m.lamp(azimuth_point(a, 0.72, DECK - 0.05), 0.08, "light")

m.nozzle(0, 0, DECK, 0.2, 0.13, 0.31, 12)
m.revolve("body", [(DECK - 0.06, 0.15), (DECK, 0.17)], "dark", 12)
for a in AXES:
    x, _, z = azimuth_point(a, 0.62, 0)
    m.nozzle(x, z, DECK, 0.27, 0.05, 0.12, 10)


# High gain antenna on the back and the cut down escape tower as a beacon mast

boom = azimuth_point(180, RS + 0.05, CAPSULE + 0.06)
dish = azimuth_point(180, 1.32, CAPSULE + 0.42)
m.tube("body", boom, dish, 0.025, "dark", 4)
m.tube("body", azimuth_point(180, RS - 0.12, CAPSULE + 0.12), add(dish, (0, -0.02, 0)), 0.018, "metal", 4)
m.revolve("body", [(dish[1], 0.04), (dish[1] + 0.05, 0.14), (dish[1] + 0.1, 0.22)], "dish", 12, (dish[0], dish[2]),
          caps=("dark", None))
m.tube("body", add(dish, (0, 0.04, 0)), add(dish, (0, 0.2, 0)), 0.012, "dark", 4)

top = APEX + 0.08
for a in DIAGONALS:
    m.tube("body", azimuth_point(a, 0.13, top), azimuth_point(a, 0.04, top + 0.22), 0.016, "dark", 4)
m.revolve("body", [(top + 0.2, 0.05), (top + 0.26, 0.05)], "accent", 8, caps=("dark", None))
m.revolve("body", [(top + 0.26, 0.05), (top + 0.36, 0.03), (top + 0.4, 0.0)], "plain", 8)
m.lamp((0, top + 0.44, 0), 0.08)
m.lamp(azimuth_point(90, RS + 0.02, (BAND + CAPSULE) / 2), 0.06, "beacon")
m.lamp(azimuth_point(270, RS + 0.02, (BAND + CAPSULE) / 2), 0.06, "green")

m.finish()
print(f"seat {SEAT}")
