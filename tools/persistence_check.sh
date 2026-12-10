#!/bin/sh
# Three real dedicated-server boots. The first replaces run/world, as server_run.sh normally does.
set -eu
cd "$(dirname "$0")/.."
exec python3 - <<'PY'
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys

root = Path.cwd()
out = root / "build/persistence"
out.mkdir(parents=True, exist_ok=True)
main, remote, y, z = 16000, 16384, 200, 16000
reads = {}
failures = []


def packed(x, y, z):
    value = ((x & 0x3ffffff) << 38) | ((z & 0x3ffffff) << 12) | (y & 0xfff)
    return value if value < 2**63 else value - 2**64


def item(slot, name, count=1):
    return (slot, f'{{id:"{name}",count:{count}}}')


def cargo_item(slot, name, count=1):
    return f'{{Slot:{slot}b,id:"{name}",count:{count}}}'


def machine_items(size, *stacks):
    slots = ['{}'] * size
    for slot, entry in stacks:
        slots[slot] = entry
    return f'Items:{{stacks:[{",".join(slots)}]}}'


def power_setup(base, end):
    generator, storage, furnace = base + 14, base + end, base + end + 2
    return [
        f'fill {base} {y-1} {z} {base+end+3} {y-1} {z+15} minecraft:stone',
        f'setblock {generator} {y} {z+4} foundation:coal_generator[facing=north]',
        f'data merge block {generator} {y} {z+4} {{Energy:5000,heat:150f,burnTime:100000,{machine_items(1, item(0, "minecraft:coal", 17))}}}',
        f'fill {generator+1} {y} {z+4} {storage-1} {y} {z+4} foundation:aluminum_wire',
        f'setblock {storage} {y} {z+4} foundation:energy_storage_module[facing=north]',
        f'data merge block {storage} {y} {z+4} {{Energy:5000}}',
        f'setblock {storage+1} {y} {z+4} foundation:aluminum_wire',
        f'setblock {furnace} {y} {z+4} foundation:electric_furnace[facing=south]',
        f'data merge block {furnace} {y} {z+4} {{Energy:1000,progress:73,processTime:1000000,processing:1b,{machine_items(3, item(1, "minecraft:iron_ore", 32))}}}',
    ]


