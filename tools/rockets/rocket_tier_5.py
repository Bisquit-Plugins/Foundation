#!/usr/bin/env python3
"""The tier 5 rocket: an orbiter riding the front of an orange external tank between two solid boosters.
usage: tools/rockets/rocket_tier_5.py"""
from rocketkit import *
from modelkit import centroid

r = Rocket("rocket_tier_5", 5)

PX = 1 / 16
TANK = (0.0, 0.6)
SRB_X, SRB_R = 1.2, 0.35
BELLY, ROOF = -0.36, -1.3
SEAT = (0, 4.7, -0.75)
MARK = 4.8
RCC = shade(DARK, 22)
TILE, TILE_LINE = (30, 31, 35), (52, 54, 60)
LINE = shade(WHITE, -62)
COVER = mix(WHITE, METAL, 0.55)


def tile(q):
    return TILE_LINE if int(q.h * 16) % 4 == 0 or q.x % 4 == 0 else TILE


def seg_dist(p, a, b):
    """Distance in the plane from `p` to the segment a-b."""
    ab, ap = (b[0] - a[0], b[1] - a[1]), (p[0] - a[0], p[1] - a[1])
    t = max(0.0, min(1.0, (ap[0] * ab[0] + ap[1] * ab[1]) / (ab[0] ** 2 + ab[1] ** 2)))
    return math.hypot(ap[0] - ab[0] * t, ap[1] - ab[1] * t)


def row(q, y):
    """Whether the texel lies in the one-texel row at height `y`."""
    return int(q.h * 16) == int(y * 16)


def girth(x):
    """Distance from the orbiter's centerline to `x` measured along its roof, over the two bevels."""
    flat, bevel = 0.28125, 0.4425
    a = abs(x)
    u = a if a <= flat else flat + (a - flat) * 1.328 if a <= bevel else flat + 0.2142 + (a - bevel) * 2.645
    return math.copysign(u, x)


def stamp_front(bitmap, x, y, colors, scale):
    """`stamp` wrapped over the orbiter's roof, centered at (x, y)."""
    rows, columns = len(bitmap), len(bitmap[0])

    def layer(q, c):
        if q.s.strip is not None or q.s.n[2] > -0.2:
            return None
        column = math.floor((x - girth(q.p[0])) * 16 / scale + columns / 2)
        line = math.floor((y - q.p[1]) * 16 / scale + rows / 2)
        if 0 <= line < rows and 0 <= column < columns:
            return colors.get(bitmap[line][column])
        return None
    return layer


def loft(sections, material, caps=(None, None), group="body"):
    start = len(r.surfaces)
    r.solid(group, sections, material, caps)
    return r.surfaces[start:]


# ---------------------------------------------------------------------------------------------- external tank

def tangent_ogive(base, length, radius, tip, steps):
    """Profile of a pointed ogive that leaves the cylinder without a corner, cut off at radius `tip`."""
    rho = (radius ** 2 + length ** 2) / (2 * radius)
    end = math.sqrt(rho ** 2 - (tip + rho - radius) ** 2)
    return [(base + end * k / steps, math.sqrt(rho ** 2 - (end * k / steps) ** 2) - (rho - radius)) for k in range(steps + 1)]


TANK_R = 0.8
DOME = [(0.85, 0.14), (0.9, 0.36), (1.0, 0.54), (1.1875, 0.69), (1.4, 0.775), (1.625, TANK_R)]
OGIVE = tangent_ogive(7.875, 2.5, TANK_R, 0.07, 9)
TANK_PROFILE = DOME + [(6.5, TANK_R), (6.5, 0.815), (7.75, 0.815), (7.75, TANK_R)] + OGIVE
PATCHES = ((170, 2.4, 2.7, 0.15), (232, 3.3, 3.5, 0.2), (118, 5.6, 5.9, 0.12), (250, 6.0, 6.2, 0.15), (200, 8.3, 8.5, 0.15),
           (60, 8.9, 9.1, 0.1), (300, 8.4, 8.7, 0.12), (20, 9.3, 9.5, 0.1))


