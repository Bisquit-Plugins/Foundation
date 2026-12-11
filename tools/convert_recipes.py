#!/usr/bin/env python3
"""Inventory legacy crafting/furnace recipes, then convert them using the content manifests.

Run --inventory first. Running without arguments rebuilds the inventory, JSON recipes,
material tag registrations, and the game tests' recipe-id list. Reference trees are read-only.
"""

import argparse
from collections import Counter, defaultdict
from dataclasses import dataclass
import json
from pathlib import Path
import re


ROOT = Path(__file__).resolve().parents[1]
REFERENCE = Path('/Users/yolki/IdeaProjects/BisquitSpace')
GC = REFERENCE / 'Galacticraft-Legacy/src/main/java/micdoodle8/mods/galacticraft'
GS = REFERENCE / 'GalaxySpace/src/main/java/galaxyspace'
ASSETS = REFERENCE / 'Galacticraft-Legacy/src/main/resources/assets'
MANIFEST = ROOT / 'tools/manifest/recipes.json'
OUTPUT = ROOT / 'src/main/resources/data/foundation/recipe'
PACKAGE = ROOT / 'src/main/kotlin/host/bisquit/foundation/recipe'


def uncomment(text):
    return re.sub(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|/\*.*?\*/|//[^\n]*',
                  lambda m: '\n' * m[0].count('\n') if m[0].startswith(('/', '/*')) else m[0],
                  text, flags=re.S)


def split_args(text):
    """Split the small Java expression subset used by the reference registrations."""
    result, start, depth, quote, escape = [], 0, 0, None, False
    for i, char in enumerate(text):
        if quote:
            if escape:
                escape = False
            elif char == '\\':
                escape = True
            elif char == quote:
                quote = None
        elif char in '\"\'':
            quote = char
        elif char in '({[':
            depth += 1
        elif char in ')}]':
            depth -= 1
        elif char == ',' and depth == 0:
            result.append(text[start:i].strip())
            start = i + 1
    if text[start:].strip():
        result.append(text[start:].strip())
    return result


def call_body(text, start):
    depth, quote, escape = 1, None, False
    for i in range(start, len(text)):
        c = text[i]
        if quote:
            if escape:
                escape = False
            elif c == '\\':
                escape = True
            elif c == quote:
                quote = None
        elif c in '\"\'':
            quote = c
        elif c == '(':
            depth += 1
        elif c == ')':
            depth -= 1
            if depth == 0:
                return text[start:i]
    raise ValueError('Unclosed Java call')


def content_entries():
    for path in sorted((ROOT / 'tools/manifest').glob('*.json')):
        if path == MANIFEST:
            continue
        data = json.loads(path.read_text())
        if not isinstance(data, dict):
            continue
        for kind in ('blocks', 'items'):
            entries = data.get(kind, [])
            if isinstance(entries, list):
                yield from entries