def setup():
    commands = [
        'gamerule spawn_mobs false', 'gamerule advance_time false',
        f'forceload add {main} {z} {main+95} {z+63}',
        f'forceload add {remote} {z} {remote+79} {z+15}', 'sleep 3',
        f'fill {main} {y-1} {z} {main+95} {y-1} {z+63} minecraft:stone',
    ]
    commands += power_setup(main, 18) + power_setup(remote, 64)
    for height in range(4):
        commands += [
            f'setblock {main+14} {y+height} {z+12} foundation:fluid_tank',
            f'data merge block {main+14} {y+height} {z+12} {{Fluid:{{id:"minecraft:water",amount:15000}}}}',
            f'setblock {main+18} {y+height} {z+12} foundation:fluid_tank',
        ]
    commands += [
        f'setblock {main+15} {y} {z+12} foundation:pull_fluid_pipe',
        f'fill {main+16} {y} {z+12} {main+17} {y} {z+12} foundation:fluid_pipe',
        f'fill {main+44} {y-1} {z+18} {main+52} {y+4} {z+26} minecraft:glass hollow',
    ]
    for x, name, capacity in [(46, 'oxygen_sealer', 10000), (50, 'oxygen_distributor', 6000)]:
        commands += [
            f'setblock {main+x} {y} {z+21} foundation:{name}',
            f'data merge block {main+x} {y} {z+21} {{Energy:20000,Tank:{{id:"foundation:oxygen",amount:{capacity}}},cooldown:1,radius:2.75f,{machine_items(3 if x == 46 else 2, item(0, "foundation:infinite_battery"), item(1, "foundation:infinite_oxygen"))}}}',
        ]
    commands += [
        f'fill {main+55} {y} {z+7} {main+57} {y} {z+9} foundation:landing_pad',
        f'fill {main+75} {y} {z+7} {main+77} {y} {z+9} foundation:landing_pad',
        f'summon foundation:rocket {main+56.5} {y+0.35} {z+8.5} {{Tags:["persistence_rocket"],Item:{{id:"foundation:tier_1_cargo_rocket",count:1}},Fuel:{{stacks:[{{id:"foundation:fuel",amount:1371}}]}},Items:[{cargo_item(2, "minecraft:diamond", 7)},{cargo_item(17, "minecraft:gold_ingot", 13)}],Destination:{{Frequency:2002,Dimension:"minecraft:overworld",Pad:[I;{main+76},{y},{z+8}]}},RetainPad:1b}}',
        f'setblock {main+54} {y} {z+8} foundation:cargo_loader',
        f'data merge block {main+54} {y} {z+8} {{Energy:10000,{machine_items(15, item(0, "foundation:infinite_battery"), item(1, "minecraft:iron_ingot", 64))}}}',
    ]
    for x, frequency, destination in [(58,2001,2002),(78,2002,2001)]:
        commands += [
            f'setblock {main+x} {y} {z+8} foundation:launch_controller',
            f'data merge block {main+x} {y} {z+8} {{Energy:10000,frequency:{frequency},destinationFrequency:{destination},OwnerName:"persistence",schedulingEnabled:0b,padRemovalDisabled:1b,{machine_items(1, item(0, "foundation:infinite_battery"))}}}',
        ]
    for x, address, destination in [(36, 1001, 1002), (46, 1002, 1001)]:
        commands += [
            f'setblock {main+x} {y} {z+8} foundation:short_range_telepad',
            f'data merge block {main+x} {y} {z+8} {{Energy:10000,address:{address},targetAddress:{destination},Owner:[I;123,456,789,731],{machine_items(1, item(0, "foundation:infinite_battery"))}}}',
        ]
    commands += [
        f'setblock {main+13} {y} {z+33} foundation:energy_storage_module[facing=north]',
        f'data merge block {main+13} {y} {z+33} {{Energy:300000}}',
        f'setblock {main+23} {y} {z+33} foundation:energy_storage_module[facing=north]',
        f'setblock {main+14} {y} {z+33} foundation:beam_receiver[facing=west]',
        f'setblock {main+18} {y} {z+33} foundation:beam_reflector',
        f'setblock {main+22} {y} {z+33} foundation:beam_receiver[facing=east]',
        f'data merge block {main+14} {y} {z+33} {{Target:{packed(main+18,y,z+33)}L}}',
        f'data merge block {main+18} {y} {z+33} {{Target:{packed(main+22,y,z+33)}L}}',
        f'setblock {main+70} {y} {z+33} foundation:terraformer',
        f'data merge block {main+70} {y} {z+33} {{treesDisabled:1b,grassDisabled:1b}}',
    ]
    return commands


def block_read(key, x, z_offset, path, height=y):
    command = f'data get block {x} {height} {z+z_offset} {path}'
    reads[command] = key
    return command


def snapshots(phase):
    commands = [f'say PERSIST_SNAPSHOT {phase}']
    for prefix, base, end in [('wire', main, 18), ('reloaded_wire', remote, 64)]:
        for suffix, offset, path in [('generator_ticks', 14, 'Ticks'), ('generator_heat', 14, 'heat'),
                                     ('storage_energy', end, 'Energy'), ('furnace_energy', end+2, 'Energy'),
                                     ('progress', end+2, 'progress'), ('items', end+2, 'Items')]:
            commands.append(block_read(prefix+'.'+suffix, base+offset, 4, path))
    for index in range(4):
        commands += [block_read(f'pipe.source{index}', main+14, 12, 'Fluid.amount', y+index),
                     block_read(f'pipe.target{index}', main+18, 12, 'Fluid.amount', y+index)]
    for index in range(3):
        commands.append(block_read(f'pipe.buffer{index}', main+15+index, 12, 'Buffer.amount'))
    for prefix, x in [('sealer', 46), ('distributor', 50)]:
        commands += [block_read(prefix+'.oxygen', main+x, 21, 'Tank.amount'),
                     block_read(prefix+'.energy', main+x, 21, 'Energy')]
    commands += [block_read('sealer.sealed', main+46, 21, 'sealed'),
                 block_read('distributor.radius', main+50, 21, 'radius'),
                 block_read('terraformer.trees', main+70, 33, 'treesDisabled'),
                 block_read('terraformer.grass', main+70, 33, 'grassDisabled')]
    for index, x in enumerate([36,46]):
        for field in ['address', 'targetAddress', 'addressValid', 'Owner']:
            commands.append(block_read(f'telepad{index}.{field}', main+x, 8, field))
    for index, x in enumerate([14,18]):
        commands.append(block_read(f'beam.link{index}', main+x, 33, 'Target'))
    commands += [block_read('beam.source', main+13, 33, 'Energy'), block_read('beam.target', main+23, 33, 'Energy')]
    commands.append(block_read('cargo.loader', main+54, 8, 'Items.stacks[1].count'))
    for index, x in enumerate([58,78]):
        for field in ['OwnerName','frequency','destinationFrequency','frequencyValid','destinationValid','schedulingEnabled','padRemovalDisabled']:
            commands.append(block_read(f'controller{index}.{field}', main+x, 8, field))
    for path in ['Fuel.stacks[0].amount', 'Items', 'Destination', 'Item', 'RetainPad', 'UUID', 'Items[{id:"minecraft:iron_ingot"}].count']:
        command = f'data get entity @e[type=foundation:rocket,tag=persistence_rocket,limit=1] {path}'
        reads[command] = 'rocket.'+path
        commands.append(command)
    commands += [f'execute if block {main+56} {y} {z+8} foundation:landing_pad_full run say PERSIST_PAD_OK',
                 f'execute if block {main+49} {y+1} {z+22} foundation:breathable_air run say PERSIST_ROOM_OK']
    return commands


