package host.bisquit.foundation.world.terrain

import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.resources.RegistryFileCodec
import net.minecraft.server.level.WorldGenRegion
import net.minecraft.world.level.LevelHeightAccessor
import net.minecraft.world.level.NoiseColumn
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.biome.BiomeManager
import net.minecraft.world.level.biome.BiomeSource
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState
import net.minecraft.world.level.levelgen.GenerationStep
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.RandomState
import net.minecraft.world.level.levelgen.blending.Blender
import net.minecraft.world.level.levelgen.structure.StructureSet
import java.util.EnumSet
import java.util.concurrent.CompletableFuture

/**
 * The chunk generator of the Galacticraft-style bodies (`foundation:surface_terrain`): the whole [Terrain] is built
 * in the noise step, so the surface and carver steps do nothing. Decoration comes from the biomes as usual.
 */
class SurfaceChunkGenerator(biomeSource: BiomeSource, val terrain: Holder<Terrain>) : ChunkGenerator(biomeSource) {
    @Volatile
    private var cached: Pair<RandomState, TerrainGenerator>? = null

    @Volatile
    private var worldSeed = 0L

    private data class ColumnChunk(val generator: TerrainGenerator, val x: Int, val z: Int, val primer: Primer)
    @Volatile
    private var columnChunk: ColumnChunk? = null

    override fun createState(structureSets: HolderLookup<StructureSet>, randomState: RandomState, seed: Long): ChunkGeneratorStructureState {
        worldSeed = seed
        cached = null
        return super.createState(structureSets, randomState, seed)
    }

    /** A generator for an explicit seed, taking biomes from this dimension's biome source. */
    fun terrainGenerator(seed: Long, sampler: Climate.Sampler): TerrainGenerator {
        val source = biomeSource
        return if (source is ZoomedBiomeSource) {
            TerrainGenerator(terrain.value(), seed, { x, z -> source.biomeAtBlock(seed, x, z) }) { x, z -> source.biomeAt(seed, x, z) }
        } else {
            TerrainGenerator(terrain.value(), seed) { x, z -> source.getNoiseBiome(x, 0, z, sampler) }
        }
    }

    private fun generator(state: RandomState): TerrainGenerator = cached?.takeIf { it.first === state }?.second
        ?: terrainGenerator(worldSeed, state.sampler()).also { cached = state to it }

    override fun codec() = CODEC

    override fun fillFromNoise(blender: Blender, randomState: RandomState, structureManager: StructureManager,
        chunk: ChunkAccess): CompletableFuture<ChunkAccess> {
        val primer = generator(randomState).generate(chunk.pos.x, chunk.pos.z)
        val minY = chunk.minBuildHeight.coerceAtLeast(0)
        val maxY = chunk.maxBuildHeight.coerceAtMost(Primer.HEIGHT)
        for (y in minY until maxY) {
            val section = chunk.getSection(chunk.getSectionIndex(y))
            for (x in 0..15) for (z in 0..15) {
                val state = primer[x, y, z]
                if (state.isAir) continue
                section.setBlockState(x, y and 15, z, state, false)
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG))
        return CompletableFuture.completedFuture(chunk)
    }

    override fun applyCarvers(region: WorldGenRegion, seed: Long, randomState: RandomState, biomeManager: BiomeManager, structureManager: StructureManager,
        chunk: ChunkAccess, step: GenerationStep.Carving) {}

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

    private fun column(x: Int, z: Int, randomState: RandomState): Array<BlockState> {
        val generator = generator(randomState)
        val cx = x shr 4
        val cz = z shr 4
        val cached = columnChunk?.takeIf { it.generator === generator && it.x == cx && it.z == cz }
            ?: ColumnChunk(generator, cx, cz, generator.generate(cx, cz, withCaves = false)).also { columnChunk = it }
        return Array(Primer.HEIGHT) { cached.primer[x and 15, it, z and 15] }
    }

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
