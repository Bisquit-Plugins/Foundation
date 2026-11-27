# /// script
# dependencies = ["pillow"]
# ///
"""Draws the cube arc lamp's textures in the arc lamp's palette: a framed light panel for the sides, lit and unlit,
and a riveted metal cap for the top and bottom"""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/foundation/textures/block"
EDGE, FRAME, BEVEL, SHADOW = (40, 36, 41), (78, 75, 77), (95, 92, 94), (51, 49, 51)


def frame(img):
    for i in range(16):
        for j in range(16):
            ring = min(i, j, 15 - i, 15 - j)
            if ring == 0:
                img.putpixel((i, j), EDGE)
            elif ring == 1:
                img.putpixel((i, j), BEVEL if i < 8 and j < 8 else FRAME)
            elif ring == 2:
                img.putpixel((i, j), SHADOW)


def side(lit):
    img = Image.new("RGB", (16, 16))
    frame(img)
    for i in range(3, 13):
        for j in range(3, 13):
            if lit:
                warm = 255 - 3 * max(abs(i - 7.5), abs(j - 7.5)) // 1
                img.putpixel((i, j), (255, int(warm), int(warm - 18)))
            else:
                img.putpixel((i, j), (64, 64, 64) if (i + j) % 4 else (72, 72, 72))
    for k in (7, 8):
        for t in range(3, 13):
            img.putpixel((k, t), FRAME if not lit else (238, 232, 210))
            img.putpixel((t, k), FRAME if not lit else (238, 232, 210))
    return img


def cap():
    img = Image.new("RGB", (16, 16), (62, 59, 62))
    frame(img)
    for i in range(3, 13):
        for j in range(3, 13):
            img.putpixel((i, j), (84, 82, 83) if (i // 2 + j // 2) % 2 else (78, 75, 77))
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        img.putpixel((x, y), BEVEL)
    return img


side(True).save(OUT / "cube_arc_lamp_on.png")
side(False).save(OUT / "cube_arc_lamp_off.png")
cap().save(OUT / "cube_arc_lamp_cap.png")
