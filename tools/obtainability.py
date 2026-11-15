#!/usr/bin/env python3
"""Audit survival acquisition with a monotone AND/OR graph.

Run tools/gradle.sh runData first. No third-party Python packages are needed.
An edge requires every group, and one alternative within each group. Steps are
parallel fixed-point rounds, not play time. Positive-probability loot counts;
quantities, travel time and resource exhaustion do not. Vanilla items are seeds
as requested. In-world blocks, inventory items, fluids, pages, power and bodies
are separate nodes: a generated ore does not automatically grant its item.
"""

import argparse
import json
import math
import re
import sys
import zipfile
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REFERENCE = Path('/Users/yolki/IdeaProjects/BisquitSpace')
KOTLIN = ROOT / 'src/main/kotlin/host/bisquit/foundation'
MOD = 'foundation:'


def ident(value):
    return value if ':' in value else MOD + value


def walk(value):
    if isinstance(value, dict):
        yield value
        for child in value.values():
            yield from walk(child)
    elif isinstance(value, list):
        for child in value:
            yield from walk(child)


@dataclass
class Edge:
    result: str
    needs: list
    source: str
    kind: str


class Audit:
    def __init__(self):
        self.data = {}
        self.tags = defaultdict(list)
        self.tag_cache = {}
        self.errors = []
        self.edges = []
        self.incoming = defaultdict(list)
        self.uses = defaultdict(set)
        self.known = {}
        self.blocks = {}
        self.items = set()
        self.biome_bodies = defaultdict(set)
        self.body_data = {}
        self.all_bodies = {}
        self.sources = {}
        self.recipes = {}
        self.expected = {}
        self.advancements = {}
        self.load()

    def load(self):
        jar = ROOT / 'build/moddev/artifacts/neoforge-21.1.265-client-extra-aka-minecraft-resources.jar'
        jars = [jar, ROOT / 'build/moddev/artifacts/neoforge-21.1.265.jar']
        for jar in jars:
            with zipfile.ZipFile(jar) as archive:
                for name in sorted(archive.namelist()):
                    if name.startswith('data/') and name.endswith('.json'):
                        self.add_data(name[5:], json.loads(archive.read(name)), str(jar.relative_to(ROOT)) + '!/' + name)
        for directory in ('src/generated/resources/data', 'src/main/resources/data'):
            for path in sorted((ROOT / directory).rglob('*.json')):
                self.add_data(str(path.relative_to(ROOT / directory)), json.loads(path.read_text()), str(path.relative_to(ROOT)))
        report = ROOT / 'src/generated/content-report.json'
        if not report.exists():
            raise SystemExit('Run tools/gradle.sh runData first')
        for module in json.loads(report.read_text()).values():
            for block in module['blocks']:
                self.blocks[ident(block['id'])] = block
                if block['item']:
                    self.items.add(ident(block['id']))
            self.items.update(map(ident, module['items']))
        self.fluids = json.loads((ROOT / 'tools/manifest/fluids.json').read_text())['fluids']
        for fluid in self.fluids:
            if fluid['block']:
                self.blocks[ident(fluid['id'])] = {'item': False, 'loot': False}
            if fluid['bucket']:
                self.items.add(ident(fluid['bucket']))
        for path in sorted((ROOT / 'tools/manifest').glob('*.json')):
            if path.name == 'obtainability.json':
                continue
            contents = json.loads(path.read_text())
            if isinstance(contents, dict):
                for category in ('blocks', 'items'):
                    entries = contents.get(category, [])
                    if isinstance(entries, list):
                        for entry in entries:
                            if isinstance(entry, dict) and 'id' in entry:
                                self.sources.setdefault(ident(entry['id']), entry)
        # The vanilla jar's item models provide the requested vanilla item list.
        with zipfile.ZipFile(jars[0]) as archive:
            vanilla = {f'minecraft:{Path(name).stem}' for name in archive.namelist()
                       if name.startswith('assets/minecraft/models/item/') and name.endswith('.json')}
        # Bow pulling and other model variants are not registered items.
        declarations = (REFERENCE / 'mc-sources/net/minecraft/world/item/Items.java').read_text()
        registered = {'minecraft:' + name.lower() for name in re.findall(r'public static final Item ([A-Z_0-9]+)\s*=', declarations)}
        vanilla &= registered
        self.vanilla = vanilla
        for item in sorted(vanilla):
            self.known[item] = {'step': 0, 'kind': 'vanilla_seed', 'source': str(jars[0].relative_to(ROOT))}
        self.known['body:minecraft:overworld'] = {'step': 0, 'kind': 'start', 'source': 'Overworld player'}
        for fluid in ('water', 'lava'):
            self.known['fluid:minecraft:' + fluid] = {'step': 0, 'kind': 'vanilla_seed', 'source': 'vanilla world'}

    def add_data(self, key, data, source):
        self.data[key] = (data, source)
        if '/tags/' in key:
            namespace, path = key.split('/tags/', 1)
            registry, tag = path.split('/', 1)
            if registry == 'worldgen':
                subtype, tag = tag.split('/', 1)
                registry += '/' + subtype
            name = (registry, namespace + ':' + tag[:-5])
            if data.get('replace'):
                self.tags[name] = []
            self.tags[name].extend(data['values'])
            remove = [v.get('id') if isinstance(v, dict) else v for v in data.get('remove', [])]
            self.tags[name] = [v for v in self.tags[name] if (v.get('id') if isinstance(v, dict) else v) not in remove]

    def entries(self, folder, namespace='foundation'):
        prefix = namespace + '/' + folder + '/'
        for key, (data, source) in sorted(self.data.items()):
            if key.startswith(prefix):
                yield namespace + ':' + key[len(prefix):-5], data, source

    def get(self, folder, name):
        namespace, path = name.split(':')
        return self.data.get(f'{namespace}/{folder}/{path}.json', ({}, 'missing ' + folder + '/' + name))

    def tag(self, registry, name, seen=()):
        key = registry, name
        if key in self.tag_cache:
            return self.tag_cache[key]
        if key in seen:
            self.errors.append('Cyclic tag ' + str(key))
            return set()
        values = set()
        for value in self.tags.get(key, []):
            value = value['id'] if isinstance(value, dict) else value
            if value.startswith('#'):
                values.update(self.tag(registry, value[1:], (*seen, key)))
            else:
                values.add(value)
        self.tag_cache[key] = values
        return values

    def group(self, value, registry='item'):
        if isinstance(value, str):
            return self.tag(registry, value[1:]) if value.startswith('#') else {value}
        if isinstance(value, list):
            return set().union(*(self.group(v, registry) for v in value))
        if 'item' in value:
            return {value['item']}
        if 'tag' in value:
            return self.tag(registry, value['tag'])
        if value.get('type') == 'neoforge:components':
            return self.group(value['items'], registry)
        if value.get('type') == 'foundation:config':
            return self.group(value['ingredient'], registry)
        raise ValueError(f'Unsupported ingredient: {value}')

    def edge(self, result, needs, source, kind):
        groups = [set([group]) if isinstance(group, str) else set(group) for group in needs]
        edge = Edge(result, groups, source, kind)
        self.edges.append(edge)
        self.incoming[result].append(edge)
        for group in groups:
            for node in group:
                self.uses[node].add(kind + ': ' + source)

    def block(self, block, body, source):
        self.edge('block:' + block, ['body:' + body], source, 'world_generation')

    def states(self, data):
        # Predicate targets/replacements/carve lists describe inputs, not outputs.
        if isinstance(data, dict):
            if 'Name' in data:
                yield data['Name']
            for key, value in data.items():
                if key not in ('target', 'replace', 'carve', 'ground', 'allowed_placement', 'caves', 'caverns'):
                    if isinstance(value, str) and key in ('block', 'state', 'shell', 'fluid', 'vent', 'sea_fluid', 'ice_layer', 'deep'):
                        yield value
                    else:
                        yield from self.states(value)
        elif isinstance(data, list):
            for value in data:
                yield from self.states(value)

    def world(self):
        for name, body, source in self.entries('foundation/celestial_body'):
            self.all_bodies[name] = body
            if body.get('destination'):
                self.body_data[body['destination']['dimension']] = (name, body, source)
        for dimension, data, source in self.entries('dimension'):
            generator = data['generator']
            biome_source = generator.get('biome_source', {})
            biomes = {v['biome'] for v in walk(biome_source) if isinstance(v.get('biome'), str)}
            if isinstance(biome_source.get('biomes'), list):
                biomes.update(b['biome'] for b in biome_source['biomes'] if 'biome' in b)
            terrain = {}
            for field, folder in [('terrain', 'surface_terrain'), ('planet', 'world_engine'), ('field', 'asteroid_field')]:
                if field in generator:
                    terrain, terrain_source = self.get('foundation/' + folder, generator[field])
                    for block in self.states(terrain):
                        self.block(block, dimension, terrain_source)
                    for cave in terrain.get('caves', []) if isinstance(terrain.get('caves', []), list) else []:
                        for block in self.states(cave.get('tube', {})):
                            self.block(block, dimension, terrain_source)
                    biomes.update(v['biome'] for v in walk(terrain) if isinstance(v.get('biome'), str))
                    # SurfaceTerrain stores palettes as registry strings.
                    for palette in terrain.get('biomes', []):
                        for key in ('top', 'filler', 'stone'):
                            if key in palette:
                                self.block(palette[key], dimension, terrain_source)
            for biome in biomes:
                self.biome_bodies[biome].add(dimension)
        for biome, data, source in self.entries('worldgen/biome', 'minecraft'):
            if biome in self.tag('worldgen/biome', 'minecraft:is_overworld'):
                self.biome_bodies[biome].add('minecraft:overworld')
        for biome, bodies in list(self.biome_bodies.items()):
            data, source = self.get('worldgen/biome', biome)
            for body in bodies:
                for features in data.get('features', []):
                    for feature in features:
                        self.feature(feature, body)
                for category in data.get('spawners', {}).values():
                    for spawn in category:
                        self.edge('entity:' + spawn['type'], ['body:' + body], source, 'spawn')
        for _, modifier, source in self.entries('neoforge/biome_modifier'):
            biomes = self.group(modifier.get('biomes', []), 'worldgen/biome')
            bodies = set().union(*(self.biome_bodies[b] for b in biomes))
            for body in sorted(bodies):
                if modifier['type'] == 'neoforge:add_features':
                    for feature in modifier['features']:
                        self.feature(feature, body)
                elif modifier['type'] == 'neoforge:add_spawns':
                    for spawn in modifier['spawners']:
                        self.edge('entity:' + spawn['type'], ['body:' + body], source, 'spawn')
        self.structures()

    def feature(self, name, body):
        data, source = self.get('worldgen/placed_feature', name)
        if not data:
            self.errors.append(source)
            return
        config = data['feature']
        if isinstance(config, str):
            config, source = self.get('worldgen/configured_feature', config)
        for block in self.states(config.get('config', {})):
            self.block(block, body, source)
        # Code-generated decorations, from the named source files.
        outputs = {
            'mars_egg': ('world/engine/PlanetDecorations.kt', ['red_slimeling_egg', 'blue_slimeling_egg', 'yellow_slimeling_egg']),
            'enceladus_crystal': ('world/engine/PlanetDecorations.kt', ['enceladus_crystal']),
            'enceladus_crystal_cluster': ('world/engine/PlanetDecorations.kt', ['enceladus_crystal']),
            'triton_striped_geyser': ('world/engine/PlanetDecorations.kt', ['triton_geyser_2']),
            'venus_crashed_probe': ('world/settlement/CrashedProbeFeature.kt', ['venus_crashed_probe']),
            'nickel_deposit': ('world/terrain/NickelDepositFeature.kt', ['asteroid_rock', 'nickel_ore', 'minecraft:copper_ore']),
            'oil_deposit': ('world/terrain/SurfaceFeatures.kt', ['oil']),
        }
        kind = config.get('type', '').removeprefix(MOD)
        if kind == 'barnarda_c1_icy_dripstone':
            outputs[kind] = ('world/exo/IcyDripstoneFeature.kt', ['barnarda_c1_dripstone_' + s for s in ('base', 'large', 'medium', 'small', 'thin')])
        if kind.startswith('barnarda_c1_') and kind.endswith('_plants'):
            outputs[kind] = ('world/exo/SnowFeatures.kt', ['barnarda_c1_dripstone_' + s for s in ('base', 'large', 'medium', 'small', 'thin')])
        if kind.startswith('barnarda_c_'):
            if kind.endswith('_tree') or '_tree_' in kind or kind.endswith('_bush'):
                outputs[kind] = ('world/exo/ExoTrees.kt', ['barnarda_c_test_log', 'barnarda_c_leaves'])
            elif kind.endswith('_plants'):
                plants = {
                    'plains': ['tall_grass', 'test_log', 'leaves'],
                    'forest': ['tall_grass', 'hopper_flower', 'test_log', 'leaves', 'leaves_balls', 'light_balls'],
                    'swamp': ['test_log', 'leaves', 'water_grass', 'reeds', 'light_balls'],
                    'jungle': ['test_log', 'leaves', 'test_glow_log', 'leaves_balls', 'tall_grass', *('glow_plant_' + str(i) for i in range(1, 5))],
                    'mountain': ['tall_grass', 'test_log', 'leaves'],
                    'desert': ['cactus', 'desert_flower'], 'ocean': [], 'river': ['sand'],
                }
                outputs[kind] = ('world/exo/BarnardaPlantsFeature.kt', ['barnarda_c_' + p for p in plants[kind.removeprefix('barnarda_c_').removesuffix('_plants')]])
        if kind.startswith('proxima_b_'):
            plants = {'rocky_plants': ['surface', 'tallgrass', 'mushroom_skin', 'mushroom_log', 'mushroom_geyser'],
                      'burnt_plants': ['log_1', 'tallgrass_2'], 'ice_plants': ['log_2'], 'surface_plants': [],
                      'burnt_tree': ['log_1'], 'burnt_tree_2': ['log_1'], 'ice_tree': ['log_2'], 'frozen_tree': ['log_2'],
                      'mushroom': ['mushroom_log', 'mushroom_skin', 'mushroom_geyser']}
            suffix = kind.removeprefix('proxima_b_')
            if suffix in plants:
                outputs[kind] = ('world/exo/ExoWorlds.kt', ['proxima_b_' + p for p in plants[suffix]])
            if suffix in ('ice_plants', 'surface_plants'):
                self.block(ident('oil'), body, 'src/main/kotlin/host/bisquit/foundation/world/exo/ExoLakes.kt')
        if kind.startswith('tauceti_f_') and kind.endswith('_plants'):
            plants = {'shelf': ['red_algae', 'slime_algae_base', 'slime_algae_top'],
                      'algae': ['algae_base', 'algae', 'algae_top'], 'deep': ['algae_base', 'algae', 'algae_top', 'thick_algae']}
            outputs[kind] = ('world/exo/TauCetiPlantsFeature.kt', ['tauceti_f_' + p for p in plants[kind.removeprefix('tauceti_f_').removesuffix('_plants')]])
        if kind in outputs:
            code, blocks = outputs[kind]
            for block in blocks:
                self.block(ident(block), body, str(KOTLIN.relative_to(ROOT) / code))
        if kind == 'venus_crashed_probe':
            self.block(ident('venus_scorched_rock'), body, 'src/main/kotlin/host/bisquit/foundation/world/settlement/CrashedProbeFeature.kt')

    def structures(self):
        # Only structures actually referenced by a structure set generate.
        active = {s['structure'] for _, data, _ in self.entries('worldgen/structure_set') for s in data['structures'] if s['weight'] > 0}
        for name, data, source in self.entries('worldgen/structure'):
            if name not in active:
                continue
            bodies = set().union(*(self.biome_bodies[b] for b in self.group(data['biomes'], 'worldgen/biome')))
            for body in bodies:
                for block in self.states(data.get('configuration', {})):
                    self.block(block, body, source)
                contents = data.get('configuration', {}).get('contents', {})
                for mob in contents.get('mobs', []):
                    self.edge('entity:' + mob, ['body:' + body], source, 'dungeon_spawn')
                if 'loot' in contents:
                    self.edge('loot:' + contents['loot'], ['body:' + body], source, 'dungeon_chest')
        # DungeonTier.kt connects the spawner to the boss and locked treasure.
        tiers = [('moon', 'evolved_skeleton_boss', 'tier_1_dungeon_key'),
                 ('mars', 'evolved_creeper_boss', 'tier_2_dungeon_key'),
                 ('venus', 'spider_queen', 'tier_3_dungeon_key'),
                 ('ceres', 'blaze_boss', 'dungeon_key_tier_4'), ('io', 'ghast_boss', 'dungeon_key_tier_5')]
        for tier, (body, boss, key) in enumerate(tiers, 1):
            source = 'src/main/kotlin/host/bisquit/foundation/dungeon/DungeonTier.kt'
            self.edge('entity:' + ident(boss), ['body:' + ident(body)], source, 'boss_spawn')
            self.edge(ident(key), ['entity:' + ident(boss)], source, 'boss_key')
        self.edge('entity:' + ident('alien_villager'), ['body:' + ident('moon')],
                  'src/main/kotlin/host/bisquit/foundation/world/settlement/VillagePieces.kt', 'village_spawn')

    def loot(self):
        boss_keys = {'evolved_skeleton_boss': 'tier_1_dungeon_key', 'evolved_creeper_boss': 'tier_2_dungeon_key',
                     'spider_queen': 'tier_3_dungeon_key', 'blaze_boss': 'dungeon_key_tier_4', 'ghast_boss': 'dungeon_key_tier_5'}
        for name, data, source in self.entries('loot_table'):
            category, _, leaf = name.removeprefix(MOD).partition('/')
            prerequisite = 'loot:' + name
            if category == 'blocks':
                prerequisite = 'block:' + ident(leaf)
            elif category == 'entities':
                prerequisite = 'entity:' + ident(leaf)
            needs = [prerequisite]
            if category == 'entities' and leaf in boss_keys:
                needs.append(ident(boss_keys[leaf]))
            self.loot_entries(data, needs, source)
        for block, description in self.blocks.items():
            if description['item']:
                self.edge('block:' + block, [block], 'BlockItem placement', 'placement')

    def loot_entries(self, data, needs, source):
        # Every branch with a positive probability is a possible acquisition.
        if isinstance(data, list):
            for child in data:
                self.loot_entries(child, needs, source)
            return
        if not isinstance(data, dict):
            return
        for condition in data.get('conditions', []):
            if condition.get('condition') == 'foundation:advanced_rocket_craft':
                if condition.get('enabled', True) is False:
                    return
            if condition.get('condition') == 'minecraft:random_chance' and condition['chance'] <= 0:
                return
        if data.get('type') == 'minecraft:item' and data.get('weight', 1) > 0:
            self.edge(data['name'], needs, source, 'loot')
        elif data.get('type') == 'minecraft:loot_table':
            self.edge('loot:' + data['value'], needs, source, 'loot_reference')
        for key in ('pools', 'entries', 'children'):
            if key in data:
                self.loot_entries(data[key], needs, source)

    def recipes_graph(self):
        machines = {
            'circuit_fabricating': 'circuit_fabricator', 'assembling': 'assembly_machine',
            'rocket_assembling': 'rocket_assembler', 'recycling': 'universal_recycler',
            'nasa_workbench': 'nasa_workbench', 'liquid_extracting': 'liquid_extractor',
            'liquid_separating': 'liquid_separator',
        }
        pages_text = (KOTLIN / 'crafting/LegacySchematicPages.kt').read_text()
        pages = {}
        for chunk in pages_text.split('SchematicPage(')[1:]:
            name = re.search(r'name = "([^"]+)"', chunk)[1]
            schematic = re.search(r'schematic = "([^"]+)"', chunk)
            if name in ('tier_2_rocket_gc', 'tier_3_rocket_gc'):
                continue
            pages[ident(name)] = ident(schematic[1]) if schematic else None
        for page, schematic in pages.items():
            self.edge('page:' + page, [schematic] if schematic else [], 'src/main/kotlin/host/bisquit/foundation/crafting/LegacySchematicPages.kt', 'schematic')
        for name, recipe, source in self.entries('recipe'):
            if not all(self.condition(condition) for condition in recipe.get('neoforge:conditions', [])):
                continue
            self.recipes[name] = recipe
            kind = recipe['type'].split(':')[1]
            needs = []
            if 'key' in recipe:
                symbols = set(''.join(recipe['pattern'])) - {' '}
                ingredients = [recipe['key'][symbol] for symbol in sorted(symbols)]
            elif isinstance(recipe.get('ingredients'), dict):
                ingredients = list(recipe['ingredients'].values())
            elif 'ingredient' in recipe:
                ingredients = [recipe['ingredient']]
            else:
                ingredients = recipe.get('ingredients', [])
            for ingredient in ingredients:
                if ingredient == []:  # empty shaped machine slot
                    continue
                values = self.group(ingredient)
                if not values:
                    self.errors.append(source + ': empty ingredient ' + json.dumps(ingredient))
                invalid = values - self.items - self.vanilla
                if invalid:
                    self.errors.append(source + ': unknown items ' + ', '.join(sorted(invalid)))
                needs.append(values)
                for entry in walk(ingredient):
                    fluid = entry.get('components', {}).get('foundation:canister_contents', {})
                    if fluid.get('amount', 0) > 0:
                        needs.append('fluid:' + fluid['id'])
            if kind.startswith('compressing_'):
                needs.extend([ident('compressor'), 'minecraft:coal'])
            elif kind in machines:
                needs.append(ident(machines[kind]))
                if kind != 'nasa_workbench':
                    needs.append('energy')
            elif kind in ('smelting', 'blasting'):
                needs.extend(['minecraft:furnace', 'minecraft:coal'])
            elif kind == 'generator_fuel':
                fuel = recipe['fuel']['id']
                self.edge('energy', [{ident('gas_generator') if recipe['gas'] else ident('fuel_generator')},
                                     {'fluid:' + fuel, *('fluid:' + f['id'] for f in recipe.get('alternatives', []))}], source, 'generator_fuel')
                continue
            elif kind not in ('crafting_shaped', 'crafting_shapeless', 'quick_crafting', 'oxygen_refill'):
                raise ValueError(f'Unsupported recipe type: {kind}')
            if kind == 'nasa_workbench':
                needs.append('page:' + recipe['page'])
            if kind == 'liquid_extracting':
                needs.append({'block:' + block for block in recipe['blocks']})
                self.edge('fluid:' + recipe['fluid']['id'], needs, source, 'machine_recipe')
                continue
            if kind == 'liquid_separating':
                self.edge('fluid:' + recipe['first']['id'], needs + ['fluid:' + recipe['input']['id']], source, 'machine_recipe')
                self.edge('fluid:' + recipe['second']['id'], needs + ['fluid:' + recipe['input']['id']], source, 'machine_recipe')
                self.edge('fluid:' + recipe['input']['id'], needs + ['fluid:' + recipe['first']['id'], 'fluid:' + recipe['second']['id']], source, 'reverse_separating')
                continue
            if kind == 'recycling':
                for output in recipe['outputs']:
                    if output['chance'] > 0:
                        self.edge(output['stack']['id'], needs, source, 'recipe')
                if recipe.get('fluid', {}).get('amount', 0) > 0:
                    self.edge('fluid:' + recipe['fluid']['id'], needs, source, 'machine_recipe')
                continue
            if kind == 'oxygen_refill':
                for tank in ('light_oxygen_tank', 'medium_oxygen_tank', 'heavy_oxygen_tank'):
                    self.edge('filled_tank:' + ident(tank), [ident(tank), {ident('liquid_oxygen_canister'), ident('infinite_oxygen')}],
                              source, 'oxygen_refill')
            if 'result' in recipe:
                self.edge(recipe['result']['id'], needs, source, 'recipe')

    def code(self):
        interactions = [
            ('ice_bucket', ['minecraft:bucket', 'minecraft:ice'], 'suit/UtilityItems.kt'),
            ('radioisotope_core', ['block:foundation:venus_crashed_probe'], 'world/settlement/CrashedProbe.kt'),
            ('unknow_crystal', ['block:foundation:enceladus_crystal'], 'fixture/Geysers.kt'),
            ('sticky_desh_pickaxe', ['desh_pickaxe', 'block:foundation:red_slimeling_egg'], 'tool/HandheldTools.kt'),
            ('barnarda_c_tree_juice', ['minecraft:iron_axe', 'block:foundation:barnarda_c_test_glow_log'], 'content/gs/exo/BarnardsBlocks.kt'),
            ('barnarda_c_yellow_fruits', ['block:foundation:barnarda_c_reeds'], 'content/gs/exo/BarnardsBlocks.kt'),
            ('strange_seed', ['body:foundation:asteroids'], 'world/settlement/BasePieces.kt'),
            ('strange_seed_1', ['body:foundation:asteroids'], 'world/settlement/BasePieces.kt'),
        ]
        for output, inputs, code in interactions:
            self.edge(ident(output), [ident(n) if ':' not in n else n for n in inputs], str(KOTLIN.relative_to(ROOT) / code), 'interaction')
        spawns = [
            ('astro_wolf', ['minecraft:bone', 'oxygen_mask', 'body:minecraft:overworld'], 'creature/CreatureFeature.kt'),
            ('slimeling', ['block:foundation:red_slimeling_egg'], 'creature/SlimelingEggBlock.kt'),
            ('sludgeling', ['block:foundation:bacterial_sludge'], 'fluid/SpaceLiquidBlock.kt'),
            ('juicer', ['entity:foundation:spider_queen'], 'boss/SpiderQueen.kt'),
            ('evolved_witch', ['entity:foundation:alien_villager', 'minecraft:trident'], 'creature/AlienVillager.kt'),
        ]
        for entity, needs, code in spawns:
            self.edge('entity:' + ident(entity), [ident(n) if ':' not in n else n for n in needs], str(KOTLIN.relative_to(ROOT) / code), 'code_spawn')
        for block in ('mars_desh_ore', 'mars_stone'):
            self.edge(ident(block), ['block:' + ident(block), 'minecraft:diamond_pickaxe'], 'src/main/kotlin/host/bisquit/foundation/content/mars/MarsBlockTypes.kt', 'silk_touch')
        for block in ('asteroid_decoration', 'concealed_detector', 'dark_decoration_slab'):
            self.block(ident(block), ident('asteroids'), 'src/main/kotlin/host/bisquit/foundation/world/settlement/BasePieces.kt')
        for block in ('mars_cavernous_vine', 'bacterial_sludge'):
            self.block(ident(block), ident('mars'), 'src/main/kotlin/host/bisquit/foundation/world/engine/Carver.kt')
        self.block(ident('parachest'), ident('moon'), 'src/main/kotlin/host/bisquit/foundation/world/travel/Journeys.kt')
        self.edge('loot:' + ident('chests/crashed_probe'), ['block:' + ident('venus_crashed_probe')],
                  'src/main/kotlin/host/bisquit/foundation/world/settlement/CrashedProbeFeature.kt', 'structure_chest')
        self.edge('block:' + ident('dry_leaves'), ['body:' + ident('moon'), 'minecraft:oak_leaves'],
                  'src/main/kotlin/host/bisquit/foundation/survival/PlantFoodRules.kt', 'plant_decay')
        self.edge(ident('dry_leaves'), ['block:' + ident('dry_leaves'), 'minecraft:diamond_pickaxe'],
                  'src/main/kotlin/host/bisquit/foundation/content/gs/blocks/GsBlockTypes.kt', 'silk_touch')
        # Runtime multiblocks and block substitutions are attainable world states,
        # even though most intentionally have no inventory form.
        substitutions = [
            ('landing_pad_full', ['landing_pad'], 'rocket/LandingPad.kt'),
            ('buggy_fueling_pad_full', ['buggy_fueling_pad'], 'rocket/LandingPad.kt'),
            ('advanced_landing_pad_full', ['advanced_landing_pad'], 'rocket/LandingPad.kt'),
            ('advanced_landing_pad_part', ['advanced_landing_pad'], 'rocket/LandingPad.kt'),
            ('miner_base_full', ['miner_base'], 'miner/MinerBase.kt'),
            ('short_range_telepad_part', ['short_range_telepad'], 'beam/Telepad.kt'),
            ('multiblock_part', ['basic_solar_panel'], 'power/PowerMultiblock.kt'),
            ('pull_fluid_pipe', ['fluid_pipe', 'standard_wrench'], 'fluid/pipe/FluidPipeBlock.kt'),
            ('air_lock_seal', ['air_lock_controller', 'air_lock_frame', 'energy'], 'oxygen/AirLock.kt'),
            ('breathable_air', ['oxygen_sealer', 'fluid:foundation:oxygen', 'energy'], 'oxygen/OxygenSealer.kt'),
            ('bright_breathable_air', ['oxygen_sealer', 'fluid:foundation:oxygen', 'energy', 'body:foundation:asteroids'], 'oxygen/OxygenSealer.kt'),
            ('space_station_base', ['body:foundation:overworld_station'], 'world/station/StationPlatform.kt'),
            ('space_wart', ['body:foundation:asteroids'], 'world/settlement/BaseRoomContents.kt'),
            ('glowstone_wall_torch', ['glowstone_torch'], 'content/core/blocks/CoreTechnical.kt'),
            ('unlit_torch', ['minecraft:torch', 'body:foundation:moon'], 'oxygen/OxygenTorches.kt'),
            ('unlit_wall_torch', ['minecraft:torch', 'body:foundation:moon'], 'oxygen/OxygenTorches.kt'),
            ('unlit_wall_torch_lit', ['minecraft:torch', 'oxygen_distributor', 'fluid:foundation:oxygen', 'body:foundation:moon'], 'oxygen/OxygenTorches.kt'),
            ('barnarda_c_farmland', ['block:foundation:barnarda_c_grass', 'minecraft:iron_hoe'], 'content/gs/exo/ExoBlocks.kt'),
        ]
        for output, inputs, code in substitutions:
            self.edge('block:' + ident(output), [ident(n) if ':' not in n and n != 'energy' else n for n in inputs],
                      str(KOTLIN.relative_to(ROOT) / code), 'block_transformation')
        # SolarDropBlock resolves the dynamic solar_drop entry at runtime.
        for path in sorted((KOTLIN / 'content/gs/solar').glob('*Content.kt')):
            for line in path.read_text().splitlines():
                match = re.search(r'block\("([^"]+)".*SolarDropBlock\(.*?, "((?:foundation|minecraft):[^"]+)"', line)
                if match:
                    block, drop = match.groups()
                    source = str(path.relative_to(ROOT))
                    self.edge(ident(block), ['block:' + ident(block), 'minecraft:diamond_pickaxe'], source, 'silk_touch')
                    if drop != 'minecraft:air':
                        self.edge(drop, ['block:' + ident(block)], source, 'dynamic_loot')
        # Code-only conversions. Keep the implementing file beside each rule.
        conversions = [
            ('fuel', ['refinery', 'fluid:foundation:oil'], 'refining/Refinery.kt'),
            ('oxygen', ['water_electrolyzer', 'fluid:minecraft:water'], 'refining/WaterElectrolyzer.kt'),
            ('hydrogen', ['water_electrolyzer', 'fluid:minecraft:water'], 'refining/WaterElectrolyzer.kt'),
            ('methane', ['methane_synthesizer', 'fluid:foundation:hydrogen', 'carbon_fragments'], 'refining/MethaneSynthesizer.kt'),
            ('oxygen', ['oxygen_collector', 'body:minecraft:overworld', 'minecraft:oak_leaves'], 'oxygen/OxygenMachines.kt'),
        ]
        for output, inputs, source in conversions:
            self.edge('fluid:' + ident(output), [*(ident(i) if ':' not in i else i for i in inputs), 'energy'], str(KOTLIN.relative_to(ROOT) / source), 'code_conversion')
        for tank in ('light_oxygen_tank', 'medium_oxygen_tank', 'heavy_oxygen_tank'):
            self.edge('filled_tank:' + ident(tank), [ident(tank), ident('oxygen_compressor'), 'fluid:' + ident('oxygen'), 'energy'],
                      'src/main/kotlin/host/bisquit/foundation/oxygen/OxygenMachines.kt', 'oxygen_compression')
        source = str(KOTLIN.relative_to(ROOT) / 'refining/GasLiquefier.kt')
        for gas, liquid in [('methane', 'fuel'), ('oxygen', 'liquid_oxygen'), ('nitrogen', 'liquid_nitrogen'), ('argon', 'liquid_argon')]:
            self.edge('fluid:' + ident(liquid), [ident('gas_liquefier'), 'energy', 'fluid:' + ident(gas)], source, 'liquefaction')
        for body, (_, data, body_source) in self.body_data.items():
            dest = data['destination']
            gases = dest.get('atmosphere', {}).get('gases', ['nitrogen', 'oxygen'] if body == 'minecraft:overworld' else [])
            if any(gas in ('methane', 'oxygen', 'nitrogen', 'argon') for gas in gases[:3]):
                self.edge('fluid:' + ident('atmospheric_gases'), [ident('gas_liquefier'), ident('atmospheric_valve'), 'energy', 'body:' + body], source, 'atmospheric_intake')
            for gas, liquid in [('methane', 'fuel'), ('oxygen', 'liquid_oxygen'), ('nitrogen', 'liquid_nitrogen'), ('argon', 'liquid_argon')]:
                if gas in gases[:3]:
                    self.edge('fluid:' + ident(liquid), [ident('gas_liquefier'), ident('atmospheric_valve'), 'energy', 'body:' + body], source, 'atmospheric_liquefaction')
            if 'carbon_dioxide' in gases:
                self.edge('fluid:' + ident('carbon_dioxide'), [ident('methane_synthesizer'), ident('atmospheric_valve'), 'energy', 'body:' + body],
                          'src/main/kotlin/host/bisquit/foundation/refining/MethaneSynthesizer.kt', 'atmospheric_intake')
            if dest.get('meteor_frequency', 0) > 0:
                self.block(ident('fallen_meteor'), body, str(KOTLIN.relative_to(ROOT) / 'world/spawning/Meteor.kt'))
        # Any early generator supplies FE; coal generation needs no prior FE.
        for generator, extra in [('coal_generator', ['minecraft:coal']), ('basic_solar_panel', []), ('advanced_solar_panel', [])]:
            code = 'machine/generator/CoalGenerator.kt' if generator == 'coal_generator' else 'power/PowerBlockEntity.kt'
            self.edge('energy', [ident(generator), *extra], str(KOTLIN.relative_to(ROOT) / code), 'generation')
        for fluid in self.fluids:
            name = ident(fluid['id'])
            source = str(KOTLIN.relative_to(ROOT) / 'fluid/SpaceFluids.kt')
            if fluid['block']:
                self.edge('fluid:' + name, ['block:' + name, 'minecraft:bucket'], source, 'world_fluid')
                self.edge('block:' + name, ['fluid:' + name], source, 'fluid_placement')
            if fluid['bucket']:
                self.edge(ident(fluid['bucket']), ['fluid:' + name, 'minecraft:bucket'], source, 'bucket')
                self.edge('fluid:' + name, [ident(fluid['bucket'])], source, 'bucket_emptying')
            if fluid['canister']:
                self.edge(ident(fluid['canister']), ['fluid:' + name, ident('oil_canister')], source, 'canister_filling')
                # The empty oil canister's item id alone does not imply oil.
                if fluid['id'] != 'oil':
                    self.edge('fluid:' + name, [ident(fluid['canister'])], source, 'canister_emptying')
        source = str(KOTLIN.relative_to(ROOT) / 'creature/AlienVillager.kt')
        trade = ['body:' + ident('moon'), ident('frequency_module'), ident('lunar_sapphire')]
        for item in ('oxygen_mask', 'light_oxygen_tank', 'oxygen_gear', 'fuel_canister', 'parachute', 'battery', 'basic_wafer'):
            self.edge(ident(item), trade, source, 'trade')
        self.edge(ident('lunar_sapphire'), ['body:' + ident('moon'), ident('frequency_module'), 'minecraft:jungle_sapling'], source, 'trade')
        for a, b in [('buggy_schematic', 'tier_2_rocket_schematic'), ('tier_2_rocket_schematic', 'buggy_schematic'), ('tier_2_rocket_schematic', 'schematic_box'), ('tin_ingot', 'compressed_tin'), ('copper_ingot', 'compressed_copper'), ('oil_canister', 'dehydrated_carrot')]:
            self.edge(ident(b), trade + [ident(a)], source, 'trade')
        source = str(KOTLIN.relative_to(ROOT) / 'suit/UtilityItems.kt')
        for schematic in ('cone', 'body', 'engine', 'booster', 'stabiliser'):
            self.edge(ident('schematic_' + schematic), [ident('schematic_box')], source, 'kit')

    def travel(self):
        thermal, _ = self.get('data_maps/item', ident('thermal_padding'))
        thermal = thermal.get('values', {})
        for dimension, (name, data, source) in self.body_data.items():
            if dimension == 'minecraft:overworld':
                continue
            dest = data['destination']
            tier = dest['tier']
            rockets = {item for item in self.items if re.fullmatch(MOD + r'(?:tier_[1-3]_rocket|rocket_tier_[4-6])(?:_cargo_\d+|_inventory_\d+)?', item)
                       and int(re.search(r'\d', item)[0]) >= tier}
            needs = [rockets, 'fluid:' + ident('fuel'), ident('fuel_loader'), 'energy', ident('landing_pad')]
            if tier >= 5:
                needs[-1] = ident('advanced_landing_pad')
            if not dest.get('atmosphere', {}).get('breathable', False):
                needs.extend([ident('oxygen_mask'), ident('oxygen_gear'), {'filled_tank:' + ident(tank) for tank in ('light_oxygen_tank', 'medium_oxygen_tank', 'heavy_oxygen_tank')}])
            # ThermalRules.kt: strength must outpace the worst daily modifier.
            temperature = abs(dest.get('temperature', 0))
            if temperature:
                viable = set()
                for strength in range(1, 5):
                    base = abs(int(200 / temperature))
                    step = max(1, int(base * 5 / (temperature / max(1, strength / 2))))
                    normal = max(1, int(int(150 / strength) / temperature * max(1, temperature / strength) / 1.5))
                    if step > normal:
                        viable.add(strength)
                    elif dest.get('thermal_swing') and self.thermal_safe(dest, strength):
                        viable.add(strength)
                for part in ('helmet', 'chestplate', 'leggings', 'boots'):
                    pieces = {item for item, strength in thermal.items() if strength in viable and (part in item or part == 'helmet' and 'helm_' in item)}
                    needs.append(pieces)
            # StationOrbit.kt: creation consumes resources before a station exists.
            if data['kind'] == 'station':
                needs.extend([ident('tin_ingot'), ident('advanced_wafer'), 'minecraft:iron_ingot', ident('aluminum_ingot')])
                if 'overworld' not in dimension:
                    needs.extend([ident('heavy_duty_plate_tier_4'), ident('hematite')])
            self.edge('travel_gear:' + dimension, needs[1:], source, 'travel_gear')
            for origin, (origin_name, _, _) in self.body_data.items():
                if origin == dimension:
                    continue
                required, distance, same_system = self.route(origin_name, name)
                route_rockets = {rocket for rocket in rockets if int(re.search(r'\d', rocket)[0]) >= required
                                 and int(re.search(r'\d', rocket)[0]) >= distance}
                route_needs = ['body:' + origin, 'travel_gear:' + dimension, route_rockets]
                if not same_system:
                    route_needs.extend([ident('modification_table'), ident('sublight_engine')])
                self.edge('body:' + dimension, route_needs,
                          source + '; route from ' + origin + ' (map/MapRoute.kt)', 'travel')

    def route(self, origin, target):
        def parent(name):
            return self.all_bodies[name].get('parent')

        def system(name):
            while self.all_bodies[name]['kind'] != 'system':
                name = parent(name)
            return name

        def planet(name):
            return parent(name) if self.all_bodies[name]['kind'] in ('moon', 'station') else name

        start = self.all_bodies[planet(origin)].get('orbit', {}).get('distance', 0)
        end = self.all_bodies[planet(target)].get('orbit', {}).get('distance', 0)
        child = self.all_bodies[target]['kind'] in ('moon', 'station')
        distance = abs(math.floor((start - end) * 100)) / 100
        if child:
            distance += self.all_bodies[target].get('orbit', {}).get('distance', 0) / 100
        elif self.all_bodies[origin]['kind'] in ('moon', 'station'):
            distance += self.all_bodies[origin].get('orbit', {}).get('distance', 0) / 100
        same_system = system(origin) == system(target)
        required = min(6, max((tier for tier in range(7) if distance >= (.25 if child else .2) * tier), default=0) + 1) if same_system else 6
        return required, distance, same_system

    def condition(self, condition):
        kind = condition['type']
        if kind == 'neoforge:not':
            return not self.condition(condition['value'])
        if kind == 'neoforge:tag_empty':
            return not self.tag('item', condition['tag'])
        raise ValueError(f'Unsupported load condition: {condition}')

    def advancement_graph(self):
        custom = {'foundation:launch_rocket': ['body:foundation:moon'],
                  'foundation:create_space_station': ['body:foundation:overworld_station'],
                  'foundation:boss_moon': ['entity:foundation:evolved_skeleton_boss']}
        trigger_source = REFERENCE / 'mc-sources/net/minecraft/advancements/CriteriaTriggers.java'
        vanilla_triggers = {'minecraft:' + name for name in re.findall(r'register\("([^"]+)"', trigger_source.read_text())}
        for name, data, source in self.entries('advancement'):
            self.advancements[name] = data
            if data.get('parent') and not self.get('advancement', data['parent'])[0]:
                self.errors.append(source + ': missing parent ' + data['parent'])
            icon = data.get('display', {}).get('icon', {}).get('id')
            if icon and icon not in self.items | self.vanilla:
                self.errors.append(source + ': unknown icon ' + icon)
            for criterion, value in data['criteria'].items():
                trigger = value['trigger']
                needs = []
                if trigger in custom:
                    needs.extend(custom[trigger])
                elif trigger not in vanilla_triggers:
                    self.errors.append(source + ': unknown trigger ' + trigger)
                conditions = value.get('conditions', {})
                if trigger == 'minecraft:inventory_changed':
                    for predicate in conditions.get('items', []):
                        values = self.group(predicate['items'])
                        if not values or values - self.items - self.vanilla:
                            self.errors.append(source + ': invalid item predicate ' + str(predicate))
                        needs.append(values)
                elif trigger == 'minecraft:changed_dimension':
                    for field in ('from', 'to'):
                        if field in conditions:
                            dimension = conditions[field]
                            if dimension not in self.body_data and not dimension.startswith('minecraft:'):
                                self.errors.append(source + ': unknown dimension ' + dimension)
                            needs.append('body:' + dimension)
                elif trigger == 'minecraft:enter_block':
                    block = conditions['block']
                    if block not in self.blocks:
                        self.errors.append(source + ': unknown block ' + block)
                    needs.append('block:' + block)
                self.edge('criterion:' + name + '/' + criterion, needs, source, 'advancement_criterion')
            requirements = data.get('requirements', [[criterion] for criterion in data['criteria']])
            for group in requirements:
                if set(group) - data['criteria'].keys():
                    self.errors.append(source + ': unknown required criterion')
            self.edge('advancement:' + name, [{'criterion:' + name + '/' + criterion for criterion in group} for group in requirements], source, 'advancement')
            seen = {name}
            parent = data.get('parent')
            while parent:
                if parent in seen:
                    self.errors.append(source + ': parent cycle ' + parent)
                    break
                seen.add(parent)
                parent = self.get('advancement', parent)[0].get('parent')

    def legacy_exceptions(self):
        # These are decisions about the supplied legacy corpus, never a fallback
        # for an unknown item. New gaps must remain unexpected.
        files = defaultdict(list)
        for directory in ('Galacticraft-Legacy/src/main/java', 'GalaxySpace/src/main/java'):
            for path in (REFERENCE / directory).rglob('*.java'):
                files[path.stem].append(path)
        self.legacy_files = files

        def evidence(items, classname, reason, anchor):
            namespace, _, name = classname.rpartition(':')
            matches = [path for path in files[name] if not namespace or namespace in path.parts]
            if len(matches) != 1:
                raise ValueError(f'Ambiguous legacy class {classname}: {matches}')
            path = matches[0]
            lines = path.read_text().splitlines()
            line = next((i + 1 for i, text in enumerate(lines) if anchor in text), None)
            if line is None:
                raise ValueError(f'Missing evidence {anchor} in {path}')
            proof = {'source': str(path.relative_to(REFERENCE)), 'line': line, 'reason': reason}
            for item in items:
                self.expected[ident(item)] = proof

        evidence([item.removeprefix(MOD) for item in self.items if item.endswith('_spawn_egg')], 'GCItems',
                 'Spawn eggs have no legacy survival recipe, loot or trade source; the new individual eggs replace creative entity spawning.', 'public class GCItems')
        for item in sorted(self.items):
            if 'prefueled' in item and 'rover' not in item:
                old = self.sources[item]['class']
                evidence([item], old, 'Prefueled creative rocket variant; normal rockets retain fuel as stack data without changing item id.', 'getSubItems')
        evidence(['infinite_battery'], 'ItemBatteryInfinite', 'Creative infinite energy item; no survival acquisition.', 'class ItemBatteryInfinite')
        evidence(['infinite_oxygen'], 'ItemCanisterOxygenInfinite', 'Creative infinite oxygen supply; no survival acquisition.', 'class ItemCanisterOxygenInfinite')
        evidence(['barnarda_c_desert_flower', 'barnarda_c_green_fern', 'barnarda_c_hopper_flower', 'barnarda_c_red_fern',
                  'barnarda_c_tall_grass', 'barnarda_c_tallgrass_dark', 'barnarda_c_yellow_grass'],
                 'Barnarda_C_Dandelions', 'Plants drop seeds/reeds or nothing, not these block items; shearing is disabled.', 'public Item getItemDropped')
        evidence(['barnarda_c_leaves_balls', 'barnarda_c_light_balls'], 'Barnarda_C_Dandelions',
                 'Harvest yields glowstone dust instead of the plant.', 'public Item getItemDropped')
        evidence(['barnarda_c_water_grass'], 'Barnarda_C_Water_Grass', 'getItemDropped returns null.', 'public Item getItemDropped')
        evidence(['barnarda_c_farmland'], 'Barnarda_C_Farmland', 'Farmland drops dirt; it can be made in-world with a hoe.', 'public Item getItemDropped')
        evidence(['barnarda_c_birch_log'], 'BRBlocks', 'Registered birch log is unused by the active legacy tree generators; only violet logs generate.', 'BARNARDA_C_BIRCH_LOG')
        evidence(['barnarda_c_grass_1'], 'Barnarda_C_Grass', 'Second registered grass variant is unused by active legacy generation or transformations.', 'GRASS_1(1')
        evidence(['barnarda_c_sandstone', 'barnarda_c_violet_door', 'barnarda_c_violet_trapdoor'], 'CraftingRecipesBarnarda_C',
                 'No legacy recipe or active world source. The entire block recipe method only crafts stone bricks and planks; beach sandstone is vanilla.', 'private static void addBlockRecipes')
        evidence(['blackhole_engine', 'plasma_engine'], 'ItemRocketModules', 'Registered unused engine variants; only ion and sublight engines have acquisition/module paths.', 'class ItemRocketModules')
        evidence(['plasma_axe', 'plasma_pickaxe', 'plasma_sword'], 'CraftingRecipesOverworld',
                 'Plasma tool crafting is inside a block comment; no other survival source.', 'GSItems.PlasmaSword')
        evidence(['empty_plasma_cell'], 'ItemPlasmaPickaxe', 'Only returned while using a plasma tool, whose crafting is disabled.', 'EMPTY_PLASMA_CELL')
        evidence(['concealed_detector'], 'BlockConcealedDetector', 'quantityDropped returns zero and canSilkHarvest returns false.', 'public int quantityDropped')
        evidence(['dungeon_finder'], 'GCItems', 'Registered locator has no recipe, loot or trade source in the supplied legacy corpus.', 'GCItems.dungeonFinder =')
        evidence(['guide_book'], 'ItemBasicGS', 'Guide item is registered and usable but has no legacy recipe, loot, trade or login grant.', 'GUIDE_BOOK(19')
        evidence(['enceladus_crystal'], 'EnceladusCrystal', 'Non-full tile-entity block drops unknown crystal rather than itself; no Silk Touch path.', 'public Item getItemDropped')
        evidence(['hydrogen_ice', 'hydrogen_ice_crystal', 'methane_ice', 'methane_ice_crystal'], 'BlockSurfaceIce',
                 'Registered ice variants have no active legacy generation or crafting source. Oxygen, nitrogen and dry ice generate.', 'class BlockSurfaceIce')
        evidence(['laser_turret'], 'RecipeManagerVenus', 'No recipe, loot or world placement source for the registered laser turret in the supplied legacy corpus.', 'public static void addUniversalRecipes')
        evidence(['mars_boss_spawner', 'venus_boss_spawner'], 'BlockBossSpawner', 'Technical dungeon spawners have no item drop or survival recipe.', 'class BlockBossSpawner')
        evidence(['mars_rover', 'mars_rover_prefueled'], 'GalaxySpace:CraftingRecipesMars', 'Registered rover has no active recipe or other survival source.', 'public class CraftingRecipesMars')
        evidence(['schematic_port_nuclear_reactor'], 'ItemSchematics', 'Registered texture/item only; no enabled workbench page, recipe or treasure source.', 'class ItemSchematics')
        evidence(['proxima_b_tallgrass', 'proxima_b_tallgrass_2'], 'Proxima_B_Dandelions', 'No block item drops; shearing is disabled.', 'public Item getItemDropped')
        evidence(['tauceti_f_algae', 'tauceti_f_algae_base', 'tauceti_f_algae_top', 'tauceti_f_red_algae', 'tauceti_f_slime_algae_base',
                  'tauceti_f_slime_algae_top', 'tauceti_f_thick_algae'], 'TauCeti_F_Watergrass',
                 'Non-full underwater plants drop no item and isShearable returns false.', 'public boolean isShearable')
        evidence([item.removeprefix(MOD) for item in self.items if item.startswith(MOD + 'tauceti_f_') and 'coral' in item], 'TauCeti_F_Corals',
                 'Corals have no active world generation or recipe; getItemDropped yields no block and shearing is disabled.', 'public boolean isShearable')
        evidence(['tauceti_f_grass'], 'WorldProviderTauCeti_F_WE', 'Active layers use stone and dirt, never the registered grass variant.', 'terrainGenerator.worldStoneBlock')
        evidence(['titanium_dust'], 'CompatModuleIC2Asteroids', 'Dust is produced by optional external-mod processing, absent with only GC, GS and AsmodeusCore.', 'titaniumDust')
        evidence(['unlit_torch'], 'BlockUnlitTorch', 'Harvest always returns the lit torch inventory item; extinguished torches exist only in-world.', 'ret.add(new ItemStack(this.litVersion))')
        evidence(['venus_vapor_spout'], 'BlockSpout', 'Tile-entity spout drops soft Venus rock; no Silk Touch inventory path.', 'public Item getItemDropped')
        evidence(['fluid:foundation:oil_gc', 'fluid:foundation:fuel_gc'], 'GCFluids',
                 'Alternative legacy fluid ids, selected only by the old-fluid-id compatibility option; the default oil/fuel sources use canonical ids.', 'class GCFluids')
        evidence(['fluid:foundation:liquid_methane'], 'TileEntityGasLiquefier',
                 'Methane liquefies to rocket fuel, not the registered unused liquidmethane fluid.', 'METHANE(0')
        evidence(['fluid:foundation:argon', 'fluid:foundation:helium'], 'AsteroidsModule',
                 'Registered compatibility gases have no standalone survival output in this three-mod set. Atmospheric argon is processed directly into liquid argon.', 'registerFluid("argon"')

    def item_uses(self):
        uses = {item: set(self.uses[item]) for item in self.items}
        # Items with behavior rather than recipe consumers. Source files are
        # cited so these claims can be checked independently of reachability.
        behavior = {
            'power/PowerBlockEntity.kt': ['iron_fan', 'steel_fan', 'plastic_fan', 'carbon_fan'],
            'suit/PlasmaTools.kt': ['filled_plasma_cell', 'plasma_axe', 'plasma_pickaxe', 'plasma_sword'],
            'suit/UtilityItems.kt': ['animal_cage', 'guide_book', 'colonist_kit', 'advanced_emergency_kit', 'antiradiation_tablets', 'emergency_portable_teleport'],
            'tool/HandheldTools.kt': ['dungeon_finder', 'standard_wrench'],
            'suit/PoweredTools.kt': ['gas_extractor', 'geo_scanner', 'fluid_manipulator'],
            'gadget/Flag.kt': ['flag'],
            'gadget/Grapple.kt': ['grapple'],
            'gadget/MeteorChunk.kt': ['hot_meteor_chunk'],
            'tool/Checklist.kt': ['prelaunch_checklist'],
            'player/GearInventory.kt': ['infinite_oxygen', 'oxygen_tank_6', 'sensor_glasses', 'shield_controller', 'temp_shield_control'],
            'creature/CreatureInventory.kt': ['slimeling_cargo'],
            'creature/AstroWolf.kt': ['wolf_thermal_suit'],
            'gsmachine/GsMachines.kt': ['module_energy', 'module_expander', 'module_speed', 'module_stabiliser'],
            'content/gs/exo/Barnards.kt': ['barnarda_c_violet_reeds'],
            'miner/AstroMinerItem.kt': ['astro_miner'],
            'world/travel/Vehicles.kt': ['buggy', 'buggy_18_cargo', 'buggy_36_cargo', 'buggy_54_cargo', 'mars_rover', 'mars_rover_prefueled'],
            'gsmachine/ModificationTable.kt': ['ion_engine', 'sublight_engine', 'oxygen_tank_epp_1'],
            'energy/BatteryItem.kt': ['battery', 'infinite_battery', 'advanced_battery', 'extra_battery', 'modern_battery', 'ultimate_battery'],
            'tool/AtomicBatteryItem.kt': ['atomic_battery'],
            'dungeon/DungeonTier.kt': ['tier_1_dungeon_key', 'tier_2_dungeon_key', 'tier_3_dungeon_key', 'dungeon_key_tier_4', 'dungeon_key_tier_5'],
        }
        for source, items in behavior.items():
            for item in items:
                if ident(item) in uses:
                    uses[ident(item)].add('behavior: src/main/kotlin/host/bisquit/foundation/' + source)
        for item in self.items:
            if item in self.blocks:
                uses[item].add('placeable block')
            if item.endswith('_spawn_egg'):
                uses[item].add('spawn entity in creative')
            if re.search(r'(?:sword|axe|pickaxe|shovel|spade|hoe)$', item):
                uses[item].add('tool or weapon: content registrations')
            if re.search(r'(?:helmet|helm_tier_[34]|chestplate|leggings|boots|cobalt_chest|cobalt_legs|space_suit_(?:light_)?(?:head|chest|legs|feet)|jetpack)$', item):
                uses[item].add('wearable: player/GearInventory.kt and content registrations')
            if 'rocket' in item and re.search(r'(?:tier_[123]_rocket|rocket_tier_[456]|cargo_rocket)', item) and not any(p in item for p in ('engine', 'fins', 'schematic')):
                uses[item].add('vehicle: rocket/RocketItem.kt')
            if re.search(r'(?:dehydrated_|cheeseburger|canned_beef|cheese_curd|cheese_slice|barnarda_c_yellow_fruits)', item):
                uses[item].add('food: content registrations')
        return {item: sorted(values) for item, values in sorted(uses.items())}

    def reverse_audit(self):
        findings = []
        for item in sorted(self.expected.keys() & self.known.keys()):
            findings.append({'item': item, 'reason': 'Legacy-unobtainable item has a survival path', 'path': self.known[item]})
        for name, recipe in self.recipes.items():
            result = recipe.get('result', {}).get('id', '')
            if 'dungeon_key' in result or result == ident('schematic_box'):
                findings.append({'recipe': name, 'reason': 'Boss key or traded schematic box is craftable'})
            if 'schematic' in result and result not in (ident('blank_schematic'), ident('schematic_box')):
                inputs = recipe.get('ingredients', [])
                inputs = inputs.values() if isinstance(inputs, dict) else inputs
                if not any(result in self.group(ingredient) for ingredient in inputs if ingredient):
                    findings.append({'recipe': name, 'reason': 'Schematic crafting does not require its original'})
        return findings

    def unused_audit(self, uses):
        dormant = {
            'blackhole_engine': ('ItemRocketModules', 'Unused legacy engine; only ion and sublight modules install.'),
            'plasma_engine': ('ItemRocketModules', 'Unused legacy engine; only ion and sublight modules install.'),
            'empty_plasma_cell': ('ItemBasicGS', 'Empty spent cell has no legacy refill recipe.'),
            'schematic_port_nuclear_reactor': ('ItemSchematics', 'No enabled legacy reactor schematic page.'),
            'strange_seed': ('ItemStrangeSeed', 'Legacy ItemStrangeSeed is a plain Item; it has no planting or crafting use.'),
            'strange_seed_1': ('ItemStrangeSeed', 'Legacy ItemStrangeSeed is a plain Item; it has no planting or crafting use.'),
            'tier_3_rocket_schematic': ('CraftingRecipesOverworld', 'Advanced rocket crafting removes the GC tier 3 workbench page, as in the default old GS configuration.'),
            'uranium_fragments': ('ItemBasicGS', 'Registered and dropped by old uranium ore/treasure, with no active recipe or fuel consumer.'),
        }
        result = {}
        for item, consumers in uses.items():
            if consumers:
                continue
            old = dormant.get(item.removeprefix(MOD))
            if old:
                classname, reason = old
                matches = self.legacy_files[classname]
                if len(matches) != 1:
                    raise ValueError(f'Ambiguous unused item evidence for {item}')
                result[item] = {'expected': True, 'source': str(matches[0].relative_to(REFERENCE)), 'reason': reason}
            else:
                result[item] = {'expected': False, 'reason': 'No recipe or runtime consumer identified'}
        return result

    @staticmethod
    def thermal_safe(dest, strength):
        # ThermalRules.kt: a cold part of the day can be offset by warming later.
        level = 0
        day = dest['day_length']
        for tick in range(day * 2):
            angle = (tick % day) / day - .25
            if angle < 0:
                angle += 1
            angle += (.5 - math.cos(angle * math.pi) / 2 - angle) / 3
            modifier = max(dest['temperature'] + abs(dest['temperature']) * math.cos(angle * math.tau) * dest['thermal_swing'], -9.102)
            base = abs(math.floor(200 / modifier))
            normal = max(1, math.floor(math.floor(150 / strength) / abs(modifier) * max(1, abs(modifier) / strength) / 1.5))
            if tick % normal == 0:
                level = level + 1 if level < 0 else max(0, level - 1)
            modifier /= max(1, strength / 2)
            cooldown = max(base, 1) + base * 4
            step = max(1, math.floor(cooldown / abs(modifier)))
            if tick % step == 0:
                level = max(-22, min(22, level + (1 if modifier > 0 else -1)))
            if step > normal:
                level = min(0, level + 2) if level < 0 else max(0, level - 2)
            elif tick % cooldown == 0 and abs(level) >= 22:
                return False
        return True

    def solve(self):
        step = 1
        while True:
            found = {}
            for edge in self.edges:
                if edge.result in self.known or edge.result in found:
                    continue
                if all(group & self.known.keys() for group in edge.needs):
                    found[edge.result] = {'step': step, 'kind': edge.kind, 'source': edge.source,
                                          'prerequisites': [min(group & self.known.keys(), key=lambda n: (self.known[n]['step'], n)) for group in edge.needs]}
            if not found:
                break
            self.known.update(found)
            step += 1

    def missing(self, node, seen=()):
        if node in seen:
            return {'node': node, 'reason': 'cycle'}
        options = self.incoming[node]
        if not options:
            return {'node': node, 'reason': 'no source'}
        best = min(options, key=lambda e: sum(not (g & self.known.keys()) for g in e.needs))
        group = next(g for g in best.needs if not (g & self.known.keys()))
        return {'node': node, 'source': best.source, 'missing': self.missing(min(group), (*seen, node)) if group else 'empty ingredient/tag'}

    def result(self, node):
        if node in self.known:
            return {'status': 'obtainable', **self.known[node]}
        return {'status': 'unobtainable', 'expected': node in self.expected, 'evidence': self.expected.get(node), 'missing': self.missing(node)}

    def run(self):
        self.world()
        self.loot()
        self.recipes_graph()
        self.code()
        self.travel()
        self.advancement_graph()
        self.legacy_exceptions()
        self.solve()
        for block in self.blocks:
            if 'block:' + block not in self.known and block in self.expected:
                self.expected['block:' + block] = self.expected[block]
        for source in sorted({edge.source for edge in self.edges if edge.source.startswith('src/main/kotlin')}):
            if not (ROOT / source).is_file():
                self.errors.append('Missing code citation: ' + source)
        entries = {item: self.result(item) for item in sorted(self.items)}
        blocks = {block: {**self.result(block if self.blocks[block]['item'] else 'block:' + block),
                          'has_item': self.blocks[block]['item'], 'world_state': self.result('block:' + block)} for block in sorted(self.blocks)}
        bodies = {dimension: self.result('body:' + dimension) for dimension in sorted(self.body_data)}
        advancements = {name: self.result('advancement:' + name) for name in self.advancements}
        uses = self.item_uses()
        unused = self.unused_audit(uses)
        reverse = self.reverse_audit()
        unknown = [item for item, result in entries.items() if result['status'] == 'unobtainable' and not result['expected']]
        unknown_blocks = [block for block, value in blocks.items() if value['status'] == 'unobtainable' and not value['expected']]
        fluids = {ident(fluid['id']): self.result('fluid:' + ident(fluid['id'])) for fluid in self.fluids}
        unknown_fluids = [fluid for fluid, value in fluids.items() if value['status'] == 'unobtainable' and not value['expected']]
        for name, value in advancements.items():
            if value['status'] != 'obtainable':
                self.errors.append('Unachievable advancement: ' + name)
        fixes = [
            {'id': 'overworld_oil', 'cause': 'GC EventHandlerGC.generateOil had no modern feature; fuel was behind interstellar travel.'},
            {'id': 'compressing/compressed_bronze', 'cause': 'Missing legacy nonempty-ore-dictionary guard for optional bronze ingots.'},
            {'id': 'compressing/compressed_steel', 'cause': 'Missing legacy nonempty-ore-dictionary guard for optional steel ingots.'},
            {'id': 'astro_wolf', 'cause': 'Missing GSEventHandler.onEntityInteract mask conversion left wolf thermal suits without a survival-obtainable target.'},
            *({'id': item, 'cause': 'Legacy Silk Touch preservation was missing while ordinary drops remained correct.'}
              for item in ('oxygen_ice', 'nitrogen_ice', 'dry_ice', 'barnarda_c_grass', 'proxima_b_grass', 'dry_leaves')),
        ]
        report = {'assumptions': {'scope': __doc__, 'configuration': 'Default server configuration, advanced rocket crafting and sublight engines enabled.',
                                 'travel': 'Declared provider tier plus distance tier, reachable departure body, fuel, pad, loader, oxygen and thermal gear; interstellar routes require an installed sublight engine.',
                                 'pressure_and_radiation': 'Cancelled by default in survival/AtmosphereRules.kt; corrosion damages armor, not the player, so a shield is optional.',
                                 'silk_touch': 'Vanilla enchanted tools are available under the requested vanilla-item seed assumption.'},
                  'counts': {'items': len(entries), 'blocks': len(blocks), 'standalone_items': len(self.items - self.blocks.keys()),
                             'obtainable_items': len(entries) - sum(v['status'] == 'unobtainable' for v in entries.values()),
                             'unobtainable_items': sum(v['status'] == 'unobtainable' for v in entries.values()),
                             'expected_unobtainable_items': sum(v['status'] == 'unobtainable' and v['expected'] for v in entries.values()),
                             'unexpected_unobtainable': len(unknown), 'unexpected_unobtainable_blocks': len(unknown_blocks),
                             'obtainable_blocks': sum(v['status'] == 'obtainable' for v in blocks.values()),
                             'expected_unobtainable_blocks': sum(v['status'] == 'unobtainable' and v['expected'] for v in blocks.values()),
                             'unexpected_unobtainable_fluids': len(unknown_fluids),
                             'recipes': len(self.recipes), 'advancements': len(advancements), 'bodies': len(bodies),
                             'gaps_found': len(fixes), 'gaps_fixed': len(fixes)},
                  'items': entries, 'blocks': blocks, 'bodies': bodies,
                  'fluids': fluids,
                  'progression': sorted([{'body': k, **v} for k, v in bodies.items() if v['status'] == 'obtainable'], key=lambda v: (v['step'], v['body'])),
                  'advancements': advancements, 'item_uses': uses, 'unused_items': unused,
                  'entities': {name.removeprefix(MOD + 'entities/'): self.result('entity:' + ident(name.removeprefix(MOD + 'entities/')))
                               for name, _, _ in self.entries('loot_table') if name.startswith(MOD + 'entities/')},
                  'reverse_audit': {'findings': reverse, 'extra_obtainability_removed': [], 'checked': 'Legacy-unobtainable items, creative variants, boss keys and schematic acquisition/duplication.'},
                  'fixes': fixes,
                  'proof_nodes': {node: value for node, value in sorted(self.known.items()) if node not in self.items and not node.startswith('minecraft:')},
                  'errors': sorted(set(self.errors))}
        (ROOT / 'tools/manifest/obtainability.json').write_text(json.dumps(report, indent=2) + '\n')
        print(json.dumps(report['counts']))
        print('Unexpected unobtainable:', ', '.join(item.removeprefix(MOD) for item in unknown))
        print('Unreachable bodies:', ', '.join(k for k, v in bodies.items() if v['status'] != 'obtainable'))
        print('Errors:', len(report['errors']))
        return bool(unknown or unknown_blocks or unknown_fluids or reverse or any(not v['expected'] for v in unused.values()) or report['errors'] or
                    any(value['status'] != 'obtainable' for value in bodies.values()))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.parse_args()
    sys.exit(Audit().run())
