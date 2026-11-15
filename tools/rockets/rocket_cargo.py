#!/usr/bin/env python3
"""The unmanned cargo rocket: a slender single-engine launcher standing on four fins that end in landing struts,
with a hammerhead payload fairing on top. usage: tools/rockets/rocket_cargo.py

Heights are laid out in texels (PX) so the markings land on whole rows. The numeral and the emblems share the
fairing, which is 56 texels around and leaves room for nothing else at their height, so the cargo hatch is on
the slim body, where a player's hands reach it. The slim body is too narrow for the marks: they need 50 texels
of its 38. Their upper rows lie on the first step of the ogive, which is cut to be six texel rows on the same
56 columns and narrows by less than a texel over the numeral's width, so the glyphs stay whole.
"""
from rocketkit import *
from modelkit import centroid

r = Rocket("rocket_cargo", "cargo", atlas=256)

PX = 1 / 16
BODY, SKIRT, FAIRING = 38 / (2 * math.pi * 16), 0.395, 0.55
EXIT, PLATE, ENGINE, CHECKER = 0.03, 6 * PX, 9 * PX, 14 * PX
HATCH, HATCH_TOP, HATCH_WIDTH = 16 * PX, 27 * PX, 8 * PX
BAND, ADAPTER, BAY, SHOULDER = 29 * PX, 33 * PX, 35 * PX, 44 * PX
NOSE, SLOPE = 1.1, 0.367
TIP = SHOULDER + 1.05
MARK = 43 * PX
SIDES = (90 + 180 / 56, 270 - 180 / 56)
QUARTERS = (45, 135, 225, 315)
HINGE = math.degrees(HATCH_WIDTH / 2 / BODY)
YELLOW = (236, 178, 34)
PRINT = mix(WHITE, DARK, 0.7)

STENCIL = ("###.##.", ".......", "##.####")
WARNING = (".r.", "rrr")
SOCKET = ("ddd", "dmd", "ddd")

RHO = (FAIRING ** 2 + NOSE ** 2) / (2 * FAIRING)


def ogive_radius(y):
    """Radius of the fairing's tangent ogive at height `y`."""
    return math.sqrt(RHO * RHO - (y - SHOULDER) ** 2) - (RHO - FAIRING)


# Paint layers

def between(y0, y1, *layers):
    """Layers that apply only between two heights."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        for each in layers:
            c = each(q, c) or c
        return c
    return layer


def tone(delta):
    return lambda q, c: shade(c, delta)


def near(q, spans):
    """Whether the texel is within one of the (azimuth, blocks to either side) spans."""
    return any(abs(q.arc(a)) < reach for a, reach in spans)


def rivets(y, clear=(), delta=-26):
    """A row of rivets one texel high from `y` up, left out within the `clear` spans."""
    return lambda q, c: shade(c, delta) if y <= q.h < y + PX and not q.x % 2 and not near(q, clear) else None


def weld(y, clear=(), delta=-18):
    """A seam around the hull one texel high from `y` up."""
    return lambda q, c: shade(c, delta) if y <= q.h < y + PX and not near(q, clear) else None


def columns(*azimuths, delta=-18):
    """Panel joints running up the hull."""
    return lambda q, c: shade(c, delta) if any(abs(q.arc(a)) * q.s.density < 0.5 for a in azimuths) else None


def panel(azimuth, y0, y1, width, line=-30, fill=-5):
    """An access panel `width` blocks wide: an outline with the sheet inside a little off the hull's color."""
    def layer(q, c):
        d = q.s.density
        across, half = abs(q.arc(azimuth)) * d, width / 2 * d
        if not y0 <= q.h < y1 or across > half:
            return None
        rim = across > half - 1 or (q.h - y0) * d < 1 or (y1 - q.h) * d <= 1
        return shade(c, line if rim else fill)
    return layer


def louver(azimuth, y0, y1, width):
    """A vent `width` blocks wide: dark slats in a frame."""
    def layer(q, c):
        d = q.s.density
        across, half = abs(q.arc(azimuth)) * d, width / 2 * d
        if not y0 <= q.h < y1 or across > half:
            return None
        rim = across > half - 1 or (q.h - y0) * d < 1 or (y1 - q.h) * d <= 1
        return shade(METAL, -30) if rim else BLACK if int((q.h - y0) * d) % 2 else shade(METAL, -10)
    return layer