def registry_symbols():
    """Resolve Java field names to old registry ids, before looking up any new ids."""
    by_class = defaultdict(set)
    sources = set()
    for entry in content_entries():
        by_class[entry['class']].add(entry['source'])
        sources.add(entry['source'])
    symbols = {}
    registries = [GC / p for p in (
        'core/GCItems.java', 'core/GCBlocks.java', 'planets/mars/items/MarsItems.java',
        'planets/mars/blocks/MarsBlocks.java', 'planets/asteroids/items/AsteroidsItems.java',
        'planets/asteroids/blocks/AsteroidBlocks.java', 'planets/venus/VenusItems.java',
        'planets/venus/VenusBlocks.java')]
    registries += [GS / p for p in (
        'core/GSItems.java', 'core/GSBlocks.java', 'systems/BarnardsSystem/core/BRItems.java',
        'systems/BarnardsSystem/core/BRBlocks.java', 'systems/ACentauriSystem/core/ACBlocks.java')]
    for path in registries:
        text = uncomment(path.read_text())
        namespace = 'galaxyspace' if path.is_relative_to(GS) else (
            'galacticraftcore' if '/core/' in str(path) else 'galacticraftplanets')
        for match in re.finditer(r'\b(\w+)\s*=\s*new\s+(\w+)\s*\(', text):
            field, cls = match.groups()
            args = call_body(text, match.end())
            candidates = {s for s in by_class[cls] if s.startswith(namespace + ':')}
            named = {namespace + ':' + name for name in re.findall(r'"([^" ]+)"', args)}
            if len(candidates & named) == 1:
                candidates &= named
            elif len(named & sources) == 1:
                candidates = named & sources
            if len(candidates) == 1:
                symbols[path.stem + '.' + field] = next(iter(candidates))
    symbols.update({
        'GCItems.ic2compat': 'galacticraftcore:ic2compat',
        'GCBlocks.spaceGlassClear': 'galacticraftcore:space_glass_clear',
        'GCBlocks.spaceGlassVanilla': 'galacticraftcore:space_glass_vanilla',
        'GCBlocks.spaceGlassStrong': 'galacticraftcore:space_glass_strong',
        'GSItems.THERMAL_PADDING_3': 'galaxyspace:thermal_padding_t3',
        'GSItems.THERMAL_PADDING_4': 'galaxyspace:thermal_padding_t4',
        'GSItems.OXYGENTANK_TIER_4': 'galaxyspace:oxygen_tank_4',
        'GSItems.OXYGENTANK_TIER_5': 'galaxyspace:oxygen_tank_5',
        'GSItems.OXYGENTANK_TIER_6': 'galaxyspace:oxygen_tank_6',
        'GSBlocks.OXYGEN_STORAGE_MODULE': 'galaxyspace:oxygen_storage_module_1',
        'GSItems.SPACE_SUIT_HELMET': 'galaxyspace:space_suit_head',
        'GSItems.SPACE_SUIT_BODY': 'galaxyspace:space_suit_chest',
        'GSItems.SPACE_SUIT_LEGGINS': 'galaxyspace:space_suit_legs',
        'GSItems.SPACE_SUIT_BOOTS': 'galaxyspace:space_suit_feet',
        'GSItems.SPACE_SUIT_LIGHT_HELMET': 'galaxyspace:space_suit_light_head',
        'GSItems.SPACE_SUIT_LIGHT_BODY': 'galaxyspace:space_suit_light_chest',
        'GSItems.SPACE_SUIT_LIGHT_LEGGINS': 'galaxyspace:space_suit_light_legs',
        'GSItems.SPACE_SUIT_LIGHT_BOOTS': 'galaxyspace:space_suit_light_feet',
        'GCItems.steelChestplate': 'galacticraftcore:steel_chestplate',
        'BRBlocks.BARNARDA_C_VIOLET_LOG': 'galaxyspace:barnarda_c_test_log',
    })
    return symbols


@dataclass(frozen=True)
class Stack:
    item: str
    meta: int = 0
    count: int = 1

    @property
    def old_id(self):
        return f'{self.item}:{self.meta}'

    def ingredient(self):
        return {'item': self.item, 'data': self.meta}


MAX_DAMAGE = {
    'GCItems.battery': 100,
    'GSItems.ADVANCED_BATTERY': 100, 'GSItems.MODERN_BATTERY': 100,
    'GSItems.EXTRA_BATTERY': 100, 'GSItems.ULTIMATE_BATTERY': 100,
    'GSItems.OXYGENTANK_TIER_4': 3500, 'GSItems.OXYGENTANK_TIER_5': 4000,
    'GSItems.OXYGENTANK_TIER_6': 4500, 'GSItems.JETPACK': 200,
    'GSItems.GAS_EXTRACTOR': 100, 'GSItems.SPACE_SUIT_HELMET': 200,
    'GSItems.SPACE_SUIT_BODY': 200, 'GSItems.SPACE_SUIT_LEGGINS': 200,
    'GSItems.SPACE_SUIT_BOOTS': 200,
}


def number(expr, variables):
    if expr == 'OreDictionary.WILDCARD_VALUE':
        return 32767
    if expr.endswith('.getMaxDamage()'):
        return MAX_DAMAGE[expr.removesuffix('.getMaxDamage()')]
    if expr == 'EnumEnclosedBlockType.ME_CABLE.getMeta()':
        return 13
    if expr in variables:
        return variables[expr]
    return int(expr)


