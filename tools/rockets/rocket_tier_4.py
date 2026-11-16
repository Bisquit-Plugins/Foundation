#!/usr/bin/env python3
"""The tier 4 rocket, after the Saturn V: a first stage on five bells with four engine fairings and fins, a
second stage, the stepped taper to the third stage, the spacecraft adapter, service and command module and the
escape tower. usage: tools/rockets/rocket_tier_4.py"""
from rocketkit import *
from modelkit import centroid, newell

r = Rocket("rocket_tier_4", 4, atlas=256)

PX = 1 / 16
AXES, DIAGONALS = (0, 90, 180, 270), (45, 135, 225, 315)

# Heights of the stack, on the texel grid so that rings and bands stay crisp.
BELL, BASE, SHIELD, THRUST = 10 * PX, 9 * PX, 11 * PX, 16 * PX
ROLL, INTERTANK, LOX, SKIRT1, STAGE1 = 25 * PX, 31 * PX, 38 * PX, 56 * PX, 61 * PX
STAGE2, AFT2, FWD2, TOP2 = 68 * PX, 72 * PX, 92 * PX, 95 * PX
STAGE3, AFT3, FWD3, UNIT = 104 * PX, 108 * PX, 120 * PX, 123 * PX
ADAPTER, SERVICE, BAND, CAPSULE, APEX, TIP = 125 * PX, 135 * PX, 141 * PX, 145 * PX, 9.55, 10.37
R1, R3, RS, RA = 1.0, 0.68, 0.6, 0.16
SEAT, MARK = 6.6, 5.21
ENGINE_RING, MOUTH, THROAT = 0.87, 0.36, 0.12
ENGINES = [(0.0, 0.0, 0.0)] + [(*azimuth_point(a, ENGINE_RING, 0)[::2], a) for a in DIAGONALS]
FAIRING_BASE, FAIRING_TOP, FAIRING_RADIUS = BASE, ROLL, 0.46


# Layers

def tint(y0, y1, amount):
    """A section whose white is a little off its neighbors'."""
    return lambda q, c: shade(c, amount) if y0 <= q.h < y1 else None