def tank_skin(q, c):
    h = q.h
    if 6.5 <= h < 7.75 and q.r > 0.805:
        c = shade(c, -16 if q.x % 2 == 0 else -4)
        if row(q, 6.5) or row(q, 7.7):
            c = shade(c, -26)
        back = q.arc(205)
        if 6.875 <= h < 7.375 and abs(back) < 0.19 and (abs(back) > 0.125 or h < 6.9375 or h >= 7.3125):
            return shade(FOAM, -70)
        vent = (abs(q.arc(150)) * 16, abs(h - 7.25) * 16)
        if max(vent) < 2:
            return DARK if max(vent) < 1 else METAL
        if row(q, 7.25) and 0.19 < q.arc(150) < 0.32:
            return RED
        return c
    if h >= 7.875:
        c = shade(c, 7)
    elif h < 1.625:
        c = shade(c, -12)
    if any(y0 <= h < y1 and abs(q.arc(a)) < w for a, y0, y1, w in PATCHES):
        c = shade(c, 10)
    if int(h * 16) % 8 == 0:
        c = shade(c, -9)
    if row(q, 7.8125) or row(q, 1.625) or (1.9 < h < 6 and int(h * 16) % 18 == 0):
        c = shade(c, -28)
    if 9.6 < h < 9.9 and int(h * 16) % 2 == 0 and min(abs(q.arc(90)), abs(q.arc(270))) < 0.1:
        return shade(DARK, 10)
    back = q.arc(180)
    if (row(q, 6.25) and abs(back) < 0.45 and int((back + 2) * 16) % 4 != 3) or (row(q, 2.25) and 0.1 < back < 0.5 and int(back * 16) % 3 != 2):
        return shade(FOAM, -80)
    if 2.125 <= h < 2.25 and -0.3 < back < -0.18:
        return RED
    return c


r.materials["tank"] = paint(FOAM, tank_skin, numeral(5, 180, MARK, DARK, 3), seams=0, sectors=0, noise=7, soot=1.5)
r.body(TANK_PROFILE, "tank", center=TANK, caps=("tank", None))
top = OGIVE[-1][0]
r.revolve("body", [(top, 0.07), (top + 0.14, 0.035)], "metal", 8, TANK, caps=(None, "metal"))
r.revolve("body", [(0.79, 0.09), (0.86, 0.16)], "dark", 8, TANK, caps=("metal", None))
r.body([(1.875, TANK_R), (1.875, 0.818), (1.9375, 0.818), (1.9375, TANK_R)], "tank", center=TANK)
r.tube("body", (0, top + 0.1, TANK[1]), (0, top + 0.36, TANK[1]), 0.015, "dark", 4)
r.beacon((0, top + 0.41, TANK[1]))


def tank_point(azimuth, y, off=0.0):
    radius = hull_at(TANK_PROFILE[5:7] + OGIVE, y)[0] if y > 1.625 else hull_at(DOME, y)[0]
    return azimuth_point(azimuth, radius + off, y, TANK)


# ---------------------------------------------------------------------------------------------- boosters