def hazard_frame(azimuth, y0, y1, width):
    """A one texel border of yellow and black dashes around the hatch between `y0` and `y1`."""
    def layer(q, c):
        d = q.s.density
        across, half = q.arc(azimuth) * d, width / 2 * d
        if not y0 - PX <= q.h < y1 + PX or abs(across) > half + 1:
            return None
        if abs(across) <= half and y0 <= q.h < y1:
            return None
        return YELLOW if (math.floor(across) + math.floor(q.h * d)) // 2 % 2 else BLACK
    return layer


def split(azimuth, y0, y1):
    """The line where the fairing halves meet between two heights: the texel column that holds `azimuth`."""
    def layer(q, c):
        if not y0 <= q.h < y1 or q.s.strip is None:
            return None
        return shade(c, -60) if q.x == int((azimuth - 180) % 360 / 360 * q.s.w) else None
    return layer


def edge(a, b, width, color):
    """A strip `width` blocks wide along the line between two (distance from the axis, height) points of a fin."""
    (r0, h0), (r1, h1) = a, b
    length = math.hypot(r1 - r0, h1 - h0)

    def layer(q, c):
        return color if abs((q.r - r0) * (h1 - h0) - (q.h - h0) * (r1 - r0)) / length < width else None
    return layer


def scorch(q, c):
    """Heat discoloration creeping up from the engine."""
    if q.h > ENGINE + 0.05:
        return None
    return mix(c, (150, 92, 58), 0.3 * max(0.0, 1 - (q.h - PLATE) / 0.12))


def skirt_plates(q, c):
    """The engine section's skin: stiffeners every other texel and a bolt row under the joint."""
    if q.s.strip is None:
        return None
    if PLATE + 0.06 < q.h < ENGINE - PX:
        c = shade(c, 10 if q.x % 2 else -8)
    if ENGINE - PX <= q.h and q.x % 2 == 0:
        c = shade(c, 30)
    return c


FIN = [(0.3, PLATE + 0.012), (0.74, 0.13), (0.74, 0.4), (0.3, 0.915)]

r.materials["hull"] = paint(
    shade(WHITE, -5),
    between(CHECKER, BAND,
            between(CHECKER + 7 * PX, BAND, tone(4)),
            weld(CHECKER + 7 * PX, ((0, 6 * PX),), -14),
            columns(67.5, 112.5, 247.5, 292.5, delta=-14),
            rivets(CHECKER, ((0, 6 * PX),)), rivets(BAND - PX, ((0, 6 * PX),)),
            louver(90, CHECKER + 2 * PX, CHECKER + 7 * PX, 4 * PX), stamp(STENCIL, 112.5, CHECKER + 11 * PX, {"#": PRINT}),
            panel(270, CHECKER + 8 * PX, CHECKER + 13 * PX, 4 * PX, fill=-10), stamp(WARNING, 270, CHECKER + 5 * PX, {"r": RED}),
            stamp(SOCKET, 157.5, CHECKER + 3.5 * PX, {"d": DARK, "m": METAL}),
            panel(0, HATCH, HATCH_TOP, HATCH_WIDTH, line=0, fill=6),
            door(0, HATCH, HATCH_TOP, HATCH_WIDTH, mix(DARK, WHITE, 0.35)),
            hazard_frame(0, HATCH, HATCH_TOP, HATCH_WIDTH)),
    checker(ENGINE, CHECKER + 0.01),
    band(BAND, ADAPTER, ORANGE), between(BAND, BAND + PX, tone(-18)),
    seams=0, sectors=0, soot=1.0,
)
r.materials["fairing"] = paint(
    shade(WHITE, 4),
    lambda q, c: shade(c, -6) if 90 < q.a < 270 else None,
    rivets(BAY, ((0, 7 * PX), (180, 7 * PX))),
    weld(SHOULDER + 0.52, delta=-22),
    between(SHOULDER + 0.52 + PX, TIP, tone(-4), columns(0, 45, 135, 180, 225, 315)),
    *[split(a, BAY, SHOULDER + SLOPE) for a in SIDES],
    numeral("cargo", 0, MARK), numeral("cargo", 180, MARK),
    *[emblem(a, MARK - PX / 2) for a in SIDES],
    seams=0, sectors=0,
)
r.materials["skirt"] = paint(DARK, skirt_plates, scorch, seams=0, sectors=0, soot=0)
r.materials["fin"] = paint(
    WHITE,
    lambda q, c: shade(c, -18) if int(q.r * 16) == 7 else None,
    beyond(0.64, ORANGE), edge(FIN[3], FIN[2], 0.05, DARK),
    seams=0, sectors=0,
)
r.materials["shield"] = paint(
    DARK,
    lambda q, c: shade(c, 34) if min(abs(q.arc(45 * k)) for k in range(8)) * q.s.density < 0.5 else None,
    lambda q, c: SOOT if q.r < 0.14 else METAL if q.r > 0.25 else None,
    seams=0, sectors=0, soot=0, outline=0,
)


