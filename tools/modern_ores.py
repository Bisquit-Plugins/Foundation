"""Bakes every ore texture in the style of current vanilla ores.

Each ore is the stone it generates in with the cluster pattern of a vanilla 1.21 ore laid over it. The vanilla
pattern's grey shading darkens or lightens the body's stone, so the clusters sit in that stone instead of on
grey, and its mineral pixels keep their vanilla colors or are recolored with the mineral's palette.

    python3 tools/modern_ores.py [--preview out.png]

Writes textures/block/ore/<id>.png and points each ore's block model at it.
"""
import argparse
import json
import zipfile
from io import BytesIO
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/foundation"
VANILLA = ROOT / "build/moddev/artifacts/neoforge-21.1.265-client-extra-aka-minecraft-resources.jar"

# Mineral: vanilla pattern and, for non-vanilla minerals, a palette from dark to light.
MINERALS = {
    "coal": ("coal", None),
    "iron": ("iron", None),
    "copper": ("copper", None),
    "gold": ("gold", None),
    "redstone": ("redstone", None),
    "lapis": ("lapis", None),
    "diamond": ("diamond", None),
    "emerald": ("emerald", None),
    "quartz": ("nether_quartz", ["#6b5f55", "#a39789", "#cbc2b5", "#e6e0d6", "#f9f6f1"]),
    "tin": ("iron", ["#4d5560", "#7c8794", "#aab4bf", "#d3dbe3", "#f4f8fb"]),
    "aluminum": ("iron", ["#5e5468", "#8f84a0", "#b9b0c8", "#ddd6ea", "#f7f4fc"]),
    "silicon": ("diamond", ["#1d1726", "#372c49", "#5a4b72", "#857aa3", "#c3bddb"]),
    "nickel": ("lapis", ["#6b6436", "#a39a56", "#cfc47a", "#e8e0a4", "#fbf7d6"]),
    "cobalt": ("lapis", ["#174b57", "#2b7b87", "#4fa9b0", "#83d0cf", "#c7f0ec"]),
    "uranium": ("emerald", ["#24361a", "#41611f", "#6c9a2a", "#a4d13c", "#e2ff9a"]),
    "titanium": ("iron", ["#262d3d", "#434e66", "#69768f", "#97a3b8", "#d0d8e5"]),
    "magnesium": ("gold", ["#6a4b5e", "#9c7590", "#c6a0ba", "#e6c9dc", "#fbeef7"]),
    "sapphire": ("gems", ["#22137a", "#3a20b4", "#5a32e4", "#8070f2", "#bcc4fb", "#ffffff"]),
    "desh": ("coal", ["#141a22", "#232d3a", "#36475a", "#55708a", "#86a6c0"]),
    "cheese": ("gold", ["#8a6a10", "#c4951c", "#e8bb34", "#f8dc6c", "#fff4b8"]),
    "sulfur": ("gold", ["#7a6a08", "#b4a014", "#e0cc2a", "#f6ea62", "#fffbb4"]),
    "volcanic": ("redstone", ["#4a0c04", "#8e1c06", "#d24410", "#f7882a", "#ffd27a"]),
    "dolomite": ("gold", ["#4a3a1c", "#6e5a2e", "#937c44", "#b9a26a", "#ddcb9c"]),
    "meteoric_iron": ("iron", ["#2d2721", "#4c443b", "#716658", "#9a8d7b", "#c7bba8"]),
    "galena": ("iron", ["#1e2127", "#363b45", "#555d6c", "#7e8899", "#b5bfcd"]),
    "ilmenite": ("coal", ["#161c2e", "#27324d", "#3d4d75", "#5f74a6", "#9aaed6"]),
    "solar": ("emerald", ["#6a2402", "#b04608", "#e2741a", "#fbab3c", "#ffe2a0"]),
    "onyx": ("emerald", ["#050507", "#101014", "#1e1e26", "#9a9aa8", "#f4f4fa"]),
}

# Hand-drawn patterns: digits pick a palette color from dark (1) up, s darkens the rock around a cluster.
PATTERNS = {
    "gems": [
        ".............sss",
        "..........64s...",
        "...65s....31s...",
        "..6543s...sss...",
        "..54321s........",
        "..s321ss........",
        "...s1ss.....64s.",
        "64s.ss......31s.",
        "31s.........sss.",
        "sss......65s....",
        "........6543s...",
        "........54321s..",
        "..64s...s321ss..",
        "..31s....s1ss...",
        "..sss.....ss.64s",
        ".............31s",
    ],
}

