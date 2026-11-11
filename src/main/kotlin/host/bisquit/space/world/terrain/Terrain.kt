package host.bisquit.space.world.terrain

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import java.util.Optional
import kotlin.jvm.optionals.getOrNull

/**
 * How one body's surface is generated: a datapack entry in `data/<namespace>/bisquitspace/surface_terrain/<body>.json`,
 * named by the `bisquitspace:surface_terrain` chunk generator of the body's dimension. [TerrainGenerator] turns it into blocks.
 */
data class Terrain(
    val shape: TerrainShape,
    /** Palettes of the biomes the dimension's biome source returns. The first stands in for any biome not listed. */
    val biomes: List<TerrainBiome>,
    val seaLevel: Int,
    /** Fills the air below [seaLevel] once the terrain is shaped, like Titan's methane seas. */
    val seaFluid: BlockState?,
    val surface: Surface,
    val craters: Craters?,
    val caves: List<Caves>,
    val layers: List<SurfaceLayer>,
    /** Laid at y 5 and scattered through y 6 to 8, just above the bedrock, like the packed ice under the icy moons. */
    val iceLayer: BlockState?,
) {
    fun palette(biome: Holder<Biome>) = biomes.firstOrNull { biome.`is`(it.biome) } ?: biomes.first()

    companion object {
        val CODEC: Codec<Terrain> = RecordCodecBuilder.create { i ->
            i.group(
                TerrainShape.CODEC.fieldOf("shape").forGetter(Terrain::shape),
                TerrainBiome.CODEC.listOf().fieldOf("biomes").forGetter(Terrain::biomes),
                Codec.INT.optionalFieldOf("sea_level", 63).forGetter(Terrain::seaLevel),
                BLOCK_STATE.nullable("sea_fluid", Terrain::seaFluid),
                Surface.CODEC.optionalFieldOf("surface", Surface()).forGetter(Terrain::surface),
                Craters.CODEC.nullable("craters", Terrain::craters),
                Caves.CODEC.listOf().optionalFieldOf("caves", listOf()).forGetter(Terrain::caves),
                SurfaceLayer.CODEC.listOf().optionalFieldOf("layers", listOf()).forGetter(Terrain::layers),
                BLOCK_STATE.nullable("ice_layer", Terrain::iceLayer),
            ).apply(i) { shape, biomes, seaLevel, seaFluid, surface, craters, caves, layers, iceLayer ->
                Terrain(shape, biomes, seaLevel, seaFluid.getOrNull(), surface, craters.getOrNull(), caves, layers, iceLayer.getOrNull())
            }
        }
    }
}

/**
 * The blocks of one biome. [baseHeight] and [heightVariation] are the 1.12 biome's values, which the shapes blend
 * into the terrain height. [deep] replaces the first block of a surface lying below [Surface.fillerMinY].
 */
data class TerrainBiome(
    val biome: ResourceKey<Biome>,
    val top: BlockState,
    val filler: BlockState,
    val stone: BlockState,
    val deep: BlockState?,
    val baseHeight: Float,
    val heightVariation: Float,
) {
    companion object {
        val CODEC: Codec<TerrainBiome> = RecordCodecBuilder.create { i ->
            i.group(
                ResourceKey.codec(Registries.BIOME).fieldOf("biome").forGetter(TerrainBiome::biome),
                BLOCK_STATE.fieldOf("top").forGetter(TerrainBiome::top),
                BLOCK_STATE.fieldOf("filler").forGetter(TerrainBiome::filler),
                BLOCK_STATE.fieldOf("stone").forGetter(TerrainBiome::stone),
                BLOCK_STATE.nullable("deep", TerrainBiome::deep),
                Codec.FLOAT.optionalFieldOf("base_height", 0f).forGetter(TerrainBiome::baseHeight),
                Codec.FLOAT.optionalFieldOf("height_variation", 0f).forGetter(TerrainBiome::heightVariation),
            ).apply(i) { biome, top, filler, stone, deep, baseHeight, heightVariation ->
                TerrainBiome(biome, top, filler, stone, deep.getOrNull(), baseHeight, heightVariation)
            }
        }
    }
}

/**
 * The top block and roughly [depth] filler blocks laid over the first stone below air in each column. A surface
 * below [topMinY] gets filler instead of the top block, and one below [fillerMinY] keeps its stone.
 * With [seaRelativeDepth], the filler cutoff is sea level minus seven minus that column's depth.
 */
data class Surface(val depth: Double = 3.0, val topMinY: Int = 0, val fillerMinY: Int = 0, val seaRelativeDepth: Boolean = false) {
    companion object {
        val CODEC: Codec<Surface> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.DOUBLE.optionalFieldOf("depth", 3.0).forGetter(Surface::depth),
                Codec.INT.optionalFieldOf("top_min_y", 0).forGetter(Surface::topMinY),
                Codec.INT.optionalFieldOf("filler_min_y", 0).forGetter(Surface::fillerMinY),
                Codec.BOOL.optionalFieldOf("sea_relative_depth", false).forGetter(Surface::seaRelativeDepth),
            ).apply(i, ::Surface)
        }
    }
}

