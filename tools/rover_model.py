#!/usr/bin/env python3
"""Generates the Mars rover: models/obj/mars_rover.obj and textures/model/mars_rover.png.

The model is in entity space: one unit is one block, the ground is y 0, the front is -z and the right is +x.
VehicleRenderer draws the groups: `body` as is, `glass` translucent, `lights` at full brightness, and `wheel`,
`fork` and `dish` around their own origin, once per wheel or on the mast. The `item_*` groups place those parts
for the item model, which hides the local ones.

The texture is painted per face at 16 texels per block, so every face keeps the world's pixel size.
usage: tools/rover_model.py
"""
import json
import math
import os
import random
import struct
import zlib

D = 16
ATLAS = 512
ROOT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/foundation")

WHEEL_R, WHEEL_W, WHEEL_Y, WHEEL_X = 0.8, 0.62, 0.8, 2.0
WHEEL_Z = (-2.4, 0.0, 2.4)
DISH_AT = (-0.95, 5.0, -1.0)


def add(a, b): return tuple(x + y for x, y in zip(a, b))
def sub(a, b): return tuple(x - y for x, y in zip(a, b))
def mul(a, s): return tuple(x * s for x in a)
def dot(a, b): return sum(x * y for x, y in zip(a, b))
def cross(a, b): return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
def norm(a):
    length = math.sqrt(dot(a, a)) or 1.0
    return mul(a, 1 / length)


def newell(points):
    n = [0.0, 0.0, 0.0]
    for i, p in enumerate(points):
        q = points[(i + 1) % len(points)]
        n[0] += (p[1] - q[1]) * (p[2] + q[2])
        n[1] += (p[2] - q[2]) * (p[0] + q[0])
        n[2] += (p[0] - q[0]) * (p[1] + q[1])
    return norm(tuple(n))


def centroid(points): return mul(tuple(map(sum, zip(*points))), 1 / len(points))


def rot_x(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c)


def rot_y(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c)


def rot_z(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2])


class Surface:
    """Polygons sharing one texture rectangle, mapped by planar projection or, for strips, by an explicit u."""

    def __init__(self, group, material, polys, right=None, up=None, strip=None, normals=None):
        self.group, self.material, self.polys = group, material, polys
        self.normals = normals
        self.strip = strip
        if strip is None:
            n = newell(polys[0])
            if right is None:
                up = norm((0, 0, -1) if abs(n[1]) > 0.9 else sub((0, 1, 0), mul(n, n[1])))
                right = cross(up, n)
            self.right, self.up, self.n = right, up, n
            us = [dot(p, right) for poly in polys for p in poly]
            ts = [dot(p, up) for poly in polys for p in poly]
            self.u0, self.t1 = min(us), max(ts)
            self.plane = dot(polys[0][0], n)
            self.w = max(1, math.ceil((max(us) - self.u0) * D - 1e-6))
            self.h = max(1, math.ceil((self.t1 - min(ts)) * D - 1e-6))
        else:
            length, width = strip
            self.w, self.h = max(1, math.ceil(length * D - 1e-6)), max(1, math.ceil(width * D - 1e-6))

    def texel(self, p, uv=None):
        if self.strip is not None:
            return uv[0] * self.w, uv[1] * self.h
        return (dot(p, self.right) - self.u0) * D, (self.t1 - dot(p, self.up)) * D

    def world(self, x, y):
        if self.strip is not None:
            return None
        u, t = self.u0 + (x + 0.5) / D, self.t1 - (y + 0.5) / D
        return add(add(mul(self.right, u), mul(self.up, t)), mul(self.n, self.plane))


surfaces = []


def face(group, material, points, center=None, **kw):
    """One convex polygon; with a center inside the solid it is turned to face outward."""
    if center is not None and dot(newell(points), sub(centroid(points), center)) < 0:
        points = points[::-1]
    surfaces.append(Surface(group, material, [points], **kw))


