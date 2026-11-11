# JEI handoff

The plugin covers all nine registered custom recipe types, all thirteen recipe-bearing NASA pages, oxygen tank compression and decompression, and oxygen refill crafting. No client was started during implementation.

`BisquitJeiPlugin` is the only plugin. Its ID uses an inlined namespace constant because JEI asks for it during mod construction, before the Kotlin mod loading context is necessarily active. All JEI imports stay in this package. The one external reference registers `RecipeCoverageGameTests`, which imports no JEI or Minecraft client classes. `OxygenRecipes` is also independent of JEI and the client.

## Coverage and client checks

In the JEI ingredient list, hover the catalyst and press **U**, then choose the named category. For NASA pages, use either workbench and select the page title shown below. Recipe source IDs have the `bisquitspace:` namespace. Counts are for the bundled recipes; datapacks can change them.

| Category | Recipe source | Recipes | Catalyst item IDs | Transfer | Click area |
| --- | --- | ---: | --- | --- | --- |
| Compressing | `compressing` | 22 | `compressor`, `electric_compressor`, `advanced_compressor` | Yes, fuel and electric menus | Yes, fuel and electric arrows |
| Circuit fabricating | `circuit_fabricating` | 6 | `circuit_fabricator`, `advanced_circuit_fabricator` | Yes, both menus | Yes, both arrows |
| Assembling | `assembling` | 40 | `assembly_machine` | Yes | Yes, arrow |
| Recycling | `recycling` | 30 | `universal_recycler` | Yes | Yes, progress graphic |
| Rocket assembling | `rocket_assembling` | 16 | `rocket_assembler` | Yes | Yes, arrow |
| Generator fuel | `generator_fuel` | 9 | `fuel_generator`, `gas_generator` | No | Yes, arrow |
| Liquid extracting | `liquid_extracting` | 5 | `liquid_extractor` | No | No, screen has no progress arrow |
| Liquid separating | `liquid_separating` | 3 | `liquid_separator` | No | Yes, arrows |
| Liquid combining | `liquid_separating`, reversed | 3 | `liquid_separator` | No | Yes, arrows |
| NASA: tier 1 rocket | `nasa_workbench`, page `tier_1_rocket` | 8 | Both workbenches | Yes | Yes, result slot |
| NASA: moon buggy | `nasa_workbench`, page `moon_buggy` | 8 | Both workbenches | Yes | Yes, result slot |
| NASA: cargo rocket | `nasa_workbench`, page `cargo_rocket` | 7 | Both workbenches | Yes | Yes, result slot |
| NASA: astro miner | `nasa_workbench`, page `astro_miner` | 1 | Both workbenches | Yes | Yes, result slot |
| NASA: tier 2 rocket | `nasa_workbench`, page `tier_2_rocket` | 32 | Both workbenches | Yes | Yes, result slot |
| NASA: rocket cone | `nasa_workbench`, page `rocket_cone` | 4 | Both workbenches | Yes | Yes, result slot |
| NASA: rocket body | `nasa_workbench`, page `rocket_body` | 4 | Both workbenches | Yes | Yes, result slot |
| NASA: rocket engine | `nasa_workbench`, page `rocket_engine` | 4 | Both workbenches | Yes | Yes, result slot |
| NASA: rocket booster | `nasa_workbench`, page `rocket_booster` | 4 | Both workbenches | Yes | Yes, result slot |
| NASA: rocket fins | `nasa_workbench`, page `rocket_fins` | 4 | Both workbenches | Yes | Yes, result slot |
| NASA: oxygen tank | `nasa_workbench`, page `oxygen_tank` | 1 | Both workbenches | Yes | Yes, result slot |
| NASA: Galacticraft tier 2 | `nasa_workbench`, page `tier_2_rocket_gc` | 8 | Both workbenches | No, disabled page | No, disabled page |
| NASA: Galacticraft tier 3 | `nasa_workbench`, page `tier_3_rocket_gc` | 8 | Both workbenches | No, disabled page | No, disabled page |
| Oxygen compressor | Fixed, tank item capacities | 7 | `oxygen_compressor` | No | Yes, oxygen bar |
| Oxygen decompressor | Fixed, tank item capacities | 7 | `oxygen_decompressor` | No | Yes, oxygen bar |
| Oxygen refill | Crafting `oxygen_refill`, evaluated with each tank and supply | 14 | `minecraft:crafting_table`, `magnetic_crafting_table` | Yes, both crafting menus | Yes, magnetic table arrow |

Both workbenches means `nasa_workbench` and `compact_nasa_workbench`. NASA transfer requires the corresponding unlocked page to be open. The disabled Galacticraft pages remain visible with an explanatory output tooltip; they have no usable menu. The add-schematic page has no crafting result or recipes and is not a recipe category. The advanced compressor currently has no processing menu in the repository; it is still registered as a catalyst as requested.

