#!/usr/bin/env python3
"""Re-extract compressor and GalaxySpace assembly/recycling recipes without writes."""
import json
import re
from pathlib import Path

import audit_recipes

legacy = audit_recipes.recipes
legacy.content_entries = audit_recipes.entries
ROOT = audit_recipes.ROOT
legacy.MAX_DAMAGE['GSItems.GEOLOGICAL_SCANNER'] = 100
symbols = legacy.registry_symbols()
converter = audit_recipes.StateConverter()
expected = []


def value(expr):
    expr = {'meteoricIronIngot': 'new ItemStack(GCItems.itemBasicMoon, 1, 0)',
            'titaniumIngot': 'new ItemStack(AsteroidsItems.basicItem, 1, 0)',
            'platingTier3': 'new ItemStack(AsteroidsItems.basicItem, 1, 5)'}.get(expr, expr)
    expr = re.sub(r'Item\.getItemFromBlock\((\w+\.\w+)\)', r'\1', expr).replace('ItemBasicGS.BasicItems.', 'BasicItems.')
    return legacy.java_value(expr.replace('.setContainerItem(null)', ''), symbols)


def ingredient(expr):
    item = value(expr)
    return converter.ingredient(item.ingredient() if isinstance(item, legacy.Stack) else item)


def stack(expr):
    if expr == 'ItemStack.EMPTY':
        return None
    old = value(expr)
    item = converter.item(old)
    item = 'minecraft:oak_log' if item == 'minecraft:log' else item
    result = {'id': item, 'count': old.count}
    components = converter.components(item, old.meta, result=True)
    if components is not None:
        result['components'] = components
    if old.count > 1 and (item.startswith('bisquitspace:schematic_') or item.endswith('_schematic')):
        result.setdefault('components', {})['minecraft:max_stack_size'] = old.count
    return result


def emit(kind, source, name, data):
    expected.append({'kind': kind, 'source': source, 'name': name, 'expected': data})


def shaped(args):
    pattern = []
    while args and args[0].startswith('"'):
        pattern.append(json.loads(args.pop(0)))
    keys = {args[i].strip("'"): ingredient(args[i + 1]) for i in range(0, len(args), 2)}
    return pattern, keys


def assembly(body, is_shaped, source):
    args = legacy.split_args(body)
    result = stack(args.pop(0))
    if is_shaped:
        pattern, key = shaped(legacy.split_args(args[0].split('{', 1)[1].rsplit('}', 1)[0]))
        inputs = [key.get(c, []) for row in pattern for c in row]
    else:
        inputs = [ingredient(a) for a in args]
    emit('assembling', source, result['id'].split(':')[1], {'type': 'bisquitspace:assembling', 'ingredients': inputs, 'shaped': is_shaped, 'result': result})


def normalize(value):
    if isinstance(value, list):
        normalized = [normalize(v) for v in value]
        if len(normalized) == 2 and all(isinstance(v, dict) for v in normalized):
            tag = next((v['tag'] for v in normalized if 'tag' in v), '')
            item = next((v['item'] for v in normalized if 'item' in v), '')
            materials = {'copper': 'copper', 'tin': 'tin', 'aluminum': 'aluminum', 'cobalt': 'cobaltum',
                         'magnesium': 'magnesium', 'nickel': 'nickel'}
            if tag.startswith('c:ingots/') and item == 'bisquitspace:' + materials.get(tag.removeprefix('c:ingots/'), '?') + '_ingot':
                return {'tag': tag}
        return normalized[0] if len(normalized) == 1 else normalized
    if isinstance(value, dict):
        result = {k: normalize(v) for k, v in value.items()}
        if result.get('components') == {'!bisquitspace:energy': {}}:
            result.pop('components')
        if result.get('shaped') is False:
            result.pop('shaped')
        if result.get('type') in ('bisquitspace:compressing_shapeless', 'bisquitspace:rocket_assembling') or value.get('shaped') is False:
            result['ingredients'] = sorted(result['ingredients'], key=lambda v: json.dumps(v, sort_keys=True))
        return result
    return value


