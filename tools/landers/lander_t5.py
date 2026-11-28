#!/usr/bin/env python3
"""Mars lander after the tier 5 orbiter: the rocket's orbiter laid flat, setting down belly first on four legs,
braked by descent engines in its tile belly placed around its centre of mass.

The orbiter is built in the rocket's own frame (long axis y, nose up, belly toward +z) with the tier 5 script's
shapes and paint, and every surface is carried into the lander frame as it is made: nose to -z, belly down,
length scaled to lander size. Painters still see rocket coordinates. Legs, descent engines and lights are built
directly in the lander frame."""
from landerkit import *

from modelkit import centroid, dot
from rocketkit import GLYPHS, RED, SOOT

# Rocket frame to lander frame: width A, length B, height C; the belly lies at height H.
A, B, C, H = 0.9, 0.55, 1.0, 0.47
BELLY = -0.36
YC = 3.78
PX = 1 / 16
RCC = shade(DARK, 22)
TILE, TILE_LINE = (30, 31, 35), (52, 54, 60)
LINE = shade(WHITE, -62)


def T(p):
    x, y, z = p
    return (-A * x, H - C * (z - BELLY), -B * (y - YC))


def T_inv(p):
    x, y, z = p
    return (-x / A, YC - z / B, BELLY - (y - H) / C)


def to_lander_normal(n):
    return norm((-n[0] / A, -n[2] / C, -n[1] / B))


def to_rocket_normal(n):
    return norm((-A * n[0], -B * n[2], -C * n[1]))


def to_lander_dir(d):
    return norm((-A * d[0], -C * d[2], -B * d[1]))


class Shuttle(Lander):
    """While `rocket` is set, geometry given in the rocket frame lands in the lander frame, and flat faces keep
    reporting rocket points and normals to their painters."""
    rocket = False

    def surface(self, group, material, polys, **kw):
        if not self.rocket:
            return super().surface(group, material, polys, **kw)
        if kw.get("normals"):
            kw["normals"] = [[to_lander_normal(n) for n in ns] for ns in kw["normals"]]
        for key in ("right", "up"):
            if kw.get(key) is not None:
                kw[key] = to_lander_dir(kw[key])
        s = super().surface(group, material, [[T(p) for p in poly] for poly in polys], **kw)
        s.rocket_polys = polys
        if s.strip is None:
            n, right, up, u0, t1, plane, d = s.n, s.right, s.up, s.u0, s.t1, s.plane, s.density
            s.world = lambda x, y: T_inv(add(add(mul(right, u0 + (x + 0.5) / d), mul(up, t1 - (y + 0.5) / d)), mul(n, plane)))
            s.n = to_rocket_normal(n)
        return s


m = Shuttle("lander_t5", "Belly Lander")
m.rocket = True


def tile(q):
    return TILE_LINE if q.x % 4 == 0 or q.y % 4 == 0 else TILE


def row(q, y):
    """Whether the texel lies in the one-texel row at rocket height `y`."""
    return abs(q.h - y) * 16 * B < 0.5


def seg_dist(p, a, b):
    ab, ap = (b[0] - a[0], b[1] - a[1]), (p[0] - a[0], p[1] - a[1])
    t = max(0.0, min(1.0, (ap[0] * ab[0] + ap[1] * ab[1]) / (ab[0] ** 2 + ab[1] ** 2)))
    return math.hypot(ap[0] - ab[0] * t, ap[1] - ab[1] * t)


def girth(x):
    flat, bevel = 0.28125, 0.4425
    a = abs(x)
    u = a if a <= flat else flat + (a - flat) * 1.328 if a <= bevel else flat + 0.2142 + (a - bevel) * 2.645
    return math.copysign(u, x)


def stamp_roof(bitmap, x, y, colors, scale):
    """A bitmap wrapped over the roof, centered at rocket (x, y), `scale` lander texels per character."""
    rows, columns = len(bitmap), len(bitmap[0])

    def layer(q, c):
        if q.s.strip is not None or q.s.n[2] > -0.2:
            return None
        column = math.floor((x - girth(q.p[0])) * 16 * A / scale + columns / 2)
        line = math.floor((y - q.p[1]) * 16 * B / scale + rows / 2)
        if 0 <= line < rows and 0 <= column < columns:
            return colors.get(bitmap[line][column])
        return None
    return layer


