#!/usr/bin/env python3
"""Tier 3 Mars lander: the tier 3 rocket's crew capsule on a cut-down trunk, landing on its thruster pods and four
booster-style legs. usage: tools/landers/lander_t3.py"""
from landerkit import *
from modelkit import dot
from rocketkit import Rocket, ogive, stamp, numeral

SHIELD, SKIRT, BAND, HEEL, SHOULDER, NECK, TIP = 0.3, 0.36, 0.76, 0.98, 1.92, 2.5, 3.06
R = 1.0
LEGS = (45, 135, 225, 315)
CAPSULE = [(BAND, R), (BAND + 0.22, R), (HEEL + 0.04, 1.1), (SHOULDER, 0.89), (NECK, 0.58)]


def between(y0, y1, *layers):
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
    return lambda q, c: shade(c, d) if any(int(q.h * 16) == int(y * 16) for y in heights) and not (dotted and q.x % 2) else None


def columns(*azimuths, d=-18):
    return lambda q, c: shade(c, d) if any(abs(q.arc(a)) * 16 < 0.5 for a in azimuths) else None


def solar(q, c):
    """The trunk's back half is solar cells, the front half its radiator."""
    if 90 <= q.a <= 270:
        if abs(q.arc(90)) * 16 < 1 or abs(q.arc(270)) * 16 < 1:
            return shade(METAL, -30)
        line = int(q.h * 16) % 3 == 0 or int(q.arc(90) * 16) % 4 == 0
        return shade(DARK, 22 if line else -26)
    line = int(q.h * 16) % 4 == 1 or int((q.arc(0) + 10) * 16) % 5 == 0
    return shade(c, -16 if line else -5)


def hatch(azimuth, y0, y1, width):
    """The side hatch around the pilot's window, with the family's orange handle above the glass."""
    def layer(q, c):
        across, half = q.arc(azimuth) * 16, width * 8
        if not y0 <= q.h < y1 or abs(across) > half:
            return None
        if abs(across) > half - 1 or (y1 - q.h) * 16 <= 1 or (q.h - y0) * 16 < 1:
            return DARK
        if abs(across) < 2.5 and 2 <= (y1 - q.h) * 16 < 3:
            return ORANGE
        return shade(c, 4)
    return layer


def scorch(q, c):
    """Plume wash from the pods on the lower capsule and trunk, heaviest under each pod."""
    if q.h > HEEL + 0.5:
        return None
    near = min(abs(wrap(q.a - a)) for a in LEGS)
    amount = max(0.0, 1 - near / 26) * max(0.0, 1 - (q.h - SKIRT) / 0.9) * 0.45
    return mix(c, (50, 48, 48), amount) if amount > 0.02 else None


def wrap(d):
    return (d + 180) % 360 - 180


m = Lander("lander_t3", "Dragonfly")
m.cargo, m.holes, m.plates = False, [], []

m.materials["hull"] = paint(
    WHITE,
    between(SKIRT, BAND, solar, rows(SKIRT + 0.02, d=-40)),
    band(BAND, BAND + 0.22, ORANGE),
    between(HEEL, SHOULDER,
            tone(7),
            columns(*[22.5 + 45 * k for k in range(8)], d=-12),
            hatch(0, HEEL + 0.06, SHOULDER - 0.04, 0.9),
            emblem(90, 1.36), emblem(270, 1.36),
            numeral(3, 180, 1.44)),
    between(SHOULDER, NECK,
            tone(3),
            rows(SHOULDER, d=-26), rows(NECK - 0.06, dotted=True, d=-20),
            *[stamp(("###",), a, 2.2, {"#": DARK}) for a in (22.5, 157.5, 202.5, 337.5)]),
    between(NECK, TIP + 1, rows(NECK, d=-30)),
    scorch,
    seams=0, sectors=0, soot=0,
)


def leg_shell(s, x, y, rng):
    c = shade(DARK, -12)
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        c = shade(c, -16)
    elif y % 4 == 2:
        c = shade(c, 16)
    return shade(c, rng.randint(-4, 4))


def fairing(s, x, y, rng):
    edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
    return shade(WHITE, (-26 if edge else 2) + rng.randint(-4, 4))


def pod(s, x, y, rng):
    """A thruster pod fairing: the side ports of its upper thrusters in the outer face, soot below."""
    p = s.world(x, y)
    edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
    if p is not None and not edge:
        out = dot(s.n, norm((p[0], 0, p[2]))) if hasattr(s, "n") else 0
        if 1.22 < p[1] < 1.42 and out > 0.8:
            return shade(BLACK, rng.randint(0, 6))
        if 1.47 < p[1] < 1.53 and out > 0.8:
            return ORANGE
    c = fairing(s, x, y, rng)
    if p is not None and p[1] < 1.2:
        c = mix(c, (50, 48, 48), (1.2 - p[1]) * 1.6)
    return c


m.materials.update(leg=leg_shell, pod=pod, fairing=fairing,
                   piston=paint(shade(METAL, 24), seams=0, sectors=0, soot=0, outline=-40),
                   ring=paint(METAL, seams=0, sectors=0, soot=0))