def java_value(expr, symbols, variables=None, block_wildcard=False):
    variables = variables or {}
    if expr.startswith('"'):
        return {'ore': json.loads(expr)}
    if expr.startswith('new ItemStack('):
        args = split_args(call_body(expr, expr.index('(') + 1))
        item = java_value(args[0], symbols)
        return Stack(item.item, number(args[2], variables) if len(args) > 2 else 0,
                     number(args[1], variables) if len(args) > 1 else 1)
    match = re.fullmatch(r'BasicItems\.(\w+)\.getItemStack\((\d*)\)', expr)
    if match:
        text = uncomment((GS / 'systems/SolarSystem/planets/overworld/items/ItemBasicGS.java').read_text())
        meta = int(re.search(r'\b' + match[1] + r'\((\d+)', text)[1])
        return Stack('galaxyspace:gs_basic', meta, int(match[2] or 1))
    if expr.startswith('plate') or expr == 'blockCopper':
        return {'ore': expr}
    if expr.startswith(('Blocks.', 'Items.')):
        return Stack('minecraft:' + expr.split('.')[1].lower(), 32767 if block_wildcard and expr.startswith('Blocks.') else 0)
    if expr not in symbols:
        raise ValueError('Unresolved legacy registry field: ' + expr)
    return Stack(symbols[expr], 32767 if block_wildcard and 'Blocks.' in expr else 0)


@dataclass
class LegacyRecipe:
    source: str
    kind: str
    result: Stack
    data: dict
    reason: str = ''

    def inventory(self):
        return {'source': self.source, 'kind': self.kind, 'result': self.result.old_id,
                'status': 'skipped', 'reason': self.reason or 'Awaiting conversion'}


def json_recipes():
    recipes = []
    for namespace in ('galacticraftcore', 'galacticraftplanets'):
        directory = ASSETS / namespace / 'recipes'
        for support in sorted(directory.glob('_*.json')):
            json.loads(support.read_text())
        for path in sorted(directory.glob('*.json')):
            if path.name.startswith('_'):
                continue
            data = json.loads(path.read_text())
            result = data['result']
            kind = 'shaped' if 'pattern' in data else 'shapeless'
            reason = ''
            for condition in data.get('conditions', []):
                if condition.get('data') == 'can_alt':
                    reason = 'Default config: alternateCanisterRecipe=false'
                elif condition.get('data') not in ('can_default', 'aa_loaded'):
                    raise ValueError(f'Unknown condition: {condition}')
            recipes.append(LegacyRecipe(str(path.relative_to(REFERENCE)), kind,
                                       Stack(result['item'], result.get('data', 0), result.get('count', 1)),
                                       data, reason))
    return recipes


def custom_layout(name, symbols):
    if name == 'ItemBasicGS.getColonistKitRecipe()':
        text = uncomment((GS / 'systems/SolarSystem/planets/overworld/items/ItemBasicGS.java').read_text())
        text = text[text.index('public static Object[] getColonistKitRecipe()'):]
        stacks = text.split('new ItemStack[] {', 1)[1].split('};', 1)[0]
        values = [java_value(s, symbols).ingredient() for s in split_args(stacks)]
        return {'pattern': ['ABC', 'DEF', 'GHI'], 'key': dict(zip('ABCDEFGHI', values))}
    if name == 'ItemEmergencyKit.getRecipe()':
        path = GC / 'core/items/ItemEmergencyKit.java'
    elif name == 'ItemBasicGS.getRecipe()':
        path = GS / 'systems/SolarSystem/planets/overworld/items/ItemBasicGS.java'
    else:
        raise ValueError(name)
    text = uncomment(path.read_text())
    if name.startswith('ItemBasicGS'):
        text = text[text.index('public static ItemStack getContents(int slot)'):]
    entries = re.findall(r'case\s+(\d+):\s*return\s+(.+?);', text)
    values = []
    for _, expr in entries:
        if expr.startswith('PotionUtils.'):
            potion = 'long_night_vision' if 'LONG_NIGHT_VISION' in expr else 'healing'
            values.append({'potion': potion})
        else:
            values.append(java_value(expr, symbols).ingredient())
    assert len(values) == 9, (name, entries)
    return {'pattern': ['EAB', 'CID', 'FGH'], 'key': dict(zip('ABCDEFGHI', values))}


JAVA_CALL = re.compile(r'(RecipeUtil\.(?:addRecipe|addCustomRecipe)|'
                       r'(?:FurnaceRecipes\.instance\(\)|GameRegistry)\.addSmelting\w*)\(')


