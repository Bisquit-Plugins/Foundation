#!/usr/bin/env python3
"""Builds language fragments for one module from the 1.12 .lang files, for every locale at once.

usage: convert_lang.py <module> <map.json>

map.json maps old keys to new keys, for example {"tile.basic_block_core.ore_tin.name": "block.bisquitspace.tin_ore"}.
All four source mods are searched. Output: src/main/lang/<module>/<locale>.json, one per locale that has any mapped key."""
import json
import sys
from collections import defaultdict
from pathlib import Path

from assetlib import ROOT, SOURCES, read_lang


def main(module, map_path):
    key_map = json.loads(Path(map_path).read_text())
    locales = defaultdict(dict)
    for root, _ in SOURCES.values():
        for lang in sorted((root / "lang").glob("*.lang")):
            for key, value in read_lang(lang).items():
                if key in key_map:
                    locales[lang.stem.lower()].setdefault(key_map[key], value)
    out = ROOT / "src/main/lang" / module
    out.mkdir(parents=True, exist_ok=True)
    for locale, entries in sorted(locales.items()):
        (out / f"{locale}.json").write_text(json.dumps(dict(sorted(entries.items())), indent=2, ensure_ascii=False) + "\n")
    missing = sorted(set(key_map) - {old for old, new in key_map.items() if new in locales.get("en_us", {})})
    print(f"{module}: {len(locales)} locales, {len(locales.get('en_us', {}))}/{len(key_map)} keys found in en_us")
    for key in missing:
        print("  not in en_us: " + key)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