def compare():
    expected.clear()
    helper = (ROOT / 'tools/helpers/gsmachine/convert_recipes.py').read_text()
    loops = helper[helper.index('text = legacy.uncomment'):helper.index("legacy.save_json(PACKAGE / 'recipe_inventory.json'")]
    loops = loops.replace("ingredient={'item': inp['id']}", 'ingredient=ingredient(args[0])')
    exec(loops, globals())
    gs_count = len(expected)
    for path in [legacy.GC / p for p in ('core/recipe/RecipeManagerGC.java', 'planets/mars/recipe/RecipeManagerMars.java', 'planets/asteroids/recipe/RecipeManagerAsteroids.java')] + [legacy.GS / 'systems/SolarSystem/planets/overworld/recipes/CraftingRecipesOverworld.java']:
        text = legacy.uncomment(path.read_text())
        for match in re.finditer(r'CompressorRecipes\.(addRecipe|addShapelessRecipe)\(', text):
            args = legacy.split_args(legacy.call_body(text, match.end()))
            result = stack(args.pop(0))
            kind = 'compressing_shaped' if match[1] == 'addRecipe' else 'compressing_shapeless'
            if kind == 'compressing_shaped':
                pattern, key = shaped(args)
                data = {'pattern': pattern, 'key': key}
            else:
                data = {'ingredients': [ingredient(arg) for arg in args]}
            data.update(type='bisquitspace:' + kind, result=result)
            emit('compressing', f'{path.relative_to(legacy.REFERENCE)}:{text[:match.start()].count(chr(10)) + 1}', result['id'].split(':')[1], data)
    circuit_paths = [legacy.GC / p for p in ('core/recipe/RecipeManagerGC.java', 'planets/venus/recipe/RecipeManagerVenus.java')]
    circuit_paths += [legacy.GS / p for p in ('systems/SolarSystem/planets/overworld/recipes/CraftingRecipesOverworld.java',
                     'systems/BarnardsSystem/moons/barnarda_c1/recipes/CraftingRecipesBarnarda_C1.java')]
    for path in circuit_paths:
        text = legacy.uncomment(path.read_text())
        variables = dict(re.findall(r'ItemStack\s+(\w+)\s*=\s*([^;]+);', text))
        for match in re.finditer(r'CircuitFabricatorRecipes\.addRecipe\(', text):
            output, inputs = legacy.split_args(legacy.call_body(text, match.end()))
            result = stack(variables.get(output, output))
            inputs = legacy.call_body(inputs, inputs.index('(') + 1)
            ingredients = [ingredient(variables.get(expr, expr)) for expr in legacy.split_args(inputs)]
            ingredients = [{'tag': 'bisquitspace:item_silicon'} if v == {'item': 'bisquitspace:raw_silicon'} else v for v in ingredients]
            emit('circuit_fabricating', str(path.relative_to(legacy.REFERENCE)), result['id'].split(':')[1],
                 {'type': 'bisquitspace:circuit_fabricating', 'ingredients': ingredients, 'result': result})
    actual = {str(p.relative_to(ROOT)): json.loads(p.read_text()) for p in (ROOT / 'src/main/resources/data/bisquitspace/recipe').rglob('*.json')}
    unmatched = []
    for entry in expected:
        candidates = [(name, data) for name, data in actual.items() if data.get('type') == entry['expected']['type'] and
                      data.get('result', {}).get('id') == entry['expected'].get('result', {}).get('id') and
                      (entry['kind'] != 'recycling' or data.get('ingredient') == entry['expected'].get('ingredient'))]
        found = next((name for name, data in candidates if normalize(data) == normalize(entry['expected'])), None)
        if found:
            entry['file'] = found
        else:
            unmatched.append(dict(entry, candidates=[name for name, _ in candidates]))
    return {'old': len(expected), 'gs': gs_count, 'compared': len(expected) - len(unmatched), 'different': unmatched,
            'entries': [{k: v for k, v in entry.items() if k != 'expected'} for entry in expected]}


if __name__ == '__main__':
    print(json.dumps(compare(), indent=2))