def solid(group, sections, materials, caps=(None, None)):
    """Loft between equal-length point rings: one face per edge, with optional end caps."""
    center = centroid([p for ring in sections for p in ring])
    for a, b in zip(sections, sections[1:]):
        for i in range(len(a)):
            j = (i + 1) % len(a)
            material = materials[i] if isinstance(materials, (list, tuple)) else materials
            if material:
                face(group, material, [a[i], a[j], b[j], b[i]], center)
    for ring, material in zip((sections[0], sections[-1]), caps):
        if material:
            face(group, material, list(ring), center)


def box(group, lo, hi, material, sides=None):
    """Axis-aligned box; `sides` maps "+x", "-y"... to materials that differ from `material`."""
    sides = sides or {}
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    c = mul(add(lo, hi), 0.5)
    quads = {
        "+x": [(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)],
        "-x": [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)],
        "+y": [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)],
        "-y": [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)],
        "+z": [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)],
        "-z": [(x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (x1, y0, z0)],
    }
    for key, quad in quads.items():
        material = sides.get(key, material)
        if material:
            face(group, material, quad, c)


def placed_box(group, lo, hi, material, place, sides=None):
    """A box built at the origin and moved by `place`, a function of a point."""
    start = len(surfaces)
    box(group, lo, hi, material, sides)
    surfaces[start:] = [Surface(group, s.material, [[place(p) for p in s.polys[0]]]) for s in surfaces[start:]]


def ring(center, radius, n, axis, phase=0.0):
    """Points of a regular n-gon around `axis` ("x", "y" or "z"), counter-clockwise seen from +axis."""
    points = []
    for k in range(n):
        a = phase + 2 * math.pi * k / n
        c, s = math.cos(a) * radius, math.sin(a) * radius
        offset = {"x": (0, c, s), "y": (s, 0, c), "z": (c, s, 0)}[axis]
        points.append(add(center, offset))
    return points


def cylinder(group, center, radius, length, axis, n, side, caps, smooth=False):
    """A cylinder along `axis` starting at `center`; the side is one strip around it."""
    step = {"x": (length, 0, 0), "y": (0, length, 0), "z": (0, 0, length)}[axis]
    a, b = ring(center, radius, n, axis), ring(add(center, step), radius, n, axis)
    middle = add(center, mul(step, 0.5))
    polys, uvs, normals = [], [], []
    for k in range(n):
        j = (k + 1) % n
        quad = [a[k], a[j], b[j], b[k]]
        if dot(newell(quad), sub(centroid(quad), middle)) < 0:
            quad, order = quad[::-1], [(k + 1, 1), (k, 1), (k, 0), (k + 1, 0)]
        else:
            order = [(k, 0), (k + 1, 0), (k + 1, 1), (k, 1)]
        polys.append(quad)
        uvs.append([(i / n, t) for i, t in order])
        normals.append([norm(sub(p, add(center, mul(norm(step), dot(sub(p, center), norm(step)))))) for p in quad])
    surface = Surface(group, side, polys, strip=(2 * math.pi * radius, length), normals=normals if smooth else None)
    surface.uvs = uvs
    surfaces.append(surface)
    for points, material in zip((a, b), caps):
        if material:
            face(group, material, list(points), middle)


def clip(points, axis, value, keep_above):
    """Sutherland-Hodgman clip of a convex polygon against one axis-aligned plane."""
    out = []
    inside = (lambda p: p[axis] >= value) if keep_above else (lambda p: p[axis] <= value)
    for i, p in enumerate(points):
        q = points[(i + 1) % len(points)]
        if inside(p):
            out.append(p)
        if inside(p) != inside(q):
            t = (value - p[axis]) / (q[axis] - p[axis])
            out.append(add(p, mul(sub(q, p), t)))
    return out


def octagon(z, cy, hw, hh, chamfer):
    pts = [(hw, -hh + chamfer), (hw, hh - chamfer), (hw - chamfer, hh), (-hw + chamfer, hh),
           (-hw, hh - chamfer), (-hw, -hh + chamfer), (-hw + chamfer, -hh), (hw - chamfer, -hh)]
    return [(x, cy + y, z) for x, y in pts]


