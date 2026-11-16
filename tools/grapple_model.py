#!/usr/bin/env python3
"""Generates the thrown grapple: models/obj/grapple.obj and textures/model/grapple.png.

It matches the item icon: a pointed metal head with four claws curving back, a rope-wrapped handle and a ring at
the tail for the rope. The grapple lies along x with the point at -x, centered on the x axis, as GrappleRenderer
expects. The texture is painted at 16 texels per block.
usage: tools/grapple_model.py
"""
import math

from modelkit import Model, shade

m = Model("grapple", "tools/grapple_model.py", atlas=128)

LIGHT, MID, DARK, OUTLINE, SHINE = (182, 184, 190), (138, 137, 149), (95, 94, 108), (33, 31, 38), (238, 238, 238)
ROPE_LIGHT, ROPE, ROPE_SHADE, ROPE_DARK = (232, 200, 144), (196, 154, 92), (151, 112, 60), (106, 75, 38)


def around(x, r, a):
    """The point at distance `r` from the x axis at angle `a` (radians), `x` along it."""
    return (x, r * math.cos(a), r * math.sin(a))


def section(x, r, n=8):
    """A ring of points around the x axis, turned by half a step so flat faces sit on top and at the sides."""
    return [around(x, r, 2 * math.pi * (k + 0.5) / n) for k in range(n)]


# Point and head.
m.solid("head", [section(-0.78, 0.0), section(-0.66, 0.07)], "light")
m.solid("head", [section(-0.66, 0.07), section(-0.6, 0.1), section(-0.5, 0.1)], ["light", "mid", "dark", "mid"] * 2)

# Four claws: out from the head, over the top and back down to a point that leans in.
CLAW = [(-0.56, 0.08), (-0.66, 0.2), (-0.64, 0.33), (-0.55, 0.42), (-0.43, 0.42), (-0.33, 0.36)]
for k in range(4):
    a = math.pi / 4 + k * math.pi / 2
    for i, ((x0, r0), (x1, r1)) in enumerate(zip(CLAW, CLAW[1:])):
        thick = 0.045 if i < len(CLAW) - 2 else 0.03
        m.tube("claw", around(x0, r0, a), around(x1, r1, a), thick, "light" if i % 2 else "mid", n=4,
               caps=(None, "dark" if i == len(CLAW) - 2 else None))

# Handle: metal collars around a rope wrap.
m.solid("handle", [section(-0.5, 0.075), section(-0.45, 0.075)], "mid", caps=("dark", None))
m.cylinder("handle", (-0.45, 0, 0), 0.065, 0.4, "x", 8, "rope", (None, None))
m.solid("handle", [section(-0.05, 0.075), section(0.0, 0.075)], "mid", caps=("dark", "dark"))

# Tail ring in the xy plane.
RING = [(0.075 + 0.075 * math.cos(2 * math.pi * k / 8), 0.075 * math.sin(2 * math.pi * k / 8)) for k in range(8)]
for k in range(8):
    (x0, y0), (x1, y1) = RING[k], RING[(k + 1) % 8]
    m.tube("ring", (x0 + 0.03, y0, 0), (x1 + 0.03, y1, 0), 0.025, "light" if k % 2 else "mid", n=4)


def flat(*colors):
    def painter(s, x, y, rng):
        c = colors[0] if y < s.h - 1 or s.h == 1 else colors[-1]
        return shade(c, rng.randint(-5, 5))
    return painter


def rope(s, x, y, rng):
    """Turns of rope along the handle, each a light strand over a dark gap, slanted like a wrap."""
    if y % 2 == 0:
        return shade(ROPE_DARK, rng.randint(-4, 4))
    return shade((ROPE_LIGHT, ROPE, ROPE_SHADE)[(x + y // 2) % 3], rng.randint(-4, 4))


MATERIALS = {"light": flat(LIGHT, MID), "mid": flat(MID, DARK), "dark": flat(DARK, OUTLINE), "rope": rope}

m.pack()
m.paint(MATERIALS)
m.write()
print(f"{len(m.surfaces)} surfaces, {m.vertices} vertices")
