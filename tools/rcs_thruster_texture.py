"""Draws the RCS thruster item: a white block with four dark nozzle bells, one on each side

    python3 tools/rcs_thruster_texture.py
"""
import math

from PIL import Image

from assetlib import ASSETS

S = 16
LIGHT = (-0.6, -0.8)
BODY = (0xdc, 0xde, 0xe0)
NOZZLE = (0x5a, 0x5c, 0x60)


def shade(c, r):
    """Darkens a color by r below 1 and blends it toward white above 1"""
    if r <= 1:
        return tuple(round(v * r) for v in c)
    return tuple(round(v + (255 - v) * min(1.0, r - 1)) for v in c)


def bell(px, cx, cy, dx, dy, length=5.0, throat=3.0, mouth=6.0):
    """A nozzle bell from its throat at (cx, cy) along (dx, dy), lit on the side facing the light"""
    nx, ny = -dy, dx
    lit = 1 if nx * LIGHT[0] + ny * LIGHT[1] > 0 else -1
    for y in range(S):
        for x in range(S):
            rx, ry = x + 0.5 - cx, y + 0.5 - cy
            u = (rx * dx + ry * dy) / length
            if not 0 <= u <= 1:
                continue
            v = (rx * nx + ry * ny) / ((throat + (mouth - throat) * u ** 0.8) / 2)
            if abs(v) > 1:
                continue
            side = v * lit
            c = shade(NOZZLE, 1.35 if side > 0.45 else 0.62 if side < -0.4 else 1.0)
            if u > 0.8:
                c = shade(NOZZLE, 1.45)
            elif u > 0.62 and abs(v) < 0.5:
                c = shade(NOZZLE, 0.8)
            elif u < 0.2:
                c = shade(NOZZLE, 0.45)
            px[(x, y)] = c


def main():
    px = {}
    for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
        bell(px, 8 + dx * 3, 8 + dy * 3, dx, dy)
    for y in range(4, 12):
        for x in range(4, 12):
            r = 1.25 if y == 4 else 0.7 if x == 11 or y == 11 else 1.12 if x == 4 else 1.0
            px[(x, y)] = shade(BODY, r)
    img = Image.new("RGBA", (S, S))
    for (x, y), c in px.items():
        edge = any((x + a, y + b) not in px for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        img.putpixel((x, y), (*(shade(c, 0.45) if edge else c), 255))
    img.save(ASSETS / "textures/item/rcs_thruster.png")


if __name__ == "__main__":
    main()