def srb_paint(outer):
    joints = (2.75, 4.375, 6.125)

    def skin(q, c):
        h = q.h
        if h < 0.82:
            return shade(c, -10) if int(h * 16) % 3 == 0 else None
        if any(row(q, j) for j in joints) or row(q, 7.5):
            return shade(WHITE, -80)
        if any(row(q, j - PX) or row(q, j + PX) for j in joints):
            return shade(WHITE, -26)
        if any(row(q, j - 2 * PX) or row(q, j + 2 * PX) for j in joints) and q.x % 2 == 0:
            return shade(WHITE, -34)
        if any(row(q, j) for j in (2.0, 3.5625, 5.25, 6.875)):
            return shade(WHITE, -20)
        if h > 8.625:
            return shade(WHITE, -14)
        o, f = q.arc(outer), abs(q.arc(0))
        if 6.5 <= h < 6.8125 and abs(o) < 0.16 and (abs(o) > 0.1 or h < 6.5625 or h >= 6.75):
            return shade(WHITE, -58)
        if (row(q, 7.25) and abs(o) < 0.28 and int((o + 1) * 16) % 3 != 2) or (row(q, 5.625) and 0.08 < f < 0.3 and int(f * 16) % 3 != 2):
            return DARK
        if 2.0625 <= h < 2.625 and abs(o) < 0.07:
            return BLACK
        if (1.875 <= h < 2.0 and 0.14 <= o < 0.27) or (row(q, 7.375) and 0.1 < f < 0.2):
            return RED
        if 2.75 < h < 4.375 or 6.125 < h < 7.5:
            return shade(WHITE, -7)
        return None
    return paint(WHITE, skin, checker(0.875, 1.1875), accent(7.625, 7.875), emblem(outer, MARK),
                 seams=0, sectors=0)


def curtain(s, x, y, rng):
    return shade(DARK, (-14 if x % 3 == 0 else 0) + rng.randint(-4, 4) - (10 if y == 0 else 0))


r.materials["curtain"] = curtain
r.materials["srb+"] = srb_paint(270)
r.materials["srb-"] = srb_paint(90)


def booster(sign):
    center = (sign * SRB_X, TANK[1])
    mat = "srb+" if sign > 0 else "srb-"
    inboard = 90 if sign > 0 else 270
    profile = [(0.125, 0.48), (0.25, 0.48), (0.8125, 0.37), (0.8125, 0.395), (0.875, 0.395), (0.875, SRB_R),
               (7.875, SRB_R), (8.625, 0.17), (8.8, 0.115), (8.92, 0.05), (8.96, 0.0)]
    r.revolve("body", profile, [mat, mat, "metal", "metal", "metal"] + [mat] * 5, 12, center)
    r.tube("body", (center[0], 8.9, center[1]), (center[0], 9.08, center[1]), 0.012, "dark", 4)
    # Attach ring and the stiffener rings of the aft segment.
    r.revolve("body", [(1.5625, SRB_R), (1.5625, 0.4), (1.6875, 0.4), (1.6875, SRB_R)], "metal", 12, center)
    for y in (1.28, 1.42):
        r.revolve("body", [(y, SRB_R), (y, 0.375), (y + 0.04, 0.375), (y + 0.04, SRB_R)], "metal", 12, center)
    # Thermal curtain inside the skirt, the bell and the hold-down posts the stack stands on.
    r.revolve("body", [(0.3, 0.46), (0.42, 0.24)], "curtain", 12, center, inside=True)
    r.nozzle(center[0], center[1], 0.62, 0.0, 0.13, 0.31)
    r.revolve("body", [(0.09, 0.295), (0.09, 0.335), (0.14, 0.335), (0.14, 0.29)], "metal", 12, center)
    for a in (inboard - 40, inboard + 40):
        r.tube("body", azimuth_point(a, 0.44, 0.3, center), azimuth_point(a, 0.25, 0.2, center), 0.025, "metal", 4)
    for a in (45, 135, 225, 315):
        r.placed_box("body", (0.38, 0.0, -0.06), (0.5, 0.2, 0.06), "dark", radial(a, center), {"+x": "hazard"})
    # Systems tunnel down the front.
    r.placed_box("body", (0.32, 0.9, -0.035), (0.385, 7.55, 0.035), "metal", radial(0, center))
    # Separation motors on the frustum and the skirt, on the side that pushes away from the tank.
    for a in (-18, 18):
        for y, rad in ((8.05, 0.31), (8.2, 0.275)):
            r.placed_box("body", (rad - 0.02, y, -0.03), (rad + 0.035, y + 0.07, 0.03), "dark", radial(inboard - sign * 55 + a, center))
    for a in (-14, 14):
        r.placed_box("body", (0.4, 0.42, -0.035), (0.47, 0.56, 0.035), "dark", radial(inboard + sign * 125 + a, center))
    # Struts to the tank: a V at the aft ring on the front and the back, and the forward fitting.
    for side in (1, -1):
        a_srb = (inboard - sign * 45 * side) % 360
        a_tank = (270 if sign > 0 else 90) + sign * 27 * side
        for y0, y1 in ((1.66, 1.85), (1.59, 1.4)):
            r.tube("body", azimuth_point(a_srb, 0.38, y0, center), azimuth_point(a_tank, TANK_R - 0.02, y1, TANK), 0.028, "dark", 5)
    r.tube("body", (sign * 0.76, 7.15, TANK[1]), (sign * 0.9, 7.15, TANK[1]), 0.07, "dark", 6)