# Cabin: an octagonal pressure hull with a faceted glass nose. Edge order: right, upper right, top, upper left,
# left, lower left, bottom, lower right.
HULL = dict(cy=2.95, hw=1.55, hh=1.2, chamfer=0.4)
nose_tip = octagon(-3.55, 2.8, 1.12, 0.85, 0.3)
cab_front, cab_back, hull_back = octagon(-2.55, **HULL), octagon(-1.2, **HULL), octagon(3.1, **HULL)
solid("glass", [nose_tip, cab_front], ["glass", "glass", "glass", "glass", "glass", None, None, None])
solid("body", [nose_tip, cab_front], [None, None, None, None, None, "paint", "paint", "paint"])
face("glass", "glass", clip(nose_tip, 1, 2.55, True), (0, 2.8, 0))
face("body", "paint", clip(nose_tip, 1, 2.55, False), (0, 2.8, 0))
solid("glass", [cab_front, cab_back], ["glass", "glass", None, "glass", "glass", None, None, None])
solid("body", [cab_front, cab_back], [None, None, "paint", None, None, "paint", "paint", "paint"])
solid("body", [cab_back, hull_back], "paint", caps=(None, "paint"))

# Cab interior: bulkhead, seat and dashboard, seen through the glass.
box("body", (-1.5, 1.75, -1.2), (1.5, 4.1, -1.1), "metal")
box("body", (-0.42, 1.75, -1.75), (0.42, 2.12, -1.25), "dark")
box("body", (-0.42, 2.12, -1.4), (0.42, 3.1, -1.25), "dark")
box("body", (-1.0, 1.75, -3.25), (1.0, 2.45, -2.75), "dark", {"+y": "console"})

# Chassis, rocker beams and bumpers.
box("body", (-1.15, 0.95, -3.0), (1.15, 1.75, 3.2), "dark")
for sx in (-1, 1):
    box("body", (min(sx * 1.2, sx * 1.72), 1.6, -2.65), (max(sx * 1.2, sx * 1.72), 1.8, 2.65), "dark")
box("body", (-1.3, 1.25, -3.85), (1.3, 1.85, -2.9), "dark", {"-z": "hazard"})
box("body", (-1.35, 1.25, 3.1), (1.35, 1.8, 3.6), "dark", {"+z": "hazard"})
box("body", (-0.6, 1.25, 3.6), (0.6, 1.33, 3.95), "metal")

# Doors, lockers and rear handrails.
box("body", (-1.58, 1.95, -0.85), (-1.55, 3.7, 0.4), "paint", {"-x": "door"})
box("body", (1.55, 1.92, 0.7), (1.68, 2.35, 2.6), "dark", {"+x": "vent"})
for sx in (-1, 1):
    box("body", (sx * 1.38 - 0.04, 2.0, 3.1), (sx * 1.38 + 0.04, 3.7, 3.2), "metal")

# Rear suit ports.
for sx in (-1, 1):
    cylinder("body", (sx * 0.72, 2.85, 3.1), 0.52, 0.12, "z", 16, "metal", (None, "hatch"))

# Roof: solar wings on pylons, antenna and camera masts, whip antenna.
for z in (0.0, 2.3):
    box("body", (-0.75, 4.15, z - 0.08), (0.75, 4.45, z + 0.08), "dark")
for sx in (-1, 1):
    tilt = math.radians(12) * sx
    placed_box("body", (0.0 if sx > 0 else -1.45, 0, -0.5), (1.45 if sx > 0 else 0.0, 0.05, 2.85), "metal",
               lambda p, tilt=tilt, sx=sx: add(rot_z(p, tilt), (sx * 0.06, 4.45, 0)), {"+y": "solar"})
box("body", (DISH_AT[0] - 0.06, 4.15, DISH_AT[2] - 0.06), (DISH_AT[0] + 0.06, DISH_AT[1], DISH_AT[2] + 0.06), "metal")
box("body", (0.95, 4.15, -1.95), (1.05, 5.1, -1.85), "metal")
box("body", (0.8, 5.1, -2.08), (1.2, 5.36, -1.8), "dark")
box("body", (-1.24, 4.15, 2.66), (-1.18, 5.7, 2.72), "dark")

