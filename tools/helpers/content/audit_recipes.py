#!/usr/bin/env python3
"""Re-extract legacy crafting/smelting recipes and compare every manifest conversion.

Read-only. Machine recipes require their own source inventories and manual review.
"""
import json
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'tools'))
import convert_recipes as recipes

POWERED = {'battery', 'advanced_battery', 'modern_battery', 'extra_battery', 'ultimate_battery',
           'jetpack', 'gas_extractor', 'geo_scanner', 'space_suit_head', 'space_suit_chest',
           'space_suit_legs', 'space_suit_feet', 'space_suit_light_head', 'space_suit_light_chest',
           'space_suit_light_legs', 'space_suit_light_feet'}


class StateConverter(recipes.Converter):
    def item(self, stack):
        if stack.item == 'galacticraftcore:basic_item' and 15 <= stack.meta <= 18:
            return 'bisquitspace:dehydrated_' + ('apple', 'carrot', 'melon', 'potato')[stack.meta - 15]
        if stack.item.startswith('galacticraftcore:space_glass_') and stack.meta == 1:
            return super().item(recipes.Stack(stack.item + '_tin'))
        if stack.item == 'galacticraftcore:emergency_box' and stack.meta == 1:
            return 'bisquitspace:emergency_post'
        try:
            return super().item(stack)
        except recipes.MissingId:
            name = super().item(recipes.Stack(stack.item))
            path = name.split(':')[1]
            if path in POWERED or 'canister' in path or 'oxygen_tank' in path:
                return name
            raise

    def components(self, item, meta, result=False):
        path = item.split(':')[1]
        if path in POWERED:
            if result:
                return {'!bisquitspace:energy': {}}
            if meta > 0:
                return {}
            capacities = {'battery': 15000, 'advanced_battery': 60000, 'modern_battery': 120000,
                          'extra_battery': 180000, 'ultimate_battery': 300000}
            return {'bisquitspace:energy': int(capacities[path] * 0.625)} if path in capacities else {}
        if 'oxygen_tank' in path:
            return {'minecraft:damage': meta}
        if 'canister' in path:
            if meta == 1001:
                return {'!bisquitspace:canister_contents': {}} if result else {}
            fluid = {'fuel_canister': 'fuel', 'oil_canister': 'oil', 'liquid_nitrogen_canister': 'liquid_nitrogen',
                     'liquid_oxygen_canister': 'liquid_oxygen', 'methane_canister': 'methane',
                     'ethane_canister': 'ethane'}.get(path)
            if fluid:
                return {'bisquitspace:canister_contents': {'id': 'bisquitspace:' + fluid, 'amount': 1001 - meta}}
        if path == 'emergency_post' and meta == 1:
            return {'minecraft:block_state': {'kit': 'true'}}
        return None

    def ingredient(self, value):
        if isinstance(value, list):
            return [self.ingredient(v) for v in value]
        if 'item' in value and value.get('data', 0) != 32767:
            item = self.item(recipes.Stack(value['item'], value.get('data', 0)))
            components = self.components(item, value.get('data', 0))
            if components is not None:
                return {'type': 'neoforge:components', 'items': item, 'components': components, 'strict': not components}
        return super().ingredient(value)

    def recipe(self, old):
        data = super().recipe(old)
        components = self.components(data['result']['id'], old.result.meta, result=True)
        if components is not None:
            data['result']['components'] = components
        if data['result']['id'] in ('bisquitspace:aluminum_wire', 'bisquitspace:battery'):
            data['type'] = 'bisquitspace:quick_crafting'
        return data


def entries():
    for path in sorted((ROOT / 'tools/manifest').glob('*.json')):
        data = json.loads(path.read_text())
        if not isinstance(data, dict):
            continue
        for kind in ('blocks', 'items'):
            if isinstance(data.get(kind), list):
                yield from data[kind]


def compare():
    recipes.content_entries = entries
    symbols = recipes.registry_symbols()
    legacy = recipes.json_recipes() + recipes.java_recipes(symbols)
    converter = StateConverter()
    manifest = json.loads(recipes.MANIFEST.read_text())
    by_source = {entry['source']: entry for entry in manifest}
    compared, different, unrecorded, skipped = [], [], [], []
    for recipe in legacy:
        entry = by_source.get(recipe.source)
        if recipe.reason:
            skipped.append({'source': recipe.source, 'reason': recipe.reason})
            continue
        if 'CanisterRecipes' in recipe.source or 'CanisterRecipes' in str(recipe.data):
            continue
        if 'CanisterRecipes' in str(entry):
            continue
        if recipe.result.item.startswith('galacticraftcore:oxygen_tank_') and '/RecipeManagerAsteroids' in recipe.source:
            continue
        if entry is None:
            unrecorded.append(recipe.source)
            continue
        if entry.get('file', '').endswith('oxygen_refill.json'):
            continue
        try:
            expected = converter.recipe(recipe)
        except recipes.MissingId as error:
            different.append({'source': recipe.source, 'reason': 'Unresolved old alias: ' + str(error)})
            continue
        if 'file' not in entry:
            different.append({'source': recipe.source, 'reason': entry.get('reason', 'no file'), 'expected': expected})
            continue
        path = ROOT / entry['file']
        actual = json.loads(path.read_text()) if path.exists() else None
        if actual != expected:
            different.append({'source': recipe.source, 'file': entry['file'], 'expected': expected, 'actual': actual})
        else:
            compared.append(entry['file'])
        if 'blasting_file' in entry:
            expected = dict(expected, type='minecraft:blasting', cookingtime=100)
            actual = json.loads((ROOT / entry['blasting_file']).read_text())
            if expected != actual:
                different.append({'source': recipe.source, 'file': entry['blasting_file'], 'expected': expected, 'actual': actual})
    return {'old': len(legacy), 'manifest': len(manifest), 'matched': len(compared), 'different': different,
            'unrecorded': unrecorded, 'skipped': skipped, 'kinds': dict(Counter(recipe.kind for recipe in legacy))}


if __name__ == '__main__':
    print(json.dumps(compare(), indent=2))
