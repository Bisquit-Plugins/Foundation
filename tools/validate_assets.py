#!/usr/bin/env python3
"""Checks that every registered block and item has what it needs to show up correctly in game:
a blockstate, models that resolve, textures that exist, a client item (items/<id>.json) whose models resolve, an
en_us name and a loot table.

usage: validate_assets.py [module ...]     (no arguments: all modules)

Reads src/generated/content-report.json, so run `tools/gradle.sh runData` first. Exits 1 if anything is missing."""
import json
import sys

from assetlib import MOD_ID, ROOT, VANILLA

RESOURCE_ROOTS = [ROOT / "src/main/resources", ROOT / "src/generated/resources"]
VANILLA_ASSETS = VANILLA / "assets/minecraft"


def vanilla_has(relative):
    """Whether a file exists in the vanilla client resources, so 1.12 texture and model names that were renamed are caught."""
    return not VANILLA_ASSETS.is_dir() or (VANILLA_ASSETS / relative).is_file()


def vanilla_json(relative):
    file = VANILLA_ASSETS / relative
    return json.loads(file.read_text()) if file.is_file() else None


def stair_piece(ref, seen=()):
    """Which vanilla stair model (stairs, inner_stairs or outer_stairs) a model inherits from, if any."""
    namespace, path = split(ref)
    if namespace == "minecraft" and path in ("block/stairs", "block/inner_stairs", "block/outer_stairs"):
        return path
    if namespace == MOD_ID:
        file = find(f"assets/{MOD_ID}/models/{path}.json")
        model = json.loads(file.read_text()) if file else {}
    else:
        model = vanilla_json(f"models/{path}.json") if vanilla_has(f"models/{path}.json") else {}
    parent = (model or {}).get("parent")
    return stair_piece(parent, (*seen, ref)) if parent and parent not in seen else None


_stairs = None


def check_stairs(variants, problems):
    """Compares a stairs blockstate with vanilla's: each facing, half and shape needs the same piece and rotation.
    1.12 blockstates mirror the corners of upside-down stairs, so converted ones get left and right swapped."""
    global _stairs
    if _stairs is None:
        reference = vanilla_json("blockstates/stone_stairs.json")
        _stairs = {frozenset(key.split(",")): value for key, value in reference["variants"].items()} if reference else {}
    def layout(value):
        return stair_piece(value["model"]), value.get("x", 0), value.get("y", 0), value.get("uvlock", False)
    for key, value in variants.items():
        expected = _stairs.get(frozenset(key.split(",")))
        if expected and layout(value) != layout(expected):
            problems.append(f"stairs variant {key} does not match vanilla stone_stairs")


def find(relative):
    return next((root / relative for root in RESOURCE_ROOTS if (root / relative).is_file()), None)


def split(ref):
    namespace, _, path = ref.rpartition(":")
    return namespace or "minecraft", path


def check_model(ref, problems, seen):
    """Follows a model and its parents, reporting missing model files and textures in our namespace."""
    namespace, path = split(ref)
    if namespace == "minecraft" and not path.startswith("builtin/") and not vanilla_has(f"models/{path}.json"):
        problems.append(f"missing vanilla model {ref}")
    if namespace != MOD_ID or ref in seen:
        return
    seen.add(ref)
    file = find(f"assets/{MOD_ID}/models/{path}.json")
    if file is None:
        problems.append(f"missing model {ref}")
        return
    model = json.loads(file.read_text())
    if model.get("loader", "").endswith(":obj"):
        obj_namespace, obj_path = split(model.get("model", ""))
        if obj_namespace == MOD_ID and find(f"assets/{MOD_ID}/{obj_path}") is None:
            problems.append(f"missing obj {model['model']} (from {ref})")
    for texture in model.get("textures", {}).values():
        texture = texture["sprite"] if isinstance(texture, dict) else texture
        texture_namespace, texture_path = split(texture)
        if texture.startswith("#"):
            continue
        if texture_namespace == MOD_ID and find(f"assets/{MOD_ID}/textures/{texture_path}.png") is None:
            problems.append(f"missing texture {texture} (from {ref})")
        if texture_namespace == "minecraft" and not vanilla_has(f"textures/{texture_path}.png"):
            problems.append(f"missing vanilla texture {texture} (from {ref}); it was probably renamed since 1.12")
    if "overrides" in model:
        problems.append(f"model {ref} has overrides, which 26.4 ignores; select models in items/ instead")
    if "parent" in model:
        check_model(model["parent"], problems, seen)


def item_models(node):
    """The models a client item definition shows, following select, condition, range_dispatch and composite."""
    if isinstance(node, list):
        for child in node:
            yield from item_models(child)
    elif isinstance(node, dict):
        if node.get("type", "").removeprefix("minecraft:") == "model":
            yield node["model"]
        elif node.get("type", "").removeprefix("minecraft:") == "special":
            yield node["base"]
        else:
            for key, child in node.items():
                if key in ("model", "on_true", "on_false", "fallback", "cases", "entries", "models"):
                    yield from item_models(child)


def check_item(name, problems):
    file = find(f"assets/{MOD_ID}/items/{name}.json")
    if file is None:
        problems.append("missing client item items/" + name + ".json")
        return
    for model in item_models(json.loads(file.read_text())["model"]):
        check_model(model, problems, set())


def blockstate_models(state):
    def models(value):
        return [entry["model"] for entry in (value if isinstance(value, list) else [value])]
    for variant in state.get("variants", {}).values():
        yield from models(variant)
    for part in state.get("multipart", []):
        yield from models(part["apply"])


def main(wanted):
    report = json.loads((ROOT / "src/generated/content-report.json").read_text())
    lang = {}
    for fragment in sorted((ROOT / "src/main/lang").glob("*/en_us.json")):
        lang.update(json.loads(fragment.read_text()))
    total = 0
    for module, content in report.items():
        if wanted and module not in wanted:
            continue
        problems = []
        for block in content["blocks"]:
            name, found = block["id"], []
            state = find(f"assets/{MOD_ID}/blockstates/{name}.json")
            if state is None:
                found.append("missing blockstate")
            else:
                definition = json.loads(state.read_text())
                variants = definition.get("variants", {})
                if "" in variants and len(variants) > 1:
                    found.append('blockstate has the catch-all variant "" next to others; the client rejects that as overlapping')
                if "facing=east,half=top,shape=inner_left" in variants:
                    check_stairs(variants, found)
                for model in blockstate_models(definition):
                    check_model(model, found, set())
            if block["item"]:
                check_item(name, found)
            if f"block.{MOD_ID}.{name}" not in lang:
                found.append("missing en_us name")
            if block["loot"] and find(f"data/{MOD_ID}/loot_table/blocks/{name}.json") is None:
                found.append("missing loot table")
            problems += [f"block {name}: {problem}" for problem in dict.fromkeys(found)]
        for name in content["items"]:
            found = []
            check_item(name, found)
            if f"item.{MOD_ID}.{name}" not in lang:
                found.append("missing en_us name")
            problems += [f"item {name}: {problem}" for problem in dict.fromkeys(found)]
        print(f"{module}: {len(content['blocks'])} blocks, {len(content['items'])} items, {len(problems)} problems")
        for problem in problems:
            print("  " + problem)
        total += len(problems)
    sys.exit(1 if total else 0)


if __name__ == "__main__":
    main(set(sys.argv[1:]))
