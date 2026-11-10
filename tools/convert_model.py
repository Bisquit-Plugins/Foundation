#!/usr/bin/env python3
"""Copies 1.12 model JSON files into assets/bisquitspace/models, rewriting texture and parent references.

usage: convert_model.py <source.json> <models-relative target, e.g. block/tin_ore> [more pairs...]

Texture references go through tools/asset_map.json. Parents in an old mod namespace are rewritten to
bisquitspace:<same path>; convert the parent too if it is not a vanilla model."""
import json
import sys
from pathlib import Path

from assetlib import ASSETS, MOD_ID, SOURCES, map_texture


def convert(source, target):
    model = json.loads(Path(source).read_text())
    if "textures" in model:
        model["textures"] = {key: map_texture(value) for key, value in model["textures"].items()}
    for key in ("parent", "model"):
        value = model.get(key)
        if isinstance(value, str) and value.partition(":")[0] in SOURCES:
            model[key] = f"{MOD_ID}:{value.partition(':')[2]}"
    for override in model.get("overrides", []):
        namespace, _, path = override.get("model", "").rpartition(":")
        if namespace in SOURCES:
            override["model"] = f"{MOD_ID}:{path}"
    out = ASSETS / "models" / f"{target}.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(model, indent=2) + "\n")


if __name__ == "__main__":
    arguments = sys.argv[1:]
    if not arguments or len(arguments) % 2:
        sys.exit(__doc__)
    for source, target in zip(arguments[::2], arguments[1::2]):
        convert(source, target)