booster(1)
booster(-1)

# ---------------------------------------------------------------------------------------------- orbiter

def hull_ring(y, hw, zt, zb, ft):
    """One section of the fuselage: flat belly toward the tank, upright sides and a roof rounded by two bevels."""
    d = zb - zt
    half = [(hw - 0.11 * hw, zb), (hw, zb - 0.1 * d), (hw, zt + 0.43 * d), (ft + (hw - ft) * 0.6, zt + 0.15 * d), (ft, zt)]
    return [(x, y, z) for x, z in [(-half[0][0], zb)] + half + [(-x, z) for x, z in half[:0:-1]]]


STATIONS = [(1.0, 0.55, ROOF, BELLY, 0.28125), (6.125, 0.55, ROOF, BELLY, 0.28125), (6.5625, 0.5, -1.07, -0.37, 0.28125),
            (6.8, 0.43, -1.0, -0.385, 0.22), (6.98, 0.34, -0.93, -0.42, 0.16), (7.1, 0.23, -0.85, -0.47, 0.1),
            (7.18, 0.11, -0.76, -0.54, 0.045)]
ENGINES = ((0.0, -1.02), (0.27, -0.6), (-0.27, -0.6))
BAY = (2.3125, 5.6875)


def orbiter_skin(q, c):
    x, y, z = q.p
    n = q.s.n
    panes = getattr(q.s, "panes", None)
    if panes is not None:
        for x0, y0, x1, y1 in panes:
            if x0 <= q.x < x1 and y0 <= q.y < y1:
                return shade(COVER, -8 if q.y == y0 else 0) if CARGO else (0, 0, 0, 0)
        return shade(BLACK, 6 if q.y == 0 else 0)
    if y > 6.98:
        return RCC
    roof = n[2] < -0.2
    if y < 1.125:
        return tile(q)
    if not roof and z > (-0.6 if y < 6.2 else -0.6 - (y - 6.2) * 0.9):
        return tile(q)
    if y > 6.8 or (y > 6.5625 and not roof):
        return tile(q)
    if y > 6.5625:
        return DARK if int(y * 16) % 3 == 1 and q.x % 3 == 1 else None
    overhead = n[2] < -0.9 and not CARGO
    if overhead and 5.84 < y < 5.97 and 0.06 < abs(x) < 0.2:
        return (0, 0, 0, 0)
    if overhead and 5.78 < y < 6.03 and abs(x) < 0.26:
        return shade(BLACK, 8)
    yi = int(y * 16)
    if roof:
        if BAY[0] <= y <= BAY[1]:
            if any(row(q, v) for v in (BAY[0], 3.15, 4.0, 4.85, BAY[1])):
                return LINE
            if abs(x) < PX / 2:
                return LINE if yi % 4 else DARK
            return shade(c, -6) if (y > 3.15) != (4.0 < y < 4.85) else c
        return shade(c, -9)
    if abs(n[0]) > 0.9:
        zi = int((z + 0.9) * 16)
        if row(q, BAY[0]) or row(q, BAY[1]):
            return LINE
        if zi == 0 and BAY[0] <= y <= BAY[1]:
            return LINE if yi % 4 else DARK
        if x > 0 and 0 <= zi <= 4 and 92 <= yi <= 96:
            if zi in (0, 4) or yi in (92, 96):
                return shade(WHITE, -80)
            if (zi, yi) == (2, 95):
                return DARK
            if (zi, yi) == (3, 93):
                return ORANGE
        if zi in (2, 3) and yi in (56, 57, 60, 61):
            return shade(WHITE, -70)
        if yi == 84 and zi in (1, 2, 4):
            return DARK
        if x > 0 and yi == 90 and zi in (1, 2):
            return RED
        if 6.6 < y < 6.75 and yi % 2 == 0:
            return None
        return shade(c, -9) if y < BAY[0] or y > BAY[1] else c
    return c