/**
 * Galacticraft's bowl craters, below y 128. A column starts one with a chance of about noise / [probability]; the
 * radius comes from the old size table plus [sizeBonus]. [floor] scatters a block on the crater floor, one carved
 * column in [CraterFloor.chance].
 */
data class Craters(val probability: Int, val sizeBonus: Int, val floor: CraterFloor?) {
    companion object {
        val CODEC: Codec<Craters> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("probability").forGetter(Craters::probability),
                Codec.INT.optionalFieldOf("size_bonus", 15).forGetter(Craters::sizeBonus),
                CraterFloor.CODEC.nullable("floor", Craters::floor),
            ).apply(i) { probability, sizeBonus, floor -> Craters(probability, sizeBonus, floor.getOrNull()) }
        }
    }
}

data class CraterFloor(val state: BlockState, val chance: Int) {
    companion object {
        val CODEC: Codec<CraterFloor> = RecordCodecBuilder.create { i ->
            i.group(
                BLOCK_STATE.fieldOf("block").forGetter(CraterFloor::state),
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("chance").forGetter(CraterFloor::chance),
            ).apply(i, ::CraterFloor)
        }
    }
}

/**
 * One 1.12 cave system. A chunk starts caves with a one in [rarity] chance. Tunnels remove [carve] blocks, and
 * [surface] blocks only one time in 25 so the ground is not riddled with holes. Below [lavaBelow] they fill with
 * its block instead of air. A [tube] system makes thin tunnels of fluid lined with a shell where they meet air.
 */
data class Caves(val rarity: Int, val carve: Set<Block>, val surface: Set<Block>, val lavaBelow: FluidFill?, val tube: Tube?) {
    data class FluidFill(val y: Int, val state: BlockState)

    data class Tube(val fluid: BlockState, val shell: BlockState)

    companion object {
        private val FLUID_FILL: Codec<FluidFill> = RecordCodecBuilder.create { i ->
            i.group(Codec.INT.fieldOf("y").forGetter(FluidFill::y), BLOCK_STATE.fieldOf("block").forGetter(FluidFill::state))
                .apply(i, ::FluidFill)
        }
        private val TUBE: Codec<Tube> = RecordCodecBuilder.create { i ->
            i.group(BLOCK_STATE.fieldOf("fluid").forGetter(Tube::fluid), BLOCK_STATE.fieldOf("shell").forGetter(Tube::shell))
                .apply(i, ::Tube)
        }

        val CODEC: Codec<Caves> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.intRange(1, Int.MAX_VALUE).optionalFieldOf("rarity", 15).forGetter(Caves::rarity),
                BLOCKS.fieldOf("carve").forGetter(Caves::carve),
                BLOCKS.optionalFieldOf("surface", setOf()).forGetter(Caves::surface),
                FLUID_FILL.nullable("lava_below", Caves::lavaBelow),
                TUBE.nullable("tube", Caves::tube),
            ).apply(i) { rarity, carve, surface, lavaBelow, tube -> Caves(rarity, carve, surface, lavaBelow.getOrNull(), tube.getOrNull()) }
        }
    }
}

/**
 * A block laid in the air above any [on] block that lies below [below] or above [above], each limit moved by up to
 * [jitter] blocks per column, like Ganymede's frost in its lowlands and on its peaks.
 */
data class SurfaceLayer(val state: BlockState, val on: Set<Block>, val below: Int?, val above: Int?, val jitter: Int) {
    companion object {
        val CODEC: Codec<SurfaceLayer> = RecordCodecBuilder.create { i ->
            i.group(
                BLOCK_STATE.fieldOf("block").forGetter(SurfaceLayer::state),
                BLOCKS.fieldOf("on").forGetter(SurfaceLayer::on),
                Codec.INT.nullable("below", SurfaceLayer::below),
                Codec.INT.nullable("above", SurfaceLayer::above),
                Codec.intRange(1, 256).optionalFieldOf("jitter", 1).forGetter(SurfaceLayer::jitter),
            ).apply(i) { state, on, below, above, jitter -> SurfaceLayer(state, on, below.getOrNull(), above.getOrNull(), jitter) }
        }
    }
}

/** A block by id, standing for its default state. */
val BLOCK_STATE: Codec<BlockState> = BuiltInRegistries.BLOCK.byNameCodec().xmap(Block::defaultBlockState, BlockState::getBlock)

private val BLOCKS: Codec<Set<Block>> = BuiltInRegistries.BLOCK.byNameCodec().listOf().xmap({ it.toSet() }, { it.toList() })

private fun <O, A : Any> Codec<A>.nullable(name: String, getter: (O) -> A?): RecordCodecBuilder<O, Optional<A>> =
    optionalFieldOf(name).forGetter { Optional.ofNullable(getter(it)) }
