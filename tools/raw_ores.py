"""Draws the raw metal items for metals vanilla has no raw item for, and writes their models and cooking recipes.

    python3 tools/raw_ores.py [--sheet out.png]

Each item is a vanilla raw ore silhouette recolored with its metal's ingot colors: the silhouette's brightness levels
map onto the ingot's brightness levels. Iron, copper and gold ores drop the vanilla raw items instead.
"""
import json
import sys
import zipfile
from io import BytesIO

from PIL import Image

from assetlib import ASSETS, ROOT

VANILLA = ROOT / "build/moddev/artifacts/neoforge-21.1.265-client-extra-aka-minecraft-resources.jar"

# Metal -> (ingot item, ingot texture, vanilla silhouette). Must match METALS in content/core/items/RawOres.kt.
METALS = {
    "tin": ("tin_ingot", "basic_item.ingot_tin", "raw_iron"),
    "aluminum": ("aluminum_ingot", "basic_item.ingot_aluminum", "raw_gold"),
    "cobalt": ("cobaltum_ingot", "ingots/cobaltum", "raw_iron"),
    "nickel": ("nickel_ingot", "ingots/nickel", "raw_iron"),
    "magnesium": ("magnesium_ingot", "ingots/magnesium", "raw_gold"),
    "lead": ("lead_ingot", "ingot_lead", "raw_iron"),
}


def luminance(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def opaque(image):
    return [c for c in image.convert("RGBA").get_flattened_data() if c[3]]


def ramp(colors, t):
    """The color at brightness quantile t (0 darkest, 1 brightest), averaged with its neighbors."""
    ordered = sorted(colors, key=luminance)
    index = round(t * (len(ordered) - 1))
    window = ordered[max(0, index - 1):index + 2]
    return tuple(round(sum(c[i] for c in window) / len(window)) for i in range(3)) + (255,)


def draw(shape, ingot):
    levels = sorted(set(opaque(shape)), key=luminance)
    palette = opaque(ingot)
    lookup = {color: ramp(palette, rank / max(1, len(levels) - 1)) for rank, color in enumerate(levels)}
    image = Image.new("RGBA", shape.size)
    image.putdata([lookup[c] if c[3] else (0, 0, 0, 0) for c in shape.get_flattened_data()])
    return image


def main():
    with zipfile.ZipFile(VANILLA) as jar:
        shapes = {name: Image.open(BytesIO(jar.read(f"assets/minecraft/textures/item/{name}.png"))).convert("RGBA")
                  for name in {shape for _, _, shape in METALS.values()}}
    sheet = Image.new("RGBA", (72 * 2, len(METALS) * 72), (48, 48, 48, 255)) if "--sheet" in sys.argv else None
    recipes = ROOT / "src/main/resources/data/foundation/recipe"
    for row, (metal, (ingot, texture, shape)) in enumerate(METALS.items()):
        item = f"raw_{metal}"
        ingot_image = Image.open(ASSETS / "textures/item" / f"{texture}.png").convert("RGBA")
        image = draw(shapes[shape], ingot_image)
        image.save(ASSETS / "textures/item" / f"{item}.png")
        model = {"parent": "minecraft:item/generated", "textures": {"layer0": f"foundation:item/{item}"}}
        (ASSETS / "models/item" / f"{item}.json").write_text(json.dumps(model, indent=2) + "\n")
        for kind, time in (("smelting", 200), ("blasting", 100)):
            recipe = {"type": f"minecraft:{kind}", "category": "misc", "cookingtime": time, "experience": 0.7,
                      "ingredient": {"item": f"foundation:{item}"}, "result": {"count": 1, "id": f"foundation:{ingot}"}}
            (recipes / f"{ingot}_from_{kind}_{item}.json").write_text(json.dumps(recipe, indent=2) + "\n")
        if sheet:
            sheet.alpha_composite(ingot_image.crop((0, 0, 16, 16)).resize((64, 64), Image.NEAREST), (4, row * 72 + 4))
            sheet.alpha_composite(image.resize((64, 64), Image.NEAREST), (76, row * 72 + 4))
        print(item)
    if sheet:
        sheet.save(sys.argv[sys.argv.index("--sheet") + 1])


if __name__ == "__main__":
    main()