placard = [stamp_front(CRATE, 0, 5.90625, {"b": BLACK, "y": YELLOW, ".": WHITE}, 1)] if CARGO else []
r.materials["orbiter"] = paint(WHITE, orbiter_skin, stamp_front(GLYPHS["5"], 0, MARK, {"#": DARK}, 3), *placard,
                               seams=0, sectors=0, soot=0, outline=0)
r.materials["tiles"] = paint(BLACK, lambda q, c: tile(q), seams=0, sectors=0, soot=0, outline=0)
r.materials["rcc"] = flat(RCC)


def base_plate(q, c):
    x, _, z = q.p
    d = min(math.hypot(x - ex, z - ez) for ex, ez in ENGINES)
    if d < 0.24:
        return shade(METAL, -50) if d > 0.19 else SOOT
    return shade(c, -12) if q.x % 4 == 0 or q.y % 4 == 0 else None


r.materials["base"] = paint(DARK, base_plate, seams=0, sectors=0, soot=0)
skin = loft([hull_ring(*s) for s in STATIONS], "orbiter", caps=("base", "rcc"))
for i in (3, 4, 5, 6, 7):
    s = skin[10 + i]
    s.panes = [(1, 2, 4, s.h - 2), (5, 2, s.w - 1, s.h - 2)] if i == 5 else [(1, 2, s.w - 1, s.h - 2)]
    if CARGO:
        continue
    middle = centroid(s.polys[0])
    r.face("glass", "glass", [sub(add(middle, mul(sub(p, middle), 0.86)), mul(s.n, 0.03)) for p in s.polys[0]])
if not CARGO:
    r.face("glass", "glass", [(-0.25, 5.8, ROOF + 0.03), (0.25, 5.8, ROOF + 0.03), (0.25, 6.02, ROOF + 0.03), (-0.25, 6.02, ROOF + 0.03)])


def wing_skin(q, c):
    x, y = abs(q.p[0]), q.p[1]
    if min(seg_dist((x, y), (0.49, 5.3), (0.9, 3.3)), seg_dist((x, y), (0.9, 3.3), (1.5, 2.05))) < 0.1:
        return RCC
    hinge = 1.2 + (x - 0.49) * 0.4 + 0.3
    if abs(y - hinge) < PX / 2:
        return LINE
    if y < hinge:
        return LINE if abs(x - 1.0) < PX / 2 else shade(c, -10)
    if abs(y - hinge - PX) < PX / 2 and int(x * 16) % 2 == 0:
        return shade(c, -24)
    if abs(x - 0.9) < PX / 2 or (x < 0.9 and (row(q, 2.5) or row(q, 3.4))):
        return shade(c, -18)
    if 1.0 <= x < 1.25 and 2.25 <= y < 2.5 and not (1.0625 <= x < 1.1875 and 2.3125 <= y < 2.4375):
        return shade(c, -24)
    if 1.3125 <= x < 1.4375 and 1.9375 <= y < 2.0:
        return RED
    return shade(c, -8) if x < 0.9 else None


r.materials["wing"] = paint(WHITE, wing_skin, seams=0, sectors=0, soot=0, outline=0)


