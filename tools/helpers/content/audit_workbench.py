#!/usr/bin/env python3
"""Compare every flattened NASA workbench layout with the legacy input-map writes."""
import json
import re

import audit_machines as machine

legacy = machine.legacy
ROOT = machine.ROOT
legacy.MAX_DAMAGE.update({'GCItems.oxTankLight': 900, 'GSItems.OXYGENTANK_TIER_EPP': 2500})
number = legacy.number


def arithmetic(expr, variables):
    if re.fullmatch(r'[\d\s+*\-]+', expr):
        return eval(expr, {'__builtins__': {}}, {})
    return number(expr, variables)


legacy.number = arithmetic


def extract(text, source, page=None, k=0, i=0):
    maps, entries = {}, []
    text = re.sub(r'if\s*\(k\s*==\s*0\)\s*(input\.put\([^;]+;)\s*else\s*(input\.put\([^;]+;)',
                  lambda m: m[1] if k == 0 else m[2], text)
    text = re.sub(r'\bk\b', str(k), text)
    text = re.sub(r'\bi\b', str(i), text)
    plate = 'new ItemStack(AsteroidsItems.basicItem, 1, 5)' if k == 0 else f'new ItemStack(GSItems.HDP, 1, {k - 1})'
    aliases = {'plate': plate, 'plateTier3': 'new ItemStack(AsteroidsItems.basicItem, 1, 5)',
               'rocketFinsTier2': 'new ItemStack(AsteroidsItems.basicItem, 1, 2)'}
    pattern = re.compile(r'\b(input2?)\s*=\s*new HashMap[^;]*;|\b(input2?)\.put\(|'
                         r'((?:RecipeUtil|MarsUtil|GalacticraftRegistry|GSRecipeUtil)\.(?:addRocketBenchRecipe|addBuggyBenchRecipe|addRocketBenchT2Recipe|adCargoRocketRecipe|addT3RocketRecipe|addAstroMinerRecipe|add\w+Recipe))\(')
    for match in pattern.finditer(text):
        if match[1]:
            copy = re.search(r'\((input2?)\)', match[0])
            maps[match[1]] = dict(maps[copy[1]]) if copy else {}
        elif match[2]:
            slot, expr = legacy.split_args(legacy.call_body(text, match.end()))
            if expr == 'ItemStack.EMPTY':
                maps[match[2]].pop(slot, None)
            else:
                maps[match[2]][slot] = {'tag': 'c:chests/wooden'} if expr == 'woodChest' else machine.ingredient(aliases.get(expr, expr))
        else:
            args = legacy.split_args(legacy.call_body(text, match.end()))
            if args[0].startswith('new NasaWorkbenchRecipe'):
                args = legacy.split_args(legacy.call_body(args[0], args[0].index('(') + 1))
            if len(args) != 2 or args[1] not in maps:
                continue
            result = machine.stack(args[0])
            name = page or {'addRocketBenchRecipe': 'tier_1_rocket', 'addBuggyBenchRecipe': 'moon_buggy',
                            'addRocketBenchT2Recipe': 'tier_2_rocket_gc', 'adCargoRocketRecipe': 'cargo_rocket',
                            'addT3RocketRecipe': 'tier_3_rocket_gc', 'addAstroMinerRecipe': 'astro_miner'}.get(match[3].split('.')[1])
            if name:
                entries.append({'source': source, 'page': name, 'expected': {'type': 'bisquitspace:nasa_workbench',
                                'page': 'bisquitspace:' + name, 'ingredients': dict(maps[args[1]]), 'result': result}})
    return entries


def compare():
    expected = []
    for relative in ('core/recipe/RecipeManagerGC.java', 'planets/mars/recipe/RecipeManagerMars.java', 'planets/asteroids/recipe/RecipeManagerAsteroids.java'):
        path = legacy.GC / relative
        expected += extract(legacy.uncomment(path.read_text()), str(path.relative_to(legacy.REFERENCE)))
    directory = legacy.GS / 'systems/SolarSystem/planets/overworld/recipes/schematic'
    pages = {'Body': 'rocket_body', 'Booster': 'rocket_booster', 'Cone': 'rocket_cone', 'Engine': 'rocket_engine',
             'Fins': 'rocket_fins', 'OxTank': 'oxygen_tank', 'Tier2': 'tier_2_rocket'}
    for cls, page in pages.items():
        path = directory / f'Schematic{cls}Recipe.java'
        text = legacy.uncomment(path.read_text())
        for variant in range(4) if cls != 'OxTank' else range(1):
            expected += extract(text, str(path.relative_to(legacy.REFERENCE)), page,
                                k=variant if cls != 'Tier2' else 0, i=variant)
    expected = list({json.dumps(entry['expected'], sort_keys=True): entry for entry in expected}.values())
    actual = {str(p.relative_to(ROOT)): json.loads(p.read_text()) for p in (ROOT / 'src/main/resources/data/bisquitspace/recipe/nasa_workbench').rglob('*.json')}
    different = []
    for entry in expected:
        candidates = [(name, data) for name, data in actual.items() if data['page'] == entry['expected']['page'] and data['result'] == entry['expected']['result']]
        found = next((name for name, data in candidates if data == entry['expected']), None)
        if found:
            entry['file'] = found
        else:
            different.append(dict(entry, candidates=[name for name, _ in candidates]))
    return {'old': len(expected), 'present': len(actual), 'matched': len(expected) - len(different), 'different': different,
            'entries': [{k: v for k, v in entry.items() if k != 'expected'} for entry in expected]}


if __name__ == '__main__':
    print(json.dumps(compare(), indent=2))
