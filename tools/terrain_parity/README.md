# Executable terrain parity

Run from the checkout root:

```sh
python3 tools/terrain_parity/compare.py --write-manifest
tools/check.sh
```

The comparison builds the old sampler with the same JDK 21 as `tools/gradle.sh`,
runs data generation and the opt-in new sampler, then compares both outputs.
It exits unsuccessfully on any differing height, stone height, fluid top, biome
or asteroid center. Every surface body has 12,288 columns: three 256 by 256 areas
centered at 0,0; 10000,-7000; and -30000,45000, sampled every four blocks.
Both asteroid fields use 4,096 owning chunks, x,z -32 through 31. Seed: 20261111.
Slope samples are absolute height changes between horizontal/vertical neighbors
four blocks apart, without connecting separate areas.

All outputs, copied source and compiled classes live in `build/terrain_parity/`.
The references are read-only. `BISQUIT_REFERENCE` can override their parent folder;
`JAVA_HOME_21` overrides the JDK just as it does for the project wrapper.

## What executes

`old/build.py` copies the old Galacticraft and AsmodeusCore noise classes intact.
It extracts the actual height/density, interpolation, biome-selection, crater and
layer-random methods from the old providers into classes with inert Minecraft
dependencies. No terrain arithmetic is translated into the harness. Constructors
retain their original random-draw sequences. Named World Engine biome constructors
retain their terrain assignments; anonymous `WE_BaseBiome` declarations retain
their constructor arguments. Palette/decorator APIs are omitted. All copied
source files have SHA-256 hashes in `old-provenance.json`.

The old layout uses the registered biome ordering, the original GenLayer methods
and the final Voronoi zoom. Labels supplied to the old sampler normalize old biome
entries to Bisquit Space ids, including anonymous World Engine entries.
Mars is `WorldProviderMars_WE`: `SolarSystemBodies` registers it when
`enableWorldEngine` and `enableMarsWorldEngine` are true, both old defaults.

Minecraft 1.12.2 noise and GenLayer source dependencies are downloaded into the
build directory from the source mirror named in `old/build.py`; checksums in
`old/vanilla-sha256.json` reject changed downloads. They are not repository sources.
The only syntax repair is CFR's lost `(byte)` cast on the interpolation-mode
constructor argument. Noise/terrain method bodies are otherwise unchanged.

The new sampler is `TerrainParity`, called by the registered
`WorldEngineGameTests.exportTerrainParity` game test. With no
`bisquitspace.terrainParity` property it does no work. With that property it writes
CSV using `PlanetTerrain`, `TerrainShape.filler`, `TerrainGenerator.shape` and
`AsteroidTerrain.centers` directly. It never requests server chunk generation.
The server only supplies decoded registries and block states.

For a new-only export:

```sh
JAVA_TOOL_OPTIONS="-Dbisquitspace.terrainParity=$PWD/build/terrain_parity/new-after.csv" tools/gradle.sh runGameTestServer
python3 tools/terrain_parity/compare.py --skip-old --skip-new
```

`bisquitspace.terrainParity.bodies` is an optional comma-separated body filter.
The old executable also accepts an optional file of arbitrary `x,z` columns:

```sh
"${JAVA_HOME_21:-/Users/yolki/Library/Java/JavaVirtualMachines/temurin-21.0.11/Contents/Home}/bin/java" \
  -cp build/terrain_parity/old-classes OldMain mars 20261111 \
  mars_plains,mars_high_plains,mars_mountains,mars_high_plains,mars_highlands columns.csv
```

## Measurements and baseline

CSV `raw_height` is the bare stone height. `height` is the highest solid after sea
fill and craters; `stone` distinguishes the underlying stone from a solid ice sea.
`fluid` says whether the highest occupied cell is liquid. These stages exclude
surface painting, snow/ice surface layers, cave/cavern carving, structures and
decoration, which were reviewed separately. Crater-floor substitutions are inert
in the old sampler because they replace existing solid cells without changing
height. Asteroid sampling executes the original gate and center selection once
per owning chunk, rather than counting overlapping generator searches.

Primary before/after results compare bare stone heights. `after.terrain` contains
the additional solid/stone/fluid comparison after seas and craters. Both must
match exactly. No body deliberately uses a different noise algorithm, so the
looser statistical height tolerances are not used. Asteroid distribution reports
also require identical centers, a stronger check than equal summary statistics.

`new-before.csv` was captured at commit `7c6ee4b`, before terrain fixes. Its hash
is recorded in `tools/manifest/parity_terrain.json`. To preserve a fresh baseline,
run the comparison with `--capture-before --new-csv <baseline-export>` before
changing generators. Later comparisons preserve this baseline in the manifest.
`--bodies` limits a rerun; `--skip-old` and `--skip-new` reuse existing CSV files.
`--record-body` updates just one body's result for incremental commits.

Titan's existing range assertion was widened from 60..120 to 60..180 after the
legacy density behavior was restored; the test sample reaches 166. Surface palette
assertions now select biomes at the same explicit seed and block coordinates as
the terrain being checked. The required tests and asset validation still run
through `tools/check.sh`.