STONE = "minecraft:stone"
# Ore id: (mineral, stone block or texture it is drawn on).
ORES = {
    "tin_ore": ("tin", STONE),
    "aluminum_ore": ("aluminum", STONE),
    "silicon_ore": ("silicon", STONE),
    "cobalt_ore": ("cobalt", STONE),
    "nickel_ore": ("nickel", STONE),
    "uranium_ore": ("uranium", STONE),
    "asteroid_aluminum_ore": ("aluminum", "asteroid_rock"),
    "asteroid_ilmenite_ore": ("ilmenite", "asteroid_rock"),
    "asteroid_iron_ore": ("iron", "asteroid_rock"),
    "moon_cheese_ore": ("cheese", "moon_rock"),
    "moon_copper_ore": ("copper", "moon_rock"),
    "moon_sapphire_ore": ("sapphire", "moon_rock"),
    "moon_tin_ore": ("tin", "moon_rock"),
    "venus_aluminum_ore": ("aluminum", "venus_hard_rock"),
    "venus_copper_ore": ("copper", "venus_hard_rock"),
    "venus_galena_ore": ("galena", "venus_hard_rock"),
    "venus_quartz_ore": ("quartz", "venus_hard_rock"),
    "venus_silicon_ore": ("silicon", "venus_hard_rock"),
    "venus_solar_ore": ("solar", "venus_hard_rock"),
    "venus_tin_ore": ("tin", "venus_hard_rock"),
    "ceres_dolomite_ore": ("dolomite", "ceres_subgrunt"),
    "ceres_meteoriciron_ore": ("meteoric_iron", "ceres_subgrunt"),
    "callisto_cobalt_ore": ("cobalt", "callisto_stone"),
    "enceladus_coal_ore": ("coal", "enceladus_grunt"),
    "europa_aluminum_ore": ("aluminum", "europa_stone"),
    "europa_emerald_ore": ("emerald", "europa_stone"),
    "europa_silicon_ore": ("silicon", "europa_stone"),
    "ganymede_magnesium_ore": ("magnesium", "ganymede_stone"),
    "ganymede_titanium_ore": ("titanium", "ganymede_stone"),
    "haumea_aluminum_ore": ("aluminum", "haumea_stone"),
    "io_copper_ore": ("copper", "io_stone"),
    "io_sulfur_ore": ("sulfur", "io_stone"),
    "io_volcanic_ore": ("volcanic", "io_grunt"),
    "mercury_iron_ore": ("iron", "mercury_stone"),
    "mercury_magnesium_ore": ("magnesium", "mercury_stone"),
    "mercury_nickel_ore": ("nickel", "mercury_stone"),
    "miranda_cobalt_ore": ("cobalt", "miranda_stone_2"),
    "miranda_diamond_ore": ("diamond", "miranda_stone"),
    "miranda_dolomite_ore": ("dolomite", "miranda_stone_2"),
    "miranda_iron_ore": ("iron", "miranda_stone_2"),
    "miranda_nickel_ore": ("nickel", "miranda_stone_3"),
    "miranda_quartz_ore": ("quartz", "miranda_stone"),
    "phobos_desh_ore": ("desh", "phobos_stone"),
    "phobos_iron_ore": ("iron", "phobos_stone"),
    "phobos_meteoriciron_ore": ("meteoric_iron", "phobos_stone"),
    "phobos_nickel_ore": ("nickel", "phobos_stone"),
    "titan_coal_ore": ("coal", "titan_stone"),
    "titan_diamond_ore": ("diamond", "titan_stone"),
    "titan_emerald_ore": ("emerald", "titan_stone"),
    "titan_lapis_ore": ("lapis", "titan_stone"),
    "titan_redstone_ore": ("redstone", "titan_stone"),
    "titan_sapphire_ore": ("sapphire", "titan_stone"),
    "proxima_b_coal_ore": ("coal", "proxima_b_stone"),
    "proxima_b_copper_ore": ("copper", "proxima_b_stone"),
    "proxima_b_diamond_ore": ("diamond", "proxima_b_stone"),
    "proxima_b_gold_ore": ("gold", "proxima_b_stone"),
    "proxima_b_silicon_ore": ("silicon", "proxima_b_stone"),
    "proxima_b_tin_ore": ("tin", "proxima_b_stone"),
    "barnarda_c1_copper_ore": ("copper", "barnarda_c1_stone"),
    "barnarda_c1_iron_ore": ("iron", "barnarda_c1_stone"),
    "barnarda_c1_onyx_ore": ("onyx", "barnarda_c1_stone"),
    "barnarda_c1_tin_ore": ("tin", "barnarda_c1_stone"),
}
for mineral in ["aluminum", "coal", "cobalt", "copper", "diamond", "gold", "iron", "lapis", "nickel", "quartz",
                "redstone", "silicon", "tin"]:
    ORES[f"barnarda_c_{mineral}_ore"] = (mineral, "barnarda_c_stone")
for mineral in ["aluminum", "coal", "copper", "diamond", "gold", "iron", "redstone", "silicon", "tin"]:
    ORES[f"mars_{mineral}_ore"] = (mineral, "mars_stone")
ORES["mars_desh_ore"] = ("desh", "mars_stone")


def rgb(hex_color):
    return np.array([int(hex_color[i:i + 2], 16) for i in (1, 3, 5)], float)


def luma(a):
    return a[..., 0] * 0.299 + a[..., 1] * 0.587 + a[..., 2] * 0.114


def saturation(a):
    hi, lo = a.max(-1), a.min(-1)
    return np.where(hi > 0, (hi - lo) / np.maximum(hi, 1), 0)


