#!/usr/bin/env python3
"""Writes the display transforms of the rocket item models from the 1.12 ItemModelRocket* matrices.

Each 1.12 wrapper built one matrix per perspective as a product of rotations, scales and translations and applied it to
the raw OBJ. The rocket item models here keep the raw OBJ too (no root transform), so each product is decomposed into
the translation, XYZ rotation and uniform scale of a vanilla display transform; left hands mirror the right as in 1.12. The GUI matrices spun with the clock;
they are taken at time 0. usage: tools/rocket_item_transforms.py
"""
import glob
import json
import math
import os

HALF_PI = math.pi / 2


def identity():
    return [[1.0 if i == j else 0.0 for j in range(4)] for i in range(4)]


def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def rot(axis, angle):
    m, c, s = identity(), math.cos(angle), math.sin(angle)
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    m[i][i], m[i][j], m[j][i], m[j][j] = c, -s, s, c
    return m


def xyz_degrees(x, y, z):
    """TRSRTransformation.quatFromXYZDegrees: X, then Y, then Z, multiplied in that order."""
    return mul(mul(rot("x", math.radians(x)), rot("y", math.radians(y))), rot("z", math.radians(z)))


def scale(s):
    m = identity()
    for i in range(3):
        m[i][i] = s
    return m


def translate(x, y, z):
    m = identity()
    m[0][3], m[1][3], m[2][3] = x, y, z
    return m


def product(*matrices):
    result = identity()
    for m in matrices:
        result = mul(result, m)
    return result


def gui(s, offset, trans, final=0.3):
    tx, tz = trans
    return product(xyz_degrees(30, 225, 0), scale(s), translate(*offset), rot("y", HALF_PI), rot("x", math.pi / 4),
                   translate(tx, 0, tz), translate(-tx, 0, -tz), scale(final))


GROUND_GC = product(scale(0.1), translate(0.5, 0, 0.5))
FIXED_GC = product(scale(0.135), rot("y", 0), translate(0.5, -2.75, 0.5))
GROUND_TALL = product(scale(0.135), translate(0.5, 1.5, 0.5))
FIXED_TALL = product(scale(0.135), rot("y", 3.1), translate(0.5, -1.5, 0.5))


def first_tall(s, trans):
    return product(xyz_degrees(0, 45, 0), scale(s), rot("x", HALF_PI), rot("z", -0.65 + math.pi), translate(*trans), rot("x", math.pi))


def third_tall(degrees, s, trans, first_x=math.pi / 3):
    return product(xyz_degrees(*degrees), scale(s), rot("x", first_x), rot("z", -math.pi / 2), rot("x", 0.3), translate(*trans))


