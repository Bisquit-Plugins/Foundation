package host.bisquit.foundation.world.engine

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.codec.RegistryCodecs
import net.minecraft.util.ExtraCodecs
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import java.util.Optional
import kotlin.jvm.optionals.getOrNull

/**
 * A World Engine planet: the full parameter set its terrain is built from. One JSON file per planet in
 * `data/<namespace>/foundation/world_engine/<planet>.json`, named by a dimension's
 * `{"type": "foundation:world_engine", "planet": "<namespace>:<planet>"}` generator.
 *
 * The world is a height field: every column takes the [biomes] entry whose `min..max` interval holds the
 * [biomeMap] noise there (the narrowest when several do, the first entry when none does), fills [stone]
 * up to that biome's [Noise] height, then [caves], [ravines] and [craters] cut it, the biome's
 * [Layer]s dress it top down, and [caverns] hollow it last.
 */
data class Planet(
    val stone: BlockState,
    /** Floor at y 0 and 1, thinning out up to y 5. */
    val bedrock: BlockState,
    val seaLevel: Int,
    /** Fills air up to [seaLevel] (water, lava, ice). Null for a dry planet. */
    val sea: BlockState?,
    val biomeMap: Noise,
    val biomes: List<PlanetBiome>,
    val caves: Carving?,
    val ravines: Carving?,
    val caverns: Caverns?,
    /** About one crater per this many columns where crater noise peaks. Null for none. */
    val craters: Int?,
) {
    companion object {
        val CODEC: Codec<Planet> = RecordCodecBuilder.create { i ->
            i.group(
                BlockState.CODEC.fieldOf("stone").forGetter(Planet::stone),
                BlockState.CODEC.optionalFieldOf("bedrock", Blocks.BEDROCK.defaultBlockState()).forGetter(Planet::bedrock),
                Codec.INT.optionalFieldOf("sea_level", 63).forGetter(Planet::seaLevel),
                BlockState.CODEC.optionalFieldOf("sea").forGetter { Optional.ofNullable(it.sea) },
                Noise.CODEC.fieldOf("biome_map").forGetter(Planet::biomeMap),
                ExtraCodecs.nonEmptyList(PlanetBiome.CODEC.listOf()).fieldOf("biomes").forGetter(Planet::biomes),
                Carving.CODEC.optionalFieldOf("caves").forGetter { Optional.ofNullable(it.caves) },
                Carving.CODEC.optionalFieldOf("ravines").forGetter { Optional.ofNullable(it.ravines) },
                Caverns.CODEC.optionalFieldOf("caverns").forGetter { Optional.ofNullable(it.caverns) },
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("craters").forGetter { Optional.ofNullable(it.craters) },
            ).apply(i) { stone, bedrock, seaLevel, sea, biomeMap, biomes, caves, ravines, caverns, craters ->
                Planet(stone, bedrock, seaLevel, sea.getOrNull(), biomeMap, biomes, caves.getOrNull(), ravines.getOrNull(), caverns.getOrNull(),
                    craters.getOrNull())
            }
        }

        /** A planet by id from the registry, or written inline. */
        val HOLDER_CODEC: Codec<Holder<Planet>> = RegistryCodecs.holder(WorldEngine.PLANETS, CODEC)
    }
}

/**
 * World Engine's octave noise: `height + amplitude * sum(persistence^i * noise(x * 2^i / scale))` over
 * [octaves]. Persistence above 1 is common and makes the finer octaves dominate.
 */
data class Noise(val height: Int, val persistence: Double, val octaves: Int, val scale: Double, val amplitude: Double) {
    companion object {
        val CODEC: Codec<Noise> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.INT.optionalFieldOf("height", 0).forGetter(Noise::height),
                Codec.DOUBLE.fieldOf("persistence").forGetter(Noise::persistence),
                Codec.intRange(0, 16).fieldOf("octaves").forGetter(Noise::octaves),
                Codec.DOUBLE.fieldOf("scale").forGetter(Noise::scale),
                Codec.DOUBLE.fieldOf("amplitude").forGetter(Noise::amplitude),
            ).apply(i, ::Noise)
        }
    }
}

/**
 * One interval of the biome map. Several entries may name the same [biome]. Near a border the terrain
 * parameters are averaged over a disc of [blendRadius] blocks before sampling, so biomes meet smoothly.
 */
data class PlanetBiome(
    val biome: Holder<Biome>,
    val min: Double,
    val max: Double,
    val terrain: Noise,
    val blendRadius: Int,
    val layers: List<Layer>,
) {
    val width get() = max - min

    companion object {
        val CODEC: Codec<PlanetBiome> = RecordCodecBuilder.create<PlanetBiome> { i ->
            i.group(
                Biome.CODEC.fieldOf("biome").forGetter(PlanetBiome::biome),
                Codec.DOUBLE.fieldOf("min").forGetter(PlanetBiome::min),
                Codec.DOUBLE.fieldOf("max").forGetter(PlanetBiome::max),
                Noise.CODEC.fieldOf("terrain").forGetter(PlanetBiome::terrain),
                Codec.intRange(0, 256).fieldOf("blend_radius").forGetter(PlanetBiome::blendRadius),
                Layer.CODEC.listOf().optionalFieldOf("layers", emptyList()).forGetter(PlanetBiome::layers),
            ).apply(i, ::PlanetBiome)
        }.validate { if (it.min <= it.max) DataResult.success(it) else DataResult.error { "Biome interval min ${it.min} is above max ${it.max}" } }
    }
}

