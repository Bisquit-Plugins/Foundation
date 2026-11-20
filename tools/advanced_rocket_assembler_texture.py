"""Draws the advanced rocket assembler: the rocket assembler's cube faces in the modern machines' magnesium purple,
with the energy input plug on one side

    uv run --with pillow --with numpy python tools/advanced_rocket_assembler_texture.py
"""
import numpy as np
from PIL import Image

from assetlib import ASSETS

TEXTURES = ASSETS / "textures"
SOURCE = TEXTURES / "gc5/block"
OUT = TEXTURES / "block"


def luminance(rgb):
    return rgb[..., 0] * 0.299 + rgb[..., 1] * 0.587 + rgb[..., 2] * 0.114


def load(path):
    return np.array(Image.open(path).convert("RGBA")).astype(float)


# Color per unit of luminance, from the modern machine casing
casing = load(SOURCE / "modern_machine.png")[..., :3].reshape(-1, 3)
TINT = casing.mean(0) / luminance(casing).mean()


def magnesium(image):
    out = image.copy()
    out[..., :3] = np.clip(luminance(image)[..., None] * TINT, 0, 255)
    return out


def save(image, name):
    Image.fromarray(np.round(image).astype(np.uint8)).save(OUT / f"advanced_rocket_assembler_{name}.png")


side = magnesium(load(SOURCE / "rocket_workbench_side.png"))
for face in ("top", "bottom"):
    save(magnesium(load(SOURCE / f"rocket_workbench_{face}.png")), face)
save(side, "side")

plug = load(SOURCE / "machine_energy_input.png")
light = plug[..., 1] > plug[..., 0] + 40
plug[~light] = magnesium(plug)[~light]
energy = side.copy()
energy[5:11, 5:11] = plug[5:11, 5:11]
save(energy, "energy_input")
