#!/usr/bin/env python3
"""Index manifest variants beside the legacy methods that define their properties.

Writes read-only evidence to /tmp/bisquit-content-audit for manual comparison.
"""
import json
import re
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
REFERENCE = Path('/Users/yolki/IdeaProjects/BisquitSpace')
OUTPUT = Path('/tmp/bisquit-content-audit')
GROUPS = ('core_blocks', 'core_items', 'mars', 'asteroids', 'venus', 'gs_blocks', 'gs_items', 'gs_solar', 'gs_exo')
METHODS = re.compile(r'Hardness|Resistance|Harvest|Material|MapColor|Sound|Light|Slipper|Opaque|FullCube|Bounding|Collision|Replace|Flamma|FireSpread|Tick|Dropped|Drops|Silk|ExpDrop|CreativeTab|SortCategory|EntityCollid|Walk|Plant|Sustain|Grow|Neighbor|neighbor|Added|Rain|StackLimit|MaxDamage|Rarity|Attack|Attribute|Armor|Enchant|Repair|Food|Heal|Saturation|BurnTime|Container|Information|Tooltip|PotionEffect')


def uncomment(text):
    return re.sub(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|/\*.*?\*/|//[^\n]*', lambda m: '\n' * m[0].count('\n') if m[0].startswith('/') else m[0], text, flags=re.S)


def methods(text):
    for match in re.finditer(r'^\s*(?:public|protected|private)\s+(?:(?:static|final|synchronized)\s+)*(?:[\w<>\[\],?]+\s+)?(\w+)\s*\([^;{}]*\)\s*(?:throws[^{}]+)?\{', text, re.M):
        end, depth = match.end(), 1
        while depth and end < len(text):
            depth += (text[end] == '{') - (text[end] == '}')
            end += 1
        yield match[1], text[match.start():end].strip()


def main():
    OUTPUT.mkdir(exist_ok=True)
    sources = defaultdict(list)
    for folder in ('Galacticraft-Legacy/src/main/java', 'GalaxySpace/src/main/java', 'AsmodeusCore-src', 'AsmodeusCore-decompiled'):
        for path in (REFERENCE / folder).rglob('*.java'):
            sources[path.stem].append(path)
    content = '\n'.join(p.read_text() for p in (ROOT / 'src/main/kotlin/host/bisquit/foundation/content').rglob('*.kt'))
    for group in GROUPS:
        data = json.loads((ROOT / 'tools/manifest' / (group + '.json')).read_text())
        chunks = []
        for kind in ('blocks', 'items'):
            classes = defaultdict(list)
            for entry in data.get(kind, []):
                classes[entry['class']].append(entry)
            for cls, entries in classes.items():
                chunks.append('\n### ' + kind + ' ' + cls)
                chunks.extend(f"{e['id']} <- {e['source']}:{e['meta']}" for e in entries)
                paths = sources.get(cls, [])
                if cls == 'ItemBattery':
                    paths = [p for p in paths if ('GalaxySpace' in str(p)) == (group == 'gs_items')]
                for path in paths[:1]:
                    source = uncomment(path.read_text())
                    chunks.append(str(path))
                    chunks.append(next((l for l in source.splitlines() if 'class ' + cls + ' ' in l), ''))
                    for name, body in methods(source):
                        if name == cls or METHODS.search(name):
                            chunks.append(body)
                if not paths:
                    chunks.append('MISSING CLASS')
        (OUTPUT / (group + '.txt')).write_text('\n'.join(chunks) + '\n')
    print(OUTPUT)


if __name__ == '__main__':
    main()
