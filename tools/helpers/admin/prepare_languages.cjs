const fs = require('node:fs');
const path = require('node:path');
const {execFileSync} = require('node:child_process');

const root = path.resolve(__dirname, '../../../../../../..');
process.chdir(root);
const directory = 'src/main/lang/admin';
const existing = new Map(fs.readdirSync(directory).filter(name => name.endsWith('.json'))
    .map(name => [name, JSON.parse(fs.readFileSync(path.join(directory, name), 'utf8'))]));
execFileSync('python3', ['tools/convert_lang.py', 'admin', path.join(__dirname, 'lang_map.json')], {stdio: 'inherit'});
for (const [name, entries] of existing) {
    const target = path.join(directory, name);
    const converted = JSON.parse(fs.readFileSync(target, 'utf8'));
    fs.writeFileSync(target, JSON.stringify({...entries, ...converted}, null, 2) + '\n');
}

const manifest = JSON.parse(fs.readFileSync('tools/manifest/config.json', 'utf8'));
const file = 'src/main/lang/admin/en_us.json';
const english = JSON.parse(fs.readFileSync(file, 'utf8'));
const labels = {
    thermalEnabled: 'Enable thermal system',
    radiationEnabled: 'Enable radiation system',
    pressureEnabled: 'Enable pressure system',
    oxygenRecharge: 'EPP oxygen recharge amount',
    pressureDamageMultiplier: 'Atmospheric pressure damage multiplier',
    radiationDamageMultiplier: 'Solar radiation damage multiplier',
    temperatureOffsetX: 'Temperature panel horizontal offset',
    temperatureOffsetY: 'Temperature panel vertical offset',
    rocketAssemblyTimeFactor: 'Rocket assembly time factor',
};
for (const option of manifest.options.filter(option => option.decision === 'ported')) {
    const key = `config.bisquitspace.${option.config_path}`;
    english[key] ??= labels[option.property] ?? option.name.replace(/_/g, ' ').replace(/([a-z])([A-Z])/g, '$1 $2');
    english[`${key}.tooltip`] ??= option.description;
}
Object.assign(english, {
    'commands.bisquitspace.destination_unavailable': 'Celestial body %s has no available destination.',
    'commands.bisquitspace.invalid_miner_count': 'Invalid Astro Miner count: %s. Use show, reset, set<number> or set <number>.',
    'commands.bisquitspace.gear_save': '[GCInv] Saving and clearing GC inventory slots of %s',
    'commands.bisquitspace.gear_restore': '[GCInv] Restored GC inventory slots of %s, or queued restoration for next login.',
    'commands.bisquitspace.gear_drop': '[GCInv] Dropped GC inventory slots of %s',
    'commands.bisquitspace.gear_clear': '[GCInv] Cleared GC inventory slots of %s',
    'commands.bisquitspace.gear_not_saved': '[GCInv] Tried to restore but player %s had no saved GC inventory items.',
});
fs.writeFileSync(file, JSON.stringify(Object.fromEntries(Object.entries(english).sort(([a], [b]) => a.localeCompare(b))), null, 2) + '\n');
