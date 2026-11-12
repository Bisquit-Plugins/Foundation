# Encyclopedia Galactica

## Commands

`<player>` is optional where shown in brackets; without it the command acts on whoever runs it. "Op" means permission level 2

### Travel

| Command | Who | What it does |
|---|---|---|
| `/dimensiontp <body> [player]` | Op | Sends a player to a celestial body (moon, mars, ...) as if they landed there |
| `/gchouston` | Anyone | Returns you to your Overworld spawn when stranded in space. Run twice within ~12 seconds to confirm. Fails in the Overworld and, outside creative, in challenge mode |
| `/gchouston <player>` | Op | Sends that player home right away, no confirmation |

### Space stations

| Command | Who | What it does |
|---|---|---|
| `/ssinvite <player>` | Station owner | Lets a player onto your stations |
| `/ssinvite +all` / `-all` | Station owner | Opens your stations to everyone or closes them again |
| `/ssuninvite <player>` | Station owner | Takes a player off your stations' guest list |
| `/ssnewowner <station> <player>` | Op | Hands station number `<station>` to a new owner |

### Player gear

| Command | Who | What it does |
|---|---|---|
| `/gckit [player]` | Op | Gives an emergency kit |
| `/gcinv save <player>` | Op | Saves the player's gear slots (mask, tanks, parachute, ...) |
| `/gcinv restore <player>` | Op | Puts saved gear back |
| `/gcinv drop <player>` | Op | Drops the player's gear on the ground |
| `/gcinv clear <player>` | Op | Deletes the player's gear |

### Astro miners

| Command | Who | What it does |
|---|---|---|
| `/gcastrominer show [player]` | Op | Shows how many astro miners a player has out |
| `/gcastrominer set <count> [player]` | Op | Sets that count |
| `/gcastrominer reset [player]` | Op | Sets that count to 0 |

### Weather

All act on the dimension you are in, and only where that weather exists

| Command | Who | What it does |
|---|---|---|
| `/toggleduststorm` | Op | Starts or stops a dust storm |
| `/togglefrozenstorm` | Op | Starts or stops a frozen storm |
| `/togglemeteoricrain` | Op | Starts or stops meteoric rain |

### Space race

| Command | Who | What it does |
|---|---|---|
| `/joinspacerace` (alias `/joinrace`) | Anyone | Accepts a pending space race team invitation |

### Development only

| Command | Who | What it does |
|---|---|---|
| `/tour <line>` | Op | Runs one tour script step. Exists only when the game starts with `-Dfoundation.tourCommands=true` |

## Ores

How to read the tables:

- **Height** is the range of y levels a vein can start at, both ends included
- **Veins** is how many veins the game tries to place per chunk (16×16 columns)
- **Blocks per vein** is the average, followed by the typical range (8 of 10 veins land inside it). Measured by running the generator's own vein code many times in solid rock; caves and other ores cut real veins smaller, and the ore only replaces its own host rock
- **Drops** is what mining it without Silk Touch gives. Ores that drop themselves are smelted into the ingot named in the section heading

Bodies not listed for a resource have none of it. Callisto, Pluto, Triton and Tau Ceti F have no ores at all

### Tin

Used for: tin canisters, vacuum glass, and compressed tin, which goes into batteries, medium oxygen tanks, oxygen vents and concentrators, the fuel loader, telemetry units, emergency posts and, mixed with compressed copper, compressed bronze (the base of heavy plating for the tier 1 rocket)

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | `tin_ore` | 0-59 | 22 | 5 (4-8) | Itself |
| Moon | `moon_tin_ore` | 0-59 | 23 | 3 (0-5) | Itself |
| Mars | `mars_tin_ore` | 0-59 | 23 | 3 (0-5) | Itself |
| Venus | `venus_tin_ore` | 0-59 | 22 | 4.5 (2-8) | Itself |
| Proxima B | `proxima_b_tin_ore` | 20-89 | 10 | 4 (3-5) | Itself |
| Barnard C | `barnarda_c_tin_ore` | 15-63 | 15 | 6 (4-8) | Itself |
| Barnard C1 | `barnarda_c1_tin_ore` | 30-119 | 8 | 4 (3-5) | Itself |

### Copper (Foundation)

Foundation's copper ingot is its own item, separate from vanilla copper (vanilla copper ore still generates in the Overworld, see [Vanilla ores](#vanilla-ores))

