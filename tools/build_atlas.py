#!/usr/bin/env python3
"""Writes assets/minecraft/atlases/blocks.json so that textures used by OBJ models but stored outside
textures/block and textures/item (which the block atlas already covers) are stitched into the block atlas.
Scans every .mtl under models/obj. Re-run after adding OBJ models."""
import json
import re

from assetlib import ASSETS, MOD_ID

textures = set()
for mtl in sorted((ASSETS / "models/obj").rglob("*.mtl")):
    for namespace, path in re.findall(r"map_K[da]\s+([a-z0-9_]+):(\S+)", mtl.read_text(errors="replace")):
        if namespace == MOD_ID and not path.startswith(("block/", "item/")):
            if (ASSETS / "textures" / f"{path}.png").is_file():
                textures.add(path)
            else:
                print(f"missing texture {path} (from {mtl.name})")

out = ASSETS.parent / "minecraft/atlases/blocks.json"
out.parent.mkdir(parents=True, exist_ok=True)
sources = [{"type": "single", "resource": f"{MOD_ID}:{path}"} for path in sorted(textures)]
out.write_text(json.dumps({"sources": sources}, indent=2) + "\n")
print(f"{len(sources)} OBJ textures added to the block atlas")