# Lights, drawn at full brightness.
for sx in (-1, 1):
    box("lights", (sx * 0.85 - 0.22, 1.45, -3.89), (sx * 0.85 + 0.22, 1.66, -3.85), "headlight")
    box("lights", (sx * 1.0 - 0.18, 1.42, 3.6), (sx * 1.0 + 0.18, 1.62, 3.64), "taillight")
    box("lights", (sx * 0.9 - 0.09, 4.15, 2.92), (sx * 0.9 + 0.09, 4.33, 3.08), "amber")
    box("lights", (sx * 1.31 - 0.02, 1.45, -3.6), (sx * 1.31 + 0.02, 1.62, -3.3), "amber")
    box("lights", (sx * 0.96 - 0.1, 5.17, -2.1), (sx * 0.96 + 0.1, 5.29, -2.08), "lens")
box("lights", (-0.6, 4.15, -2.5), (0.6, 4.24, -2.36), "headlight")

# Wheel: tyre with grousers, hub on the +x side, around its own center.
cylinder("wheel", (-WHEEL_W / 2, 0, 0), WHEEL_R, WHEEL_W, "x", 24, "tread", ("rim_in", None), smooth=True)
face("wheel", "hub", ring((WHEEL_W / 2, 0, 0), WHEEL_R, 24, "x")[::-1], (0, 0, 0),
     right=(0, 0, -1), up=(0, 1, 0))
cylinder("wheel", (WHEEL_W / 2, 0, 0), 0.2, 0.09, "x", 8, "metal", (None, "cap"))
for k in range(12):
    angle = 2 * math.pi * k / 12
    placed_box("wheel", (-WHEEL_W / 2, WHEEL_R - 0.02, -0.035), (WHEEL_W / 2, WHEEL_R + 0.05, 0.035), "grouser",
               lambda p, a=angle: rot_x(p, a))

# Fork: the upright that holds a wheel, drawn on the inner (-x) side.
box("fork", (-0.44, -0.12, -0.16), (-0.34, 1.0, 0.16), "dark")
box("fork", (-0.34, -0.09, -0.09), (-0.31, 0.09, 0.09), "metal")

# Dish: a shallow cone on a yoke, around the mast top.
dish_rings = [ring((0, 0.06, 0), 0.06, 12, "y"), ring((0, 0.24, 0), 0.5, 12, "y")]
solid("dish", [ring((0, 0.0, 0), 0.06, 12, "y"), ring((0, 0.2, 0), 0.5, 12, "y")], "metal", caps=("metal", None))
dish_quads = [[a, b, c, d] for a, b, c, d in zip(
    dish_rings[0], dish_rings[0][1:] + dish_rings[0][:1], dish_rings[1][1:] + dish_rings[1][:1], dish_rings[1])]
surfaces.append(Surface("dish", "dish", [q if newell(q)[1] > 0 else q[::-1] for q in dish_quads],
                        right=(1, 0, 0), up=(0, 0, -1)))
solid("dish", [ring((0, 0.2, 0), 0.5, 12, "y"), ring((0, 0.24, 0), 0.5, 12, "y")], "metal")
box("dish", (-0.035, 0.06, -0.035), (0.035, 0.42, 0.035), "dark")
box("dish", (-0.06, 0.42, -0.06), (0.06, 0.5, 0.06), "dark")
box("dish", (-0.09, -0.08, -0.09), (0.09, 0.02, 0.09), "dark")


def wheel_place(z, left, steer=0.0):
    def place(p):
        if left:
            p = rot_y(p, math.pi)
        return add(rot_y(p, math.radians(steer)), (-WHEEL_X if left else WHEEL_X, WHEEL_Y, z))
    return place


def dish_place(p):
    return add(rot_x(p, math.radians(-30)), DISH_AT)


for source, target, places in (
    ("wheel", "item_wheels", [wheel_place(z, left) for z in WHEEL_Z for left in (False, True)]),
    ("fork", "item_wheels", [wheel_place(z, left) for z in WHEEL_Z for left in (False, True)]),
    ("dish", "item_dish", [dish_place]),
):
    for s in [s for s in surfaces if s.group == source]:
        for place in places:
            copy = Surface(target, s.material, [[place(p) for p in poly] for poly in s.polys],
                           strip=s.strip, normals=None)
            if s.strip is not None:
                copy.uvs = s.uvs
            else:
                copy.right, copy.up = norm(sub(place(s.right), place((0, 0, 0)))), norm(sub(place(s.up), place((0, 0, 0))))
                copy.n = cross(copy.right, copy.up)
                copy.u0 = min(dot(p, copy.right) for poly in copy.polys for p in poly)
                copy.t1 = max(dot(p, copy.up) for poly in copy.polys for p in poly)
                copy.plane = dot(copy.polys[0][0], copy.n)
            copy.shared = s
            surfaces.append(copy)


