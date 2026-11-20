"""Replaces the GalaxySpace logo text baked into the imported GUI textures with "Foundation"

    uv run --with pillow --with numpy python tools/foundation_gui_labels.py
"""
import numpy as np
from PIL import Image, ImageDraw, ImageFont

from assetlib import ASSETS

FONTS = "/System/Library/Fonts/Supplemental/"
SCALE = 8
TEXT = "Foundation"

# texture, area holding the old text, background (None leaves it transparent), font, cap height, baseline, center x
LABELS = [
    ("gui/rocket_assembly", (119, 10, 206, 29), (0, 42, 70), "Times New Roman Bold.ttf", 10, 21, 160.5),
    ("gui/schematics/schematic_clear", (106, 8, 189, 26), (0, 42, 70), "Times New Roman Bold.ttf", 10, 21, 148),
    ("gui/guimenu", (286, 16, 428, 45), None, "Tahoma.ttf", 17, 38, 356.5),
]


def font_for(path, cap):
    """The font size whose capital F is [cap] pixels tall"""
    size = cap
    while True:
        font = ImageFont.truetype(FONTS + path, size * SCALE)
        top, bottom = font.getbbox("F")[1], font.getbbox("F")[3]
        if bottom - top >= cap * SCALE:
            return font
        size += 0.25


def relabel(name, box, background, font_name, cap, baseline, center):
    path = ASSETS / "textures" / f"{name}.png"
    image = np.array(Image.open(path).convert("RGBA")).astype(int)
    x0, y0, x1, y1 = box
    area = image[y0:y1, x0:x1]
    r, g, b, a = area[..., 0], area[..., 1], area[..., 2], area[..., 3]
    text = (a > 0) & (np.abs(r - b) < 70) & (r > 20)
    area[text] = [0, 0, 0, 0] if background is None else [*background, 255]

    font = font_for(font_name, cap)
    width = font.getlength(TEXT)
    left, top = round((center - x0) * SCALE - width / 2), (baseline + 1 - y0) * SCALE - font.getbbox("F")[3]
    mask = Image.new("L", ((x1 - x0) * SCALE, (y1 - y0) * SCALE))
    ImageDraw.Draw(mask).text((left, top), TEXT, font=font, fill=255)
    alpha = np.array(mask.resize((x1 - x0, y1 - y0), Image.BOX)).astype(float) / 255
    ink = alpha > 0
    if background is None:
        area[ink] = np.stack([np.full_like(alpha, 255)] * 3 + [np.round(alpha * 255)], -1)[ink]
    else:
        for c in range(3):
            area[..., c] = np.round(area[..., c] * (1 - alpha) + 255 * alpha)
    image[y0:y1, x0:x1] = area
    Image.fromarray(image.astype(np.uint8)).save(path)


for label in LABELS:
    relabel(*label)