Fluid transfer is skipped for generators, extraction, separation, combining, and oxygen processors. These recipes consume world blocks, fluids, or tank-item state, while their menus expose container-item slots. The registered transfer handlers only move item ingredients.

Check the following in the client:

- Compare the compressor and fabricator slots and animated bars against their screens. Try transfer in both variants.
- Open recycling for `dolomite_meal`, hover both item outputs for their chance, and check fluid-output recipes and counted inputs.
- Open both assembly categories and transfer a recipe, including rocket recipes with optional chest slots.
- Open generator fuel through each generator. Check liquid and gas alternatives, tank capacities, burn duration, and multiplier. The multiplier comes from the recipe; machine warm-up and generation formulas are not copied into JEI.
- Open liquid extraction and both separator modes. Hover each fluid for amount and capacity, and verify that combining reverses the roles of the same recipe fluids.
- Open every NASA page listed above. Compare the slots with the page descriptions, check the rocket part illustrations and large tier-1-rocket slot, then transfer while that page is open. Both disabled pages should have a warning tooltip.
- Open both oxygen processors and check empty/full tank states, oxygen quantities, and the animated oxygen bar. Quantities use the tank item's public capacity, so larger tanks represent several processing batches.
- Open oxygen refill through either crafting catalyst. Check the filled tank and the supply returned after crafting. Try the LOX canister and infinite oxygen variants. Display results and remainders come directly from the server recipe implementation.
- Open ingredient information for `fluid_pipe`, `fuel_loader`, `oxygen_collector`, `oxygen_distributor`, `oxygen_sealer`, `electric_compressor`, `magnetic_crafting_table`, `arc_lamp`, `standard_wrench`, and `ice_bucket`. The AE2-specific compressor page is conditional on AE2 being installed.

The legacy category code uses JEI 1.12 item positions including a one-pixel padding. The new slots use ingredient coordinates, so their positions include that pixel. NASA slots follow the current `SchematicPage` descriptions. GalaxySpace machines without a legacy JEI category use their current shared machine atlas. Language fragments were imported with `tools/convert_lang.py jei .../lang-map.json` for all 25 normalized legacy locales. Missing source translations use English; the five added labels also have Russian translations.

## Fixed conversion blockers

The following four categories are unfinished. Their numerical conversions cannot be referenced through public constants, and this task forbids copying the quantities or editing their feature files. No empty or approximate categories were registered for them.

| Machine | File relative to `src/main/kotlin/host/bisquit/space` | Needed outside this task's files |
| --- | --- | --- |
| Refinery | `refining/Refinery.kt` | Extract public conversion amounts and tier-dependent cycle durations from `Refinery.tick()`; they are currently literals. |
| Gas liquefier | `refining/GasLiquefier.kt` | Expose `Companion.gases` and `Companion.products`, plus conversion descriptions for the private `liquefy()`, `supplyGas()`, and `liquidGas()` logic. Ratios, atmospheric yields, and batch limits are literals. |
| Methane synthesizer | `refining/MethaneSynthesizer.kt` | Extract public conversion descriptions from `MethaneSynthesizer.tick()`, including hydrogen use, methane output, carbon dioxide use, and the carbon-fragment cycle. These are literals. |
| Water electrolyzer | `refining/WaterElectrolyzer.kt` | Extract public water, oxygen, hydrogen, and cycle constants from `WaterElectrolyzer.tick()`; they are currently literals. |

Once those values are public, the missing categories can use `refinery_recipe`, `gas_liquefier_recipe`, `methane_synthesizer_recipe`, and the electrolyzer's machine GUI. Their legacy layouts and imported textures were inspected. No feature file was changed.

The private `OxygenMachine.LOX_RATIO` does not need opening for this implementation: oxygen refill snapshots call `OxygenRefillRecipe.assemble()` and `getRemainingItems()` instead of repeating that ratio.

## Verification

Run `tools/gradle.sh compileKotlin`, then `tools/check.sh`. The single coverage game test checks every registered custom recipe type, every NASA recipe page, the presence of oxygen refill crafting, and nonempty oxygen display snapshots. It logs loaded counts for the handoff table. These checks do not validate client rendering or transfer packets; the client checks above remain for the parent agent.

Both commands passed for this change. The full check printed `OK`, with zero asset validation problems and all 392 required game tests passing. The dedicated-server coverage log confirmed the table's recipe counts, including 93 NASA recipes, seven tank variants, and fourteen refill displays. The earlier initialization-order failure was fixed before these final runs.