# Packing: shelves of rectangles, tallest first; copies reuse their source's rectangle.
PAD = 1
x = y = shelf = 0
for s in sorted([s for s in surfaces if not hasattr(s, "shared")], key=lambda s: -s.h):
    if x + s.w + 2 * PAD > ATLAS:
        x, y, shelf = 0, y + shelf, 0
    s.rect = (x + PAD, y + PAD)
    x += s.w + 2 * PAD
    shelf = max(shelf, s.h + 2 * PAD)
    assert y + shelf <= ATLAS, "atlas full"
for s in surfaces:
    if hasattr(s, "shared"):
        s.rect = s.shared.rect


# Painting.
PAINT, ORANGE, DUST = (234, 233, 228), (231, 116, 36), (176, 106, 72)


def mix(a, b, t): return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))
def shade(c, d): return tuple(max(0, min(255, int(x + d))) for x in c)


def paint(s, x, y, rng):
    p = s.world(x, y)
    edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
    c = PAINT
    if p is not None:
        vertical = abs(s.n[1]) < 0.6
        if vertical and 2.42 <= p[1] < 2.6:
            c = ORANGE
        if abs(((p[2] + 1.2) / 1.075) - round((p[2] + 1.2) / 1.075)) * 1.075 * D < 0.5 and p[2] > -1.15:
            c = shade(c, -26)
        dust = max(0.0, min(1.0, (2.3 - p[1]) / 0.55))
        if dust:
            c = mix(c, DUST, dust * (0.22 + rng.random() * 0.12))
    c = shade(c, rng.randint(-5, 4))
    return shade(c, -34) if edge else c


def flat(base, border, noise=5):
    def painter(s, x, y, rng):
        edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
        return shade(border if edge else base, rng.randint(-noise, noise))
    return painter


def glass(s, x, y, rng):
    if x < 2 or y < 2 or x >= s.w - 2 or y >= s.h - 2:
        return shade(PAINT, -30 if x in (0, s.w - 1) or y in (0, s.h - 1) else -6)
    t = y / max(1, s.h)
    c = mix((120, 190, 230), (30, 70, 120), t)
    streak = (x + y) % 28
    if streak < 2 or streak == 4:
        c = mix(c, (225, 240, 250), 0.35)
    return c + (150,)


def solar(s, x, y, rng):
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        return shade((196, 200, 206), rng.randint(-4, 4))
    if (x - 1) % 6 == 0 or (y - 1) % 6 == 0:
        return (150, 160, 182)
    c = mix((34, 62, 150), (20, 36, 104), ((x % 6) + (y % 6)) / 12)
    return shade(c, rng.randint(-6, 6))


def tread(s, x, y, rng):
    if y == 0 or y == s.h - 1:
        return (28, 28, 30)
    chevron = (x + abs(y - (s.h - 1) / 2) * 0.6) % 8
    c = (60, 60, 62) if chevron < 2 else (40, 40, 42)
    if rng.random() < 0.06:
        c = mix(c, DUST, 0.5)
    return shade(c, rng.randint(-3, 3))


def radial(s, x, y):
    cx, cy = (s.w - 1) / 2, (s.h - 1) / 2
    r = math.hypot(x - cx, y - cy) / (min(s.w, s.h) / 2)
    return r, math.atan2(y - cy, x - cx)


def hub(s, x, y, rng):
    r, a = radial(s, x, y)
    if r > 0.86:
        c = (40, 39, 39)
    elif r > 0.72:
        c = (58, 57, 57)
    elif r > 0.64:
        c = (186, 190, 196)
    else:
        c = (214, 216, 220)
        if 0.32 < r < 0.46 and (a * 6 / (2 * math.pi)) % 1 < 0.22:
            c = (70, 72, 78)
        if r < 0.3:
            c = (196, 199, 204)
    if r > 0.64 and rng.random() < 0.15:
        c = mix(c, DUST, 0.4)
    return shade(c, rng.randint(-4, 4))