def loft(sections, material, caps=(None, None)):
    start = len(m.surfaces)
    m.solid("body", sections, material, caps)
    return m.surfaces[start:]


# ---------------------------------------------------------------------------------------------- orbiter, as in rocket_tier_5.py

def hull_ring(y, hw, zt, zb, ft):
    """One section of the fuselage: flat belly, upright sides and a roof rounded by two bevels."""
    d = zb - zt
    half = [(hw - 0.11 * hw, zb), (hw, zb - 0.1 * d), (hw, zt + 0.43 * d), (ft + (hw - ft) * 0.6, zt + 0.15 * d), (ft, zt)]
    return [(x, y, z) for x, z in [(-half[0][0], zb)] + half + [(-x, z) for x, z in half[:0:-1]]]


ROOF = -1.3
MARK = 4.8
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
                return (0, 0, 0, 0)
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
        return DARK if q.x % 3 == 1 and q.y % 3 == 1 else None
    overhead = n[2] < -0.9
    if overhead and 5.84 < y < 5.97 and 0.06 < abs(x) < 0.2:
        return (0, 0, 0, 0)
    if overhead and 5.78 < y < 6.03 and abs(x) < 0.26:
        return shade(BLACK, 8)
    yi = int(y * 16)
    li = int(y * 16 * B)
    if roof:
        if BAY[0] <= y <= BAY[1]:
            if any(row(q, v) for v in (BAY[0], 3.15, 4.0, 4.85, BAY[1])):
                return LINE
            if abs(x) * 16 * A < 0.5:
                return LINE if li % 4 else DARK
            return shade(c, -6) if (y > 3.15) != (4.0 < y < 4.85) else c
        return shade(c, -9)
    if abs(n[0]) > 0.9:
        zi = int((z + 0.9) * 16)
        if row(q, BAY[0]) or row(q, BAY[1]):
            return LINE
        if zi == 0 and BAY[0] <= y <= BAY[1]:
            return LINE if li % 4 else DARK
        if x > 0 and 0 <= zi <= 4 and 92 <= yi <= 96:
            if zi in (0, 4) or row(q, 5.75) or row(q, 6.0625):
                return shade(WHITE, -80)
            if zi == 2 and yi == 95:
                return DARK
            if zi == 3 and yi == 93:
                return ORANGE
        if zi in (2, 3) and yi in (56, 57, 60, 61):
            return shade(WHITE, -70)
        if yi == 84 and zi in (1, 2, 4):
            return DARK
        if x > 0 and yi == 90 and zi in (1, 2):
            return RED
        if 6.6 < y < 6.75 and li % 2 == 0:
            return None
        return shade(c, -9) if y < BAY[0] or y > BAY[1] else c
    return c


m.materials["orbiter"] = paint(WHITE, orbiter_skin, stamp_roof(GLYPHS["5"], 0, MARK, {"#": DARK}, 2),
                               seams=0, sectors=0, soot=0, outline=0)
m.materials["tiles"] = paint(BLACK, lambda q, c: tile(q), seams=0, sectors=0, soot=0, outline=0)
m.materials["rcc"] = flat(RCC)


def base_plate(q, c):
    x, _, z = q.p
    d = min(math.hypot(x - ex, z - ez) for ex, ez in ENGINES)
    if d < 0.24:
        return shade(METAL, -50) if d > 0.19 else SOOT
    return shade(c, -12) if q.x % 4 == 0 or q.y % 4 == 0 else None