class Vanilla:
    def __init__(self):
        self.jar = zipfile.ZipFile(VANILLA)

    def texture(self, name):
        data = self.jar.read(f"assets/minecraft/textures/block/{name}.png")
        return np.array(Image.open(BytesIO(data)).convert("RGB").crop((0, 0, 16, 16)), float)

    def pattern(self, name):
        base = self.texture("netherrack" if name == "nether_quartz" else "stone")
        return self.texture(f"{name}_ore"), base


def model(ref):
    path = ASSETS / "models" / f"{ref.split(':')[1]}.json"
    data = json.loads(path.read_text())
    textures = {}
    if data.get("parent", "").startswith("foundation:"):
        textures.update(model(data["parent"])[1])
    textures.update(data.get("textures", {}))
    return path, textures


def block_model(block):
    path = ASSETS / "blockstates" / f"{block}.json"
    if not path.exists():
        return f"foundation:block/{block}"
    variants = json.loads(path.read_text())["variants"]
    first = next(iter(variants.values()))
    return (first[0] if isinstance(first, list) else first)["model"]


def stone_texture(vanilla, stone):
    if stone == STONE:
        return vanilla.texture("stone")
    textures = model(block_model(stone))[1]
    ref = textures.get("all") or textures.get("side") or next(v for v in textures.values() if not v.startswith("#"))
    path = ASSETS / "textures" / f"{ref.split(':')[1]}.png"
    return np.array(Image.open(path).convert("RGB").crop((0, 0, 16, 16)), float)


def bake_drawn(rows, palette, stone):
    ramp = [rgb(c) for c in palette]
    out = stone.copy()
    for y, row in enumerate(rows):
        for x, cell in enumerate(row):
            if cell == "s":
                out[y, x] = stone[y, x] * 0.68
            elif cell.isdigit():
                out[y, x] = ramp[int(cell) - 1]
    return Image.fromarray(np.clip(np.round(out), 0, 255).astype(np.uint8))


def bake(vanilla, mineral, stone):
    pattern_name, palette = MINERALS[mineral]
    if pattern_name in PATTERNS:
        return bake_drawn(PATTERNS[pattern_name], palette, stone)
    ore, base = vanilla.pattern(pattern_name)
    ore_luma, base_luma = luma(ore), luma(base)
    changed = np.abs(ore - base).sum(-1) > 0

    # How much of a pixel is mineral rather than shaded rock: dark coal-like pixels and colored pixels.
    weight = np.clip((saturation(ore) - 0.08) / 0.25, 0, 1)
    weight = np.where(ore_luma < 88, 1.0, weight)
    if pattern_name == "nether_quartz":
        # Netherrack is saturated red, so there the crystal is whatever is not red.
        weight = (saturation(ore) < 0.45).astype(float)
    weight = np.where(changed, weight, 0.0)

    shaded = stone * (ore_luma / np.maximum(base_luma, 1))[..., None]
    if palette is not None:
        ramp = np.array([rgb(c) for c in palette])
        mineral_luma = ore_luma[weight > 0.3]
        t = np.clip((ore_luma - mineral_luma.min()) / max(np.ptp(mineral_luma), 1), 0, 1) * (len(ramp) - 1)
        low = np.floor(t).astype(int).clip(0, len(ramp) - 2)
        ore = ramp[low] + (ramp[low + 1] - ramp[low]) * (t - low)[..., None]
    out = weight[..., None] * ore + (1 - weight[..., None]) * shaded
    return Image.fromarray(np.clip(np.round(out), 0, 255).astype(np.uint8))


def ore_model_path(ore):
    return ASSETS / "models" / f"{block_model(ore).split(':')[1]}.json"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--preview", help="also write a contact sheet of every baked ore here")
    args = parser.parse_args()
    vanilla = Vanilla()
    out_dir = ASSETS / "textures/block/ore"
    out_dir.mkdir(exist_ok=True)
    baked = {}
    for ore, (mineral, stone) in sorted(ORES.items()):
        image = bake(vanilla, mineral, stone_texture(vanilla, stone))
        image.save(out_dir / f"{ore}.png")
        baked[ore] = image
        ore_model_path(ore).write_text(json.dumps(
            {"parent": "minecraft:block/cube_all", "textures": {"all": f"foundation:block/ore/{ore}"}}, indent=2) + "\n")
        item_model = ASSETS / "models/item" / f"{ore}.json"
        if item_model.exists() and "textures" in json.loads(item_model.read_text()):
            item_model.write_text(json.dumps({"parent": block_model(ore)}, indent=2) + "\n")
    if args.preview:
        cols, size = 10, 96
        rows = (len(baked) + cols - 1) // cols
        sheet = Image.new("RGB", (cols * (size + 8), rows * (size + 22)), (34, 34, 34))
        draw = ImageDraw.Draw(sheet)
        for i, (ore, image) in enumerate(baked.items()):
            x, y = i % cols * (size + 8), i // cols * (size + 22)
            sheet.paste(image.resize((size, size), Image.NEAREST), (x + 4, y + 2))
            draw.text((x + 2, y + size + 4), ore[:17], fill="white")
        sheet.save(args.preview)
    print(f"baked {len(baked)} ores")


if __name__ == "__main__":
    main()