def rim_in(s, x, y, rng):
    r, _ = radial(s, x, y)
    return shade((42, 41, 41) if r > 0.7 else (96, 98, 104), rng.randint(-4, 4))


def cap(s, x, y, rng):
    r, _ = radial(s, x, y)
    return ORANGE if r < 0.55 else (186, 190, 196)


def hatch(s, x, y, rng):
    r, a = radial(s, x, y)
    if r > 0.86:
        c = (120, 124, 130)
    elif r > 0.78:
        c = (70, 72, 78)
    else:
        c = PAINT
        if abs(y - (s.h - 1) / 2) < 1 and r < 0.5:
            c = ORANGE
        if 0.66 < r < 0.74 and (a * 8 / (2 * math.pi)) % 1 < 0.3:
            c = (110, 112, 118)
    return shade(c, rng.randint(-4, 4))


def hazard(s, x, y, rng):
    if y == 0 or y == s.h - 1:
        return (30, 30, 32)
    return shade((236, 178, 34) if (x + y) % 8 < 4 else (34, 34, 36), rng.randint(-4, 4))


def door(s, x, y, rng):
    c = paint(s, x, y, rng)
    if x in (1, s.w - 2) or y in (1, s.h - 2):
        return shade(c, -40)
    if 4 <= x <= 6 and s.h // 2 - 2 <= y <= s.h // 2 + 1:
        return ORANGE
    return c


def vent(s, x, y, rng):
    edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
    return shade((48, 50, 54) if edge or y % 2 else (22, 23, 26), rng.randint(-3, 3))


def console(s, x, y, rng):
    if 1 <= y <= 4 and 2 <= x % 10 <= 7:
        return (90, 200, 230) if (x + y) % 5 else (230, 240, 120)
    return shade((40, 42, 46), rng.randint(-3, 3))


def dish(s, x, y, rng):
    r, _ = radial(s, x, y)
    c = (226, 228, 230) if int(r * 7) % 2 else (210, 212, 216)
    return shade(c, rng.randint(-3, 3))


def emissive(core, rim):
    def painter(s, x, y, rng):
        edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
        return rim if edge and s.w > 2 and s.h > 2 else core
    return painter


def lens(s, x, y, rng):
    return (180, 220, 255) if x == 1 and y == 0 else (16, 18, 28)


MATERIALS = {
    "paint": paint, "glass": glass, "solar": solar, "tread": tread, "hub": hub, "rim_in": rim_in, "cap": cap,
    "hatch": hatch, "hazard": hazard, "door": door, "vent": vent, "console": console, "dish": dish, "lens": lens,
    "dark": flat((62, 64, 70), (40, 41, 45)), "metal": flat((168, 172, 178), (120, 124, 130)),
    "grouser": flat((36, 35, 35), (24, 23, 23), 3),
    "headlight": emissive((255, 250, 226), (200, 196, 176)), "taillight": emissive((240, 40, 28), (150, 24, 18)),
    "amber": emissive((255, 160, 36), (200, 110, 20)),
}

pixels = [[(0, 0, 0, 0)] * ATLAS for _ in range(ATLAS)]
for i, s in enumerate(s for s in surfaces if not hasattr(s, "shared")):
    rng = random.Random(i * 7919 + s.w * 31 + s.h)
    painter = MATERIALS[s.material]
    rx, ry = s.rect
    for yy in range(-PAD, s.h + PAD):
        for xx in range(-PAD, s.w + PAD):
            c = painter(s, min(max(xx, 0), s.w - 1), min(max(yy, 0), s.h - 1), rng)
            pixels[ry + yy][rx + xx] = c if len(c) == 4 else c + (255,)


def write_png(path, rows):
    raw = b"".join(b"\0" + bytes(v for px in row for v in px) for row in rows)
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", ATLAS, ATLAS, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


write_png(os.path.join(ROOT, "textures/model/mars_rover.png"), pixels)