def raceway(s, x, y, rng):
    """A cable cover with a clamp every half block."""
    edge = x == 0 or x == s.w - 1
    return shade(DARK if y % 8 == 3 else shade(METAL, -22) if edge else METAL, rng.randint(-4, 4))


def bell(s, x, y, rng):
    """The engine bell by height: cooling tubes down to the manifold, a banded extension below it and a lip."""
    h = s.world(x, y)[1]
    if h < EXIT + 0.02:
        c = METAL
    elif h > MANIFOLD:
        c = (66, 68, 76) if x % 2 else (96, 98, 106)
    else:
        c = mix((60, 62, 68) if int(h * 32) % 2 else (86, 88, 96), (150, 92, 58), 0.2 + 0.5 * (MANIFOLD - h) / MANIFOLD)
    return shade(c, rng.randint(-4, 4))


r.materials["bell"] = bell
r.materials["manifold"] = lambda s, x, y, rng: shade(mix(METAL, (150, 92, 58), 0.3) if x % 4 else DARK, rng.randint(-5, 5))
r.materials["raceway"] = raceway
r.materials["rail"] = lambda s, x, y, rng: shade(METAL, -44 + rng.randint(-4, 4))


# Geometry helpers

def ring(y0, y1, inner, outer, material, n=16, center=(0.0, 0.0)):
    """A raised band around a hull of radius `inner`."""
    r.revolve("body", [(y0, inner), (y0, outer), (y1, outer), (y1, inner)], material, n, center)


def round_off(strips):
    """Gives revolved strips the normals of the true ogive, so light falls over the nose without bands."""
    for s in strips:
        s.normals = [[norm(add(mul(sub(azimuth_point(180 + 360 * u, 1, 0), (0, 0, 0)), ogive_radius(p[1]) + RHO - FAIRING),
                               (0, p[1] - SHOULDER, 0))) for p, (u, t) in zip(poly, corners)]
                     for poly, corners in zip(s.polys, s.uvs)]


def wedge(outline, azimuth, root, tip, material):
    """A fin plate that thins from half-thickness `root` at its innermost point to `tip` at its outermost."""
    place = radial(azimuth)
    x0, x1 = min(x for x, _ in outline), max(x for x, _ in outline)
    front = [place((x, y, -root - (tip - root) * (x - x0) / (x1 - x0))) for x, y in outline]
    back = [place((x, y, root + (tip - root) * (x - x0) / (x1 - x0))) for x, y in outline]
    center = centroid(front + back)
    for points in (front, back, *([front[i], front[i - 1], back[i - 1], back[i]] for i in range(len(outline)))):
        r.face("body", material, points, center)


