package host.bisquit.foundation.world.asteroids

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.world.terrain.GridCache
import host.bisquit.foundation.world.terrain.fillChunkAsync
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.server.level.WorldGenRegion
import net.minecraft.world.level.LevelHeightAccessor
import net.minecraft.world.level.levelgen.NoiseColumn
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.biome.BiomeManager
import net.minecraft.world.level.biome.FixedBiomeSource
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.RandomState
import net.minecraft.world.level.levelgen.blending.Blender
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext
import net.minecraft.world.level.levelgen.structure.StructureSet
import java.util.concurrent.CompletableFuture

/**
 * Complete asteroids use world-coordinate skew samples and their own random stream before clipping.
 * Population is evaluated against its asteroid, so overlapping hollows cannot change each other's random draws.
 * Structures and saved visited/mined flags are outside this generator.
 *
 * Algorithm and float noise derived from Galacticraft, Copyright (c) 2023 Team Galacticraft, MIT.
 */
class AsteroidFieldGenerator(val field: Holder<AsteroidField>) : ChunkGenerator(FixedBiomeSource(field.value().biome)) {
    /** The terrain for the world seed, with the chunks its height queries were answered from. */
    private class Seeded(val terrain: AsteroidTerrain) {
        val columns = GridCache(3) { x, z -> terrain.generate(x, z) }
    }

    @Volatile
    private var seeded = Seeded(AsteroidTerrain(field.value(), 0))

    private fun volume(x: Int, z: Int) = seeded.columns[x, z]

    override fun codec() = CODEC

    override fun createState(structureSets: HolderLookup<StructureSet>, randomState: RandomState, seed: Long): ChunkGeneratorStructureState {
        seeded = Seeded(AsteroidTerrain(field.value(), seed))
        return super.createState(structureSets, randomState, seed)
    }

    override fun buildTerrain(chunk: ChunkAccess, blender: Blender, randomState: RandomState, structures: StructureManager, biomeManager: BiomeManager,
        carverBiomeRegion: WorldGenRegion?, possibleBiomes: Set<Holder<Biome>>): CompletableFuture<ChunkAccess> =
        fillChunkAsync(chunk) {
            val volume = seeded.terrain.generate(chunk.pos.x, chunk.pos.z)
            for (y in maxOf(chunk.minY, 0)..minOf(chunk.maxY, 255)) {
                val section = chunk.getSection(chunk.getSectionIndex(y))
                for (x in 0 until 16) for (z in 0 until 16) section.setBlockState(x, y and 15, z, volume[volume.minX + x, y, volume.minZ + z], false)
            }
        }

    override fun getBaseColumn(x: Int, z: Int, level: LevelHeightAccessor, randomState: RandomState): NoiseColumn {
        val volume = volume(x shr 4, z shr 4)
        return NoiseColumn(level.minY, Array(level.height) { volume[x, level.minY + it, z] })
    }

    override fun getBaseHeight(x: Int, z: Int, type: Heightmap.Types, level: LevelHeightAccessor, randomState: RandomState): Int {
        val volume = volume(x shr 4, z shr 4)
        return (minOf(level.maxY, 255) downTo maxOf(level.minY, 0))
            .firstOrNull { type.isOpaque().test(volume[x, it, z]) }?.plus(1) ?: level.minY
    }

    override fun spawnOriginalMobs(region: WorldGenRegion) {}
    override fun addDebugScreenInfo(info: MutableList<String>, randomState: RandomState, pos: BlockPos, samplerContext: SamplerContext) {}
    override fun getGenDepth() = 256
    override fun getSeaLevel() = 0
    override fun getMinY() = 0

    companion object {
        val CODEC: MapCodec<AsteroidFieldGenerator> = AsteroidField.HOLDER_CODEC.fieldOf("field").xmap(::AsteroidFieldGenerator, AsteroidFieldGenerator::field)
    }
}
