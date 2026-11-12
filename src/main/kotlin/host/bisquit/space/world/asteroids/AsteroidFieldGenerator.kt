package host.bisquit.space.world.asteroids

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.server.level.WorldGenRegion
import net.minecraft.world.level.LevelHeightAccessor
import net.minecraft.world.level.NoiseColumn
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.biome.BiomeManager
import net.minecraft.world.level.biome.FixedBiomeSource
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState
import net.minecraft.world.level.levelgen.GenerationStep
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.RandomState
import net.minecraft.world.level.levelgen.blending.Blender
import net.minecraft.world.level.levelgen.structure.StructureSet
import java.util.concurrent.CompletableFuture
import java.util.EnumSet

/**
 * Shared Galacticraft Asteroids / GalaxySpace Kuiper Belt generator.
 *
 * Differences in the two source generators: Asteroids fills with asteroid rock 1, uses aluminum,
 * ilmenite, iron, silicon, meteoric iron and diamond cores, and scatters rock 1 with rare ilmenite,
 * iron and aluminum blocks. AsmodeusCore additionally contributes air cores, weight 5, thickness .2.
 * Kuiper Belt fills and scatters dense ice and replaces those ore cores with cobalt, nickel, uranium
 * and coal. Both retain rock 2/1/0 cores with weights 5/7/11 and thicknesses .3/.3/.25. Their common
 * shells are rock 0/1/2 and dense ice, weights 1/3/1/1, thickness .15. Only Asteroids places bright air.
 * Asteroids also has an optional challenge population switch; both here use its default, false.
 *
 * There are no density, size, height or shape-noise differences: chance 800 on a two-block lattice,
 * radii [5,25), centers y [48,208), skew 8, density Billowed .009/.6/two octaves/.25 persistence,
 * turbulence Gradient .08/.5, and skew Gradient .005 on the primary axis and 1/r on the others.
 * Both have a 1/2 shell chance, hollow fraction [.6,.8), hollow chance 1/10 for radius >=15, a dense
 * ice hollow shell, and identical grass/dirt/glowstone interiors, oak trees, grass, flowers and lakes.
 * Debris is enabled in half the chunks, in alternating vertical sections, with count
 * clamp(hash,.4,1)*200*density*.54+50. Population chances are all 1/2, floor glowstone 1/20.
 * The unused core-chance, fade-zone and hollow-lava constants do not affect either generator.
 *
 * Complete asteroids use world-coordinate skew samples and their own random stream before clipping.
 * This removes clipped-array seams, chunk-local ore/glowstone streams and stateful population. The floor
 * lookup includes both x and z rather than the source's missing z index. Population is evaluated
 * against its asteroid, so overlapping hollows cannot change each other's random draws. Vanilla
 * lighting replaces direct nibble-array light writes; the existing bright-air block emits level 15.
 * Structures and saved visited/mined flags are intentionally outside this generator.
 *
 * Algorithm and float noise derived from Galacticraft, Copyright (c) 2023 Team Galacticraft, MIT.
 */
class AsteroidFieldGenerator(val field: Holder<AsteroidField>) : ChunkGenerator(FixedBiomeSource(field.value().biome)) {
    @Volatile
    private var terrain = AsteroidTerrain(field.value(), 0)

    private data class ColumnChunk(val terrain: AsteroidTerrain, val x: Int, val z: Int, val volume: FieldVolume)
    @Volatile
    private var columnChunk: ColumnChunk? = null

    private fun volume(x: Int, z: Int): FieldVolume {
        val terrain = terrain
        return (columnChunk?.takeIf { it.terrain === terrain && it.x == x && it.z == z }
            ?: ColumnChunk(terrain, x, z, terrain.generate(x, z)).also { columnChunk = it }).volume
    }

    override fun codec() = CODEC

    override fun createState(structureSets: HolderLookup<StructureSet>, randomState: RandomState, seed: Long): ChunkGeneratorStructureState {
        terrain = AsteroidTerrain(field.value(), seed)
        return super.createState(structureSets, randomState, seed)
    }

    override fun fillFromNoise(blender: Blender, randomState: RandomState, structures: StructureManager, chunk: ChunkAccess): CompletableFuture<ChunkAccess> {
        val volume = terrain.generate(chunk.pos.x, chunk.pos.z)
        for (sectionY in maxOf(chunk.minBuildHeight, 0) until minOf(chunk.maxBuildHeight, 256) step 16) {
            val section = chunk.getSection(chunk.getSectionIndex(sectionY))
            section.acquire()
            try {
                for (y in sectionY until minOf(sectionY + 16, 256)) for (x in 0 until 16) for (z in 0 until 16) {
                    val state = volume[volume.minX + x, y, volume.minZ + z]
                    section.setBlockState(x, y and 15, z, state, false)
                }
            } finally {
                section.release()
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG))
        return CompletableFuture.completedFuture(chunk)
    }

    override fun getBaseColumn(x: Int, z: Int, level: LevelHeightAccessor, randomState: RandomState): NoiseColumn {
        val volume = volume(x shr 4, z shr 4)
        return NoiseColumn(level.minBuildHeight, Array(level.height) { volume[x, level.minBuildHeight + it, z] })
    }

    override fun getBaseHeight(x: Int, z: Int, type: Heightmap.Types, level: LevelHeightAccessor, randomState: RandomState): Int {
        val volume = volume(x shr 4, z shr 4)
        return (minOf(level.maxBuildHeight, 256) - 1 downTo maxOf(level.minBuildHeight, 0))
            .firstOrNull { type.isOpaque().test(volume[x, it, z]) }?.plus(1) ?: level.minBuildHeight
    }

    override fun applyCarvers(region: WorldGenRegion, seed: Long, randomState: RandomState, biomeManager: BiomeManager, structures: StructureManager, chunk: ChunkAccess, step: GenerationStep.Carving) {}
    override fun buildSurface(region: WorldGenRegion, structures: StructureManager, randomState: RandomState, chunk: ChunkAccess) {}
    override fun spawnOriginalMobs(region: WorldGenRegion) {}
    override fun addDebugScreenInfo(info: MutableList<String>, randomState: RandomState, pos: BlockPos) {}
    override fun getGenDepth() = 256
    override fun getSeaLevel() = 0
    override fun getMinY() = 0

    companion object {
        val CODEC: MapCodec<AsteroidFieldGenerator> = AsteroidField.HOLDER_CODEC.fieldOf("field").xmap(::AsteroidFieldGenerator, AsteroidFieldGenerator::field)
    }
}