# OBJ: triangles and quads only, since the loader reads at most four corners per face.
lines = ["# Generated by tools/rover_model.py", "mtllib mars_rover.mtl"]
v_count = vt_count = vn_count = 0
for group in dict.fromkeys(s.group for s in surfaces):
    lines += [f"o {group}", "usemtl rover"]
    for s in (s for s in surfaces if s.group == group):
        rx, ry = s.rect
        for k, poly in enumerate(s.polys):
            if s.strip is not None:
                uv = [s.texel(p, t) for p, t in zip(poly, s.uvs[k])]
            else:
                uv = [s.texel(p) for p in poly]
            normals = s.normals[k] if s.normals else [newell(poly)] * len(poly)
            base = (v_count, vt_count, vn_count)
            for p, (tx, ty), n in zip(poly, uv, normals):
                tx = min(max(tx, 0), s.w)
                ty = min(max(ty, 0), s.h)
                lines.append("v %.5f %.5f %.5f" % p)
                lines.append("vt %.6f %.6f" % ((rx + tx) / ATLAS, 1 - (ry + ty) / ATLAS))
                lines.append("vn %.4f %.4f %.4f" % n)
            v_count, vt_count, vn_count = v_count + len(poly), vt_count + len(poly), vn_count + len(poly)
            idx = list(range(len(poly)))
            tris = [idx] if len(poly) <= 4 else [[0, i, i + 1] for i in range(1, len(poly) - 1)]
            for t in tris:
                lines.append("f " + " ".join(f"{base[0] + i + 1}/{base[1] + i + 1}/{base[2] + i + 1}" for i in t))

with open(os.path.join(ROOT, "models/obj/mars_rover.obj"), "w") as f:
    f.write("\n".join(lines) + "\n")
with open(os.path.join(ROOT, "models/obj/mars_rover.mtl"), "w") as f:
    f.write("newmtl rover\nKa 1.0 1.0 1.0\nKd 1.0 1.0 1.0\nd 1.0\nmap_Kd foundation:model/mars_rover\n")
print(f"{len(surfaces)} surfaces, {v_count} vertices")


def display(rotation, scale, offset=(0, 0, 0)):
    """A display transform that turns the model by `rotation` (XYZ degrees), scales it and puts its center at
    `offset` (in sixteenths), undoing the item renderer's half-block shift."""
    points = [p for s in surfaces if s.group in ITEM_GROUPS for poly in s.polys for p in poly]
    center = [(min(p[i] for p in points) + max(p[i] for p in points)) / 2 for i in range(3)]
    p = sub(center, (0.5, 0.5, 0.5))
    p = rot_z(p, math.radians(rotation[2]))
    p = rot_y(p, math.radians(rotation[1]))
    p = rot_x(p, math.radians(rotation[0]))
    translation = [round(-v * scale * D + o, 3) for v, o in zip(p, offset)]
    return {"rotation": list(rotation), "translation": translation, "scale": [scale] * 3}


ITEM_GROUPS = ("body", "glass", "lights", "item_wheels", "item_dish")
item = {
    "loader": "neoforge:obj",
    "model": "foundation:models/obj/mars_rover.obj",
    "flip_v": True,
    "automatic_culling": False,
    "gui_light": "front",
    "textures": {"particle": "foundation:model/mars_rover"},
    "visibility": {group: False for group in ("wheel", "fork", "dish")},
    "display": {
        "gui": display((30, 225, 0), 0.118),
        "ground": display((0, 0, 0), 0.06, (0, 2, 0)),
        "fixed": display((0, 90, 0), 0.11),
        "firstperson_righthand": display((0, 45, 0), 0.04, (0, 2, 0)),
        "firstperson_lefthand": display((0, 45, 0), 0.04, (0, 2, 0)),
        "thirdperson_righthand": display((75, 45, 0), 0.06, (0, 2.5, 0)),
        "thirdperson_lefthand": display((75, 45, 0), 0.06, (0, 2.5, 0)),
    },
}
with open(os.path.join(ROOT, "models/item/mars_rover.json"), "w") as f:
    json.dump(item, f, indent=2)
    f.write("\n")