def ribs(y0, y1, depth=14):
    """Corrugated skin: every other texel column in shadow."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        column = q.x if q.s.strip is not None else int(q.arc(0) * q.s.density)
        return shade(c, -depth if column % 2 else depth // 3)
    return layer


def welds(y0, y1, pitch, amount=-16):
    """Horizontal seams every `pitch` texel rows from `y0` up."""
    def layer(q, c):
        if y0 <= q.h < y1 and int((q.h - y0) * q.s.density + 1e-6) % pitch == 0:
            return shade(c, amount)
        return None
    return layer


def staves(y0, y1, count, offset=0.0, amount=-16):
    """`count` vertical seams around the hull, the first at azimuth `offset`."""
    step = 360 / count

    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        off = (q.a - offset) % step
        return shade(c, amount) if math.radians(min(off, step - off)) * q.r * q.s.density < 0.5 else None
    return layer


def panel(azimuth, y0, y1, width, fill=None, line=-30):
    """An outlined rectangle: an access panel, a radiator, a plate."""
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


def rivets(y, spacing=3, amount=-34):
    """A dotted row at height `y`."""
    def layer(q, c):
        if int(q.h * q.s.density) != int(y * q.s.density + 1e-6):
            return None
        column = q.x if q.s.strip is not None else int(q.arc(0) * q.s.density)
        return shade(c, amount) if column % spacing == 0 else None
    return layer


def pinwheel(q, c):
    """Fins are black on their clockwise face."""
    return BLACK if q.a % 90 > 45 else None


STENCIL = ("##.#.###", "........", "#.###.#.")
PORT = (".mm.", "mddm", "mddm", ".mm.")
CHEVRON = ("...#...", "..###..", ".##.##.", "##...##")
CHEVRONS = (*CHEVRON, ".......", *CHEVRON, ".......", *CHEVRON)


def stencil(azimuth, y):
    """A block of stenciled service text, too small to read."""
    return stamp(STENCIL, azimuth, y, {"#": shade(DARK, 70)})


def chevrons(azimuth, y):
    """Three orange chevrons pointing up the stack."""
    return stamp(CHEVRONS, azimuth, y, {"#": ORANGE})


def port(azimuth, y):
    """A fill or vent port with a metal collar."""
    return stamp(PORT, azimuth, y, {"m": shade(METAL, -20), "d": BLACK})


def brushed(y0, y1):
    return lambda q, c: shade(c, (int(q.a * q.r * 0.9) * 37 % 9) - 4) if y0 <= q.h < y1 else None


# Geometry helpers

def sheet(group, material, point, nu, rows, size, inside):
    """A curved skin from `point(u, t)` (u across in `nu` steps, t down through the values in `rows`) as one
    painted strip of `size` blocks, facing away from the point `inside`."""
    def normal(u, t, fallback):
        e = 1e-3
        du = sub(point(min(1, u + e), t), point(max(0, u - e), t))
        dt = sub(point(u, min(1, t + e)), point(u, max(0, t - e)))
        n = cross(du, dt)
        if dot(n, n) < 1e-14:
            return fallback
        n = norm(n)
        return n if dot(n, sub(point(u, t), inside)) > 0 else mul(n, -1)

    polys, uvs, normals = [], [], []
    for i in range(nu):
        for t0, t1 in zip(rows, rows[1:]):
            corners = [(i / nu, t1), ((i + 1) / nu, t1), ((i + 1) / nu, t0), (i / nu, t0)]
            poly = [point(u, t) for u, t in corners]
            keep = [k for k in range(4) if math.dist(poly[k], poly[k - 1]) > 1e-6]
            corners, poly = [corners[k] for k in keep], [poly[k] for k in keep]
            if len(poly) < 3:
                continue
            flat = newell(poly)
            if dot(flat, sub(centroid(poly), inside)) < 0:
                corners, poly, flat = corners[::-1], poly[::-1], mul(flat, -1)
            polys.append(poly)
            uvs.append(corners)
            normals.append([normal(u, t, flat) for u, t in corners])
    s = r.surface(group, material, polys, strip=size, normals=normals)
    s.uvs, s.frame = uvs, point
    return s


def blister(azimuth, outline, width, material="blister"):
    """A box fairing standing off the hull: `outline` lists (distance from the axis, height)."""
    r.extrude("body", outline, width, radial(azimuth), material)


def teardrop(azimuth, y0, y1, radius, width, proud, material="blister", nose=0.5, tail=0.2):
    """A streamlined fairing on the hull between two heights: a half-round skin `width` wide standing `proud`
    of the hull, closing to a point over the top `nose` and the bottom `tail` of its length. `radius` is the
    hull's radius or a function of height."""
    place = radial(azimuth)
    hull = radius if callable(radius) else (lambda y: radius)

    def point(u, t):
        y = y1 + (y0 - y1) * t
        k = math.sqrt(max(0.0, min(1.0, t / nose, (1 - t) / tail)))
        theta = math.radians(-90 + 180 * u)
        return place((hull(y) - 0.03 + (proud + 0.03) * k * math.cos(theta), y, width / 2 * k * math.sin(theta)))
    rows = [0, nose * 0.3, nose, 1 - tail, 1 - tail * 0.3, 1]
    sheet("body", material, point, 4, rows, (width * 1.4, y1 - y0), place((hull(y0) - 0.3, (y0 + y1) / 2, 0)))


# Materials

def shield(s, x, y, rng):
    """The base heat shield seen from below: insulation panels, beams between the engines, a dark boot
    around each engine."""
    p = s.world(x, y)
    near = min(math.hypot(p[0] - ex, p[2] - ez) for ex, ez, _ in ENGINES)
    c = (116, 120, 128)
    if near < 0.22:
        c = BLACK
    elif near < 0.29:
        c = DARK
    elif abs(p[0]) < PX or abs(p[2]) < PX or abs(abs(p[0]) - abs(p[2])) < PX * 0.7:
        c = shade(DARK, 14)
    elif int((p[0] + 4) * 16) % 4 == 0 or int((p[2] + 4) * 16) % 4 == 0:
        c = shade(c, -22)
    c = mix(c, SOOT, 0.12 + 0.2 * rng.random())
    return shade(c, rng.randint(-4, 4))


