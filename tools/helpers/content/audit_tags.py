#!/usr/bin/env python3
"""Compare every resolvable legacy ore dictionary membership with generated tags."""
import json
import re
from collections import defaultdict
from pathlib import Path

import audit_recipes

legacy = audit_recipes.recipes
legacy.content_entries = audit_recipes.entries
ROOT = audit_recipes.ROOT


def compare():
    converter = audit_recipes.StateConverter()
    symbols = legacy.registry_symbols()
    expected, excluded, dynamic = defaultdict(set), [], []
    for root in (legacy.GC, legacy.GS, legacy.REFERENCE / 'AsmodeusCore-src', legacy.REFERENCE / 'AsmodeusCore-decompiled'):
        for path in sorted(root.rglob('*.java')):
            text = legacy.uncomment(path.read_text())
            for match in re.finditer(r'OreDictionary\.registerOre\(', text):
                args = legacy.split_args(legacy.call_body(text, match.end()))
                if not args[0].startswith('"'):
                    dynamic.append({'file': str(path.relative_to(legacy.REFERENCE)), 'expression': args[0]})
                    continue
                ore = json.loads(args[0])
                expr = args[1]
                expr = expr.replace('EnumBlockBasicMoon.MOON_TURF.getMeta()', '5')
                if expr == 'ingotNew':
                    continue
                expr = re.sub(r'new ItemStack\((\w+)(?=\s*[,\)])', lambda m: 'new ItemStack(' + path.stem + '.' + m[1], expr)
                try:
                    if expr.startswith('BlockBasicVenus.EnumBlockBasicVenus.'):
                        enum = expr.split('.')[2]
                        venus = (legacy.GC / 'planets/venus/blocks/BlockBasicVenus.java').read_text()
                        stack = legacy.Stack('galacticraftplanets:venus', int(re.search(r'\b' + enum + r'\((\d+)', venus)[1]))
                    else:
                        stack = legacy.java_value(expr, symbols)
                    values = converter.ingredient(stack.ingredient())
                    for value in values if isinstance(values, list) else [values]:
                        expected[legacy.ore_tag(ore)].add(value['item'])
                except (ValueError, KeyError) as error:
                    excluded.append({'file': str(path.relative_to(legacy.REFERENCE)), 'ore': ore, 'expression': expr, 'reason': str(error)})
    names = (legacy.GC / 'core/items/ItemBasic.java').read_text().split('String[] names =', 1)[1].split('};', 1)[0]
    for meta, name in enumerate(re.findall(r'"([^"]+)"', names)):
        if any(word in name for word in ('ingot', 'compressed', 'wafer')):
            ore = re.sub(r'_([a-z])', lambda m: m[1].upper(), name)
            expected[legacy.ore_tag(ore)].add(converter.item(legacy.Stack('galacticraftcore:basic_item', meta)))
    expected['bisquitspace:item_silicon'].add('bisquitspace:raw_silicon')

    def members(tag, registry, seen=None):
        seen = set() if seen is None else seen
        if tag in seen:
            return set()
        seen.add(tag)
        namespace, name = tag.split(':')
        values = set()
        for base in ('src/generated/resources', 'src/main/resources'):
            path = ROOT / base / 'data' / namespace / 'tags' / registry / (name + '.json')
            if not path.exists():
                continue
            for value in json.loads(path.read_text())['values']:
                value = value['id'] if isinstance(value, dict) else value
                values.update(members(value[1:], registry, seen) if value.startswith('#') else [value])
        return values

    missing = []
    blocks = set()
    for path in (ROOT / 'tools/manifest').glob('*.json'):
        data = json.loads(path.read_text())
        if isinstance(data, dict) and isinstance(data.get('blocks'), list):
            blocks.update('bisquitspace:' + entry['id'] for entry in data['blocks'])
    for tag, ids in sorted(expected.items()):
        for registry in ('item', 'block'):
            wanted = ids if registry == 'item' else ids & blocks
            absent = wanted - members(tag, registry)
            if absent:
                missing.append({'registry': registry, 'tag': tag, 'ids': sorted(absent)})
    return {'compared': len(expected), 'memberships': sum(map(len, expected.values())), 'missing': missing,
            'excluded': excluded, 'dynamic': dynamic, 'expected': {tag: sorted(ids) for tag, ids in sorted(expected.items())}}


if __name__ == '__main__':
    print(json.dumps(compare(), indent=2))
