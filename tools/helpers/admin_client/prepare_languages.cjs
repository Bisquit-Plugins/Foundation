const fs = require('node:fs');
const path = require('node:path');
const {execFileSync} = require('node:child_process');

const root = path.resolve(__dirname, '../../..');
const fields = new Set([
    'moreStars', 'disableVehicleCameraChanges', 'disableAmbientLightning', 'enableMethaneParticle',
    'renderBodyPosY', 'enableRenderBody', 'enableRenderAtmosphere', 'enableColorStars',
]);
const options = JSON.parse(fs.readFileSync(path.join(root, 'tools/manifest/config.json'), 'utf8')).options
    .filter(option => fields.has(option.field));
const mapping = Object.fromEntries(options.flatMap(option => ['', '.tooltip'].map(suffix => [
    option.language_key + suffix, `config.bisquitspace.client.${option.field}${suffix}`,
])));
const mapFile = path.join(__dirname, 'lang_map.json');
fs.writeFileSync(mapFile, JSON.stringify(mapping, null, 2) + '\n');
execFileSync('python3', [path.join(root, 'tools/convert_lang.py'), 'admin_client', mapFile], {cwd: root, stdio: 'inherit'});

const englishFile = path.join(root, 'src/main/lang/admin_client/en_us.json');
const english = JSON.parse(fs.readFileSync(englishFile, 'utf8'));
const labels = {
    enableColorStars: 'Colored stars',
    enableMethaneParticle: 'Methane particles',
    enableRenderAtmosphere: 'Planet atmospheres',
    enableRenderBody: 'Render body below the horizon',
    renderBodyPosY: 'Minimum height for body rendering',
};
for (const option of options) {
    const key = `config.bisquitspace.client.${option.field}`;
    english[key] ??= labels[option.field] ?? option.name.replace(/([a-z])([A-Z])/g, '$1 $2');
    english[`${key}.tooltip`] ??= option.description;
}
fs.writeFileSync(englishFile, JSON.stringify(Object.fromEntries(Object.entries(english).sort()), null, 2) + '\n');