/**
 * Sets [block] from [top] down to [bottom], only over [replace] when given. Layers run in order, so a later
 * layer can replace an earlier one. With [underLiquid] false, liquid right above [top] stops this and every
 * following layer of the column.
 */
data class Layer(val block: BlockState, val replace: Block?, val top: Bound, val bottom: Bound, val underLiquid: Boolean) {
    companion object {
        val CODEC: Codec<Layer> = RecordCodecBuilder.create { i ->
            i.group(
                BlockState.CODEC.fieldOf("block").forGetter(Layer::block),
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("replace").forGetter { Optional.ofNullable(it.replace) },
                Bound.CODEC.fieldOf("top").forGetter(Layer::top),
                Bound.CODEC.fieldOf("bottom").forGetter(Layer::bottom),
                Codec.BOOL.optionalFieldOf("under_liquid", true).forGetter(Layer::underLiquid),
            ).apply(i) { block, replace, top, bottom, underLiquid -> Layer(block, replace.getOrNull(), top, bottom, underLiquid) }
        }
    }
}

/**
 * A layer edge: `{"surface": -4}` is 4 below the column's highest solid block, `{"y": 0}` is absolute.
 * `jitter` moves it by a random 0..jitter per column, upward when positive and downward when negative.
 */
data class Bound(val fromSurface: Boolean, val offset: Int, val jitter: Int) {
    companion object {
        val CODEC: Codec<Bound> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.mapEither(Codec.INT.fieldOf("surface"), Codec.INT.fieldOf("y"))
                    .forGetter { if (it.fromSurface) Either.left(it.offset) else Either.right(it.offset) },
                Codec.INT.optionalFieldOf("jitter", 0).forGetter(Bound::jitter),
            ).apply(i) { anchor, jitter -> anchor.map({ Bound(true, it, jitter) }, { Bound(false, it, jitter) }) }
        }
    }
}

/**
 * Caves or ravines carved through [replace] and filled with [fill]. At or below [lavaLevel] they become [lava] when set.
 * Tunnels start up to [range] chunks away. [frequency] and [maxY] shape caves only; ravines are fixed at one
 * per 50 chunks between y 20 and 67, as in World Engine.
 */
data class Carving(
    val replace: List<Block>, val lava: BlockState?, val lavaLevel: Int, val range: Int, val frequency: Int, val maxY: Int,
    val fill: BlockState = Blocks.AIR.defaultBlockState(), val ignoreLiquid: Boolean = false,
    val minY: Int = 1,
) {
    companion object {
        val CODEC: Codec<Carving> = RecordCodecBuilder.create { i ->
            i.group(
                BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("replace").forGetter(Carving::replace),
                BlockState.CODEC.optionalFieldOf("lava").forGetter { Optional.ofNullable(it.lava) },
                Codec.INT.optionalFieldOf("lava_level", 12).forGetter(Carving::lavaLevel),
                Codec.intRange(1, 64).optionalFieldOf("range", 8).forGetter(Carving::range),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("frequency", 15).forGetter(Carving::frequency),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("max_y", 120).forGetter(Carving::maxY),
                BlockState.CODEC.optionalFieldOf("fill", Blocks.AIR.defaultBlockState()).forGetter(Carving::fill),
                Codec.BOOL.optionalFieldOf("ignore_liquid", false).forGetter(Carving::ignoreLiquid),
                Codec.intRange(1, 255).optionalFieldOf("min_y", 1).forGetter(Carving::minY),
            ).apply(i) { replace, lava, lavaLevel, range, frequency, maxY, fill, ignoreLiquid, minY ->
                Carving(replace, lava.getOrNull(), lavaLevel, range, frequency, maxY, fill, ignoreLiquid, minY)
            }
        }
    }
}

/**
 * Large flat caverns (Galacticraft's Mars caverns): an ellipsoid of [radius] by [height] centred at [y],
 * one per [rarity] chunks, hollowed out of [replace] after the surface layers are placed.
 */
data class Caverns(val replace: List<Block>, val rarity: Int, val y: Int, val radius: Double, val height: Double) {
    companion object {
        val CODEC: Codec<Caverns> = RecordCodecBuilder.create { i ->
            i.group(
                BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("replace").forGetter(Caverns::replace),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("rarity", 100).forGetter(Caverns::rarity),
                Codec.INT.optionalFieldOf("y", 25).forGetter(Caverns::y),
                Codec.doubleRange(1.0, 64.0).optionalFieldOf("radius", 40.0).forGetter(Caverns::radius),
                Codec.doubleRange(1.0, 64.0).optionalFieldOf("height", 8.0).forGetter(Caverns::height),
            ).apply(i, ::Caverns)
        }
    }
}
