"""Convert the three legacy machine recipe registries without writing outside this feature."""
from pathlib import Path
import json
import re
import sys

ROOT = Path(__file__).resolve().parents[7]
sys.path.insert(0, str(ROOT / 'tools'))
import convert_recipes as legacy

symbols = legacy.registry_symbols()
converter = legacy.Converter()
PACKAGE = Path(__file__).parent
OUT = ROOT / 'src/main/resources/data/bisquitspace/recipe'
inventory = []
files = {}


def value(expr):
    expr = expr.replace('.setContainerItem(null)', '')
    if expr.endswith('.getMaxDamage())'):
        expr = re.sub(r', [\w.]+\.getMaxDamage\(\)\)', ', 0)', expr)
    return legacy.java_value(expr, symbols)


def ingredient(expr):
    item = value(expr)
    if isinstance(item, legacy.Stack) and ('canister' in item.item or 'ox_tank' in item.item):
        item = legacy.Stack(item.item, 0, item.count)
    return converter.ingredient(item.ingredient() if isinstance(item, legacy.Stack) else item)


def stack(expr):
    if expr == 'ItemStack.EMPTY':
        return None
    item = value(expr)
    try:
        name = converter.item(item)
    except legacy.MissingId:
        # Canister damage represents fullness rather than a flattened variant.
        if 'canister' in item.item:
            name = converter.item(legacy.Stack(item.item))
        else:
            raise
    if name == 'minecraft:log':
        name = 'minecraft:oak_log'
    result = dict(id=name, count=item.count)
    if item.item == 'galacticraftcore:schematic' and item.count > 1:
        # The legacy duplication output is a pair even though the modern item is unstackable.
        result['components'] = {'minecraft:max_stack_size': item.count}
    return result


def emit(kind, source, name, data):
    base = name
    n = 2
    while (kind, name) in files:
        name = f'{base}_{n}'
        n += 1
    files[kind, name] = data
    legacy.save_json(OUT / kind / (name + '.json'), data)
    inventory.append(dict(kind=kind, source=source, id=f'{kind}/{name}'))


def assembly(body, shaped, source):
    args = legacy.split_args(body)
    result = stack(args.pop(0))
    if shaped:
        content = args[0].removeprefix('new Object[]{').removesuffix('}')
        args = legacy.split_args(content)
        pattern = []
        while args and args[0].startswith('"'):
            pattern.append(json.loads(args.pop(0)))
        key = {args[i][1]: ingredient(args[i + 1]) for i in range(0, len(args), 2)}
        inputs = [key.get(c, []) for row in pattern for c in row]
    else:
        inputs = [ingredient(a) for a in args]
    emit('assembling', source, result['id'].split(':')[1], dict(type='bisquitspace:assembling', ingredients=inputs, shaped=shaped, result=result))


text = legacy.uncomment((legacy.GS / 'systems/SolarSystem/planets/overworld/recipes/CraftingRecipesOverworld.java').read_text())
for match in re.finditer(r'\bAssemblyRecipes\.(addRecipe|addShapelessRecipe)\(', text):
    body = legacy.call_body(text, match.end())
    variants = range(6) if 'GSItems.SCHEMATICS, 2, i' in body else range(3) if '5 * i +' in body else [None]
    for i in variants:
        expanded = body
        if i is not None:
            expanded = re.sub(r'5 \* i \+ (\d+)', lambda m: str(5 * i + int(m[1])), expanded)
            expanded = re.sub(r'\bi\b', str(i), expanded)
        assembly(expanded, match[1] == 'addRecipe', f'CraftingRecipesOverworld.java:{text[:match.start()].count(chr(10)) + 1}' + (f' i={i}' if i is not None else ''))

for path in sorted(legacy.GS.rglob('*.java')):
    if '/integration/' in str(path):
        continue
    text = legacy.uncomment(path.read_text())
    for match in re.finditer(r'RecyclerRecipes\.recycling\(\)\.addNewRecipe\(', text):
        source = f'{path.relative_to(legacy.GS)}:{text[:match.start()].count(chr(10)) + 1}'
        args = legacy.split_args(legacy.call_body(text, match.end()))
        try:
            inp = stack(args[0])
            primary = stack(args[1])
            secondary = stack(args[2]) if len(args) == 6 else None
            chance = int(args[3] if len(args) == 6 else args[2]) if len(args) > 3 else 100
            chance2 = int(args[4]) if len(args) == 6 else 100
            fluid = args[-1]
            data = dict(type='bisquitspace:recycling', ingredient={'item': inp['id']}, count=inp['count'], outputs=[])
            if primary:
                data['outputs'].append(dict(stack=primary, chance=chance))
            if secondary:
                data['outputs'].append(dict(stack=secondary, chance=chance2))
            if fluid != 'null':
                amount = int(re.search(r',\s*(\d+)\s*\)', fluid)[1])
                fluid_name = re.search(r'"([^"]+)"', fluid)
                name = fluid_name[1] if fluid_name else re.search(r'(?:GSFluids|FluidRegistry)\.(\w+)', fluid)[1]
                names = {'WATER': 'minecraft:water', 'Helium3': 'bisquitspace:helium_3', 'Ethane': 'bisquitspace:ethane', 'sulphuricacid': 'bisquitspace:sulphuric_acid'}
                data['fluid'] = dict(id=names.get(name, 'bisquitspace:' + name.lower()), amount=amount)
            emit('recycling', source, inp['id'].split(':')[1], data)
        except (ValueError, KeyError) as error:
            inventory.append(dict(kind='recycling', source=source, missing=str(error)))

for tier, rocket, first, key in [(3, 'AsteroidsItems.tier3Rocket', 0, 2), (4, 'GSItems.ROCKET_TIER_4', 5, 8), (5, 'GSItems.ROCKET_TIER_5', 10, 9), (6, 'GSItems.ROCKET_TIER_6', 15, 10)]:
    for chests in range(4):
        inputs = [ingredient(f'new ItemStack(GSItems.ROCKET_PARTS, 1, {first + part})') for part in (0, 1, 1, 2, 3, 3, 4, 4)]
        inputs.append(ingredient(f'new ItemStack(GSItems.ROCKET_MODULES, 1, {key})'))
        inputs.extend([{'item': 'minecraft:chest'}] * chests)
        result = stack(f'new ItemStack({rocket}, 1, {chests})')
        emit('rocket_assembling', f'CraftingRecipesOverworld.addRocketRecipe tier={tier} chests={chests}', f'tier_{tier}_{chests}', dict(type='bisquitspace:rocket_assembling', ingredients=inputs, result=result))

legacy.save_json(PACKAGE / 'recipe_inventory.json', inventory)
lines = ['package host.bisquit.space.gsmachine.test', '', 'internal val machineRecipeIds = listOf(']
lines += [f'    "{kind}/{name}",' for kind, name in sorted(files)]
lines += [')', '']
(PACKAGE / 'test').mkdir(exist_ok=True)
(PACKAGE / 'test/RecipeIds.kt').write_text('\n'.join(lines))
for kind in ('assembling', 'recycling', 'rocket_assembling'):
    print(kind, 'old', sum(e['kind'] == kind for e in inventory), 'files', sum(k == kind for k, _ in files))
for entry in inventory:
    if 'missing' in entry:
        print(entry)