def bell(s, x, y, rng):
    """An engine bell by height: a tube wall above the exhaust manifold, a banded extension below it."""
    p = s.world(x, y)
    h = p[1]
    if h < PX:
        return shade(METAL, rng.randint(-4, 4))
    if h > 0.33:
        c = (70, 72, 80) if x % 2 else (98, 100, 108)
        if int(h * 16) % 3 == 0:
            c = shade(METAL, -30)
    else:
        c = (58, 60, 66) if int(h * 16) % 2 == 0 else (84, 86, 94)
        c = mix(c, (150, 92, 58), max(0.0, 0.75 - h / 0.33) * 0.8)
    return shade(c, rng.randint(-4, 4))


def clamp(s, x, y, rng):
    """Warning stripes narrow enough for a small plate."""
    return shade(BLACK if y % 2 else (236, 178, 34), rng.randint(-4, 4))


def manifold(s, x, y, rng):
    return shade(mix(METAL, (150, 92, 58), 0.25) if x % 4 else DARK, rng.randint(-5, 5))


hull_layers = [
    tint(BASE, THRUST, -8), tint(INTERTANK, LOX, -7), tint(SKIRT1, STAGE1, -5), tint(STAGE1, STAGE2, -12),
    tint(STAGE2, TOP2, -3), tint(TOP2, STAGE3, -10), tint(ADAPTER, SERVICE, -6), tint(CAPSULE, APEX + 1, 4),

    *[stripe(a, 2 * math.pi * R1 / 8, BASE, ROLL, BLACK) for a in AXES],
    checker(ROLL, INTERTANK, sectors=16),
    *[stripe(a, 2 * math.pi * R1 / 8, SKIRT1, STAGE1, BLACK) for a in AXES],
    *[stripe(a, 2 * math.pi * R3 / 8, STAGE3 + PX, AFT3, BLACK) for a in AXES],
    band(UNIT, ADAPTER, DARK),
    band(SERVICE, BAND, STEEL), brushed(SERVICE, BAND),
    accent(BAND, CAPSULE),

    ribs(BASE, THRUST), ribs(INTERTANK, LOX), ribs(SKIRT1, STAGE1, 10), ribs(STAGE1 + PX, STAGE2),
    ribs(STAGE2 + PX, AFT2, 10), ribs(FWD2, TOP2, 10), ribs(TOP2 + PX, STAGE3, 9), ribs(STAGE3 + PX, AFT3, 10),
    ribs(FWD3, UNIT, 10),
    welds(THRUST, ROLL, 5), staves(THRUST, ROLL, 8, 22.5),
    welds(LOX, SKIRT1, 6), staves(LOX, SKIRT1, 8, 22.5),
    welds(AFT2, FWD2, 7), staves(AFT2, FWD2, 12, 15),
    welds(AFT3, FWD3, 4), staves(AFT3, FWD3, 6, 30),
    staves(ADAPTER + PX, SERVICE, 4, 45, -30), welds(ADAPTER + 6 * PX, ADAPTER + 7 * PX, 1, -12),
    *[panel(a, SERVICE + PX, BAND - PX, 0.36, WHITE) for a in AXES],
    staves(CAPSULE, APEX, 8, 22.5, -10),

    panel(0, LOX + 2 * PX, LOX + 7 * PX, 0.3), panel(180, LOX + 2 * PX, LOX + 7 * PX, 0.3),
    port(98, LOX + 0.5), port(278, LOX + 0.5), stencil(98, LOX + 0.22), stencil(278, LOX + 0.22),
    *[panel(a, TOP2 + 0.18, STAGE3 - 0.14, 0.26) for a in AXES], rivets(TOP2 + PX, 2), rivets(STAGE3 - 2 * PX, 2),
    *[chevrons(a, (LOX + SKIRT1) / 2) for a in DIAGONALS],
    *[panel(a, UNIT, ADAPTER - PX, 0.14, WHITE, -60) for a in range(30, 360, 60)],
    stencil(35, FWD3 - 0.25),
    panel(180, INTERTANK + PX, INTERTANK + 5 * PX, 0.3, shade(METAL, -10)),
    rivets(STAGE1 - 2 * PX), rivets(STAGE2 + PX), rivets(TOP2 - 2 * PX), rivets(STAGE3 + PX),
    welds(CAPSULE + 0.26, CAPSULE + 0.3, 1, -12),
    panel(0, CAPSULE + 0.08, CAPSULE + 0.36, 0.26, line=-50), panel(0, CAPSULE + 0.19, CAPSULE + 0.3, 0.12, DARK),
    panel(52, CAPSULE + 0.2, CAPSULE + 0.32, 0.1, DARK), panel(308, CAPSULE + 0.2, CAPSULE + 0.32, 0.1, DARK),

    numeral(4, 0, MARK, scale=3), numeral(4, 180, MARK, scale=3),
    emblem(90, MARK), emblem(270, MARK),
    door(0, AFT3 + 2 * PX, FWD3 - 2 * PX, 0.5),
    *([crate(305, 113.5 * PX), crate(158, 113.5 * PX)] if CARGO else []),
]

