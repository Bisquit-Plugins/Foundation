# Foundation

A NeoForge 26.4 mod written in Kotlin (Java 25) that recreates three Forge 1.12.2 mods as one: Galacticraft
(core and planets), GalaxySpace, and the AsmodeusCore library GalaxySpace depends on. Mod id
`foundation`, package `host.bisquit.foundation`.

Do not translate data structures or APIs one to one. Read the old code to learn what a thing is and
does, then write the simplest 26.4 implementation of that. The `26.3` and `1.21.1` branches keep the 26.3 and 1.21.1 versions of the mod.

## Where things are

Reference material is read-only and lives in the main checkout only (not in git worktrees), so use
absolute paths:

- `/Users/yolki/IdeaProjects/BisquitSpace/Galacticraft-Legacy` - Galacticraft 1.12.2. Code in
  `src/main/java/micdoodle8/mods/galacticraft/{core,planets/mars,planets/asteroids,planets/venus,api}`,
  assets in `src/main/resources/assets/{galacticraftcore,galacticraftplanets}`.
- `/Users/yolki/IdeaProjects/BisquitSpace/GalaxySpace` - GalaxySpace 1.12.2. Code in
  `src/main/java/galaxyspace`, assets in `src/main/resources/assets/galaxyspace`.
- `/Users/yolki/IdeaProjects/BisquitSpace/AsmodeusCore-src` and `AsmodeusCore-decompiled` - the library.
- `/Users/yolki/IdeaProjects/BisquitSpace/mc-sources-26.4` - Minecraft 26.4 and NeoForge 26.4.0.16-beta sources (the build targets 26.4.0.5-beta; 0.6 renamed `GuiLayer` to `HudLayer`), with
  the vanilla `assets` and `data` JSON. Grep here to confirm a class, method or signature instead of guessing.
  `mc-sources` holds the 1.21.1 sources the `1.21.1` branch builds against.

In this repository:

- `src/main/kotlin/host/bisquit/foundation/core` - shared framework. Change it only if your task says so.
- `src/main/kotlin/host/bisquit/foundation/content/<group>` - content, one directory per group.
- `src/main/kotlin/host/bisquit/foundation/<feature>` - systems (`space`, `energy`, `fluid`, `oxygen`, `player`, `machine`,
  `survival`,
  `mob`, `boss`, `creature`, `rocket`, `world`), each a `Feature` object listed in `core/Features.kt`. See `core/Feature.kt`.
- `src/main/java/host/bisquit/foundation/mixin` - mixins, the only Java in the project. Use one only when no
  NeoForge event or vanilla hook does the job; see the package's `package-info.java`.
- `src/main/resources/assets/foundation` - assets. Textures, sounds and OBJ models from all three
  mods are already imported; `tools/asset_map.json` says where each old file went.
- `src/main/lang/<module>/<locale>.json` - language fragments, merged at build time.
- `tools/manifest/<group>.json` - old id to new id mapping, written by content agents.
- `tools/rockets/<model>.py`, `tools/landers/<model>.py` and `tools/rover_model.py` - generate the rocket, lander and rover models (OBJ, texture, item models)
  with `tools/modelkit.py`; `tools/rockets/rocketkit.py` holds the rockets' shared style. `tools/model_preview.py <model>`
  renders one to `build/preview` without starting the game.
- `tools/music/<track>.py` - compose the soundtrack with `tools/music/musickit.py`; `uv run --script tools/music/<track>.py`
  writes `sounds/music/<track>.ogg`. Add it to a pool in `sounds.json`: a celestial body plays the pool named by its
  `destination.music`, or `music.space` if it names none.
- `src/generated` - data generator output. Not committed; regenerate with `tools/gradle.sh runData`.

## Build and verify

Several agents share this machine, so always build through the wrapper, never `./gradlew` directly:

- `tools/gradle.sh compileKotlin` - compile.
- `GAME_TESTS=<Class,...> tools/check.sh [module ...]` - the check: data generation, asset validation for the named
  modules (all if none), then a headless server boot with the game tests. Your work is done when this
  prints `OK` for your modules.
- Run only the game tests relevant to your change: set `GAME_TESTS` to the simple names of the test classes of the
  features and groups you touched, plus those of any code that calls what you changed (for example
  `GAME_TESTS=TravelGameTests,AdminGameTests tools/check.sh travel admin`). Run the whole suite, with `GAME_TESTS`
  unset, only after changing shared code (`core`, mixins, data generation, `build.gradle.kts`) or when asked to.
- Do not run `runClient` or `runServer`. Do not start long-lived processes.

Checks beyond the game tests, for whoever coordinates the work (they open the game on the owner's screen or
bind fixed ports, so only one agent at a time runs them, and only when its task says so):

- `tools/server_run.sh "<command>" ...` - a development dedicated server with RCON commands; game tests do not
  generate chunks, so run it after any world generation change.
- `tools/persistence_check.sh` - three restarts of one world, checking that machines, networks and rockets resume.
- `tools/prod_server.sh` - a production NeoForge server with the built jar and no development classpath.
- `tools/client_tour.sh [--server] <tour>` - the development client driven by a script from `tools/tours/`
  (`devtour/`), taking its own screenshots; `--server` joins the production server.
- `tools/prism_client.sh` - the same tours in a production client, through a Prism Launcher instance.
- `tools/gradle.sh jar` generates data before packaging; `src/generated` is never committed.

## How content is declared

A module is a Kotlin `object` extending `ContentModule` (see `core/registry/ContentModule.kt` and
`Entries.kt`). Blocks and items are properties; loot and tags are set fluently on the entry:

```kotlin
object MoonBlocks : ContentModule("moon_blocks") {
    val MOON_ROCK = block("moon_rock", Properties.of().mapColor(MapColor.STONE).strength(1.5f, 6f).requiresCorrectToolForDrops())
        .pickaxe()
    val MOON_TIN_ORE = block("moon_tin_ore", ORE).pickaxe(ToolLevel.STONE).dropsOre(CoreItems.RAW_TIN)
    val OXYGEN_SEALER = block("oxygen_sealer", Tab.MACHINES) { FacingBlock(MACHINE) }.pickaxe()
}
```

Then add the object to your group's list (for example `coreBlockModules` in
`content/core/blocks/CoreBlocks.kt`). That list file and everything else in your group directory is
yours; `content/Modules.kt` already includes every group.

- Loot tables and block and item tags are generated from the entries. Default loot is "drops itself".
- Recipes go in the module's `recipes` override. Blockstates or models you prefer to generate go in a function
  `(BlockModelGenerators, ItemModelGenerators)` in a `client` package next to the module (model classes are client-only),
  listed in `core/datagen/client/Models.kt`. Every item gets a client item (`items/<id>.json`) showing `item/<id>` unless
  such a function describes it or a hand-written one exists. Hand-written or converted JSON under
  `src/main/resources` is equally fine; use whichever is less work for the block at hand.
- Creative tabs and JEI are sorted by `core/registry/TabOrder.kt`, which groups entries by id and class. When you add
  blocks or items, check where they land among their neighbours (an id such as `music_disc_sulfur_rain` can match
  the wrong group) and extend `TabOrder` if they would be scattered or misplaced.
- Tags for content you do not own, and all entity type tags, go through `core/datagen/ExtraTags`. The data
  generator allows one tag provider per registry per mod, so never add your own tags provider.
- Other registries (block entity types, entity types, menus, sounds, armor materials, fluids) come
  from `registry(Registries.X)` inside the module.
- To refer to content owned by another group, look it up lazily by id, since groups are built in
  parallel and merged later: `Supplier { BuiltInRegistries.ITEM.get(Foundation.id("raw_tin")) }`.

## Converting 1.12 content