T456_GUI = dict(final=0.25, trans=(-0.12, -0.12))
TRANSFORMS = {
    "rocket_t1.obj": {
        "gui": gui(0.57, (-0.5, -0.6, 0), (-0.15, -0.15)),
        "firstperson": product(xyz_degrees(0, 45, 0), scale(0.5), rot("x", HALF_PI), rot("z", -0.65), translate(0.5, -3.2, -2.6)),
        "thirdperson": product(xyz_degrees(75, 0, 0), scale(0.5), rot("z", -HALF_PI), rot("y", HALF_PI), rot("x", 0.2), rot("z", 0.5),
                               rot("z", -0.65), translate(0.4, -2.8, 1.2)),
        "ground": GROUND_GC, "fixed": FIXED_GC,
    },
    "rocket_t2.obj": {
        "gui": gui(0.5, (-0.6, -0.7, 0), (-0.15, -0.15)),
        "firstperson": first_tall(0.5, (0.5, 4.2, -3.6)),
        "thirdperson": third_tall((75, 15, 5), 0.5, (0.0, -3.9, 1.45), first_x=math.pi / 2),
        "ground": GROUND_GC, "fixed": FIXED_GC,
    },
    "cargo_rocket.obj": {
        "gui": gui(0.5, (-0.3, -0.4, 0), (-0.15, -0.15)),
        "firstperson": product(xyz_degrees(0, 45, 0), scale(4.0), rot("x", HALF_PI), rot("z", -0.65 + math.pi), translate(-2.5, 1.8, -3.0),
                               rot("y", math.pi / 4), rot("x", math.pi)),
        "thirdperson": product(third_tall((65, 15, -3), 0.5, (1.2, -2.7, 1.0)), rot("y", math.pi / 4)),
        "ground": GROUND_GC, "fixed": FIXED_GC,
    },
    "tier3rocket.obj": {
        "gui": gui(0.61, (-0.25, -0.35, 0), (-0.15, -0.15)),
        "firstperson": first_tall(0.45, (0.5, 3.2, -3.6)),
        "thirdperson": third_tall((75, 15, 0), 0.6, (1.0, -2.5, 1.05)),
        "ground": GROUND_TALL, "fixed": FIXED_TALL,
    },
    "tier4rocket.obj": {
        "gui": gui(0.61, (-0.7, -0.7, 0), **T456_GUI),
        "firstperson": first_tall(0.45, (0.5, 3.2, -3.6)),
        "thirdperson": third_tall((75, 15, 0), 0.6, (1.0, -3.5, 1.05)),
        "ground": GROUND_TALL, "fixed": FIXED_TALL,
    },
    **{obj: {
        "gui": gui(0.41, (-1.1, -1.0, 0), **T456_GUI),
        "firstperson": first_tall(0.45, (0.5, 3.2, -3.6)),
        "thirdperson": third_tall((75, 15, 0), 0.5, (1.0, -8.5, 1.05)),
        "ground": GROUND_TALL, "fixed": FIXED_TALL,
    } for obj in ("tier5rocket.obj", "tier6rocket.obj")},
}


def decompose(m):
    linear = [row[:3] for row in m[:3]]
    det = (linear[0][0] * (linear[1][1] * linear[2][2] - linear[1][2] * linear[2][1])
           - linear[0][1] * (linear[1][0] * linear[2][2] - linear[1][2] * linear[2][0])
           + linear[0][2] * (linear[1][0] * linear[2][1] - linear[1][1] * linear[2][0]))
    s = det ** (1 / 3)
    r = [[v / s for v in row] for row in linear]
    # r = Rx(a) Ry(b) Rz(c)
    b = math.asin(max(-1.0, min(1.0, r[0][2])))
    if abs(math.cos(b)) > 1e-6:
        a = math.atan2(-r[1][2], r[2][2])
        c = math.atan2(-r[0][1], r[0][0])
    else:
        a, c = math.atan2(r[2][1], r[1][1]), 0.0
    translation = [m[i][3] * 16 for i in range(3)]
    if any(abs(t) > 80 for t in translation) or s > 4.001:
        return None
    rounded = lambda v: round(v, 4) + 0.0
    return {"rotation": [rounded(math.degrees(v)) for v in (a, b, c)], "translation": [rounded(t) for t in translation],
            "scale": [rounded(s)] * 3}


def main():
    root = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/bisquitspace/models/item")
    for path in sorted(glob.glob(os.path.join(root, "*.json"))):
        with open(path) as file:
            model = json.load(file)
        obj = model.get("model", "").rsplit("/", 1)[-1]
        if model.get("loader") != "neoforge:obj" or obj not in TRANSFORMS:
            continue
        transforms = {name: decompose(matrix) for name, matrix in TRANSFORMS[obj].items()}
        if model.pop("transform", None) is not None and None in transforms.values():
            raise ValueError(f"{path}: a transform is out of the vanilla range and the old one assumed a root transform")
        old = model.get("display", {})
        display = {"gui": transforms["gui"], "ground": transforms["ground"], "fixed": transforms["fixed"],
                   "firstperson_righthand": transforms["firstperson"], "thirdperson_righthand": transforms["thirdperson"]}
        # Out of the vanilla range (the cargo rocket's first person view, four times its size and far off screen):
        # the existing display stays.
        model["display"] = {key: value if value is not None else old[key] for key, value in display.items()}
        with open(path, "w") as file:
            json.dump(model, file, indent=2)
            file.write("\n")
        print(os.path.basename(path), obj)


if __name__ == "__main__":
    main()