r.materials.update({
    "hull": paint(WHITE, *hull_layers, seams=0, sectors=0, soot=1.25),
    "joint": paint(shade(METAL, -40), seams=0, sectors=0, soot=0),
    "fairing": paint(WHITE, welds(FAIRING_BASE, 2, 4),
                     *[panel(a + 13, FAIRING_BASE + 0.3, FAIRING_BASE + 0.52, 0.15) for a in DIAGONALS],
                     seams=0, sectors=0, soot=1.25),
    "motor": paint(shade(WHITE, -10), band(STAGE1, STAGE1 + 0.14, DARK), band(TOP2, TOP2 + 0.2, DARK),
                   band(STAGE3, STAGE3 + 0.13, DARK), seams=0, sectors=0, soot=0),
    "fin": paint(WHITE, pinwheel, seams=0, sectors=0, soot=1.25),
    "blister": paint(shade(WHITE, -10), welds(0, 20, 4, -14), seams=0, sectors=0),
    "plain": paint(WHITE, seams=0, sectors=0, soot=0),
    "pod": paint(WHITE, band(STAGE3, STAGE3 + 0.14, DARK), welds(STAGE3 + 0.14, STAGE3 + 0.7, 3), seams=0, sectors=0, soot=0),
    "shield": shield,
    "clamp": clamp,
    "bell": bell,
    "manifold": manifold,
})


# The stack

profile, materials = [(BASE, R1)], []


def up(y, radius=None, material="hull"):
    profile.append((y, profile[-1][1] if radius is None else radius))
    materials.append(material)


def ring(y, proud=0.03, rows=1):
    """A structural ring `rows` texels high standing `proud` of the hull, from height `y` up."""
    inner = profile[-1][1]
    up(y)
    up(y, inner + proud, "joint")
    up(y + rows * PX, None, "joint")
    up(y + rows * PX, inner, "joint")


ring(BASE)
up(INTERTANK)
up(INTERTANK, R1 + 0.03)
up(LOX)
up(LOX, R1)
ring(STAGE1 - PX)
ring(STAGE2)
ring(TOP2 - PX)
up(TOP2)
up(STAGE3, R3)
ring(STAGE3)
ring(UNIT - PX, 0.02)
ring(ADAPTER - PX, 0.02)
up(ADAPTER)
up(SERVICE, RS)
ring(SERVICE, 0.02)
ring(CAPSULE - PX, 0.02)
up(CAPSULE)
up(APEX, RA)
r.body(profile, materials, caps=(None, "plain"))
r.face("body", "shield", [azimuth_point(22.5 * k, R1 - 0.005, SHIELD) for k in range(16)][::-1])
r.porthole(0, SEAT + 1.55, 0.15, profile)


# Engines

def bell_radius(y):
    return THROAT + (MOUTH - THROAT) * math.sqrt((BELL - y) / BELL)