**Flattening.** 1.12 packs several things into one id with metadata. Each variant becomes its own
id (`basic_block_moon` meta 0..7 becomes `moon_copper_ore`, `moon_tin_ore`, ...). Metadata that is
orientation, on/off, connections or fill level becomes block state properties on one block.

**Ids.** snake_case in vanilla style: `tin_ore`, `raw_tin`, `tin_block`, `oxygen_collector`. Prefix
body-specific content with the body: `moon_tin_ore`, `mars_cobblestone`, `venus_rock`. Ids are shared
by the whole mod, so do not take a generic name for something body-specific.

**Properties.** Hardness carries over unchanged. A 1.12 `setResistance(r)` is `0.6 * r` in
`strength(hardness, resistance)`. `setLightLevel(f)` is `lightLevel { (15 * f).toInt() }`. Harvest
level 0, 1, 2, 3 is `ToolLevel.ANY`, `STONE`, `IRON`, `DIAMOND`. Carry over sound type, map color,
slipperiness, opacity and collision shape. Use the vanilla class when one fits (slab, stair, wall,
pane, torch, falling block, sapling, crop); use `core/block/FacingBlock` for things that face the player.

**Looks.** Keep the original appearance. `tools/convert_model.py <old.json> <block/name|item/name>`
copies a 1.12 model and rewrites its texture and parent references. Forge-format blockstates
(`"forge_marker": 1`) must be rewritten as vanilla `variants` or `multipart`. For an OBJ model use
`{"loader": "neoforge:obj", "model": "foundation:models/obj/<file>.obj", "flip_v": true}`.
`assetlib.map_texture` translates one texture reference.

**Names.** `tools/convert_lang.py <module> <map.json>` takes a map from old lang keys to new ones
(`block.foundation.<id>`, `item.foundation.<id>`) and writes the fragments for every locale.

**Manifest.** Record every id you create in `tools/manifest/<group>.json`. Later work (recipes,
machines, renderers) is driven from it:

```json
{
  "blocks": [{"id": "moon_tin_ore", "source": "galacticraftcore:basic_block_moon", "meta": 1, "class": "BlockBasicMoon", "todo": []}],
  "items": [{"id": "oxygen_mask", "source": "galacticraftcore:oxygen_mask", "meta": 0, "class": "ItemOxygenMask", "todo": ["behavior", "renderer"]}]
}
```

`source` is the 1.12 registry name, `meta` the metadata value (0 if unused), `class` the old Java
class. `todo` lists what is still missing, from: `block_entity`, `menu`, `renderer`, `behavior`,
`fluid`, `entity`, `model` (a placeholder model stands in for the real one).

## Code style

- Kotlin that reads like Kotlin: inferred types, expression bodies, `object`s, sealed types, no `Any`,
  no `!!`, no casting wrappers, no Java-style getters or builders where a property or default
  argument does the job.
- Keep it simple. Build what the task needs and no speculative abstraction. If three blocks share
  behavior, one class with constructor parameters beats three classes.
- Comments only above a class or function whose use is not obvious. No line-by-line narration, no
  TODO comments (use the manifest's `todo`), no notes about the port.
- Tests are game tests in `core/test` style, focused on behavior that can break. No smoke tests.
  Each test runs in its own 16x16x16 box of air (`CoreGameTests.EMPTY`) beside other tests: keep everything a
  test places or spawns within x and z 0..15 of its origin. The box has barrier walls and, unless the test sets
  `skyAccess = true`, a barrier ceiling at y 16. A test may start ticking many ticks after its
  entities were spawned, so never assert on an exact remaining duration or tick count since setup.

## Working rules

- Stay inside the files and directories your task names. If you need a change elsewhere, say so in
  your final message instead of making it.
- Commit your work on the branch you were given, with a plain message. Never push, never rewrite
  history, never touch the reference folders.
- Never claim something works unless you ran the check. If part of the task is unfinished, list it.