def wing(sign):
    x0, x1, x2 = 0.49, 0.9, 1.5

    def trail(x): return 1.2 + (x - x0) * 0.4
    def top(x, y): return (sign * x, y, BELLY - 0.17 + (x - x0) / (x2 - x0) * 0.1)
    def low(x, y): return (sign * x, y, BELLY)
    middle = (sign * 0.9, 2.6, BELLY - 0.06)
    for piece in ([(x0, 5.3), (x1, 3.3), (x1, trail(x1)), (x0, trail(x0))], [(x1, 3.3), (x2, 2.05), (x2, trail(x2)), (x1, trail(x1))]):
        r.face("body", "wing", [top(*p) for p in piece], middle)
        r.face("body", "tiles", [low(*p) for p in piece], middle)
    for a, b, material in (((x0, 5.3), (x1, 3.3), "rcc"), ((x1, 3.3), (x2, 2.05), "rcc"), ((x2, 2.05), (x2, trail(x2)), "rcc"),
                           ((x2, trail(x2)), (x0, trail(x0)), "dark")):
        r.face("body", material, [top(*a), top(*b), low(*b), low(*a)], middle)


wing(1)
wing(-1)


def tail_skin(q, c):
    d, y = -q.p[2], q.p[1]
    if seg_dist((d, y), (1.27, 2.75), (2.25, 1.62)) < 0.1:
        return RCC
    t = (d - 1.27) / 0.98
    trail, lead = 1.15 - 0.2 * t, 2.75 - 1.13 * t
    hinge = trail + (lead - trail) * 0.38
    if d > 2.19:
        return DARK
    if row(q, 2.0) and 1.4 < d < 1.75 and int(d * 16) % 3 != 2:
        return DARK
    if 2.125 <= y < 2.25 and 1.4 < d < 1.47:
        return RED
    if abs(y - hinge) < PX / 2:
        return LINE
    if y < hinge:
        return LINE if abs(d - 1.78) < PX / 2 else shade(c, -10)
    return None


r.materials["tail"] = paint(WHITE, tail_skin, seams=0, sectors=0, soot=0, outline=0)
r.solid("body", [[(x, y, -1.27) for x, y in ((0.07, 2.75), (-0.07, 2.75), (-0.07, 1.15), (0.07, 1.15))],
                 [(x, y, -2.25) for x, y in ((0.03, 1.62), (-0.03, 1.62), (-0.03, 0.95), (0.03, 0.95))]],
        ["rcc", "tail", "dark", "tail"], caps=(None, "dark"))


def pod_skin(q, c):
    x, y, z = q.p
    if y > 2.3:
        return tile(q)
    if 1.125 < y < 1.4375 and (abs(x) > 0.5 or z < -1.37):
        return METAL if int(y * 16) % 3 == 1 and q.x % 3 == 1 else BLACK
    return LINE if row(q, 1.0625) or row(q, 1.625) else None


r.materials["pod"] = paint(WHITE, pod_skin, seams=0, sectors=0, soot=0, outline=0)


def pod(sign):
    cx, cz = sign * 0.385, -1.2

    def ring8(y, k, dz=0.0):
        pts = [(0.19, 0.09), (0.09, 0.2), (-0.09, 0.2), (-0.19, 0.09), (-0.19, -0.09), (-0.09, -0.2), (0.09, -0.2), (0.19, -0.09)]
        return [(cx + px * k, y, cz + dz + pz * k) for px, pz in pts]
    loft([ring8(0.94, 0.72), ring8(1.06, 1), ring8(1.62, 1), ring8(2.05, 0.8, 0.03), ring8(2.4, 0.46, 0.07),
          ring8(2.62, 0.12, 0.1)], "pod", caps=("dark", "pod"))
    r.revolve("body", [(0.7, 0.115), (0.8, 0.09), (0.95, 0.045)], "nozzle", 8, (cx, cz), caps=(None, "dark"))


pod(1)
pod(-1)

