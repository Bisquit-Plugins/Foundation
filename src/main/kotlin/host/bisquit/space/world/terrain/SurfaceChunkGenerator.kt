package host.bisquit.space.world.terrain

import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.space.BisquitSpace
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.resources.RegistryFileCodec
import net.minecraft.server.level.WorldGenRegion
import net.minecraft.world.level.LevelHeightAccessor
import net.minecraft.world.level.NoiseColumn
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.biome.BiomeManager
import net.minecraft.world.level.biome.BiomeSource
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.GenerationStep
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.RandomState
import net.minecraft.world.level.levelgen.blending.Blender
import java.util.concurrent.CompletableFuture

/**
 * The chunk generator of the Galacticraft-style bodies (`bisquitspace:surface_terrain`): the whole [Terrain] is built
 * in the noise step, so the surface and carver steps do nothing. Decoration comes from the biomes as usual.
 */
class SurfaceChunkGenerator(biomeSource: BiomeSource, val terrain: Holder<Terrain>) : ChunkGenerator(biomeSource) {
    @Volatile
    private var cached: Pair<RandomState, TerrainGenerator>? = null

    /** A generator for an explicit seed, taking biomes from this dimension's biome source. */
    fun terrainGenerator(seed: Long, sampler: Climate.Sampler) =
        TerrainGenerator(terrain.value(), seed) { x, z -> biomeSource.getNoiseBiome(x, 0, z, sampler) }

    private fun generator(state: RandomState): TerrainGenerator = cached?.takeIf { it.first === state }?.second
        ?: terrainGenerator(seed(state), state.sampler()).also { cached = state to it }

    /** Every dimension shares the world seed, so each body's terrain id is hashed in to keep bodies with equal parameters apart. */
    private fun seed(state: RandomState): Long {
        val body = terrain.unwrapKey().map { it.location().path }.orElse("inline")
        return state.getOrCreateRandomFactory(BisquitSpace.id("surface_terrain/$body")).at(0, 0, 0).nextLong()
    }

    override fun codec() = CODEC

    override fun fillFromNoise(blender: Blender, randomState: RandomState, structureManager: StructureManager, chunk: ChunkAccess): CompletableFuture<ChunkAccess> {
        val primer = generator(randomState).generate(chunk.pos.x, chunk.pos.z)
        val oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG)
        val worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG)
        val minY = chunk.minBuildHeight.coerceAtLeast(0)
        val maxY = chunk.maxBuildHeight.coerceAtMost(Primer.HEIGHT)
        for (y in minY until maxY) {
            val section = chunk.getSection(chunk.getSectionIndex(y))
            for (x in 0..15) for (z in 0..15) {
                val state = primer[x, y, z]
                if (state.isAir) continue
                section.setBlockState(x, y and 15, z, state, false)
                oceanFloor.update(x, y, z, state)
                worldSurface.update(x, y, z, state)
            }
        }
        return CompletableFuture.completedFuture(chunk)
    }

    override fun applyCarvers(region: WorldGenRegion, seed: Long, randomState: RandomState, biomeManager: BiomeManager, structureManager: StructureManager, chunk: ChunkAccess, step: GenerationStep.Carving) {}

    override fun buildSurface(region: WorldGenRegion, structureManager: StructureManager, randomState: RandomState, chunk: ChunkAccess) {}

    override fun spawnOriginalMobs(region: WorldGenRegion) {}

    override fun getGenDepth() = Primer.HEIGHT

    override fun getSeaLevel() = terrain.value().seaLevel

    override fun getMinY() = 0

    override fun getBaseHeight(x: Int, z: Int, type: Heightmap.Types, level: LevelHeightAccessor, randomState: RandomState): Int {
        val column = column(x, z, randomState)
        return (column.size - 1 downTo 0).firstOrNull { type.isOpaque().test(column[it]) }?.plus(1) ?: 0
    }

    override fun getBaseColumn(x: Int, z: Int, level: LevelHeightAccessor, randomState: RandomState) = NoiseColumn(0, column(x, z, randomState))

    private fun column(x: Int, z: Int, randomState: RandomState) =
        generator(randomState).generate(x shr 4, z shr 4, withCaves = false).let { primer -> Array(Primer.HEIGHT) { primer[x and 15, it, z and 15] } }

    override fun addDebugScreenInfo(info: MutableList<String>, randomState: RandomState, pos: BlockPos) {}

    companion object {
        val CODEC: MapCodec<SurfaceChunkGenerator> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                BiomeSource.CODEC.fieldOf("biome_source").forGetter(SurfaceChunkGenerator::getBiomeSource),
                RegistryFileCodec.create(SurfaceWorlds.TERRAIN, Terrain.CODEC).fieldOf("terrain").forGetter(SurfaceChunkGenerator::terrain),
            ).apply(i, ::SurfaceChunkGenerator)
        }
    }
}