def part(azimuth, lo, hi, material, group="body"):
    """A box on the hull at `azimuth`: x is the distance from the axis, y the height and z runs along the hull.
    The side toward the axis is left open."""
    place = radial(azimuth)
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    middle = place(mul(add(lo, hi), 0.5))
    quads = (
        ((x1,) * 4, (y0, y1, y1, y0), (z0, z0, z1, z1)),
        ((x0, x0, x1, x1), (y1,) * 4, (z0, z1, z1, z0)),
        ((x0, x0, x1, x1), (y0,) * 4, (z0, z1, z1, z0)),
        ((x0, x0, x1, x1), (y0, y1, y1, y0), (z0,) * 4),
        ((x0, x0, x1, x1), (y0, y1, y1, y0), (z1,) * 4),
    )
    for xs, ys, zs in quads:
        r.face(group, material, [place(p) for p in zip(xs, ys, zs)], middle)


# The stack, from the thrust plate up to the tip of the fairing.
nose = [(SHOULDER + y, ogive_radius(SHOULDER + y)) for y in (0, SLOPE, 0.52, 0.66, 0.78, 0.88)]
cap = [nose[-1]] + [(SHOULDER + y, ogive_radius(SHOULDER + y)) for y in (0.96, 1.01)] + [(TIP, 0.055)]
r.body([(PLATE, 0.29), (PLATE + 0.05, SKIRT), (ENGINE, SKIRT)], "skirt", caps=("shield", None))
r.body([(ENGINE, BODY), (ADAPTER, BODY)])
r.body([(ADAPTER, BODY), (BAY, FAIRING)], "dark")
r.body([(BAY, FAIRING), (SHOULDER, FAIRING)], "fairing")
round_off(r.body(nose, "fairing"))
round_off(r.body(cap[:-1], "dark"))
r.body(cap[-2:], "dark", caps=(None, "dark"))
ring(cap[0][0] - 0.02, cap[0][0] + 0.01, cap[0][1] - 0.04, cap[0][1] + 0.022, "metal")
ring(ENGINE - 0.02, ENGINE + 0.015, BODY - 0.02, SKIRT + 0.015, "metal")
ring(ADAPTER - 0.03, ADAPTER + 0.02, BODY - 0.02, BODY + 0.03, "metal")
r.body([(BAY - PX, FAIRING - 0.1), (BAY - PX, FAIRING + 0.015), (BAY, FAIRING + 0.015), (BAY, FAIRING - 0.02)], ["dark", "metal", "dark"])
for k in range(8):
    r.extrude("body", [(BODY - 0.02, ADAPTER + 0.02), (BODY + 0.025, ADAPTER + 0.02), (FAIRING - 0.03, BAY - PX + 0.01),
                       (FAIRING - 0.08, BAY - PX + 0.01)], 0.03, radial(22.5 + 45 * k), "metal")

# The engine: a chamber and bell hung under the thrust plate, with its manifold, gimbal struts, pump exhaust,
# feed line and two pressure bottles.
THROAT, MANIFOLD, MOUTH = PLATE - 0.075, 0.13, 0.235


def bell_radius(y):
    return 0.055 + (MOUTH - 0.055) * math.sqrt((THROAT - y) / (THROAT - EXIT))


r.revolve("body", [(y, bell_radius(y)) for y in (EXIT, 0.065, MANIFOLD, 0.2, 0.26, THROAT)], "bell", 12)
r.face("body", "dark", [azimuth_point(-30 * k, 0.055, THROAT) for k in range(12)])
r.face("burn", "burn", [azimuth_point(-30 * k, bell_radius(0.11) - 0.01, 0.11) for k in range(12)], right=(1, 0, 0), up=(0, 0, 1))
r.flame(0, EXIT, 0, MOUTH)
r.revolve("body", [(THROAT, 0.055), (THROAT + 0.015, 0.09), (PLATE + 0.01, 0.09)], "metal", 8)
ring(MANIFOLD, MANIFOLD + 0.03, bell_radius(MANIFOLD + 0.03) - 0.02, bell_radius(MANIFOLD) + 0.03, "manifold", 12)
for a in (0, 90, 180, 270):
    r.tube("body", azimuth_point(a, 0.26, PLATE + 0.01), azimuth_point(a, bell_radius(MANIFOLD) + 0.015, MANIFOLD + 0.025), 0.013, "metal", 4)
