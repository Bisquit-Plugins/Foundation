# Exoplanet generation sources

All paths below are relative to the read-only GalaxySpace reference checkout at
`/Users/yolki/IdeaProjects/BisquitSpace/GalaxySpace/src/main/java/galaxyspace/`.

## Terrain and ores

The planet files follow their `WorldProvider*_WE.genSettings` methods and the biomes those methods
actually add. Disabled biome registrations and debug-only Barnarda C2 are excluded. `WE_BaseBiome`
uses amplitude 1.5; the named planet biome classes use their explicit amplitudes, usually 1.7.
Absolute-value biome intervals expand to `[-max - 0.5, max]`, following `WE_Biome.getBiomeAt`.
The three Barnarda C mountain entries remain separate because their terrain parameters differ.

Layer bounds and jitter use the same conversion as Mars and Europa. In particular, `-256` means
the current surface, `-1` means one below it, and `(0, 0, 1, 2)` is retained as written even though
its top is below its bottom. Surface layers with `under_liquid: false` stop later layers in a
submerged column. This also preserves the old frozen-ocean layer ordering.

Ore height maxima are exclusive in `WE_OreGen`, so the placed features use `max - 1`. Provider ores
apply to every biome. Barnarda C mountain surface stone veins are a separate biome-specific feature.
Tau Ceti's base block really is metadata 0, now `tauceti_f_dirt`; its surface layer is metadata 2,
now `tauceti_f_stone`.

## Trees and decorations

| Kotlin implementation | Reference source |
| --- | --- |
| `MatrixTreeFeature`, `TreeMatrices.BIG_JUNGLE`, `BIG_JUNGLE_2` | AsmodeusCore `WorldGenTree_BigJungle`, `WorldGenTree_BigJungle2` |
| `MatrixTreeFeature`, `TreeMatrices.FOREST`, `FOREST_2` | AsmodeusCore `WorldGenTree_Forest`, `WorldGenTree_Forest2` |
| `MatrixTreeFeature`, `TreeMatrices.SMALL`, `SWAMP`, `SWAMP_2` | Barnarda C `WorldGenTree_Small`, `WorldGenTree_Swampland`, `WorldGenTree_Swampland_2` |
| `JungleTreeFeature`, `TreeCoordinates.JUNGLE_*` | Barnarda C `WorldGenTree_Jungle` |
| `FrozenTreeFeature`, `TreeCoordinates.FROZEN_*` | Proxima B `WorldGenFrozenTree` |
| `MushroomFeature` | Proxima B `WorldGenMushroom` |
| `JungleBushFeature`, `BarnardaPlantsFeature` | Barnarda C `world/gen/we/Barnarda_C_*.decorateBiome` |
| `ProximaPlantsFeature` | Proxima provider's two anonymous biomes and the active Proxima named biome decorators |
| `IcyDripstoneFeature`, `C1PlantsFeature` | C1 `WorldGenIcyDripstone` and provider's anonymous biome decorators |
| `TauCetiPlantsFeature` | Tau Ceti provider's anonymous biome decorators |
| `MountainSnowFeature` | AsmodeusCore `WE_SnowGen`, configured by `Barnarda_C_Mountains` |
| `lake`, `oilPool`, `circle` | GalaxySpace `WE_LakesGen`, `WorldGenPool`, `WorldGenCircleBlock` |

Matrices retain every cell and their height/x/z iteration order. Rotation 2 retains the original
switch fallthrough to rotation 3. Coordinate lists retain placement order, including wood written
after leaves. Modern leaf distances are assigned after placement so generated foliage can survive
random ticks. Proxima's active trees use air in place of leaves. `WorldGenFrozenTree` has no old
call site, so its three shapes are registered but are not added to a biome's decoration.

Biome configured features contain the old attempt counts and one-in-N chances. The compound
decorators keep the order of their loops and random calls, including random loop bounds. The
old negative `isAreaLoaded` guards are not carried over; the feature placement system owns chunk
availability. The jungle tree's mob spawner and loot chest are omitted as requested. The existing
violet sapling already names `barnarda_c_violet_tree`, which now resolves to the two forest shapes;
its registration needs no change. A game test grows the actual registered sapling.

Every active biome clears World Engine's default decoration lists, so `WE_WorldTreeGen`,
`WE_TreeGen`, `WE_BigTreeGen`, `WE_LakeGen`, and `WE_GrassGen` are not active generators here.

## World Engine settings unavailable in Planet

| Old class and line | Setting | Result |
| --- | --- | --- |
| `systems/TauCetiSystem/planets/tauceti_f/dimensions/WorldProviderTauCeti_F_WE.java:238` | Additional Perlin noise, persistence 1.5, scale 400 | No additional-noise list in `Planet`. The old `getBiomeAt` also ignores this list. |
| Same class, line 253 | `cg.d6_range = 4.5` | The engine retains its fixed cave base radius of 1.5. |
| Same class, lines 256 and 267 | Cave and ravine `caveBlock = WATER` | The engine carves air above the configured lava level. |
| Same class, lines 257 and 268 | Cave and ravine `ignoreLiquid = true` | The engine retains its liquid-shell avoidance. |
| `systems/BarnardsSystem/planets/barnarda_c/world/gen/we/Barnarda_C_River.java:32` | `biomeNumNoise = 1` | No per-biome noise selector in `Planet`. The old `getBiomeAt` ignores this field too. |

The engine has not been edited. The unsupported flooded-cave and cave-width settings mean Tau Ceti's
underground terrain cannot match the old world exactly within this task's file boundary.

## Needed content fixes outside this task

The imported block definitions have survival rules that reject some ground used by the old
decorators. Those rules were unrestricted in the old plant classes. These are outside the permitted
sapling-only content edits and have not been changed:

- `content/gs/exo/TauCeti.kt`: algae placed on `tauceti_f_stone` need to accept that block as soil.
- `content/gs/exo/Centauri.kt`: `proxima_b_tallgrass` placed on `proxima_b_surface` needs to accept it.
- `content/gs/exo/Barnards.kt`: the desert flower needs sand support. The existing double-plant block
  also requires both halves, while the old decorator intentionally places only the lower half in
  two out of three attempts. Matching that behavior needs a block representation that permits it.

Dimension biome colors store the providers' base RGB values. Their time- and weather-dependent
modulation, custom day lengths, and sky effects belong to the excluded sky/weather systems.
