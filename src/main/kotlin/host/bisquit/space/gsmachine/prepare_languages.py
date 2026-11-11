"""Prepare the old-key map consumed by tools/convert_lang.py."""
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[7]
sys.path.insert(0, str(ROOT / 'tools'))
from assetlib import SOURCES, read_lang

source = Path('/Users/yolki/IdeaProjects/BisquitSpace/GalaxySpace/src/main/java/galaxyspace')
names = ['Assembler', 'UniversalRecycler', 'RocketAssembler', 'ModernStorageModule', 'HydroponicBase',
         'GravitationModule', 'RadiationStabiliser', 'PlanetShield', 'ModificationTable']
files = [source / f'systems/SolarSystem/planets/overworld/gui/Gui{name}.java' for name in names]
files.append(source / 'core/client/gui/tile/GuiTileBase.java')
keys = set()
for path in files:
    keys.update(key for key in re.findall(r'"(gui\.[a-zA-Z0-9_.]+)"', path.read_text()) if not key.endswith('.'))
for root, _ in SOURCES.values():
    for key in read_lang(root / 'lang/en_US.lang') if (root / 'lang/en_US.lang').exists() else read_lang(root / 'lang/en_us.lang'):
        if key.startswith('gui.module.'):
            keys.add(key)
keys.update(['gui.module.available_modules', 'gui.gravity.radius.name', 'gui.gravity.strength.name'])
mapping = {key: 'gsmachine.' + key for key in sorted(keys)}
(Path(__file__).parent / 'lang_map.json').write_text(json.dumps(mapping, indent=2) + '\n')