r.tube("body", azimuth_point(157.5, 0.16, PLATE + 0.01), azimuth_point(157.5, 0.25, 0.17), 0.03, "dark", 6, caps=(None, "black"))
r.tube("body", azimuth_point(337.5, 0.2, PLATE + 0.01), azimuth_point(337.5, bell_radius(MANIFOLD) + 0.015, MANIFOLD + 0.02), 0.018, "metal", 5)
for a in (67.5, 247.5):
    x, _, z = azimuth_point(a, 0.19, 0)
    r.revolve("body", [(PLATE - 0.11 + 0.06 * (1 - math.cos(t)), 0.06 * math.sin(t)) for t in (0, 0.8, 1.57, 2.2, 2.7)],
              "metal", 6, (x, z))

# Fins, each ending in a landing strut: housing, piston and pad.
for a in QUARTERS:
    wedge(FIN, a, 0.05, 0.025, "fin")
    x, _, z = azimuth_point(a, 0.74, 0)
    r.revolve("body", [(0.0, 0.055), (0.03, 0.055), (0.03, 0.022), (0.13, 0.022), (0.13, 0.045), (0.4, 0.045), (0.46, 0.012)],
              ["dark", "dark", "metal", "dark", "dark", "dark"], 6, (x, z), caps=("dark", None))
for a in (0, 90, 180, 270):
    part(a, (SKIRT - 0.02, PLATE + 0.06, -0.05), (SKIRT + 0.035, ENGINE - 0.03, 0.05), "metal")

# Along the body: the cable raceway and a pressure line up the back, a drain stub and thruster blocks on the band.
part(180, (BODY - 0.02, ENGINE + 0.05, -0.035), (BODY + 0.04, ADAPTER - 0.04, 0.035), "raceway")
r.tube("body", azimuth_point(202.5, BODY + 0.012, ENGINE + 0.05), azimuth_point(202.5, BODY + 0.012, ADAPTER - 0.02), 0.012, "dark", 4)
r.tube("body", radial(270)((BODY - 0.02, CHECKER + 10.5 * PX, 0)), radial(270)((BODY + 0.045, CHECKER + 10.5 * PX, 0)), 0.04,
       "metal", 6, caps=(None, "black"))
for a in (90, 270):
    part(a, (BODY - 0.02, BAND + 0.07, -0.045), (BODY + 0.04, BAND + 0.15, 0.045), "dark")
    for z in (-0.07, 0.07):
        r.tube("body", radial(a)((BODY + 0.02, BAND + 0.11, z * 0.5)), radial(a)((BODY + 0.02, BAND + 0.11, z)), 0.014, "metal", 4,
               caps=("metal", "metal"))

# The cargo hatch: hinges on its left edge and a lamp under a hood above it.
for y in (HATCH + 2 * PX, HATCH_TOP - 4 * PX):
    part(-HINGE * 4.5 / 4, (BODY - 0.02, y, -0.031), (BODY + 0.035, y + 2 * PX, 0.031), "metal")
part(0, (BODY - 0.02, BAND + 0.5 * PX, -0.05), (BODY + 0.035, BAND + 1.7 * PX, 0.05), "light", "lights")
part(0, (BODY - 0.02, BAND + 1.5 * PX, -0.065), (BODY + 0.055, BAND + 2 * PX, 0.065), "dark")

# On the fairing: the separation rail over the nose and latches across the split line.
rail = [(radius + 0.014, y) for y, radius in nose[1:]]
for a in SIDES:
    r.extrude("body", rail + [(nose[-1][1] - 0.05, nose[-1][0]), (nose[1][1] - 0.05, nose[1][0])], 0.045, radial(a), "rail")
for a in SIDES:
    for y in (BAY + 0.5 * PX, SHOULDER + SLOPE + PX, nose[3][0] + 0.03):
        reach = FAIRING if y < SHOULDER else hull_at(nose, y)[0]
        part(a, (reach - 0.06, y, -0.04), (reach + 0.025, y + PX, 0.04), "metal")
r.beacon((0, TIP + 0.05, 0))

r.finish(seat=None, hitbox=(0.9, TIP))