def decode(output):
    result, phase = {}, None
    markers = set()
    for record in re.split(r'(?m)^> ', output):
        lines = record.splitlines()
        if not lines:
            continue
        command, reply = lines[0], '\n'.join(lines[1:])
        if command.startswith('say PERSIST_SNAPSHOT '):
            phase = command.split()[-1]
            result[phase] = {}
        if phase and command in reads:
            value = reply.split(' data: ', 1)[-1].strip()
            if 'Found no elements' in value:
                value = '0'
            match = re.fullmatch(r'(-?\d+(?:\.\d+)?)[bBsSlLfFdD]?', value)
            result[phase][reads[command]] = float(match[1]) if match else value
        if 'PERSIST_' in reply:
            markers.update(re.findall(r'PERSIST_[A-Z_]+', reply))
    return result, markers


def check(stage, label, condition, details=''):
    print(f'{"PASS" if condition else "FAIL"} run {stage}: {label}{": "+details if not condition else ""}', flush=True)
    if not condition:
        failures.append((stage, label, details))


previous = None
for stage in [1,2,3]:
    print(f'== persistence server run {stage}/3', flush=True)
    commands = ['tick freeze']
    if stage == 1:
        commands += setup()
    else:
        commands += [f'execute unless loaded {remote+64} {y} {z+4} run say PERSIST_UNLOADED_OK',
                     f'forceload add {remote} {z} {remote+79} {z+15}', 'sleep 3']
    commands += snapshots('before')
    commands += ['tick step 200' if stage == 1 else 'tick step 100', 'sleep 12']
    commands += snapshots('after')
    commands += [f'forceload remove {remote} {z} {remote+79} {z+15}',
                 f'forceload add {remote} {z} {remote+15} {z+15}',
                 'sleep 20', f'execute unless loaded {remote+64} {y} {z+4} run say PERSIST_UNLOADED_OK', 'save-all flush']
    command_file = out / f'run-{stage}.commands'
    command_file.write_text('\n'.join(commands)+'\n')
    env = dict(os.environ, SERVER_KEEP_WORLD='0' if stage == 1 else '1')
    log = out / f'run-{stage}.log'
    with log.open('w') as stream:
        process = subprocess.Popen(['tools/server_run.sh', '@'+str(command_file)], stdout=stream,
                                   stderr=subprocess.STDOUT, env=env, start_new_session=True)
        try:
            code = process.wait(timeout=720)
        except BaseException:
            os.killpg(process.pid, signal.SIGTERM)
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait()
            raise
    shutil.copyfile(root / 'build/server.log', out / f'run-{stage}-server.log')
    output = log.read_text()
    state, markers = decode(output)
    server_log = (out / f'run-{stage}-server.log').read_text()
    markers.update(re.findall(r'PERSIST_[A-Z_]+', server_log))
    (out / f'run-{stage}.json').write_text(json.dumps(state, indent=2, sort_keys=True)+'\n')
    if code or not all(phase in state for phase in ['before','after']):
        sys.exit(f'FAIL run {stage}: server or RCON failed; see {log}')
    before, after = state['before'], state['after']
    def number(key, snapshot=after):
        value = snapshot.get(key)
        return value if isinstance(value, (float,int)) else -1
    check(stage, 'chunks really unloaded', 'PERSIST_UNLOADED_OK' in markers)
    check(stage, 'scenario commands accepted', not re.search(r"does not have property|Unknown block type|Unknown entity|Incorrect argument", output))
    for prefix in ['wire','reloaded_wire']:
        check(stage, prefix+' resumes processing', number(prefix+'.progress') > number(prefix+'.progress',before) >= 73)
        check(stage, prefix+' moves energy', number(prefix+'.storage_energy') != number(prefix+'.storage_energy',before)
              and number(prefix+'.furnace_energy') > 0)
        check(stage, prefix+' keeps inventory', after.get(prefix+'.items') == before.get(prefix+'.items') and 'minecraft:iron_ore' in str(after.get(prefix+'.items')))
    total = sum(number(f'pipe.{kind}{i}') for kind in ['source','target'] for i in range(4)) + sum(number(f'pipe.buffer{i}') for i in range(3))
    check(stage, 'pipes conserve all 60000 mB', total == 60000, str(total))
    check(stage, 'pipes resume transfer', sum(number(f'pipe.target{i}') for i in range(4)) > sum(number(f'pipe.target{i}',before) for i in range(4)))
    check(stage, 'sealed room resumes', number('sealer.sealed') == 1 and 'PERSIST_ROOM_OK' in markers and number('sealer.oxygen') > 0)
    check(stage, 'distributor resumes', number('distributor.radius') > number('distributor.radius',before) and number('distributor.oxygen') > 0)
    check(stage, 'rocket keeps fuel, cargo, destination and pad', all(after.get('rocket.'+key) == before.get('rocket.'+key)
          for key in ['Fuel.stacks[0].amount','Destination','Item','RetainPad','UUID']) and number('rocket.Fuel.stacks[0].amount') == 1371
          and all(f'count: {count}, Slot: {slot}b, id: "minecraft:{name}"' in str(after.get('rocket.Items')) for count,slot,name in [(7,2,'diamond'),(13,17,'gold_ingot')])
          and 'PERSIST_PAD_OK' in markers)
    cargo_key = 'rocket.Items[{id:"minecraft:iron_ingot"}].count'
    check(stage, 'cargo loader resumes without item loss', number('cargo.loader') + number(cargo_key) == 64 and number(cargo_key) > number(cargo_key,before))
    check(stage, 'launch controller links and configuration survive', all(number(f'controller{i}.frequency') == 2001+i
          and number(f'controller{i}.destinationFrequency') == 2002-i and number(f'controller{i}.frequencyValid') == number(f'controller{i}.destinationValid') == 1
          and number(f'controller{i}.schedulingEnabled') == 0 and number(f'controller{i}.padRemovalDisabled') == 1
          and after.get(f'controller{i}.OwnerName') == '"persistence"' for i in range(2)))
    check(stage, 'telepad pair keeps addresses and owners', all(number(f'telepad{i}.address') == 1001+i and number(f'telepad{i}.targetAddress') == 1002-i
          and number(f'telepad{i}.addressValid') == 1 and after.get(f'telepad{i}.Owner') == before.get(f'telepad{i}.Owner') for i in range(2)))
    check(stage, 'linked beams resume transfer', number('beam.target') > number('beam.target',before) and all(after.get(f'beam.link{i}') == before.get(f'beam.link{i}') for i in range(2)))
    check(stage, 'terraformer keeps disabled options', number('terraformer.trees') == number('terraformer.grass') == 1)
    if previous:
        stable = ['wire.items','reloaded_wire.items','rocket.Fuel.stacks[0].amount','rocket.Destination','rocket.Item','rocket.UUID',
                  'telepad0.address','telepad1.address','telepad0.Owner','telepad1.Owner','beam.link0','beam.link1']
        check(stage, 'saved state matches previous shutdown', all(before.get(key) == previous.get(key) for key in stable)
              and number('reloaded_wire.progress',before) == number('reloaded_wire.progress',previous)
              and number('wire.progress',before) >= number('wire.progress',previous))
    previous = after

