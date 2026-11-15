#!/usr/bin/env python3
"""Writes the display transforms of OBJ item models from the 1.12 ModelTransformWrapper matrices (ItemModelBuggy,
ItemModelFlag, ItemModelAstroMiner, ItemModelBeamReceiver, ItemModelBeamReflector, ItemModelGrapple, ItemModelTelepad,
ItemRendererJetpack).

Each 1.12 wrapper built one matrix per perspective as a product of rotations, scales and translations and applied it to
the raw OBJ. The item models here keep the raw OBJ too (no root transform), so each product is decomposed into
the translation, XYZ rotation and uniform scale of a vanilla display transform; left hands mirror their matrix as in 1.12, and
use the right hand's where the wrapper had no separate one. The GUI matrices spun with the clock;
they are taken at time 0, and the flag's raise while in use is left out. usage: tools/obj_item_transforms.py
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


TRANSFORMS = {
    "buggy_inv.obj": {
        "gui": product(xyz_degrees(30, 225, 0), scale(0.1085), translate(0.2, -0.8, 0), rot("y", -0.3)),
        "firstperson": product(scale(0.15), translate(0, -0.4, -0.3)),
        "thirdperson": product(xyz_degrees(75, 15, 0), scale(0.35), rot("y", HALF_PI), rot("x", 0.2 - math.pi), rot("z", 0.5),
                               rot("z", -0.65), translate(0, -0.4, 1.2)),
        "ground": product(scale(0.075), translate(0.5, 0, 0.5)),
        "fixed": product(scale(0.1), rot("y", 1.5), translate(1.5, -1.5, -0.15)),
    },
    "flag.obj": {
        "gui": product(scale(0.25), translate(-0.22, -1.6, 0), rot("x", 0.5), rot("y", -HALF_PI / 2)),
        "firstperson": product(rot("z", 0), rot("y", 1.5), rot("y", -math.pi / 3), translate(1.5, -0.05, 0)),
        "firstperson_left": product(rot("z", 0), rot("y", 1.5), rot("y", -math.pi / 3), translate(0.65, -0.08, 0)),
        "thirdperson": product(scale(0.5), translate(0.54, -0.4, 0.54), translate(0, 0.5, 0)),
        "ground": product(scale(0.125), translate(0.5, 0, 0.5)),
        "fixed": product(scale(0.2), rot("y", 3.15), translate(0.5, -1.0, 0.6)),
    },
    "astro_miner_inv.obj": {
        "gui": product(xyz_degrees(30, 225, 0), scale(0.85), translate(0.36, 0.3, 0), translate(-0.17, 0, -0.17),
                       translate(0.17, 0, 0.17), scale(0.3)),
        "firstperson": product(xyz_degrees(0, 45, 0), scale(4.0), rot("x", HALF_PI), rot("z", -0.65), translate(0.5, 0, -1.7),
                               rot("x", -HALF_PI)),
        "thirdperson": product(xyz_degrees(75, 15, 0), scale(0.8), rot("z", -HALF_PI), rot("y", HALF_PI), rot("x", 0.2), rot("z", 0.5),
                               rot("z", -0.65), translate(-0.2, 0, 1.1), rot("x", -HALF_PI), rot("z", math.pi)),
        "ground": product(scale(0.2), translate(0.5, 1.0, 0.5)),
        "fixed": product(scale(0.3), rot("y", 1.5), translate(0.5, 0.5, 0.6)),
    },
    "receiver.obj": {
        "gui": product(xyz_degrees(30, -45, 0), translate(0.5, 0, 0.75), scale(1.0)),
        "firstperson": product(xyz_degrees(0, 90, 0), rot("y", math.pi), scale(0.35), translate(0.5, 0.4, 0.7)),
        "firstperson_left": product(xyz_degrees(0, -90, 0), rot("y", math.pi), scale(0.35), translate(-0.5, 0.4, 0.3)),
        "thirdperson": product(xyz_degrees(70, -225, 0), scale(0.35), translate(0.4, 0, 0.5)),
        "thirdperson_left": product(xyz_degrees(70, -45, 0), scale(0.35), translate(-0.4, 0, 0.5)),
        "ground": product(scale(0.35), translate(0.1, 0.25, 0.5)),
        "fixed": product(scale(0.6), rot("y", 1.565), translate(0.4, -0.2, 0.45)),
    },
    "reflector.obj": {
        "gui": product(xyz_degrees(30, 225, 0), translate(0.55, 0.15, 0), scale(0.6)),
        "firstperson": product(xyz_degrees(0, -90, 0), rot("y", math.pi), scale(0.3), translate(0.5, 0.5, 0.5)),
        "firstperson_left": product(xyz_degrees(0, -90, 0), rot("y", math.pi), scale(0.3), translate(-0.5, 0.5, 0.5)),
        "thirdperson": product(xyz_degrees(70, 45, 0), scale(0.35), translate(0.6, 0.3, 0.3)),
        "thirdperson_left": product(xyz_degrees(70, 45, 0), scale(0.35), translate(-0.3, 0.3, 0.3)),
        "ground": product(scale(0.25), translate(0.5, 0.25, 0.5)),
        "fixed": product(scale(0.4), rot("y", 1.565), translate(0.5, 0, 0.5)),
    },
    "grapple.obj": {
        "gui": product(xyz_degrees(30, 45, 0), scale(0.7), translate(-0.3, 1.15, 0), rot("y", HALF_PI)),
        "firstperson": product(xyz_degrees(0, 45, 0), scale(1.6), translate(0.5, 0.05, -0.2), rot("y", -math.pi / 1.2)),
        "firstperson_left": product(xyz_degrees(-180, 75, 0), scale(1.6), translate(-0.275, 0.925, 0.2), rot("y", -math.pi / 1.2)),
        "thirdperson": product(xyz_degrees(0, 0, 0), scale(0.35), translate(0.3, -0.2, 0.8), rot("y", -HALF_PI), rot("z", -HALF_PI)),
        "thirdperson_left": product(xyz_degrees(180, 0, 0), scale(0.35), translate(0.3, 0.2, 0.2), rot("y", -HALF_PI), rot("z", -HALF_PI)),
        "ground": product(scale(0.35), translate(0.65, 0.35, 0.5)),
        "fixed": product(scale(0.6), rot("y", 3.15), translate(0.8, 0.5, 0.525)),
    },
    "telepad_short.obj": {
        "gui": product(xyz_degrees(8, 0, 0), translate(0.12, -0.2, 0.24), rot("x", math.pi / 12), rot("y", math.pi / 5), scale(0.1625)),
        "firstperson": product(xyz_degrees(-12, 20, 0), scale(0.1), translate(0.5, 1.0, 0.7)),
        "thirdperson": product(xyz_degrees(80, 225, 0), scale(0.1), translate(-0.6, 0.1, 1.6)),
        "ground": product(scale(0.1), translate(0.5, 0, 0.5)),
        "fixed": product(scale(0.15), rot("y", 1.575), translate(0.5, -1.0, 0.5)),
    },
    "jetpack.obj": {
        "gui": product(translate(0.28, 0.45, 0), scale(0.7), rot("y", 0.7)),
        "firstperson": product(xyz_degrees(-10, 0, 0), scale(0.38), translate(0, 1.3, 0.8)),
        "thirdperson": product(xyz_degrees(38, 0, 0), scale(0.68), translate(0.5, 0.4, -0.1)),
        "ground": product(scale(0.65), translate(0.5, 1.0, 0)),
        "fixed": product(xyz_degrees(30, 0, 0), scale(0.8), rot("y", 3.15), translate(0, 0, 0.4)),
    },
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
        # Beyond the vanilla range: the astro miner in first person, four times its size and blocks above the camera,
        # which 1.12 drew out of view. Nothing is drawn instead.
        return {"scale": [0, 0, 0]}
    rounded = lambda v: round(v, 4) + 0.0
    return {"rotation": [rounded(math.degrees(v)) for v in (a, b, c)], "translation": [rounded(t) for t in translation],
            "scale": [rounded(s)] * 3}


def main():
    root = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/foundation/models/item")
    for path in sorted(glob.glob(os.path.join(root, "*.json"))):
        with open(path) as file:
            model = json.load(file)
        obj = model.get("model", "").rsplit("/", 1)[-1]
        if model.get("loader") != "neoforge:obj" or obj not in TRANSFORMS:
            continue
        transforms = {name: decompose(matrix) for name, matrix in TRANSFORMS[obj].items()}
        model.pop("transform", None)
        display = {"gui": transforms["gui"], "ground": transforms["ground"], "fixed": transforms["fixed"],
                   "firstperson_righthand": transforms["firstperson"], "thirdperson_righthand": transforms["thirdperson"],
                   **{f"{view}_lefthand": transforms[f"{view}_left"] for view in ("firstperson", "thirdperson") if f"{view}_left" in transforms}}
        model["display"] = display
        with open(path, "w") as file:
            json.dump(model, file, indent=2)
            file.write("\n")
        print(os.path.basename(path), obj)


if __name__ == "__main__":
    main()
