"""Draws the raw ore items: one per ore block, shaped like a vanilla raw ore and colored after that ore's own texture.

    python3 tools/raw_ores.py [--sheet out.png]

The ore pixels are the ones that differ from the body's stone texture (found automatically), or, when no stone
texture matches, the ones far from the texture's median color. The vanilla raw item shape is recolored by mapping
its brightness onto those pixels' brightness. Writes textures/item/<raw>.png and models/item/<raw>.json.
"""
import colorsys
import json
import sys
import zipfile
from io import BytesIO
from pathlib import Path

from PIL import Image

from assetlib import ASSETS, ROOT

VANILLA = ROOT / "build/moddev/artifacts/neoforge-21.1.265-client-extra-aka-minecraft-resources.jar"

# Ore block id -> metal. Must match ORES in content/core/items/RawOres.kt.
ORES = {
    "tin_ore": "tin", "aluminum_ore": "aluminum", "cobalt_ore": "cobalt", "nickel_ore": "nickel",
    "moon_copper_ore": "copper", "moon_tin_ore": "tin",
    "mars_copper_ore": "copper", "mars_tin_ore": "tin", "mars_iron_ore": "iron", "mars_gold_ore": "gold",
    "mars_aluminum_ore": "aluminum",
    "asteroid_aluminum_ore": "aluminum", "asteroid_iron_ore": "iron",
    "venus_aluminum_ore": "aluminum", "venus_copper_ore": "copper", "venus_galena_ore": "lead", "venus_tin_ore": "tin",
    "mercury_iron_ore": "iron", "mercury_magnesium_ore": "magnesium", "mercury_nickel_ore": "nickel",
    "phobos_nickel_ore": "nickel",
    "europa_aluminum_ore": "aluminum", "ganymede_magnesium_ore": "magnesium", "io_copper_ore": "copper",
    "haumea_aluminum_ore": "aluminum",
    "miranda_cobalt_ore": "cobalt", "miranda_iron_ore": "iron", "miranda_nickel_ore": "nickel",
    "proxima_b_copper_ore": "copper", "proxima_b_gold_ore": "gold", "proxima_b_tin_ore": "tin",
    "barnarda_c_aluminum_ore": "aluminum", "barnarda_c_cobalt_ore": "cobalt", "barnarda_c_copper_ore": "copper",
    "barnarda_c_gold_ore": "gold", "barnarda_c_iron_ore": "iron", "barnarda_c_nickel_ore": "nickel",
    "barnarda_c_tin_ore": "tin",
    "barnarda_c1_copper_ore": "copper", "barnarda_c1_iron_ore": "iron", "barnarda_c1_tin_ore": "tin",
}

# Each metal reuses one of the three vanilla raw ore silhouettes.
SHAPE = {"iron": "raw_iron", "tin": "raw_iron", "nickel": "raw_iron",
         "copper": "raw_copper", "cobalt": "raw_copper", "magnesium": "raw_copper",
         "gold": "raw_gold", "aluminum": "raw_gold", "lead": "raw_gold"}


INGOTS = {"iron": "minecraft:iron_ingot", "gold": "minecraft:gold_ingot", "copper": "foundation:copper_ingot",
          "tin": "foundation:tin_ingot", "aluminum": "foundation:aluminum_ingot", "cobalt": "foundation:cobaltum_ingot",
          "nickel": "foundation:nickel_ingot", "magnesium": "foundation:magnesium_ingot", "lead": "foundation:lead_ingot"}


def raw_id(ore):
    """`mars_iron_ore` -> `mars_raw_iron`, `tin_ore` -> `raw_tin`. Must match rawId in RawOres.kt."""
    *body, mineral = ore.removesuffix("_ore").split("_")
    return "_".join(body + ["raw", mineral])


def pixels(image):
    return list(image.convert("RGBA").get_flattened_data())