Used for: the compressor, the coal generator, copper canisters, and compressed copper, which goes into compressed bronze, light oxygen tanks, the fuel loader, the water electrolyzer, telemetry units and the lander module

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | `copper_ore` | 0-74 | 24 | 5 (4-8) | Itself |
| Overworld | `copper_ore` in nickel deposits | see [Nickel](#nickel) | | 0-1 | Itself |
| Moon | `moon_copper_ore` | 0-59 | 26 | 3 (0-5) | Itself |
| Mars | `mars_copper_ore` | 0-59 | 26 | 3 (0-5) | Itself |
| Venus | `venus_copper_ore` | 0-59 | 24 | 4.5 (2-8) | Itself |
| Io | `io_copper_ore` | 10-59 | 24 | 3 (0-5) | Itself |
| Proxima B | `proxima_b_copper_ore` | 20-89 | 15 | 4 (3-5) | Itself |
| Barnard C | `barnarda_c_copper_ore` | 20-149 | 20 | 6 (4-8) | Itself |
| Barnard C1 | `barnarda_c1_copper_ore` | 30-119 | 10 | 4 (3-5) | Itself |

### Aluminum

Used for: aluminum wire, the circuit fabricator, the compressor, the wind generator, clear vacuum glass, and compressed aluminum, which goes into every oxygen machine (collector, sealer, distributor, compressor, decompressor, detector), the electric furnace, the light space suit, air lock frames, cargo loaders and unloaders, the communications dish and heavy plating

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | `aluminum_ore` | 0-44 | 18 | 5 (4-8) | Itself |
| Mars | `mars_aluminum_ore` | 6-44 | 16 | 4.5 (2-8) | Itself |
| Venus | `venus_aluminum_ore` | 0-59 | 18 | 4.5 (2-8) | Itself |
| Europa | `europa_aluminum_ore` | 1-44 | 8 | 6 (4-8) | Itself |
| Haumea | `haumea_aluminum_ore` | 15-39 | 5 | 4 (3-5) | Itself |
| Barnard C | `barnarda_c_aluminum_ore` | 5-29 | 15 | 3 (2-5) | Itself |
| Asteroids | `asteroid_aluminum_ore` | see [Asteroid fields](#asteroid-fields) | | | Itself |

### Silicon

Used for: every wafer made in the circuit fabricator (basic, advanced, solar and thin solar wafers), which in turn go into almost every machine, solar panel and rocket part

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | `silicon_ore` | 0-24 | 3 | 5 (4-8) | 1 raw silicon, more with Fortune |
| Mars | `mars_silicon_ore` | 6-19 | 4 | 5 (2-8) | 3 raw silicon |
| Venus | `venus_silicon_ore` | 0-59 | 4 | 4.5 (2-8) | Raw silicon |
| Europa | `europa_silicon_ore` | 1-24 | 6 | 4 (3-5) | 1 raw silicon |
| Proxima B | `proxima_b_silicon_ore` | 5-19 | 5 | 2 (0-4) | Raw silicon |
| Barnard C | `barnarda_c_silicon_ore` | 10-39 | 8 | 4 (3-5) | Raw silicon |
| Asteroids | `silicon_ore` | see [Asteroid fields](#asteroid-fields) | | | Raw silicon |

### Iron

Smelts into the vanilla iron ingot. Used for: compressed iron and compressed steel (iron plus coal). Steel is the frame of nearly every machine, solar panel, the NASA workbench, steel tools and armor, and heavy plating; compressed iron goes into landing pads, buggy parts, fans and the frequency module

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | vanilla `iron_ore` | see [Vanilla ores](#vanilla-ores) | | | Raw iron |
| Mars | `mars_iron_ore` | 0-63 | 20 | 5 (2-8) | Itself |
| Mercury | `mercury_iron_ore` | 5-59 | 18 | 3.7 (2-5) | Itself |
| Phobos | `phobos_iron_ore` | 10-59 | 16 | 4.5 (2-8) | Iron shards |
| Miranda | `miranda_iron_ore` | 10-79 | 16 | 4.5 (2-8) | Itself |
| Barnard C | `barnarda_c_iron_ore` | 5-69 | 15 | 4 (3-5) | Itself |
| Barnard C1 | `barnarda_c1_iron_ore` | 10-59 | 6 | 3 (2-5) | Itself |
| Asteroids | `asteroid_iron_ore` | see [Asteroid fields](#asteroid-fields) | | | Itself |

### Gold

Used for: module bases and modern solar panels, plus everything vanilla

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld, Nether | vanilla gold ores | see [Vanilla ores](#vanilla-ores) | | | |
| Mars | `mars_gold_ore` | 6-29 | 10 | 4.5 (2-8) | Itself |
| Proxima B | `proxima_b_gold_ore` | 10-79 | 8 | 4 (3-5) | Itself |
| Barnard C | `barnarda_c_gold_ore` | 5-44 | 10 | 4 (3-5) | Itself |

### Coal

Used for: compressed steel, compressed coal, batteries, carbon fragments, and fuel for the coal generator and furnaces

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | vanilla `coal_ore` | see [Vanilla ores](#vanilla-ores) | | | Coal |
| Mars | `mars_coal_ore` | 6-69 | 15 | 15 (6-26) | Coal |
| Titan | `titan_coal_ore` | 0-89 | 16 | 15 (6-26) | Coal |
| Enceladus | `enceladus_coal_ore` | 10-119 | 20 | 8 (6-11) | 5-6 coal |
| Proxima B | `proxima_b_coal_ore` | 20-89 | 15 | 8 (6-11) | Coal |
| Barnard C | `barnarda_c_coal_ore` | 5-149 | 20 | 17 (14-21) | Coal |
| Kuiper Belt | vanilla `coal_ore` | see [Asteroid fields](#asteroid-fields) | | | Coal |

### Diamond

Used for: every wafer made in the circuit fabricator, slimeling cargo, plus everything vanilla

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | vanilla `diamond_ore` | see [Vanilla ores](#vanilla-ores) | | | Diamond |
| Mars | `mars_diamond_ore` | 4-17 | 6 | 3 (0-5) | Diamond |
| Titan | `titan_diamond_ore` | 0-19 | 6 | 4.5 (2-8) | Diamond |
| Miranda | `miranda_diamond_ore` | 5-15 | 4 | 3 (0-5) | Diamond |
| Proxima B | `proxima_b_diamond_ore` | 3-14 | 4 | 2 (0-4) | Diamond |
| Barnard C | `barnarda_c_diamond_ore` | 5-11 | 8 | 3 (2-5) | Diamond |
| Asteroids | vanilla `diamond_ore` | see [Asteroid fields](#asteroid-fields) | | | Diamond |

### Redstone

Used for: every wafer, every battery tier, fans, the energy pad, module bases, the modification table, thermal cloth, the short range telepad, plus everything vanilla

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | vanilla `redstone_ore` | see [Vanilla ores](#vanilla-ores) | | | Redstone |
| Mars | `mars_redstone_ore` | 6-19 | 10 | 7 (2-12) | 5 redstone |
| Titan | `titan_redstone_ore` | 0-29 | 10 | 4.5 (2-8) | 5-7 redstone |
| Barnard C | `barnarda_c_redstone_ore` | 5-14 | 20 | 4 (3-5) | Redstone |

### Lapis lazuli

Used for: solar wafers, blue futuristic glass, blue parachutes, plus everything vanilla

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | vanilla `lapis_ore` | see [Vanilla ores](#vanilla-ores) | | | Lapis |
| Titan | `titan_lapis_ore` | 0-39 | 8 | 3 (0-5) | 9-11 lapis |
| Barnard C | `barnarda_c_lapis_ore` | 5-34 | 4 | 2 (0-4) | Lapis |

### Emerald

No Foundation recipe uses emeralds; they are for vanilla trading and crafting

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | vanilla `emerald_ore` | see [Vanilla ores](#vanilla-ores) | | | Emerald |
| Titan | `titan_emerald_ore` | 0-19 | 4 | 3 (0-5) | Emerald |
| Europa | `europa_emerald_ore` | 1-7 | 4 | 0 | Emerald |

Europa's emerald veins are configured with size 2, which is too small for the vein shape to cover a single block, so Europa emerald ore never actually generates

### Nether quartz

No Foundation recipe uses quartz; it is for vanilla crafting

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Nether | vanilla `nether_quartz_ore` | see [Vanilla ores](#vanilla-ores) | | | Quartz |
| Venus | `venus_quartz_ore` | 0-59 | 26 | 4.5 (2-8) | Quartz |
| Miranda | `miranda_quartz_ore` | 10-89 | 16 | 7 (2-12) | Quartz |
| Barnard C | `barnarda_c_quartz_ore` | 5-14 | 8 | 2 (0-4) | Quartz |

### Desh

Used for: desh tools and armor, desh sticks, the arc lamp, the atmospheric valve, the launch controller, the terraformer, thermal fabric (tier 2 thermal padding), and compressed desh, which goes into tier 3 heavy duty plates (tier 3 rocket), the space suit, solar panels, the advanced circuit fabricator, the advanced wind generator, the cryogenic chamber, the energy pad, the gas collector and the astro miner base

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Mars | `mars_desh_ore` | 20-63 | 15 | 4.5 (2-8) | Raw desh |
| Phobos | `phobos_desh_ore` | 10-79 | 4 | 3 (0-5) | Raw desh |

### Meteoric iron

Used for: the electric arc furnace, the fluid manipulator, sensor glasses, spin thrusters, and compressed meteoric iron, which goes into heavy duty plates (tier 2 rocket and cargo rocket), the advanced compressor, the air lock controller, the gas generator, the wind generator, tier 1 boosters, sensor lenses and blank schematics

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Ceres | `ceres_meteoriciron_ore` | 5-39 | 12 | 3 (0-5) | 2 raw meteoric iron |
| Phobos | `phobos_meteoriciron_ore` | 10-29 | 4 | 1.3 (0-4) | 1 raw meteoric iron, needs a diamond pickaxe |
| Asteroids | `meteoric_iron_block` | see [Asteroid fields](#asteroid-fields) | | | Itself (9 ingots) |
| Many bodies | Fallen meteors | see [Meteors](#meteors) | | 1 | 1-2 raw meteoric iron |

### Titanium

Used for: compressed titanium, which goes into titanium tools and armor, tier 3 rocket fins, oxygen tanks tier 4-6, the advanced machine frame, the advanced landing pad, beam receivers and reflectors, the geo scanner, the panel controller, the short range telepad, modern batteries and walkways

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Ganymede | `ganymede_titanium_ore` | 10-39 | 10 | 3 (0-5) | Titanium shard |
| Asteroids | `asteroid_ilmenite_ore` | see [Asteroid fields](#asteroid-fields) | | | 1 titanium shard and 1 iron shard, more with Fortune |

### Cobalt

Used for: cobalt tools and armor, the energy and expander modules, the universal recycler, and compressed cobalt, which goes into tier 5 heavy duty plates, modern solar panels, the modification table and module bases

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | `cobalt_ore` | 0-59 | 6 | 3.6 (2-5) | Itself |
| Miranda | `miranda_cobalt_ore` | 10-49 | 10 | 7 (2-12) | Itself |
| Barnard C | `barnarda_c_cobalt_ore` | 5-24 | 20 | 2 (0-4) | Itself |
| Kuiper Belt | `cobalt_ore` | see [Asteroid fields](#asteroid-fields) | | | Itself |

### Nickel

Used for: the space suit, the speed module, and compressed nickel, which goes into tier 5 heavy duty plates, advanced batteries and the light space suit

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Overworld | `nickel_ore` in nickel deposits | 5-39 | 0.85 | 4-5 | Itself |
| Mercury | `mercury_nickel_ore` | 5-59 | 12 | 3 (0-5) | Itself |
| Phobos | `phobos_nickel_ore` | 10-39 | 8 | 4.5 (2-8) | Itself |
| Miranda | `miranda_nickel_ore` | 30-89 | 8 | 7 (2-12) | Itself |
| Barnard C | `barnarda_c_nickel_ore` | 5-14 | 15 | 2 (0-4) | Itself |
| Kuiper Belt | `nickel_ore` | see [Asteroid fields](#asteroid-fields) | | | Itself |

An Overworld nickel deposit is a small fixed-shape pod of asteroid rock found in 85% of chunks, holding 4 nickel ore and one block that is either nickel or Foundation copper ore

### Magnesium

Used for: the modern storage module, the stabiliser module, and compressed magnesium, which goes into tier 4 heavy duty plates and the modern machine frame

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Mercury | `mercury_magnesium_ore` | 5-39 | 8 | 3.7 (2-5) | Itself |
| Ganymede | `ganymede_magnesium_ore` | 10-59 | 16 | 3 (0-5) | Itself |

### Lead

Galena smelts into lead ingots. Used for: the advanced wind generator, the atomic battery and the geothermal generator

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Venus | `venus_galena_ore` | 0-59 | 18 | 4.5 (2-8) | Itself |

### Lunar sapphire

Used for: modern wafers in the circuit fabricator

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Moon | `moon_sapphire_ore` | 4-31 | 3-8 | 1 | Lunar sapphire |
| Titan | `titan_sapphire_ore` | 0-39 | 6 | 3 (0-5) | 1-3 lunar sapphire |

Moon sapphire ore is placed as single blocks inside moon rock or moon dirt rather than in veins

### Onyx

Used for: modern wafers in the circuit fabricator

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Barnard C1 | `barnarda_c1_onyx_ore` | 1-29 | 2 | 2 (0-4) | Onyx |

### Solar dust

Used for: thin solar wafers, the energy module and tier 4 thermal cloth

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Venus | `venus_solar_ore` | 0-49 | 6 | 3.7 (2-5) | Solar dust |

### Dolomite

Used for: the advanced circuit fabricator, the panel controller, the radiation stabiliser, and the expander and stabiliser modules

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Ceres | `ceres_dolomite_ore` | 10-59 | 12 | 4.5 (2-8) | Dolomite crystal, more with Fortune |
| Miranda | `miranda_dolomite_ore` | 10-39 | 10 | 3 (0-5) | Dolomite crystal |

### Sulfur

Used for: extra and modern batteries

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Io | `io_sulfur_ore` | 20-59 | 12 | 1.3 (0-4) | Sulfur |

### Volcanic stone

Used for: tier 6 heavy duty plates, tier 3 thermal cloth and the expander module

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Io | `io_volcanic_ore` | Surface | | | Volcanic stone |

Io volcanic ore is not a vein ore: it makes up about 1 in 16 blocks of the rim around Io's surface lava lakes, and a lava lake forms in roughly 1 of 5 chunks

### Uranium

No recipe uses uranium fragments yet

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Kuiper Belt | `uranium_ore` | see [Asteroid fields](#asteroid-fields) | | | Uranium fragments |

### Moon cheese

Used for: cheese blocks (food) and slime balls

| Body | Block | Height | Veins | Blocks per vein | Drops |
|---|---|---|---|---|---|
| Moon | `moon_cheese_ore` | 0-84 | 14 | 1.3 (0-4) | Cheese curd, a second one is likely with Fortune |

### Asteroid fields

The Asteroids and the Kuiper Belt have no ground, only floating asteroids with a radius of 5 to 24 blocks and centers between y 48 and 207. Each solid asteroid has a core, picked from the table below; inside the core, half the blocks are the core ore and half plain asteroid rock. Larger asteroids lean towards plain rock cores. About 1 in 10 asteroids of radius 15 or more is hollow, with a grassy cave inside and no core

| Field | Core ore | Share of asteroids | Core ore blocks at radius 5 / 15 / 24 |
|---|---|---|---|
| Asteroids | `asteroid_aluminum_ore` | 13% | 23 / 630 / 2600 |
| Asteroids | `asteroid_ilmenite_ore` | 11% | 15 / 410 / 1700 |
| Asteroids | `asteroid_iron_ore` | 8% | 23 / 630 / 2600 |
| Asteroids | `meteoric_iron_block` | 6% | 12 / 330 / 1350 |
| Asteroids | `silicon_ore` | 5.5% | 15 / 410 / 1700 |
| Asteroids | vanilla `diamond_ore` | 3% | 8 / 220 / 900 |
| Kuiper Belt | `cobalt_ore` | 10% | 11 / 290 / 1200 |
| Kuiper Belt | vanilla `coal_ore` | 7% | 90 / 2500 / 10200 |
| Kuiper Belt | `nickel_ore` | 7% | 90 / 2500 / 10200 |
| Kuiper Belt | `uranium_ore` | 3.5% | 23 / 630 / 2600 |

The rest of the asteroids have a plain rock core. Block counts ignore the asteroids' lumpy shape, so treat them as rough sizes

The Asteroids also scatter loose single debris blocks between the asteroids, in half of all chunks and in alternating 16-block layers. Each debris block has a 1 in 400 chance to be ilmenite ore, then 1 in 300 to be asteroid iron ore, then 1 in 250 to be asteroid aluminum ore; the rest is asteroid rock. Kuiper Belt debris is dense ice with no ore

### Meteors

On many bodies meteors fall from the sky near players: they spawn at y 355 about 160-180 blocks east of the player (pulled closer if that is beyond the view distance), fall at an angle, explode on impact and leave a **fallen meteor** block where they land. Every player rolls separately, except that of two players within 100 blocks of each other only one rolls

There are two kinds: small meteors explode with the power of a creeper (2), large ones with power 4. Average time between meteors for one player, with the default config:

| Body | Small meteor | Large meteor |
|---|---|---|
| Barnard C1 | every 34 seconds | every 1.7 minutes |
| Mercury, Phobos, Ceres, Io, Europa, Ganymede, Callisto, Enceladus, Miranda, Triton, Pluto, Haumea | every 1.9 minutes | every 5.6 minutes |
| Moon | every 3.1 minutes | every 9.4 minutes |
| Mars, Asteroids, Kuiper Belt, Tau Ceti F | every 6.3 minutes | every 19 minutes |
| Venus | every 56 hours | every 7 days |
| Overworld, space stations, Titan, Proxima B, Barnard C | never | never |

A fallen meteor stays hot for about 4 minutes: touching it sets you on fire and knocks you back. It is very hard (hardness 40, a titanium pickaxe mines it twice as fast) and drops 1-2 raw meteoric iron (2 three times out of four) plus 3-7 experience; Silk Touch gives the block itself. It falls if the block under it is removed. Server config `world.meteorSpawnModifier` (0 to 1) makes meteors rarer, and `world.meteorBlockDamageEnabled` stops their explosions from breaking blocks

**Meteoric rain** on Ceres is a separate weather event lasting 5-10 minutes. While it runs, each player has meteors raining down within 30 blocks every few ticks (about 1.7 per second); these blasts are wider and only 1 in 25 leaves a fallen meteor. Ops can start or stop it with `/togglemeteoricrain`

### Vanilla ores

Vanilla generation is unchanged. Overworld ores below y 0 are the deepslate variants. "Triangle" heights are densest in the middle of the range and thin out towards the ends; some vanilla veins drop part of their blocks where they touch air, so exposed veins come out smaller than the numbers below

| Ore | Where | Height | Veins | Blocks per vein | Drops | Used for |
|---|---|---|---|---|---|---|
| Coal | Overworld | 136-320 | 30 | 22 (18-26) | Coal | See [Coal](#coal) |
| Coal | Overworld | 0-192, triangle | 20 | 22 (18-26), half of exposed blocks removed | Coal | |
| Iron | Overworld | 80-320, triangle (mountains) | 90 | 7 (4-9) | Raw iron | See [Iron](#iron) |
| Iron | Overworld | -24-56, triangle | 10 | 7 (4-9) | Raw iron | |
| Iron | Overworld | -64-72 | 10 | 2 (0-4) | Raw iron | |
| Copper | Overworld | -16-112, triangle | 16 | 8 (6-11) | 2-5 raw copper | Vanilla only (Foundation uses its own copper) |
| Copper | Dripstone caves | -16-112, triangle | 16 more | 33 (26-39) | 2-5 raw copper | |
| Gold | Overworld | -64-32, triangle | 4 | 7 (4-9) | Raw gold | See [Gold](#gold) |
| Gold | Overworld | -64 to -48 | 0-1 | 7 (4-9) | Raw gold | |
| Gold | Badlands | 32-256 | 50 more | 7 (4-9) | Raw gold | |
| Redstone | Overworld | -64-15 | 4 | 6 (4-8) | 4-5 redstone | See [Redstone](#redstone) |
| Redstone | Overworld | -64 to -32, densest at the bottom | 8 | 6 (4-8) | 4-5 redstone | |
| Lapis | Overworld | -32-32, triangle | 2 | 5 (4-8) | 4-9 lapis | See [Lapis lazuli](#lapis-lazuli) |
| Lapis | Overworld | -64-64, only fully buried blocks | 4 | 5 (4-8) | 4-9 lapis | |
| Diamond | Overworld | -64-16, densest at the bottom | 7 | 2 (0-4) | Diamond | See [Diamond](#diamond) |
| Diamond | Overworld | -64-16, only fully buried blocks | 4 | 6 (4-8) | Diamond | |
| Diamond | Overworld | -64 to -4 | 2 | 6 (4-8) | Diamond | |
| Diamond | Overworld | -64-16, in 1 of 9 chunks | 1 | 12 (9-14), most exposed blocks removed | Diamond | |
| Emerald | Mountain biomes | -16-320, triangle | 100 | 0.5 (0-2) | Emerald | See [Emerald](#emerald) |
| Nether gold | Nether | 10-117 | 10 (20 in basalt deltas) | 8 (6-11) | 2-6 gold nuggets | Vanilla only |
| Nether quartz | Nether | 10-117 | 16 (32 in basalt deltas) | 15 (12-19) | Quartz | See [Nether quartz](#nether-quartz) |
| Ancient debris | Nether | 8-24, triangle | 1 | up to 3, never touching air | Itself | Vanilla only (netherite) |
| Ancient debris | Nether | 8-119 | 1 | up to 2, never touching air | Itself | |