def java_recipes(symbols):
    files = [GC / p for p in ('core/recipe/RecipeManagerGC.java',
             'planets/mars/recipe/RecipeManagerMars.java',
             'planets/asteroids/recipe/RecipeManagerAsteroids.java',
             'planets/venus/recipe/RecipeManagerVenus.java')]
    files += sorted((GS / 'systems').glob('**/recipes/*.java'))
    recipes = []
    for path in files:
        text = uncomment(path.read_text())
        for match in JAVA_CALL.finditer(text):
            args = split_args(call_body(text, match.end()))
            method = list(re.finditer(r'(?:public|private)\s+static\s+void\s+(\w+)\(', text[:match.start()]))[-1][1]
            line = text.count('\n', 0, match.start()) + 1
            source = f'{path.relative_to(REFERENCE) if path.is_relative_to(REFERENCE) else path}:{line} ({path.stem}.{method})'
            variants = [{}]
            reason = ''
            if method == 'addBuildCraftCraftingRecipes':
                variants = [{'i': n} for n in range(7, 11)]
                reason = 'Requires another 1.12 mod: BuildCraft Transport'
            elif method == 'addAppEngRecipes':
                reason = 'Requires another 1.12 mod: Applied Energistics 2'
            elif 'new ItemStack(GCItems.ic2compat' in args[0]:
                reason = 'Requires another 1.12 mod: IC2, AE2, Thermal Expansion, Ender IO or Actually Additions'
            if 'var2' in ','.join(args):
                variants = [{'var2': i} for i in range(16)]
            elif re.search(r'\bi\b', ','.join(args)) and not reason:
                assert method == 'addItemRecipes'
                variants = [{'i': i} for i in range(3)]
            for variables in variants:
                location = source + (f' [{next(iter(variables))}={next(iter(variables.values()))}]' if variables else '')
                if 'Smelting' in match[1]:
                    ingredient = java_value(args[0], symbols, variables,
                                            block_wildcard=match[1].endswith('ForBlock'))
                    result = java_value(args[1], symbols)
                    data = {'ingredient': ingredient.ingredient(), 'experience': float(args[2].rstrip('Ff'))}
                    recipes.append(LegacyRecipe(location, 'smelting', result, data, reason))
                elif match[1].endswith('addCustomRecipe'):
                    nested = args[0]
                    custom_args = split_args(call_body(nested, nested.index('(') + 1))
                    result = java_value(custom_args[0], symbols)
                    if nested.startswith('new CanisterRecipes'):
                        index = int(custom_args[1][-1]) - 1
                        canister = Stack('galacticraftplanets:canister_partial_lox', [751, 834, 918][index])
                        tank = Stack(result.item, [2700, 1800, 900][index])
                        data = {'ingredients': [canister.ingredient(), tank.ingredient()]}
                        recipes.append(LegacyRecipe(location, 'shapeless', result, data))
                    else:
                        data = custom_layout(custom_args[1], symbols)
                        recipes.append(LegacyRecipe(location, 'shaped', result, data))
                else:
                    result = java_value(args[0], symbols, variables)
                    if reason:
                        recipes.append(LegacyRecipe(location, 'shaped', result, {}, reason))
                        continue
                    layout = args[1].split('{', 1)[1].rsplit('}', 1)[0]
                    parts = split_args(layout)
                    pattern = []
                    while parts and parts[0].startswith('"'):
                        pattern.append(json.loads(parts.pop(0)))
                    key = {}
                    for char, expr in zip(parts[::2], parts[1::2]):
                        value = java_value(expr, symbols, variables, block_wildcard=True)
                        key[char.strip("'")] = value.ingredient() if isinstance(value, Stack) else value
                    recipes.append(LegacyRecipe(location, 'shaped', result, {'pattern': pattern, 'key': key}))
    return recipes


def save_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n')


COLORS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray',
          'light_gray', 'cyan', 'purple', 'blue', 'brown', 'green', 'red', 'black']
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak']
VANILLA_VARIANTS = {
    'dye': ['ink_sac', 'red_dye', 'green_dye', 'cocoa_beans', 'lapis_lazuli', 'purple_dye',
            'cyan_dye', 'light_gray_dye', 'gray_dye', 'pink_dye', 'lime_dye', 'yellow_dye',
            'light_blue_dye', 'magenta_dye', 'orange_dye', 'bone_meal'],
    'coal': ['coal', 'charcoal'],
    'stone': ['stone', 'granite', 'polished_granite', 'diorite', 'polished_diorite',
              'andesite', 'polished_andesite'],
    'planks': [wood + '_planks' for wood in WOODS],
    'sand': ['sand', 'red_sand'],
    **{old: [color + '_' + new for color in COLORS] for old, new in (
        ('wool', 'wool'), ('stained_glass', 'stained_glass'),
        ('stained_glass_pane', 'stained_glass_pane'), ('carpet', 'carpet'), ('bed', 'bed'))},
}
VANILLA_RENAMES = {'lit_pumpkin': 'jack_o_lantern', 'melon': 'melon_slice',
                   'melon_block': 'melon', 'potionitem': 'potion'}
