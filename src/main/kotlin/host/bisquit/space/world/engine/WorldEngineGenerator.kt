package host.bisquit.space.world.engine

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.server.level.WorldGenRegion
import net.minecraft.world.level.LevelHeightAccessor
import net.minecraft.world.level.NoiseColumn
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.biome.BiomeManager
import net.minecraft.world.level.biome.BiomeSource
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState
import net.minecraft.world.level.levelgen.GenerationStep
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.RandomState
import net.minecraft.world.level.levelgen.blending.Blender
import net.minecraft.world.level.levelgen.structure.StructureSet
import java.util.concurrent.CompletableFuture

/**
 * The `bisquitspace:world_engine` chunk generator: a [Planet]'s height-field terrain, decorated afterwards by
 * the features of its biomes like any other world.
 */
class WorldEngineGenerator private constructor(val planet: Holder<Planet>, private val biomes: PlanetBiomeSource) : ChunkGenerator(biomes) {
    constructor(planet: Holder<Planet>) : this(planet, PlanetBiomeSource(planet))

    private val terrain get() = biomes.terrain

    override fun codec() = CODEC

    override fun createState(structureSets: HolderLookup<StructureSet>, randomState: RandomState, seed: Long): ChunkGeneratorStructureState {
        biomes.terrain = PlanetTerrain(planet.value(), seed)
        return super.createState(structureSets, randomState, seed)
    }

    override fun fillFromNoise(blender: Blender, randomState: RandomState, structures: StructureManager, chunk: ChunkAccess): CompletableFuture<ChunkAccess> {
        val primer = terrain.generate(chunk.pos.x, chunk.pos.z)
        val oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG)
        val surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG)
        val minY = maxOf(chunk.minBuildHeight, 0)
        val maxY = minOf(chunk.maxBuildHeight, Primer.HEIGHT)
        for (y in minY until maxY) {
            val section = chunk.getSection(chunk.getSectionIndex(y))
            section.acquire()
            for (x in 0 until 16) for (z in 0 until 16) {
                val state = primer[x, y, z]
                if (state.isAir) continue
                section.setBlockState(x, y and 15, z, state, false)
                oceanFloor.update(x, y, z, state)
                surface.update(x, y, z, state)
            }
            section.release()
        }
        return CompletableFuture.completedFuture(chunk)
    }

    override fun getBaseHeight(x: Int, z: Int, type: Heightmap.Types, level: LevelHeightAccessor, randomState: RandomState): Int {
        val ground = terrain.heightAt(x, z)
        val sea = planet.value().sea
        val top = if (sea != null && type.isOpaque().test(sea)) maxOf(ground, planet.value().seaLevel) else ground
        return top + 1
    }

    override fun getBaseColumn(x: Int, z: Int, level: LevelHeightAccessor, randomState: RandomState): NoiseColumn {
        val planet = planet.value()
        val ground = terrain.heightAt(x, z)
        return NoiseColumn(level.minBuildHeight, Array(level.height) { i ->
            val y = level.minBuildHeight + i
            when {
                y == 0 -> planet.bedrock
                y in 1..ground -> planet.stone
                planet.sea != null && y in 1..planet.seaLevel -> planet.sea
                else -> Blocks.AIR.defaultBlockState()
            }
        })
    }

    override fun applyCarvers(region: WorldGenRegion, seed: Long, randomState: RandomState, biomeManager: BiomeManager, structures: StructureManager, chunk: ChunkAccess, step: GenerationStep.Carving) {}

    override fun buildSurface(region: WorldGenRegion, structures: StructureManager, randomState: RandomState, chunk: ChunkAccess) {}

    override fun spawnOriginalMobs(region: WorldGenRegion) {}

    override fun addDebugScreenInfo(info: MutableList<String>, randomState: RandomState, pos: BlockPos) {}

    override fun getGenDepth() = Primer.HEIGHT

    override fun getSeaLevel() = planet.value().seaLevel

    override fun getMinY() = 0

    companion object {
        val CODEC: MapCodec<WorldEngineGenerator> = Planet.HOLDER_CODEC.fieldOf("planet").xmap(::WorldEngineGenerator, WorldEngineGenerator::planet)
    }
}

/**
 * Biomes of a [Planet], read off its biome map. The world seed reaches it through [WorldEngineGenerator],
 * which replaces [terrain] once the level is created; on its own it lays biomes out for seed 0.
 */
class PlanetBiomeSource(val planet: Holder<Planet>) : BiomeSource() {
    @Volatile
    var terrain: PlanetTerrain = PlanetTerrain(planet.value(), 0)

    override fun codec() = CODEC

    override fun collectPossibleBiomes() = planet.value().biomes.stream().map(PlanetBiome::biome).distinct()

    override fun getNoiseBiome(x: Int, y: Int, z: Int, sampler: Climate.Sampler): Holder<Biome> =
        terrain.biomeAt((x shl 2) + 2, (z shl 2) + 2).biome

    companion object {
        val CODEC: MapCodec<PlanetBiomeSource> = Planet.HOLDER_CODEC.fieldOf("planet").xmap(::PlanetBiomeSource, PlanetBiomeSource::planet)
    }
}
