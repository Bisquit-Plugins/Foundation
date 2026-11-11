const fs = require('node:fs');
const path = require('node:path');

const sources = [
  '/Users/yolki/IdeaProjects/BisquitSpace/Galacticraft-Legacy/src/main/resources/assets/galacticraftcore/lang',
  '/Users/yolki/IdeaProjects/BisquitSpace/Galacticraft-Legacy/src/main/resources/assets/galacticraftplanets/lang',
  '/Users/yolki/IdeaProjects/BisquitSpace/GalaxySpace/src/main/resources/assets/galaxyspace/lang',
  '/Users/yolki/IdeaProjects/BisquitSpace/AsmodeusCore-src/assets/asmodeuscore/lang',
];
const labels = {
  en_us: ['Toggled downfall', 'Weather damage', 'Dust storm damage multiplier', 'Toxic rain damage multiplier', 'Extra planetary weather'],
  en_gb: ['Toggled downfall', 'Weather damage', 'Dust storm damage multiplier', 'Toxic rain damage multiplier', 'Extra planetary weather'],
  cs_cz: ['Počasí změněno', 'Poškození počasím', 'Násobitel poškození prachovou bouří', 'Násobitel poškození toxickým deštěm', 'Další planetární počasí'],
  cy_gb: ['Newidiwyd y tywydd', 'Difrod gan y tywydd', 'Lluosydd difrod storm lwch', 'Lluosydd difrod glaw gwenwynig', 'Tywydd planedol ychwanegol'],
  de_de: ['Niederschlag umgeschaltet', 'Wetterschaden', 'Schadensmultiplikator für Staubstürme', 'Schadensmultiplikator für giftigen Regen', 'Zusätzliches Planetenwetter'],
  es_es: ['Precipitación alternada', 'Daño por el clima', 'Multiplicador de daño de tormentas de polvo', 'Multiplicador de daño de lluvia tóxica', 'Clima planetario adicional'],
  fi_fi: ['Sää vaihdettu', 'Sään aiheuttama vahinko', 'Pölymyrskyn vahinkokerroin', 'Myrkyllisen sateen vahinkokerroin', 'Planeettojen lisäsää'],
  fr_ca: ['Précipitations inversées', 'Dégâts météorologiques', 'Multiplicateur des dégâts des tempêtes de poussière', 'Multiplicateur des dégâts de la pluie toxique', 'Météo planétaire supplémentaire'],
  fr_fr: ['Précipitations inversées', 'Dégâts météorologiques', 'Multiplicateur des dégâts des tempêtes de poussière', 'Multiplicateur des dégâts de la pluie toxique', 'Météo planétaire supplémentaire'],
  hr_hr: ['Vrijeme promijenjeno', 'Šteta od vremenskih uvjeta', 'Množitelj štete pješčane oluje', 'Množitelj štete otrovne kiše', 'Dodatni planetarni vremenski uvjeti'],
  hu_hu: ['Csapadék átváltva', 'Időjárási sebzés', 'Porvihar sebzésszorzója', 'Mérgező eső sebzésszorzója', 'További bolygóidőjárás'],
  it_it: ['Precipitazioni invertite', 'Danni meteorologici', 'Moltiplicatore dei danni delle tempeste di polvere', 'Moltiplicatore dei danni della pioggia tossica', 'Meteo planetario aggiuntivo'],
  ja_jp: ['降水を切り替えました', '天候によるダメージ', '砂嵐のダメージ倍率', '有毒な雨のダメージ倍率', '惑星の追加天候'],
  ko_kr: ['강수 상태를 전환했습니다', '날씨 피해', '먼지 폭풍 피해 배율', '독성 비 피해 배율', '추가 행성 날씨'],
  nl_nl: ['Neerslag omgeschakeld', 'Weerschade', 'Schadevermenigvuldiger voor stofstormen', 'Schadevermenigvuldiger voor giftige regen', 'Extra planetair weer'],
  pl_pl: ['Przełączono opady', 'Obrażenia od pogody', 'Mnożnik obrażeń od burz pyłowych', 'Mnożnik obrażeń od toksycznego deszczu', 'Dodatkowa pogoda na planetach'],
  pt_br: ['Precipitação alternada', 'Dano climático', 'Multiplicador de dano de tempestades de poeira', 'Multiplicador de dano de chuva tóxica', 'Clima planetário adicional'],
  pt_pt: ['Precipitação alternada', 'Dano meteorológico', 'Multiplicador de dano de tempestades de poeira', 'Multiplicador de dano de chuva tóxica', 'Clima planetário adicional'],
  ru_ru: ['Осадки переключены', 'Урон от погоды', 'Множитель урона от пылевых бурь', 'Множитель урона от токсичного дождя', 'Дополнительная погода на планетах'],
  sv_se: ['Nederbörd växlad', 'Väderskada', 'Skademultiplikator för dammstormar', 'Skademultiplikator för giftigt regn', 'Extra planetväder'],
  th_th: ['สลับสถานะฝนแล้ว', 'ความเสียหายจากสภาพอากาศ', 'ตัวคูณความเสียหายจากพายุฝุ่น', 'ตัวคูณความเสียหายจากฝนพิษ', 'สภาพอากาศเพิ่มเติมบนดาวเคราะห์'],
  tr_tr: ['Yağış değiştirildi', 'Hava koşulu hasarı', 'Toz fırtınası hasar çarpanı', 'Zehirli yağmur hasar çarpanı', 'Ek gezegen hava koşulları'],
  uk_ua: ['Опади перемкнено', 'Шкода від погоди', 'Множник шкоди від пилових бур', 'Множник шкоди від токсичного дощу', 'Додаткова погода на планетах'],
  zh_cn: ['已切换降水', '天气伤害', '沙尘暴伤害倍率', '有毒降雨伤害倍率', '额外行星天气'],
  zh_tw: ['已切換降水', '天氣傷害', '沙塵暴傷害倍率', '有毒降雨傷害倍率', '額外行星天氣'],
};

const keys = Object.values(JSON.parse(fs.readFileSync(path.join(__dirname, 'lang_map.json'), 'utf8')));
const destination = path.resolve(__dirname, '../../../../../../../src/main/lang/weather');
fs.mkdirSync(destination, { recursive: true });
const locales = new Set(sources.flatMap(source => fs.readdirSync(source).filter(file => file.endsWith('.lang')).map(file => file.slice(0, -5).toLowerCase())));
for (const locale of locales) {
  if (!labels[locale]) throw new Error(`Missing weather labels for ${locale}`);
  const file = path.join(destination, `${locale}.json`);
  const converted = fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : {};
  const entries = Object.fromEntries(keys.map((key, index) => [key, converted[key] ?? labels[locale][index]]));
  fs.writeFileSync(file, `${JSON.stringify(entries, null, 2)}\n`);
}
console.log(`weather: completed messages and configuration labels for ${locales.size} locales`);
