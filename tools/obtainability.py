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
KOTLIN = ROOT / 'src/main/kotlin/host/bisquit/space'
MOD = 'bisquitspace:'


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
        self.sources = {}
        self.recipes = {}
        self.expected = {}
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

    def entries(self, folder, namespace='bisquitspace'):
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
        if value.get('type') == 'bisquitspace:config':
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
        for name, body, source in self.entries('bisquitspace/celestial_body'):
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
                    terrain, terrain_source = self.get('bisquitspace/' + folder, generator[field])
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
            'nickel_deposit': ('world/terrain/NickelDepositFeature.kt', ['asteroid_rock', 'nickel_ore', 'copper_ore']),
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
                self.block(ident('oil'), body, 'src/main/kotlin/host/bisquit/space/world/exo/ExoLakes.kt')
        if kind.startswith('tauceti_f_') and kind.endswith('_plants'):
            plants = {'shelf': ['red_algae', 'slime_algae_base', 'slime_algae_top'],
                      'algae': ['algae_base', 'algae', 'algae_top'], 'deep': ['algae_base', 'algae', 'algae_top', 'thick_algae']}
            outputs[kind] = ('world/exo/TauCetiPlantsFeature.kt', ['tauceti_f_' + p for p in plants[kind.removeprefix('tauceti_f_').removesuffix('_plants')]])
        if kind in outputs:
            code, blocks = outputs[kind]
            for block in blocks:
                self.block(ident(block), body, str(KOTLIN.relative_to(ROOT) / code))
        if kind == 'venus_crashed_probe':
            self.block(ident('venus_scorched_rock'), body, 'src/main/kotlin/host/bisquit/space/world/settlement/CrashedProbeFeature.kt')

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
            source = 'src/main/kotlin/host/bisquit/space/dungeon/DungeonTier.kt'
            self.edge('entity:' + ident(boss), ['body:' + ident(body)], source, 'boss_spawn')
            self.edge(ident(key), ['entity:' + ident(boss)], source, 'boss_key')
        self.edge('entity:' + ident('alien_villager'), ['body:' + ident('moon')],
                  'src/main/kotlin/host/bisquit/space/world/settlement/VillagePieces.kt', 'village_spawn')

    def loot(self):
        for name, data, source in self.entries('loot_table'):
            category, _, leaf = name.removeprefix(MOD).partition('/')
            prerequisite = 'loot:' + name
            if category == 'blocks':
                prerequisite = 'block:' + ident(leaf)
            elif category == 'entities':
                prerequisite = 'entity:' + ident(leaf)
            self.loot_entries(data, [prerequisite], source)
        for block, description in self.blocks.items():
            if description['item']:
                self.edge('block:' + block, [block], 'BlockItem placement', 'placement')

    def loot_entries(self, data, needs, source):
        # Every branch with a positive probability is a possible acquisition.
        for entry in walk(data):
            if entry.get('type') == 'minecraft:item':
                if entry.get('weight', 1) <= 0:
                    continue
                self.edge(entry['name'], needs, source, 'loot')
            elif entry.get('type') == 'minecraft:loot_table':
                self.edge('loot:' + entry['value'], needs, source, 'loot_reference')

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
            self.edge('page:' + page, [schematic] if schematic else [], 'src/main/kotlin/host/bisquit/space/crafting/LegacySchematicPages.kt', 'schematic')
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
                    fluid = entry.get('components', {}).get('bisquitspace:canister_contents', {})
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
            if 'result' in recipe:
                self.edge(recipe['result']['id'], needs, source, 'recipe')

    def code(self):
        interactions = [
            ('ice_bucket', ['minecraft:bucket', 'minecraft:ice'], 'suit/UtilityItems.kt'),
            ('radioisotope_core', ['block:bisquitspace:venus_crashed_probe'], 'world/settlement/CrashedProbe.kt'),
            ('unknow_crystal', ['block:bisquitspace:enceladus_crystal'], 'fixture/Geysers.kt'),
            ('sticky_desh_pickaxe', ['desh_pickaxe', 'block:bisquitspace:red_slimeling_egg'], 'tool/HandheldTools.kt'),
            ('barnarda_c_tree_juice', ['minecraft:iron_axe', 'block:bisquitspace:barnarda_c_test_glow_log'], 'content/gs/exo/BarnardsBlocks.kt'),
            ('barnarda_c_yellow_fruits', ['block:bisquitspace:barnarda_c_reeds'], 'content/gs/exo/BarnardsBlocks.kt'),
            ('strange_seed', ['body:bisquitspace:asteroids'], 'world/settlement/BasePieces.kt'),
            ('strange_seed_1', ['body:bisquitspace:asteroids'], 'world/settlement/BasePieces.kt'),
        ]
        for output, inputs, code in interactions:
            self.edge(ident(output), [ident(n) if ':' not in n else n for n in inputs], str(KOTLIN.relative_to(ROOT) / code), 'interaction')
        for block in ('mars_desh_ore', 'mars_stone'):
            self.edge(ident(block), ['block:' + ident(block), 'minecraft:diamond_pickaxe'], 'src/main/kotlin/host/bisquit/space/content/mars/MarsBlockTypes.kt', 'silk_touch')
        for block in ('asteroid_decoration', 'concealed_detector', 'dark_decoration_slab'):
            self.block(ident(block), ident('asteroids'), 'src/main/kotlin/host/bisquit/space/world/settlement/BasePieces.kt')
        for block in ('mars_cavernous_vine', 'bacterial_sludge'):
            self.block(ident(block), ident('mars'), 'src/main/kotlin/host/bisquit/space/world/engine/Carver.kt')
        self.block(ident('parachest'), ident('moon'), 'src/main/kotlin/host/bisquit/space/world/travel/Journeys.kt')
        # SolarDropBlock resolves the dynamic solar_drop entry at runtime.
        for path in sorted((KOTLIN / 'content/gs/solar').glob('*Content.kt')):
            for line in path.read_text().splitlines():
                match = re.search(r'block\("([^"]+)".*SolarDropBlock\(.*?, "((?:bisquitspace|minecraft):[^"]+)"', line)
                if match:
                    block, drop = match.groups()
                    source = str(path.relative_to(ROOT))
                    self.edge(ident(block), ['block:' + ident(block), 'minecraft:diamond_pickaxe'], source, 'silk_touch')
                    if drop != 'minecraft:air':
                        self.edge(drop, ['block:' + ident(block)], source, 'dynamic_loot')
        # Code-only conversions. Keep the implementing file beside each rule.
        conversions = [
            ('fuel', ['refinery', 'fluid:bisquitspace:oil'], 'refining/Refinery.kt'),
            ('oxygen', ['water_electrolyzer', 'fluid:minecraft:water'], 'refining/WaterElectrolyzer.kt'),
            ('hydrogen', ['water_electrolyzer', 'fluid:minecraft:water'], 'refining/WaterElectrolyzer.kt'),
            ('methane', ['methane_synthesizer', 'fluid:bisquitspace:hydrogen', 'carbon_fragments'], 'refining/MethaneSynthesizer.kt'),
            ('oxygen', ['oxygen_collector', 'body:minecraft:overworld', 'minecraft:oak_leaves'], 'oxygen/OxygenMachines.kt'),
        ]
        for output, inputs, source in conversions:
            self.edge('fluid:' + ident(output), [*(ident(i) if ':' not in i else i for i in inputs), 'energy'], str(KOTLIN.relative_to(ROOT) / source), 'code_conversion')
        source = str(KOTLIN.relative_to(ROOT) / 'refining/GasLiquefier.kt')
        for gas, liquid in [('methane', 'fuel'), ('oxygen', 'liquid_oxygen'), ('nitrogen', 'liquid_nitrogen'), ('argon', 'liquid_argon')]:
            self.edge('fluid:' + ident(liquid), [ident('gas_liquefier'), 'energy', 'fluid:' + ident(gas)], source, 'liquefaction')
        for body, (_, data, body_source) in self.body_data.items():
            dest = data['destination']
            gases = dest.get('atmosphere', {}).get('gases', ['nitrogen', 'oxygen'] if body == 'minecraft:overworld' else [])
            for gas, liquid in [('methane', 'fuel'), ('oxygen', 'liquid_oxygen'), ('nitrogen', 'liquid_nitrogen'), ('argon', 'liquid_argon')]:
                if gas in gases[:3]:
                    self.edge('fluid:' + ident(liquid), [ident('gas_liquefier'), ident('atmospheric_valve'), 'energy', 'body:' + body], source, 'atmospheric_liquefaction')
            if dest.get('meteor_frequency', 0) > 0:
                self.block(ident('fallen_meteor'), body, str(KOTLIN.relative_to(ROOT) / 'world/spawning/Meteor.kt'))
        # Any early generator supplies FE; coal generation needs no prior FE.
        for generator, extra in [('coal_generator', ['minecraft:coal']), ('basic_solar_panel', []), ('advanced_solar_panel', [])]:
            self.edge('energy', [ident(generator), *extra], str(KOTLIN.relative_to(ROOT) / 'machine/Generators.kt'), 'generation')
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
                needs.extend([ident('oxygen_mask'), ident('oxygen_gear'), {ident('light_oxygen_tank'), ident('medium_oxygen_tank'), ident('heavy_oxygen_tank')},
                              ident('oxygen_compressor'), 'fluid:' + ident('oxygen')])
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
            self.edge('body:' + dimension, needs, source, 'travel')

    def condition(self, condition):
        kind = condition['type']
        if kind == 'neoforge:not':
            return not self.condition(condition['value'])
        if kind == 'neoforge:tag_empty':
            return not self.tag('item', condition['tag'])
        raise ValueError(f'Unsupported load condition: {condition}')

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
        self.solve()
        entries = {item: self.result(item) for item in sorted(self.items)}
        blocks = {block: self.result(block if self.blocks[block]['item'] else 'block:' + block) for block in sorted(self.blocks)}
        bodies = {dimension: self.result('body:' + dimension) for dimension in sorted(self.body_data)}
        unknown = [item for item, result in entries.items() if result['status'] == 'unobtainable' and not result['expected']]
        report = {'assumptions': __doc__, 'counts': {'items': len(entries), 'blocks': len(blocks), 'obtainable_items': len(entries) - sum(v['status'] == 'unobtainable' for v in entries.values()),
                  'unexpected_unobtainable': len(unknown)}, 'items': entries, 'blocks': blocks, 'bodies': bodies,
                  'fluids': {ident(f['id']): self.result('fluid:' + ident(f['id'])) for f in self.fluids},
                  'progression': sorted([{'body': k, **v} for k, v in bodies.items() if v['status'] == 'obtainable'], key=lambda v: (v['step'], v['body'])),
                  'unused_items': sorted(item for item in self.items if not self.uses[item]), 'errors': sorted(set(self.errors))}
        (ROOT / 'tools/manifest/obtainability.json').write_text(json.dumps(report, indent=2) + '\n')
        print(json.dumps(report['counts']))
        print('Unexpected unobtainable:', ', '.join(item.removeprefix(MOD) for item in unknown))
        print('Unreachable bodies:', ', '.join(k for k, v in bodies.items() if v['status'] != 'obtainable'))
        print('Errors:', len(report['errors']))
        return bool(unknown or report['errors'])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.parse_args()
    sys.exit(Audit().run())