def engine(x, z, inward):
    """An F-1: the bell with its exhaust manifold, the chamber going up through the heat shield, the turbopump
    with its exhaust duct on one side and two gimbal actuators toward azimuth `inward` + 180."""
    c = (x, z)
    r.revolve("body", [(y, bell_radius(y)) for y in (0.0, 0.1, 0.25, 0.33, 0.47, BELL)], "bell", 12, c)
    wrap_radius = bell_radius(0.29) + 0.045
    r.revolve("body", [(0.25, bell_radius(0.25)), (0.265, wrap_radius), (0.315, wrap_radius), (0.33, bell_radius(0.33))],
              "manifold", 12, c)
    r.revolve("body", [(BELL, THROAT), (BELL + 0.03, 0.15), (SHIELD + 0.02, 0.15)], "dark", 12, c)
    r.face("body", "dark", [azimuth_point(-30 * k, THROAT, BELL, c) for k in range(12)])
    r.face("burn", "burn", [azimuth_point(-30 * k, bell_radius(0.19) - 0.01, 0.19, c) for k in range(12)],
           right=(1, 0, 0), up=(0, 0, 1))
    r.flame(x, 0.0, z, MOUTH)

    pump = azimuth_point(inward + 90, 0.21, 0, c)
    r.revolve("body", [(0.46, 0.065), (SHIELD + 0.02, 0.065)], "metal", 6, (pump[0], pump[2]), caps=("metal", None))
    r.tube("body", azimuth_point(inward + 90, 0.19, 0.48, c), azimuth_point(inward + 90, wrap_radius - 0.02, 0.29, c),
           0.035, "dark", 5)
    for side in (-50, 50):
        r.tube("body", azimuth_point(inward + 180 + side, bell_radius(0.45) - 0.02, 0.45, c),
               azimuth_point(inward + 180 + side, 0.36, SHIELD + 0.02, c), 0.018, "metal", 4)


for x, z, a in ENGINES:
    engine(x, z, a)


# Engine fairings and fins

def fairing(azimuth):
    place = radial(azimuth)

    def point(u, t):
        theta = math.radians(-100 + 200 * u)
        distance, radius = 0.95 + (ENGINE_RING - 0.95) * t, FAIRING_RADIUS * t
        return place((distance + radius * math.cos(theta), FAIRING_TOP + (FAIRING_BASE - FAIRING_TOP) * t,
                      radius * math.sin(theta)))
    sheet("body", "fairing", point, 8, [0, 0.25, 0.5, 0.75, 1], (1.6, 1.1), place((0.6, 0.9, 0)))


for a in DIAGONALS:
    fairing(a)
for a in DIAGONALS:
    r.extrude("body", [(1.2, FAIRING_BASE), (1.44, FAIRING_BASE), (1.44, FAIRING_BASE + 0.3), (0.98, FAIRING_BASE + 0.9)],
              0.07, radial(a), "fin", "metal")
for a in AXES:
    r.placed_box("body", (R1 - 0.03, BASE - 0.04, -0.1), (R1 + 0.07, BASE + 0.2, 0.1), "metal", radial(a), {"+x": "clamp"})


# Tunnels, motors and pods along the stack

def tunnel(azimuth, y0, y1, radius, width=0.09, proud=0.06):
    blister(azimuth, [(radius - 0.04, y0), (radius + proud, y0 + 0.07), (radius + proud, y1 - 0.07), (radius - 0.04, y1)], width)


def cone_radius(y):
    return R1 + (R3 - R1) * (y - TOP2) / (STAGE3 - TOP2)


for a in (75, 255):
    tunnel(a, THRUST + 0.15, SKIRT1 + 0.15, R1, proud=0.075)
for a in (162, 342):
    tunnel(a, LOX + 0.1, SKIRT1 - 0.04, R1, 0.05, 0.04)
for k in range(8):
    teardrop(22.5 + 45 * k, STAGE1 + 0.07, STAGE2 - 0.03, R1, 0.14, 0.085, "motor", nose=0.6, tail=0.15)
for a in DIAGONALS:
    teardrop(a, STAGE2 + 0.03, STAGE2 + 0.95, R1, 0.2, 0.1, nose=0.55, tail=0.12)
    teardrop(a, TOP2 + 0.06, STAGE3 - 0.06, cone_radius, 0.13, 0.07, "motor", nose=0.3, tail=0.4)