ADVANCED_METALS = {
    'meteoric_iron_ingot': ('galacticraftcore:item_basic_moon', 0),
    'meteoric_iron_plate': ('galacticraftcore:item_basic_moon', 1),
    'desh_ingot': ('galacticraftplanets:item_basic_mars', 2),
    'desh_plate': ('galacticraftplanets:item_basic_mars', 5),
    'titanium_ingot': ('galacticraftplanets:item_basic_asteroids', 0),
    'titanium_plate': ('galacticraftplanets:item_basic_asteroids', 6),
    'lead_ingot': ('galacticraftplanets:basic_item_venus', 1),
}


def snake(name):
    return re.sub(r'(?<!^)(?=[A-Z])', '_', name).lower()


def ore_tag(name):
    fixed = {'stickWood': 'c:rods/wooden', 'stone': 'c:stones', 'dirt': 'minecraft:dirt',
             'string': 'c:strings', 'leather': 'c:leathers', 'slimeball': 'c:slime_balls',
             'plankWood': 'minecraft:planks', 'logWood': 'minecraft:logs',
             'blockGlass': 'c:glass_blocks', 'chestWood': 'c:chests/wooden'}
    if name in fixed:
        return fixed[name]
    for prefix, group in (('compressed', 'plates'), ('plate', 'plates'), ('ingot', 'ingots'),
                          ('ore', 'ores'), ('block', 'storage_blocks'), ('dust', 'dusts'),
                          ('gem', 'gems'), ('dye', 'dyes')):
        if name.startswith(prefix):
            material = snake(name[len(prefix):])
            if material in ('aluminium', 'natural_aluminum'):
                material = 'aluminum'
            return f'c:{group}/{material}'
    return 'foundation:' + snake(name)


class MissingId(ValueError):
    pass


class Converter:
    def __init__(self):
        self.ids = {}
        for entry in content_entries():
            key = (entry['source'], entry['meta'])
            # Wall torches share the old block id; the standing item owns crafting.
            self.ids.setdefault(key, 'foundation:' + entry['id'])
        for old, variants in VANILLA_VARIANTS.items():
            for meta, new in enumerate(variants):
                self.ids['minecraft:' + old, meta] = 'minecraft:' + new
        self.used_ores = set()

    def item(self, stack):
        key = (stack.item, stack.meta)
        if key in self.ids:
            return self.ids[key]
        if stack.item.startswith('minecraft:') and stack.meta == 0:
            path = stack.item.split(':')[1]
            return 'minecraft:' + VANILLA_RENAMES.get(path, path)
        raise MissingId(stack.old_id)

    def ingredient(self, value):
        """A 26.4 ingredient: an item id, `#tag`, a list of item ids, or a NeoForge custom ingredient."""
        if isinstance(value, list):
            parts = [self.ingredient(v) for v in value]
            items = [i for p in parts for i in (p if isinstance(p, list) else [p])]
            if len(parts) == 1:
                return parts[0]
            if all(isinstance(i, str) and not i.startswith('#') for i in items):
                return items
            return {'neoforge:ingredient_type': 'neoforge:compound', 'children': parts}
        if 'potion' in value:
            return {'neoforge:ingredient_type': 'neoforge:components', 'items': 'minecraft:potion',
                    'components': {'minecraft:potion_contents': {'potion': 'minecraft:' + value['potion']}},
                    'strict': True}
        if 'metal' in value:
            item, meta = ADVANCED_METALS[value['metal']]
            return self.item(Stack(item, meta))
        if value.get('type') == 'galacticraftcore:item_silicon':
            value = {'ore': 'itemSilicon'}
        if 'ore' in value:
            self.used_ores.add(value['ore'])
            return '#' + ore_tag(value['ore'])
        item, meta = value['item'], value.get('data', 0)
        if meta == 32767:
            choices = sorted({new for (old, _), new in self.ids.items() if old == item})
            if not choices and item.startswith('minecraft:'):
                choices = [self.item(Stack(item))]
            if not choices:
                raise MissingId(f'{item}:32767')
            return choices[0] if len(choices) == 1 else choices
        return self.item(Stack(item, meta))

    def recipe(self, old):
        data = {'type': 'minecraft:' + ('smelting' if old.kind == 'smelting' else 'crafting_' + old.kind),
                'category': 'misc', 'result': {'id': self.item(old.result), 'count': old.result.count}}
        if old.kind == 'shaped':
            data['pattern'] = old.data['pattern']
            data['key'] = {char: self.ingredient(v) for char, v in old.data['key'].items()}
        elif old.kind == 'shapeless':
            data['ingredients'] = [self.ingredient(v) for v in old.data['ingredients']]
        else:
            data.update(ingredient=self.ingredient(old.data['ingredient']),
                        experience=old.data['experience'], cookingtime=200)
        return data

    def missing_ids(self, old):
        missing = set()
        try:
            self.item(old.result)
        except MissingId as error:
            missing.add(str(error))

        def check(value):
            if isinstance(value, list):
                for alternative in value:
                    check(alternative)
            else:
                try:
                    self.ingredient(value)
                except MissingId as error:
                    missing.add(str(error))

        if old.kind == 'shaped':
            for value in old.data['key'].values():
                check(value)
        elif old.kind == 'shapeless':
            for value in old.data['ingredients']:
                check(value)
        else:
            check(old.data['ingredient'])
        return sorted(missing)


