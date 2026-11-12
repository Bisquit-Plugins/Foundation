# JEI handoff

The plugin covers all nine registered custom recipe types, all thirteen recipe-bearing NASA pages, oxygen tank compression and decompression, oxygen refill crafting, and the four fixed refining conversions. No client was started during implementation.

`FoundationJeiPlugin` is the only plugin. Its ID uses an inlined namespace constant because JEI asks for it during mod construction, before the Kotlin mod loading context is necessarily active. All JEI imports stay in this package. The one external reference registers `RecipeCoverageGameTests`, which imports no JEI or Minecraft client classes. `OxygenRecipes` and `RefiningRecipes` are also independent of JEI and the client.

## Coverage and client checks

In the JEI ingredient list, hover the catalyst and press **U**, then choose the named category. For NASA pages, use either workbench and select the page title shown below. Recipe source IDs have the `foundation:` namespace. Counts are for the bundled recipes; datapacks can change them.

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
| Refinery | Fixed, `Refinery` companion constants | 1 | `refinery` | No | Yes, fuel gauge |
| Gas liquefier | Fixed, `GasLiquefier` companion constants and gas/product lists | 10 | `gas_liquefier` | No | Yes, output gauges |
| Methane synthesizer | Fixed, `MethaneSynthesizer` companion constants | 2 | `methane_synthesizer` | No | Yes, methane gauge |
| Water electrolyzer | Fixed, `WaterElectrolyzer` companion constants | 1 | `water_electrolyzer` | No | Yes, output gauges |

Both workbenches means `nasa_workbench` and `compact_nasa_workbench`. NASA transfer requires the corresponding unlocked page to be open. The disabled Galacticraft pages remain visible with an explanatory output tooltip; they have no usable menu. The add-schematic page has no crafting result or recipes and is not a recipe category. The advanced compressor currently has no processing menu in the repository; it is still registered as a catalyst as requested.

Fluid transfer is skipped for generators, extraction, separation, combining, oxygen processors, and refining machines. These recipes consume world blocks, fluids, or tank-item state, while their menus expose container-item slots. The registered transfer handlers only move item ingredients.

The liquefier has four direct gas entries, four atmospheric product entries, and two entries for liquid oxygen/nitrogen supplied through containers. Atmospheric entries show the per-product 2:1 ratio; the output tooltip explains the constituent-dependent batch yields. Only gases among the atmosphere's first three constituents can be collected, and two output tanks can limit which products fit. A final single mB of direct gas still produces one mB of liquid. Methane condensate appears as liquid methane in the tank and fuel in its output canister, matching the machine. The synthesizer's fragment entry covers all 40 cycles of one fragment; its atmospheric entry covers one cycle. Output fluid tooltips give cycle lengths by power tier. Partial fills and drains retain the machines' existing behavior.

Check the following in the client:

- Compare the compressor and fabricator slots and animated bars against their screens. Try transfer in both variants.
- Open recycling for `dolomite_meal`, hover both item outputs for their chance, and check fluid-output recipes and counted inputs.
- Open both assembly categories and transfer a recipe, including rocket recipes with optional chest slots.
- Open generator fuel through each generator. Check liquid and gas alternatives, tank capacities, burn duration, and multiplier. The multiplier comes from the recipe; machine warm-up and generation formulas are not copied into JEI.
- Open liquid extraction and both separator modes. Hover each fluid for amount and capacity, and verify that combining reverses the roles of the same recipe fluids.
- Open every NASA page listed above. Compare the slots with the page descriptions, check the rocket part illustrations and large tier-1-rocket slot, then transfer while that page is open. Both disabled pages should have a warning tooltip.
- Open both oxygen processors and check empty/full tank states, oxygen quantities, and the animated oxygen bar. Quantities use the tank item's public capacity, so larger tanks represent several processing batches.
- Open oxygen refill through either crafting catalyst. Check the filled tank and the supply returned after crafting. Try the LOX canister and infinite oxygen variants. Display results and remainders come directly from the server recipe implementation.
- Open all four refining categories. Compare their slots, draining input bars, and filling output bars with the legacy recipe panels. The electrolyzer uses its current machine GUI, since the legacy plugin has no electrolyzer category. Check all ten liquefier entries, the atmospheric yield tooltip, both synthesizer carbon sources, and the two electrolyzer gases. Click the output fluid gauges in each machine screen to open its category.
- Open ingredient information for `fluid_pipe`, `fuel_loader`, `oxygen_collector`, `oxygen_distributor`, `oxygen_sealer`, `electric_compressor`, `magnetic_crafting_table`, `arc_lamp`, `standard_wrench`, and `ice_bucket`. The AE2-specific compressor page is conditional on AE2 being installed.

The legacy category code uses JEI 1.12 item positions including a one-pixel padding. The new slots use ingredient coordinates, so their positions include that pixel. NASA slots follow the current `SchematicPage` descriptions. GalaxySpace machines without a legacy JEI category use their current shared machine atlas. Language fragments were imported with `tools/convert_lang.py jei .../lang-map.json` for all 25 normalized legacy locales. The converter was rerun for the four refining titles, preserving every existing entry. Missing source translations use English; the added labels and atmospheric yield tooltip also have Russian translations. No language map is kept in the Kotlin package.

The private `OxygenMachine.LOX_RATIO` does not need opening for this implementation: oxygen refill snapshots call `OxygenRefillRecipe.assemble()` and `getRemainingItems()` instead of repeating that ratio.

## Verification

Run `tools/gradle.sh compileKotlin`, then `tools/check.sh`. The single coverage game test checks every registered custom recipe type, every NASA recipe page, the presence of oxygen refill crafting, nonempty oxygen display snapshots, and the four refining displays. Refining checks cover accepted oils, every accepted liquefier gas and atmospheric product, liquid-container feeds, both carbon sources, hydrogen quantities, and both electrolyzer gases. It logs loaded counts for the handoff table. These checks do not validate client rendering or transfer packets; the client checks above remain for the parent agent.

`tools/gradle.sh compileKotlin` passed. The full `tools/check.sh` printed `OK`, with zero asset validation problems and all 409 required game tests passing. The dedicated-server coverage log confirmed 1 refinery, 10 liquefier, 2 synthesizer, and 1 electrolyzer display, along with the existing category counts. No real client was run.