tunnel(237, AFT2 - 0.1, TOP2 - 0.08, R1)
tunnel(202, AFT3, FWD3 + 0.1, R3, 0.08, 0.05)
for a in (90, 270):
    teardrop(a, STAGE3 + 0.02, STAGE3 + 0.62, R3, 0.28, 0.17, "pod", nose=0.5, tail=0.2)
    for side in (-1, 1):
        r.tube("body", radial(a)((R3 + 0.08, STAGE3 + 0.24, side * 0.08)), radial(a)((R3 + 0.1, STAGE3 + 0.24, side * 0.15)),
               0.025, "dark", 4)
for a in (128, 308):
    teardrop(a, STAGE3 + 0.06, STAGE3 + 0.36, R3, 0.11, 0.07, "motor", nose=0.6, tail=0.15)


# Service module

def quad(azimuth, y):
    """A reaction control quad: a housing with four thrusters in a cross."""
    place = radial(azimuth)
    r.placed_box("body", (RS - 0.03, y - 0.07, -0.06), (RS + 0.045, y + 0.07, 0.06), "metal", place)
    for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        r.tube("body", place((RS + 0.05, y + dy * 0.03, dz * 0.03)), place((RS + 0.08, y + dy * 0.12, dz * 0.12)),
               0.028, "dark", 4)


for a in AXES:
    radius = hull_at(profile, ADAPTER + 0.06)[0]
    r.placed_box("body", (radius - 0.03, ADAPTER + 0.03, -0.07), (radius + 0.025, ADAPTER + 0.09, 0.07), "metal", radial(a))
    r.placed_box("body", (R1 - 0.03, FWD2 - 0.02, -0.02), (R1 + 0.05, FWD2 + 0.08, 0.02), "metal", radial(a + 22.5))
for a in DIAGONALS:
    quad(a, (SERVICE + BAND) / 2 + 0.01)
r.placed_box("body", (RS - 0.16, BAND + 0.04, -0.08), (RS + 0.06, CAPSULE + 0.1, 0.08), "metal", radial(180))


# Escape tower and beacon

def tower(top):
    """The launch escape system: a lattice of four legs carrying the motor, its nozzle skirt, the orange
    collar and the canard nose."""
    foot, neck = APEX - 0.07, APEX + 0.36
    waist = (foot + neck) / 2

    def leg(a, y):
        return azimuth_point(a, 0.2 + (0.075 - 0.2) * (y - foot) / (neck - foot), y)
    for a in DIAGONALS:
        r.tube("body", leg(a, foot), leg(a, neck), 0.022, "dark", 4)
        r.tube("body", leg(a, waist), leg(a + 90, waist), 0.016, "dark", 4)
        r.tube("body", leg(a, foot + 0.03), leg(a + 90, waist), 0.014, "dark", 3)
        r.tube("body", leg(a, waist), leg(a + 90, neck - 0.03), 0.014, "dark", 3)
        r.tube("body", azimuth_point(a, 0.07, neck + 0.02), azimuth_point(a, 0.15, neck - 0.07), 0.03, "dark", 4)
    r.revolve("body", [(neck - 0.03, 0.1), (neck + 0.03, 0.085), (neck + 0.1, 0.085)], "dark", 8, caps=("dark", None))
    r.revolve("body", [(neck + 0.1, 0.085), (neck + 0.17, 0.085)], "accent", 8)
    r.revolve("body", [(neck + 0.17, 0.085), (top - 0.17, 0.085), (top - 0.15, 0.07), (top - 0.07, 0.045), (top, 0.02)],
              ["plain", "dark", "plain", "plain"], 8, caps=(None, "plain"))
    for a in (90, 270):
        r.extrude("body", [(0.05, top - 0.13), (0.13, top - 0.15), (0.13, top - 0.1), (0.05, top - 0.08)], 0.02,
                  radial(a), "dark")


tower(TIP)
r.beacon((0, TIP + 0.04, 0), 0.08)

r.finish(seat=(0, SEAT, 0), hitbox=(2.0, APEX))