def ore_members(symbols, converter):
    """Read explicit registrations, plus the GC loop that derives names from ItemBasic.names."""
    members = defaultdict(set)
    for root in (GC, GS):
        for path in sorted(root.rglob('*.java')):
            text = uncomment(path.read_text())
            for match in re.finditer(r'OreDictionary\.registerOre\(', text):
                args = split_args(call_body(text, match.end()))
                if not args[0].startswith('"'):
                    continue
                ore = json.loads(args[0])
                if ore not in converter.used_ores:
                    continue
                expr = args[1]
                if expr == 'ingotNew':
                    continue
                expr = re.sub(r'new ItemStack\((\w+)(?=\s*[,\)])',
                              lambda m: 'new ItemStack(' + path.stem + '.' + m[1], expr)
                if expr.startswith('BlockBasicVenus.EnumBlockBasicVenus.'):
                    enum = expr.split('.')[2]
                    venus = (GC / 'planets/venus/blocks/BlockBasicVenus.java').read_text()
                    meta = int(re.search(r'\b' + enum + r'\((\d+)', venus)[1])
                    stack = Stack('galacticraftplanets:venus', meta)
                else:
                    stack = java_value(expr, symbols)
                values = converter.ingredient(stack.ingredient())
                for value in values if isinstance(values, list) else [values]:
                    members[ore_tag(ore)].add(value)
    names = (GC / 'core/items/ItemBasic.java').read_text().split('String[] names =', 1)[1].split('};', 1)[0]
    for meta, name in enumerate(re.findall(r'"([^"]+)"', names)):
        if any(word in name for word in ('ingot', 'compressed', 'wafer')):
            ore = re.sub(r'_([a-z])', lambda m: m[1].upper(), name)
            if ore in converter.used_ores:
                members[ore_tag(ore)].add(converter.item(Stack('galacticraftcore:basic_item', meta)))
    if 'itemSilicon' in converter.used_ores:
        members[ore_tag('itemSilicon')].add(converter.item(Stack('galacticraftcore:basic_item', 2)))
    return members


def write_feature(members):
    lines = [
        'package host.bisquit.foundation.recipe', '',
        'import host.bisquit.foundation.core.Feature',
        'import host.bisquit.foundation.core.datagen.ExtraTags',
        'import host.bisquit.foundation.recipe.test.RecipeGameTests',
        'import net.minecraft.core.registries.Registries',
        'import net.minecraft.resources.ResourceLocation',
        'import net.minecraft.tags.TagKey',
        'import net.neoforged.bus.api.IEventBus', '',
        '/** Crafting and smelting recipes and material tags. Regenerated by tools/convert_recipes.py. */',
        'object RecipeFeature : Feature {',
        '    override val gameTests = listOf(RecipeGameTests::class.java)', '',
        '    override fun register(modBus: IEventBus) {',
    ]
    for tag, ids in sorted(members.items()):
        lines += ['        ExtraTags.item(',
                  f'            TagKey.create(Registries.ITEM, ResourceLocation.parse("{tag}")),']
        lines += [f'            "{item}",' for item in sorted(ids)]
        lines += ['        )']
    lines += ['    }', '}', '']
    (PACKAGE / 'RecipeFeature.kt').write_text('\n'.join(lines))