def luminance(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def json_file(kind, name):
    for base in (ASSETS, ROOT / "src/generated/resources/assets/foundation"):
        path = base / kind / f"{name}.json"
        if path.exists():
            return json.loads(path.read_text())
    return None


def model_textures(model):
    namespace, _, name = model.partition(":") if ":" in model else ("foundation", "", model)
    if namespace != "foundation":
        return {}
    data = json_file("models", name) or {}
    textures = model_textures(data["parent"]) if "parent" in data else {}
    return textures | data.get("textures", {})


def ore_texture(ore):
    """The ore's texture, plus its stone texture when the model layers an overlay on one."""
    states = json_file("blockstates", ore)
    variant = next(iter(states["variants"].values())) if "variants" in states else states["multipart"][0]["apply"]
    if isinstance(variant, list):
        variant = variant[0]
    textures = model_textures(variant["model"])
    path = lambda ref: ASSETS / "textures" / f"{ref.split(':')[1]}.png"
    if "overlay" in textures:
        return path(textures["overlay"]), True
    return path(textures.get("all") or textures["particle"]), False


def stone_candidates(exclude):
    found = {}
    for path in (ASSETS / "textures/block").rglob("*.png"):
        if path == exclude or "ore" in path.stem:
            continue
        try:
            image = Image.open(path)
        except OSError:
            continue
        if image.size == (16, 16):
            found[path] = pixels(image)
    return found


def ore_pixels(ore):
    path, overlay = ore_texture(ore)
    texture = pixels(Image.open(path).convert("RGBA").crop((0, 0, 16, 16)))
    if overlay:
        return [p for p in texture if p[3] > 0]
    best, matches = None, 0
    for candidate, data in stone_candidates(path).items():
        same = sum(a == b for a, b in zip(texture, data))
        if same > matches:
            best, matches = data, same
    if matches >= 100:
        stone = set(best)
        near = lambda c: any(sum((x - y) ** 2 for x, y in zip(c[:3], s[:3])) < 14 ** 2 for s in stone)
        return [a for a, b in zip(texture, best) if a != b and not near(a)]
    ordered = sorted(texture, key=luminance)
    median = ordered[len(ordered) // 2]
    return [p for p in texture if sum((a - b) ** 2 for a, b in zip(p[:3], median[:3])) > 40 ** 2]


def hue_groups(colors):
    """Splits colors into a main and an optional second hue (copper with green patina), largest first."""
    saturated = [c for c in colors if colorsys.rgb_to_hsv(*(v / 255 for v in c[:3]))[1] > 0.25]
    if len(saturated) < 4:
        return [colors]
    hue = lambda c: colorsys.rgb_to_hsv(*(v / 255 for v in c[:3]))[0]
    best = None
    for split in (i / 36 for i in range(36)):
        a = [c for c in saturated if (hue(c) - split) % 1 < 0.5]
        b = [c for c in saturated if (hue(c) - split) % 1 >= 0.5]
        if not a or not b:
            continue
        spread = lambda group: max(min(abs(hue(x) - hue(y)), 1 - abs(hue(x) - hue(y))) for x in group for y in group)
        score = max(spread(a), spread(b))
        if best is None or score < best[0]:
            best = (score, a, b)
    if best is None or best[0] > 0.12:
        return [colors]
    groups = sorted(best[1:], key=len, reverse=True)
    if len(groups[1]) < 0.2 * len(colors):
        return [colors]
    # Unsaturated pixels (outlines, highlights) belong to the main hue.
    groups[0] = groups[0] + [c for c in colors if c not in saturated]
    return groups


def ramp(colors, t):
    """The color at brightness quantile t (0 darkest, 1 brightest), averaged over its neighbors."""
    ordered = sorted(colors, key=luminance)
    index = round(t * (len(ordered) - 1))
    window = ordered[max(0, index - 1):index + 2]
    return tuple(round(sum(c[i] for c in window) / len(window)) for i in range(3)) + (255,)


def shade(color, template_luminance):
    """Moves the color halfway to the template's brightness, keeping its hue, so every item keeps the outline."""
    current = max(1.0, luminance(color))
    scale = (current + template_luminance) / 2 / current
    return tuple(min(255, round(v * scale)) for v in color[:3]) + (255,)


def draw(ore, shapes):
    shape = shapes[SHAPE[ORES[ore]]]
    template = [c for c in pixels(shape) if c[3]]
    template_groups = hue_groups(sorted(set(template), key=luminance))
    ore_groups = hue_groups(ore_pixels(ore))
    lookup = {}
    for index, group in enumerate(template_groups):
        target = ore_groups[min(index, len(ore_groups) - 1)]
        levels = sorted(group, key=luminance)
        for rank, color in enumerate(levels):
            lookup[color] = shade(ramp(target, rank / max(1, len(levels) - 1)), luminance(color))
    image = Image.new("RGBA", shape.size)
    image.putdata([lookup[c] if c[3] else (0, 0, 0, 0) for c in pixels(shape)])
    return image


def main():
    with zipfile.ZipFile(VANILLA) as jar:
        shapes = {name: Image.open(BytesIO(jar.read(f"assets/minecraft/textures/item/{name}.png"))).convert("RGBA")
                  for name in set(SHAPE.values())}
    sheet = Image.new("RGBA", (16 * 2 * 8 + 8, len(ORES) * 72), (48, 48, 48, 255)) if "--sheet" in sys.argv else None
    for row, ore in enumerate(ORES):
        item = raw_id(ore)
        image = draw(ore, shapes)
        image.save(ASSETS / "textures/item" / f"{item}.png")
        model = {"parent": "minecraft:item/generated", "textures": {"layer0": f"foundation:item/{item}"}}
        (ASSETS / "models/item" / f"{item}.json").write_text(json.dumps(model, indent=2) + "\n")
        if sheet:
            path, _ = ore_texture(ore)
            block = Image.open(path).convert("RGBA").crop((0, 0, 16, 16))
            sheet.paste(block.resize((64, 64), Image.NEAREST), (4, row * 72 + 4))
            sheet.alpha_composite(image.resize((64, 64), Image.NEAREST), (136, row * 72 + 4))
        print(item)
    recipes = ROOT / "src/main/resources/data/foundation/recipe"
    for metal, ingot in INGOTS.items():
        sources = [{"item": f"foundation:{raw_id(ore)}"} for ore, m in ORES.items() if m == metal]
        for kind, time in (("smelting", 200), ("blasting", 100)):
            recipe = {"type": f"minecraft:{kind}", "category": "misc", "cookingtime": time, "experience": 0.7,
                      "ingredient": sources, "result": {"count": 1, "id": ingot}}
            name = f"{ingot.split(':')[1]}_from_{kind}_raw_ores.json"
            (recipes / name).write_text(json.dumps(recipe, indent=2) + "\n")
    if sheet:
        sheet.save(sys.argv[sys.argv.index("--sheet") + 1])


if __name__ == "__main__":
    main()