audit_log = root / 'build/check.log'
if audit_log.exists():
    attachment_state = {
        'astro_miners': 'miners: UUID -> dimension, chunk, creative; copy on death',
        'miner_count_adjustment': 'integer count correction; copy on death',
        'cryogenic_cooldown': 'remaining cooldown ticks; copy on death',
        'earth_gravity': 'earth-gravity toggle; BOOL codec, copy on death',
        'glass_palette': 'glass, clearGlass, strongGlass colors; copy on death',
        'just_landed': 'one-tick arrival flag; deliberately not serialized or copied',
        'lighting_panel_bases': 'panel id -> exact BlockState; copy on death',
        'lighting_panel_color': 'RGB color; copy on death',
        'parachute': 'active flag; serialized, reset on death',
        'player_gear': 'ordered GearSlot item stacks and components; keepInventory/death-drop handlers',
        'prelaunch_checklist': 'checked entry ids; copy on death',
        'space_bed_spawns': 'set of dimension keys with bed spawns; copy on death',
        'space_bed_warning': 'warning-seen flag; copy on death',
        'space_spawn_points': 'dimension -> absolute BlockPos; copy on death',
        'survival': 'thermalLevel, radiation, nextSuffocation, suffocationHits, oxygenValid; reset on death; air and thermalNormalising are derived',
        'unlocked_schematics': 'earned page ids; copy on death',
    }
    component_state = {
        'canister_contents': 'fluid registry id, amount and fluid components; FluidStackTemplate.CODEC',
        'energy': 'stored FE; NON_NEGATIVE_INT codec',
        'meteor_cools_at': 'game tick when a hot meteor finishes cooling; LONG codec',
        'rocket_engine': 'RocketEngine enum; RocketEngine.CODEC',
        'rocket_fuel': 'fuel amount; INT codec',
        'shield_time': 'remaining corrosion-shield seconds; INT codec',
        'space_suit_modules': 'ordered module-name list; STRING.listOf codec',
        'suit_enabled': 'enabled flag; BOOL codec',
    }
    declarations = {}
    for source in (root / 'src/main/kotlin/host/bisquit/foundation').rglob('*.kt'):
        if 'client' in source.parts or 'test' in source.parts:
            continue
        current = None
        for line in source.read_text().splitlines():
            match = re.match(r'^(?:(?:internal|private|open|abstract|sealed|data)\s+)*(?:class|object)\s+(\w+)', line)
            if match:
                current = match[1]
                declarations[current] = []
                if re.search(r'\b(?:val|var)\s+', line):
                    declarations[current].append(line.strip())
            elif line == '}':
                current = None
            if current and re.match(r'^    (?:(?:private|internal|public|protected|override|open|abstract|final|lateinit)\s+)*(?:var|val)\s+', line):
                declarations[current].append(line.strip())
    lines = ['# Persistence inventory', '',
             'Generated from the registered types exercised by tools/check.sh and their Kotlin declarations.',
             'Properties below include mutable containers, delegated fields and synchronized entity properties. Immutable configuration is included for context.', '',
             'Machine inventories, energy, fluid ports and saved(...) fields use the shared machine serializer. Entity base state uses vanilla serializers.',
             'Capability and topology caches, packet comparison state, viewers, input keys, interpolation and AI navigation are transient.',
             'Player environmental state resets on death; gear follows keepInventory and drop handlers; just_landed is intentionally transient.', '']
    lines += ['Small asteroids explicitly opt out of world saves; footprints are documented as ephemeral.',
              'Legacy incompatible-fluid merges intentionally discard the smaller buffer. That gameplay rule is unchanged.', '']
    entries = sorted(set(re.findall(r'PERSISTENCE INVENTORY (.+)', audit_log.read_text())))
    counts = {}
    for entry in entries:
        kind, identifier, *_ = entry.split()
        counts[kind] = counts.get(kind, 0) + 1
        lines += [f'## {kind} {identifier}', '']
        if kind == 'attachment':
            lines += [attachment_state[identifier], '']
        elif kind == 'component':
            lines += [component_state[identifier], '']
        hierarchy = re.search(r'hierarchy=\[([^]]*)\]', entry)
        if hierarchy:
            for name in hierarchy[1].split(', '):
                lines += [name, '', '```kotlin', *declarations.get(name, ['// No declared Kotlin state.']), '```', '']
        else:
            lines += [entry, '']
    lines += ['## Shared and nested state', '']
    for name in ['EnergyBuffer','MachineInventory','MachineTank','CargoHold','CreatureInventory','GearInventory',
                 'SurvivalState','GlassPalette','UnlockedSchematics','ChecklistState','MinerOwnerData','OwnedMiner',
                 'StationRecord','StationSpin','SpinStructure','StormState','RaceTeam','RaceColor','FlagDesign','TelemetryData',
                 'WireGrid','WireNetwork','FluidNetwork','RoomSealing','OxygenBubbles','AreaEffects','MinerTickets']:
        lines += [name, '', '```kotlin', *declarations.get(name, []), '```', '']
    lines += ['## Registered counts', '', json.dumps(counts, sort_keys=True), '']
    (out / 'inventory.md').write_text('\n'.join(lines))

if failures:
    sys.exit(f'FAIL: {len(failures)} persistence checks failed; logs and snapshots: {out}')
print(f'OK: all three persistence runs passed; logs and snapshots: {out}', flush=True)
PY
