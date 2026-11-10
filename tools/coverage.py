#!/usr/bin/env python3
"""Lists 1.12 block and item display names that no new language entry carries, as a rough check for
content that was never ported. Names that changed on purpose, fluids and compat items show up too."""
import json

from assetlib import ROOT, SOURCES, read_lang

new = {}
for fragment in (ROOT / "src/main/lang").glob("*/en_us.json"):
    new.update(json.loads(fragment.read_text()))
have = {value.strip().lower() for value in new.values()}
for namespace, (root, _) in SOURCES.items():
    lang = next(iter(sorted(root.glob("lang/en_[uU][sS].lang"))), None)
    if lang is None:
        continue
    names = {key: value for key, value in read_lang(lang).items() if key.startswith(("tile.", "item.")) and key.endswith(".name")}
    missing = {key: value for key, value in names.items() if value.strip().lower() not in have}
    print(f"{namespace}: {len(names)} old names, {len(missing)} unmatched")
    for key, value in sorted(missing.items()):
        print(f"  {key} = {value}")