# Main engines: a powerhead dome on the base plate and a bell each.
for x, z in ENGINES:
    r.revolve("body", [(0.9, 0.09), (0.96, 0.15), (1.03, 0.17)], "dark", 8, (x, z))
    r.nozzle(x, z, 0.95, 0.38, 0.07, 0.215)
    r.revolve("body", [(0.79, 0.13), (0.81, 0.16), (0.85, 0.16), (0.87, 0.115)], "metal", 8, (x, z))
    for side in (-1, 1):
        r.tube("body", (x + side * 0.15, 1.02, z - 0.08), (x + side * 0.12, 0.83, z - 0.02), 0.015, "metal", 4)
r.box("body", (-0.45, 0.62, -0.445), (0.45, 1.03, -0.365), "dark", {"+z": "tiles"})

# ---------------------------------------------------------------------------------------------- attachment and plumbing

# Forward bipod and the aft attach struts with their crossbeam.
for sign in (1, -1):
    r.tube("body", tank_point(sign * -22, 5.75, -0.02), (0, 5.98, BELLY + 0.02), 0.025, "dark", 5)
    r.tube("body", tank_point(sign * -26, 1.35, -0.02), (sign * 0.35, 1.62, BELLY + 0.02), 0.03, "dark", 5)
    r.tube("body", tank_point(sign * -26, 1.8, -0.02), (sign * 0.35, 1.66, BELLY + 0.02), 0.03, "dark", 5)
    r.box("body", (sign * 0.3 - 0.09, 1.76, BELLY - 0.02), (sign * 0.3 + 0.09, 1.98, BELLY + 0.07), "dark")
r.tube("body", (-0.42, 1.5, -0.2), (0.42, 1.5, -0.2), 0.03, "dark", 5)

# Oxygen feed line down the tank into the orbiter, with brackets, and the short hydrogen line on the other side.
FEED = 52
r.tube("body", tank_point(FEED, 6.42, 0.06), tank_point(FEED, 2.0, 0.06), 0.05, "metal", 6)
r.placed_box("body", (0.78, 6.34, -0.085), (0.93, 6.47, 0.085), "dark", radial(FEED, TANK))
r.tube("body", tank_point(FEED, 2.0, 0.06), (-0.3, 1.87, BELLY + 0.05), 0.05, "metal", 6)
for y in (2.4, 3.4, 4.4, 5.4):
    r.placed_box("body", (0.78, y, -0.075), (0.9, y + 0.07, 0.075), "dark", radial(FEED, TANK))
r.tube("body", tank_point(-40, 1.45, -0.03), (0.3, 1.87, BELLY + 0.05), 0.05, "metal", 6)

# Cable tray up the other side and the pressurization line that follows the nose to the tip.
TRAY = -52
r.materials["tray"] = flat(mix(FOAM, DARK, 0.65))
r.placed_box("body", (0.78, 1.7, -0.04), (0.84, 7.95, 0.04), "tray", radial(TRAY, TANK))
line = [(1.7, TANK_R)] + [p for p in OGIVE if p[0] > 7.9]
for (y0, r0), (y1, r1) in zip(line, line[1:]):
    r.tube("body", azimuth_point(TRAY - 9, r0 + 0.02, y0, TANK), azimuth_point(TRAY - 9, r1 + 0.02, y1, TANK), 0.02, "metal", 4)

# A second line with its brackets up the back of the tank.
BACK = 132
r.tube("body", tank_point(BACK, 1.75, 0.02), tank_point(BACK, 7.82, 0.02), 0.022, "metal", 4)
for y in (2.2, 3.3, 4.4, 5.5, 6.6, 7.7):
    r.placed_box("body", (0.78, y, -0.05), (0.855, y + 0.06, 0.05), "dark", radial(BACK, TANK))

r.finish(seat=SEAT, hitbox=(2.2, 10.5))
print(sum(len(s.polys) for s in r.surfaces), "faces")
