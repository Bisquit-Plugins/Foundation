#!/usr/bin/env python3
"""Adds keys taken from the 1.12 .lang files to an existing module's language fragments, for every locale that has them,
keeping the fragment's other entries (convert_lang.py rewrites whole fragments instead).

usage: add_lang.py <module> <old key>=<new key> ..."""
import json
import sys

from assetlib import ROOT, SOURCES, read_lang


def main(module, pairs):
    key_map = dict(pair.split("=", 1) for pair in pairs)
    found = set()
    for root, _ in SOURCES.values():
        for lang in sorted((root / "lang").glob("*.lang")):
            entries = {key_map[k]: v for k, v in read_lang(lang).items() if k in key_map}
            if not entries:
                continue
            path = ROOT / "src/main/lang" / module / f"{lang.stem.lower()}.json"
            fragment = json.loads(path.read_text()) if path.exists() else {}
            for key, value in entries.items():
                fragment.setdefault(key, value)
            found |= set(entries) if lang.stem.lower() == "en_us" else set()
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(json.dumps(dict(sorted(fragment.items())), indent=2, ensure_ascii=False) + "\n")
    for key in sorted(set(key_map.values()) - found):
        print(f"not in en_us: {key}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])
