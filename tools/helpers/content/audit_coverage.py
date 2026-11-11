#!/usr/bin/env python3
"""Inventory legacy non-content registrations and collect modern counterpart candidates.

Candidates need manual review: merged block entities and entity types do not share old names.
"""
import json
import re
from collections import defaultdict
from pathlib import Path

from audit_index import uncomment
from audit_recipes import ROOT, entries, recipes


def inventory():
    sources = {}
    for folder in ('Galacticraft-Legacy/src/main/java', 'GalaxySpace/src/main/java', 'AsmodeusCore-src'):
        for path in (recipes.REFERENCE / folder).rglob('*.java'):
            sources[path] = uncomment(path.read_text())
    classes = {path.stem: (path, text) for path, text in sources.items()}
    current = {str(path.relative_to(ROOT)): path.read_text() for path in (ROOT / 'src/main/kotlin').rglob('*.kt')}
    by_class = defaultdict(set)
    for entry in entries():
        by_class[entry['class']].add(entry['id'])

    def find(token):
        return [path for path, text in current.items() if token in text]

    found = defaultdict(dict)
    for path, text in sources.items():
        source = str(path.relative_to(recipes.REFERENCE))
        for cls in re.findall(r'\b(?:registerTileEntity|register)\(\s*(TileEntity\w+)\.class', text):
            ids = set()
            for old_class, new_ids in by_class.items():
                old_source = classes.get(old_class)
                if old_source and re.search(r'\b' + cls + r'\b', old_source[1]):
                    ids.update(new_ids)
            candidates = sorted({file for id in ids for file in find('"' + id + '"') if '/content/' in file})
            found['tile_entity'][cls] = {'source': source, 'blocks': sorted(ids), 'candidates': candidates}
        for cls, id in re.findall(r'registerGalacticraft(?:Creature|NonMobEntity)\(\s*(\w+)\.class,\s*"([^"]+)"', text):
            found['entity'][cls] = {'source': source, 'old_id': id, 'candidates': find('"' + id + '"')}
        for cls in re.findall(r'registerServerCommand\(new (\w+)', text):
            old_source = classes.get(cls)
            name = re.search(r'getName\(\)\s*\{\s*return\s*"([^"]+)"', old_source[1]) if old_source else None
            id = name[1] if name else cls
            found['command'][cls] = {'source': source, 'old_id': id, 'candidates': find('"' + id + '"')}
        for id in re.findall(r'new KeyBinding\(GCCoreUtil.translate\("([^"]+)"', text):
            found['key'][id] = {'source': source, 'candidates': []}
        if path.name in ('GuiHandler.java', 'GSGuiHandler.java') or ('Module' in path.stem and 'getGui' in text):
            for cls in re.findall(r'new (Gui\w+|Container\w+)\(', text):
                found['gui'][cls] = {'source': source, 'candidates': find(cls.removeprefix('Gui').removeprefix('Container'))}
        for cls in re.findall(r'public class (\w+) extends Potion\b', text):
            found['effect'][cls] = {'source': source, 'candidates': find(cls)}
        for cls in re.findall(r'public class (\w+) extends Enchantment\b', text):
            found['enchantment'][cls] = {'source': source, 'candidates': find(cls)}
        for id in re.findall(r'(?:new Fluid|registerFluid)\(\s*"([^"]+)"', text):
            found['fluid'][id] = {'source': source, 'candidates': find('"' + id + '"')}
        for match in re.finditer(r'\.(?:setDimensionInfo|setProviderData|registerDimension)\(', text):
            for cls in re.findall(r'\b(WorldProvider\w+)\.class', recipes.call_body(text, match.end())):
                name = cls.removeprefix('WorldProvider').removesuffix('_WE').lower()
                name = {'overworldorbit': 'overworld_station', 'mars_we': 'mars', 'marsss': 'mars_station',
                        'venusss': 'venus_station', 'kuiperbelt': 'kuiper_belt'}.get(name, name)
                resource = ROOT / 'src/main/resources/data/bisquitspace/dimension' / (name + '.json')
                found['dimension'][cls] = {'source': source, 'candidates': [str(resource.relative_to(ROOT))] if resource.exists() else []}

    sounds = json.loads((ROOT / 'src/main/resources/assets/bisquitspace/sounds.json').read_text())
    for folder in ('Galacticraft-Legacy/src/main/resources/assets', 'GalaxySpace/src/main/resources/assets', 'AsmodeusCore-src/assets'):
        for path in (recipes.REFERENCE / folder).glob('*/sounds.json'):
            for id in json.loads(path.read_text()):
                found['sound'][path.parent.name + ':' + id] = {'source': str(path.relative_to(recipes.REFERENCE)),
                    'candidates': ['src/main/resources/assets/bisquitspace/sounds.json'] if id in sounds else []}
    for folder in ('Galacticraft-Legacy/src/main/resources/assets', 'GalaxySpace/src/main/resources/assets', 'AsmodeusCore-src/assets'):
        for path in (recipes.REFERENCE / folder).glob('*/advancements/**/*.json'):
            name = str(path).split('/advancements/', 1)[1]
            candidates = [str(p.relative_to(ROOT)) for p in (ROOT / 'src/main/resources/data/bisquitspace/advancement').rglob(Path(name).name)]
            found['advancement'][path.parts[path.parts.index('advancements') - 1] + ':' + name.removesuffix('.json')] = {
                'source': str(path.relative_to(recipes.REFERENCE)), 'candidates': candidates}
    return {kind: [{'old': name, **entry} for name, entry in sorted(values.items())] for kind, values in sorted(found.items())}


if __name__ == '__main__':
    print(json.dumps(inventory(), indent=2))