m.materials["base"] = paint(DARK, base_plate, seams=0, sectors=0, soot=0)
skin = loft([hull_ring(*s) for s in STATIONS], "orbiter", caps=("base", "rcc"))
for i in (3, 4, 5, 6, 7):
    s = skin[10 + i]
    s.panes = [(1, 1, s.w // 2 - 1, s.h - 1), (s.w // 2, 1, s.w - 1, s.h - 1)] if i == 5 else [(1, 1, s.w - 1, s.h - 1)]
    middle = centroid(s.rocket_polys[0])
    m.face("glass", "glass", [sub(p, mul(s.n, 0.03)) for p in s.rocket_polys[0]])
m.face("glass", "glass", [(-0.25, 5.8, ROOF + 0.03), (0.25, 5.8, ROOF + 0.03), (0.25, 6.02, ROOF + 0.03), (-0.25, 6.02, ROOF + 0.03)])


def wing_skin(q, c):
    x, y = abs(q.p[0]), q.p[1]
    if min(seg_dist((x, y), (0.49, 5.3), (0.9, 3.3)), seg_dist((x, y), (0.9, 3.3), (1.5, 2.05))) < 0.1:
        return RCC
    hinge = 1.2 + (x - 0.49) * 0.4 + 0.3
    if row(q, hinge):
        return LINE
    if y < hinge:
        return LINE if abs(x - 1.0) * 16 * A < 0.5 else shade(c, -10)
    if row(q, hinge + PX) and int(x * 16 * A) % 2 == 0:
        return shade(c, -24)
    if abs(x - 0.9) * 16 * A < 0.5 or (x < 0.9 and (row(q, 2.5) or row(q, 3.4))):
        return shade(c, -18)
    if 1.0 <= x < 1.25 and 2.25 <= y < 2.5 and not (1.0625 <= x < 1.1875 and 2.3125 <= y < 2.4375):
        return shade(c, -24)
    if 1.3125 <= x < 1.4375 and 1.9375 <= y < 2.0:
        return RED
    return shade(c, -8) if x < 0.9 else None


m.materials["wing"] = paint(WHITE, wing_skin, seams=0, sectors=0, soot=0, outline=0)


def wing(sign):
    x0, x1, x2 = 0.49, 0.9, 1.5

    def trail(x): return 1.2 + (x - x0) * 0.4
    def top(x, y): return (sign * x, y, BELLY - 0.17 + (x - x0) / (x2 - x0) * 0.1)
    def low(x, y): return (sign * x, y, BELLY)
    middle = (sign * 0.9, 2.6, BELLY - 0.06)
    for piece in ([(x0, 5.3), (x1, 3.3), (x1, trail(x1)), (x0, trail(x0))], [(x1, 3.3), (x2, 2.05), (x2, trail(x2)), (x1, trail(x1))]):
        m.face("body", "wing", [top(*p) for p in piece], middle)
        m.face("body", "tiles", [low(*p) for p in piece], middle)
    for a, b, material in (((x0, 5.3), (x1, 3.3), "rcc"), ((x1, 3.3), (x2, 2.05), "rcc"), ((x2, 2.05), (x2, trail(x2)), "rcc"),
                           ((x2, trail(x2)), (x0, trail(x0)), "dark")):
        m.face("body", material, [top(*a), top(*b), low(*b), low(*a)], middle)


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
    if row(q, hinge):
        return LINE
    if y < hinge:
        return LINE if abs(d - 1.78) * 16 < 0.5 else shade(c, -10)
    return None


m.materials["tail"] = paint(WHITE, tail_skin, seams=0, sectors=0, soot=0, outline=0)
m.solid("body", [[(x, y, -1.27) for x, y in ((0.07, 2.75), (-0.07, 2.75), (-0.07, 1.15), (0.07, 1.15))],
                 [(x, y, -2.25) for x, y in ((0.03, 1.62), (-0.03, 1.62), (-0.03, 0.95), (0.03, 0.95))]],
        ["rcc", "tail", "dark", "tail"], caps=(None, "dark"))


def pod_skin(q, c):
    x, y, z = q.p
    if y > 2.3:
        return tile(q)
    if 1.125 < y < 1.4375 and (abs(x) > 0.5 or z < -1.37):
        return METAL if q.y % 3 == 1 and q.x % 3 == 1 else BLACK
    return LINE if row(q, 1.0625) or row(q, 1.625) else None


m.materials["pod"] = paint(WHITE, pod_skin, seams=0, sectors=0, soot=0, outline=0)


def pod(sign):
    cx, cz = sign * 0.385, -1.2

    def ring8(y, k, dz=0.0):
        pts = [(0.19, 0.09), (0.09, 0.2), (-0.09, 0.2), (-0.19, 0.09), (-0.19, -0.09), (-0.09, -0.2), (0.09, -0.2), (0.19, -0.09)]
        return [(cx + px * k, y, cz + dz + pz * k) for px, pz in pts]
    loft([ring8(0.94, 0.72), ring8(1.06, 1), ring8(1.62, 1), ring8(2.05, 0.8, 0.03), ring8(2.4, 0.46, 0.07),
          ring8(2.62, 0.12, 0.1)], "pod", caps=("dark", "pod"))
    m.revolve("body", [(0.7, 0.115), (0.8, 0.09), (0.95, 0.045)], "nozzle", 8, (cx, cz), caps=(None, "dark"))


pod(1)
pod(-1)

# Main engines, as the rocket's but cold: powerhead dome, bell, gimbal ring and actuators.
for x, z in ENGINES:
    m.revolve("body", [(0.9, 0.09), (0.96, 0.15), (1.03, 0.17)], "dark", 8, (x, z))
    bell = [(0.38 + 0.57 * (1 - t), 0.07 + 0.145 * math.sqrt(t)) for t in (1.0, 0.55, 0.2, 0.0)]
    m.revolve("body", bell, "nozzle", 12, (x, z))
    m.face("body", "dark", [azimuth_point(-360 * k / 12, 0.07, 0.95, (x, z)) for k in range(12)])
    m.revolve("body", [(0.79, 0.13), (0.81, 0.16), (0.85, 0.16), (0.87, 0.115)], "metal", 8, (x, z))
    for side in (-1, 1):
        m.tube("body", (x + side * 0.15, 1.02, z - 0.08), (x + side * 0.12, 0.83, z - 0.02), 0.015, "metal", 4)
m.box("body", (-0.45, 0.62, -0.445), (0.45, 1.03, -0.365), "dark", {"+z": "tiles"})

m.rocket = False

# The cockpit behind the windows: a dark cabin with a console under the windscreen, so the glass shows a room
# instead of the far side of the hull.
(gx0, gy0, gz0), (gx1, gy1, gz1) = m.bounds(["glass"])
CABIN = ((gx0 + 0.16, H + 0.08, gz0 + 0.16), (gx1 - 0.16, gy0 + 0.3, gz1 + 0.25))
m.box("body", CABIN[0], CABIN[1], "cabin")
m.box("body", (CABIN[0][0] + 0.04, H + 0.08, CABIN[0][2] + 0.02), (CABIN[1][0] - 0.04, gy0 + 0.05, CABIN[0][2] + 0.16), "dark", {"+y": "console"})
m.materials["cabin"] = flat((46, 48, 54), (34, 35, 40), 3)
m.materials["console"] = lambda s, x, y, rng: (90, 200, 230) if (x // 2 + y) % 3 == 0 else shade((40, 42, 46), rng.randint(-3, 3))

# ---------------------------------------------------------------------------------------------- centre of mass

def area_centroid(surfaces):
    """Area-weighted centroid of the polygons, a stand-in for the mass of an evenly built shell."""
    total, acc = 0.0, (0.0, 0.0, 0.0)
    for s in surfaces:
        for poly in s.polys:
            twice = (0.0, 0.0, 0.0)
            for p, q in zip(poly, poly[1:] + poly[:1]):
                twice = add(twice, cross(p, q))
            a = math.sqrt(dot(twice, twice)) / 2
            total += a
            acc = add(acc, mul(centroid(poly), a))
    return mul(acc, 1 / total)


COM = area_centroid([s for s in m.surfaces if s.group == "body"])
CX, CZ = 0.0, COM[2]

# ---------------------------------------------------------------------------------------------- landing gear

m.materials["pad"] = paint(DARK, hazard(-1, 0.06, 2), seams=0, sectors=0, soot=0)


def gear(sx, hip, foot, brace):
    """A telescoping leg from a belly hip to a footpad, with a brace from further in and the opened tile door."""
    hx, hz = hip
    fx, fz = foot
    top, knee = (sx * hx, H, hz), (sx * (hx + (fx - hx) * 0.55), H * 0.45, hz + (fz - hz) * 0.55)
    m.tube("body", top, knee, 0.05, "metal", 8, caps=("dark", "dark"))
    m.tube("body", knee, (sx * fx, 0.1, fz), 0.032, "steel", 8)
    m.revolve("body", [(H * 0.45 - 0.04, 0.062), (H * 0.45 + 0.03, 0.062)], "dark", 8, (knee[0], knee[2]), caps=("dark", "dark"))
    m.tube("body", (sx * brace[0], H, brace[1]), add(knee, (0, 0.06, 0)), 0.024, "dark", 6)
    m.revolve("body", [(0.0, 0.15), (0.03, 0.16), (0.07, 0.12), (0.11, 0.05)], ["pad", "dark", "dark"], 10, (sx * fx, fz),
              caps=("dark", "dark"))
    m.tube("body", (sx * fx, 0.1, fz), (sx * fx, 0.14, fz), 0.04, "dark", 6)
    door_x = sx * (hx + 0.1)
    m.box("body", (min(door_x, door_x + sx * 0.02), H - 0.24, hz - 0.11), (max(door_x, door_x + sx * 0.02), H, hz + 0.11),
          "tiles", {"-x" if sx > 0 else "+x": "metal"})


# The footprint is centred on the centre of mass: nose legs on the fuselage, main legs under the wings.
LEG = 0.72
for sx in (-1, 1):
    gear(sx, (0.27, CZ - LEG), (0.6, CZ - LEG - 0.22), (0.08, CZ - LEG + 0.2))
    gear(sx, (0.86, CZ + LEG), (1.18, CZ + LEG + 0.22), (0.55, CZ + LEG - 0.1))

# ---------------------------------------------------------------------------------------------- descent engines

THRUSTERS = []


def descent(x, z, mouth, top):
    """A descent engine sunk in the belly, firing straight down, in a dark recess ring."""
    m.revolve("body", [(H - 0.004, mouth + 0.06), (H - 0.004, mouth + 0.02)], "metal", 12, (x, z))
    m.revolve("body", [(H - 0.002, mouth + 0.085), (H - 0.002, mouth + 0.06)], "dark", 12, (x, z))
    m.nozzle(x, z, top, H - 0.1, mouth * 0.45, mouth, 12)
    THRUSTERS.append((x, z, mouth ** 2))


# A pair fore and a larger pair aft of the centre of mass, their moments balanced by thrust (mouth area) times
# distance, and a pair in the wing roots level with it.
FORE, FORE_MOUTH, AFT_MOUTH = 1.05, 0.1, 0.12
AFT = FORE * (FORE_MOUTH / AFT_MOUTH) ** 2
for sx in (-1, 1):
    descent(sx * 0.22, CZ - FORE, FORE_MOUTH, H + 0.12)
    descent(sx * 0.22, CZ + AFT, AFT_MOUTH, H + 0.12)
    descent(sx * 0.68, CZ, 0.09, H + 0.07)
weight = sum(t[2] for t in THRUSTERS)
THRUST = (sum(t[0] * t[2] for t in THRUSTERS) / weight, sum(t[1] * t[2] for t in THRUSTERS) / weight)

# Landing lights in the belly.
m.box("lights", (-0.05, H - 0.012, -1.38), (0.05, H - 0.002, -1.3), "light")
m.box("lights", (-0.05, H - 0.012, CZ + 0.3), (0.05, H - 0.002, CZ + 0.38), "light")

m.finish()
print(f"centre of mass x {COM[0]:.3f} z {COM[2]:.3f} (y {COM[1]:.3f}); thrust centroid x {THRUST[0]:.3f} z {THRUST[1]:.3f}")
print("seat", (0.0, 0.75, -0.9))