def loft(sections, place, materials, caps=(None, None)):
    m.solid("body", [[place(p) for p in ring] for ring in sections], materials, caps)


# Heat shield, trunk, capsule and nose
m.revolve("body", [(SHIELD, 0.0), (SHIELD + 0.03, 0.55), (SKIRT, R + 0.02)], "shield", 16)
m.revolve("body", [(SKIRT, R + 0.02), (SKIRT + 0.04, R + 0.02), (SKIRT + 0.04, R)], ["ring", "ring"], 16)
m.revolve("body", [(SKIRT + 0.04, R), (BAND, R)], "hull", 16)
m.revolve("body", CAPSULE, ["hull", "dark", "hull", "hull"], 16)
m.revolve("body", ogive(NECK, TIP, 0.58, steps=4), "hull", 16)
m.revolve("body", [(BAND - 0.02, R + 0.016), (BAND + 0.01, R + 0.016)], "dark", 16)

# Windows: the pilot's in the hatch, two small ones on the sides
Rocket.porthole(m, 0, 1.5, 0.17, CAPSULE)
Rocket.porthole(m, 90, 1.8, 0.09, CAPSULE)
Rocket.porthole(m, 270, 1.8, 0.09, CAPSULE)

# Thruster pods with a pair of landing engines under each, and the booster's folding legs below them
for a in LEGS:
    place = radial(a)
    loft([[(1.06, 1.0, -0.2), (1.28, 1.0, -0.15), (1.28, 1.0, 0.15), (1.06, 1.0, 0.2)],
          [(0.96, 1.46, -0.18), (1.13, 1.46, -0.135), (1.13, 1.46, 0.135), (0.96, 1.46, 0.18)],
          [(0.86, 1.86, -0.11), (0.92, 1.86, -0.06), (0.92, 1.86, 0.06), (0.86, 1.86, 0.11)]],
         place, ["pod", "pod", "pod", None], ("dark", "pod"))
    for side in (-1, 1):
        x, _, z = place((1.17, 0, 0.12 * side))
        m.nozzle(x, z, 1.0, 0.74, 0.04, 0.088, n=8)

    loft([[(0.97, 0.66, -0.26), (0.97, 0.66, 0.26), (0.97, 0.46, 0.26), (0.97, 0.46, -0.26)],
          [(1.6, 0.22, -0.07), (1.6, 0.22, 0.07), (1.6, 0.1, 0.07), (1.6, 0.1, -0.07)]], place, "leg", (None, "leg"))
    for side in (-1, 1):
        loft([[(0.97, 0.72, 0.21 * side), (0.97, 0.72, 0.28 * side), (0.97, 0.6, 0.28 * side), (0.97, 0.6, 0.21 * side)],
              [(1.6, 0.28, 0.03 * side), (1.6, 0.28, 0.08 * side), (1.6, 0.2, 0.08 * side), (1.6, 0.2, 0.03 * side)]],
             place, "dark", (None, "dark"))
        m.placed_box("body", (0.94, 0.44, 0.23 * side - 0.05), (1.05, 0.74, 0.23 * side + 0.05), "metal", place)
    foot = place((1.63, 0, 0))
    m.revolve("body", [(0.0, 0.16), (0.05, 0.18), (0.12, 0.09)], "metal", 8, (foot[0], foot[2]), ("metal", "metal"))
    top, end = (1.17, 0.98, 0), (1.56, 0.25, 0)
    stops = [0.0, 0.4, 0.72, 1.0]
    for (t0, t1), radius, material in zip(zip(stops, stops[1:]), (0.06, 0.047, 0.035), ("dark", "metal", "piston")):
        m.tube("body", place(add(top, mul(sub(end, top), t0))), place(add(top, mul(sub(end, top), t1))), radius,
               material, 6, (material, material))
    m.placed_box("body", (1.1, 0.9, -0.05), (1.24, 1.0, 0.05), "dark", place)

# Umbilical fairing, neck vent, landing lights and the beacon
m.placed_box("body", (0.97, SKIRT + 0.08, -0.09), (1.06, BAND - 0.04, 0.09), "fairing", radial(202.5))
m.placed_box("body", (0.54, NECK - 0.1, -0.08), (0.63, NECK + 0.06, 0.08), "dark", radial(180))
for a in (0, 90, 180, 270):
    m.placed_box("body", (0.98, SKIRT + 0.1, -0.07), (1.06, SKIRT + 0.22, 0.07), "dark", radial(a))
    m.lamp(azimuth_point(a, 1.075, SKIRT + 0.16), 0.08, "light")
m.tube("body", (0, TIP - 0.03, 0), (0, TIP + 0.06, 0), 0.025, "dark", 4)
m.lamp((0, TIP + 0.1, 0), 0.1)

m.materials = {name: painter if name in ("glass", "burn", "beacon", "light", "green") else Rocket._holed(m, painter)
               for name, painter in m.materials.items()}
m.finish()