def write_test_ids(ids):
    directory = PACKAGE / 'test'
    directory.mkdir(parents=True, exist_ok=True)
    lines = ['package host.bisquit.foundation.recipe.test', '',
             '/** Recipe ids from every converted manifest entry, including its blasting variant. */',
             'internal val convertedRecipeIds = listOf(']
    lines += [f'    "{recipe_id}",' for recipe_id in sorted(ids)]
    lines += [')', '']
    (directory / 'ConvertedRecipeIds.kt').write_text('\n'.join(lines))


def convert(recipes, symbols, previous):
    converter = Converter()
    entries, files, runtime_ids = [], {}, []
    for old in recipes:
        entry = old.inventory()
        if old.reason:
            entries.append(entry)
            continue
        missing = converter.missing_ids(old)
        if missing:
            entry['reason'] = 'No new id: ' + ', '.join(missing)
            entries.append(entry)
            continue
        data = converter.recipe(old)
        name = data['result']['id'].split(':')[1]
        if name in files:
            number = 2
            while f'{name}_{number}' in files:
                number += 1
            name = f'{name}_{number}'
        files[name] = data
        runtime_ids.append(name)
        entry.update(status='converted', file=str((OUTPUT / (name + '.json')).relative_to(ROOT)))
        entry.pop('reason')
        if old.kind == 'smelting':
            result = data['result']['id'].split(':')[1]
            translated = data['ingredient']
            ore = translated.get('item', '').split(':')[-1] if isinstance(translated, dict) else ''
            if (ore.endswith('_ore') and result != 'cheese_curd') or (
                    result.endswith('_ingot') and any(part in ore for part in ('raw', 'shard', 'dust'))):
                blast_name = data['result']['id'].split(':')[1]
                number = 2
                while blast_name in files:
                    blast_name = data['result']['id'].split(':')[1] + f'_{number}'
                    number += 1
                files[blast_name] = dict(data, type='minecraft:blasting', cookingtime=100)
                runtime_ids.append(blast_name)
                entry['blasting_file'] = str((OUTPUT / (blast_name + '.json')).relative_to(ROOT))
        entries.append(entry)
    for entry in previous:
        for field in ('file', 'blasting_file'):
            if field in entry:
                path = ROOT / entry[field]
                assert path.parent == OUTPUT
                if path.stem not in files:
                    path.unlink(missing_ok=True)
    for name, data in files.items():
        save_json(OUTPUT / (name + '.json'), data)
    members = ore_members(symbols, converter)
    write_feature(members)
    write_test_ids(runtime_ids)
    save_json(MANIFEST, entries)
    for group, subset in (
            ('A', [e for e in entries if '/resources/' in e['source']]),
            ('B', [e for e in entries if e['source'].startswith('Galacticraft-Legacy/src/main/java')]),
            ('C', [e for e in entries if e['source'].startswith('GalaxySpace/')])):
        print(group, len(subset), Counter(e['status'] for e in subset))
    print('JSON files:', len(files), 'including', len(files) - sum(e['status'] == 'converted' for e in entries), 'blasting variants')
    print('Skipped:', Counter(e['reason'] for e in entries if e['status'] == 'skipped'))
    print('Custom tags:', sorted(t for t in members if t.startswith('foundation:')))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--inventory', action='store_true')
    args = parser.parse_args()
    symbols = registry_symbols()
    recipes = json_recipes() + java_recipes(symbols)
    previous = json.loads(MANIFEST.read_text()) if MANIFEST.exists() else []
    save_json(MANIFEST, [recipe.inventory() for recipe in recipes])
    print('Inventoried', len(recipes), Counter(recipe.kind for recipe in recipes))
    if not args.inventory:
        convert(recipes, symbols, previous)


if __name__ == '__main__':
    main()
