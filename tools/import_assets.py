#!/usr/bin/env python3
"""Bulk-copies textures (with .mcmeta), sounds and OBJ/MTL models from the 1.12.2 sources into
assets/bisquitspace and records where each file went in tools/asset_map.json.

textures/blocks -> textures/block, textures/items -> textures/item, everything lowercased.
When two sources want the same path with different bytes, the later one gets a _<source> suffix.
OBJ and MTL files go to models/obj/. Re-running is idempotent."""
import json
import re
import shutil

from assetlib import ASSET_MAP, ASSETS, SOURCES

RENAMES = {"textures/blocks/": "textures/block/", "textures/items/": "textures/item/"}


def destination(relative):
    relative = relative.lower()
    for old, new in RENAMES.items():
        if relative.startswith(old):
            return new + relative[len(old):]
    if relative.endswith((".obj", ".mtl")):
        return "models/obj/" + relative[len("models/"):]
    return relative


def main():
    mapping, written, collisions = {}, {}, []
    for namespace, (root, suffix) in SOURCES.items():
        files = [p for kind in ("textures", "sounds", "models") for p in sorted((root / kind).rglob("*")) if p.is_file()]
        for source in files:
            relative = source.relative_to(root).as_posix()
            if relative.startswith("models/") and not relative.lower().endswith((".obj", ".mtl")):
                continue
            if not relative.lower().endswith((".png", ".ogg", ".obj", ".mtl")):
                continue
            target = destination(relative)
            data = source.read_bytes()
            if target in written and written[target] != data:
                stem, dot, extension = target.rpartition(".")
                target = f"{stem}_{suffix}{dot}{extension}"
                collisions.append(f"{namespace}:{relative} -> {target}")
            written[target] = data
            mapping[f"{namespace}:{relative.lower()}"] = target
            out = ASSETS / target
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(data)
            meta = source.with_name(source.name + ".mcmeta")
            if meta.exists():
                shutil.copyfile(meta, out.with_name(out.name + ".mcmeta"))

    # MTL files name their textures as namespace:path; point them at the new locations.
    for mtl in (ASSETS / "models/obj").rglob("*.mtl"):
        def fix(match):
            namespace, path = match.group(2), match.group(3)
            new = mapping.get(f"{namespace}:textures/{path.lower()}.png")
            return f"{match.group(1)}bisquitspace:{new[len('textures/'):-len('.png')]}" if new else match.group(0)
        mtl.write_text(re.sub(r"(map_K[da]\s+)([a-z0-9_]+):(\S+)", fix, mtl.read_text(errors="replace")))

    ASSET_MAP.write_text(json.dumps(mapping, indent=0, sort_keys=True))
    print(f"{len(mapping)} files imported, {len(collisions)} renamed on collision")
    for line in collisions:
        print("  " + line)


if __name__ == "__main__":
    main()
