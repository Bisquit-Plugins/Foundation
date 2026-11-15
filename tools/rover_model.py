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

from modelkit import ROOT, Model, add, clip, mix, mul, newell, ring, rot_x, rot_y, rot_z, shade

D = 16

WHEEL_R, WHEEL_W, WHEEL_Y, WHEEL_X = 0.8, 0.62, 0.8, 2.0
WHEEL_Z = (-2.4, 0.0, 2.4)
DISH_AT = (-0.95, 5.0, -1.0)


m = Model("mars_rover", "tools/rover_model.py", material="rover")
face, solid, box, placed_box, cylinder = m.face, m.solid, m.box, m.placed_box, m.cylinder


def onward(side, material):
    """Box sides from `side` on, in the order +x -x +y -y +z -z, all in `material`."""
    order = ("+x", "-x", "+y", "-y", "+z", "-z")
    return {key: material for key in order[order.index(side):]}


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
box("body", (-1.0, 1.75, -3.25), (1.0, 2.45, -2.75), "dark", onward("+y", "console"))

# Chassis, rocker beams and bumpers.
box("body", (-1.15, 0.95, -3.0), (1.15, 1.75, 3.2), "dark")
for sx in (-1, 1):
    box("body", (min(sx * 1.2, sx * 1.72), 1.6, -2.65), (max(sx * 1.2, sx * 1.72), 1.8, 2.65), "dark")
box("body", (-1.3, 1.25, -3.85), (1.3, 1.85, -2.9), "dark", {"-z": "hazard"})
box("body", (-1.35, 1.25, 3.1), (1.35, 1.8, 3.6), "dark", onward("+z", "hazard"))
box("body", (-0.6, 1.25, 3.6), (0.6, 1.33, 3.95), "metal")

# Doors, lockers and rear handrails.
box("body", (-1.58, 1.95, -0.85), (-1.55, 3.7, 0.4), "paint", onward("-x", "door"))
box("body", (1.55, 1.92, 0.7), (1.68, 2.35, 2.6), "dark", onward("+x", "vent"))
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
               lambda p, tilt=tilt, sx=sx: add(rot_z(p, tilt), (sx * 0.06, 4.45, 0)), onward("+y", "solar"))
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
m.surface("dish", "dish", [q if newell(q)[1] > 0 else q[::-1] for q in dish_quads], right=(1, 0, 0), up=(0, 0, -1))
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
    m.copy(source, target, places)


# Painting.
PAINT, ORANGE, DUST = (234, 233, 228), (231, 116, 36), (176, 106, 72)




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

m.pack()
m.paint(MATERIALS)
m.write()
print(f"{len(m.surfaces)} surfaces, {m.vertices} vertices")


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
        "gui": m.display(ITEM_GROUPS, (30, 225, 0), 0.118),
        "ground": m.display(ITEM_GROUPS, (0, 0, 0), 0.06, (0, 2, 0)),
        "fixed": m.display(ITEM_GROUPS, (0, 90, 0), 0.11),
        "firstperson_righthand": m.display(ITEM_GROUPS, (0, 45, 0), 0.04, (0, 2, 0)),
        "firstperson_lefthand": m.display(ITEM_GROUPS, (0, 45, 0), 0.04, (0, 2, 0)),
        "thirdperson_righthand": m.display(ITEM_GROUPS, (75, 45, 0), 0.06, (0, 2.5, 0)),
        "thirdperson_lefthand": m.display(ITEM_GROUPS, (75, 45, 0), 0.06, (0, 2.5, 0)),
    },
}
with open(os.path.join(ROOT, "models/item/mars_rover.json"), "w") as f:
    json.dump(item, f, indent=2)
    f.write("\n")
