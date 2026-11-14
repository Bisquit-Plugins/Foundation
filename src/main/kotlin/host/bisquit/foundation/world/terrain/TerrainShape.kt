package host.bisquit.foundation.world.terrain

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.util.Mth
import net.minecraft.util.StringRepresentable
import java.util.Random
import kotlin.math.abs
import kotlin.math.sqrt

/** One chunk being shaped: its position, and the palette of the biome at any quart (4 by 4 column) position. */
class ChunkContext(val x: Int, val z: Int, blockBiomeAt: ((Int, Int) -> TerrainBiome)? = null, val biomeAt: (Int, Int) -> TerrainBiome) {
    private val columns = Array(256) {
        blockBiomeAt?.invoke(x * 16 + it / 16, z * 16 + it % 16)
            ?: biomeAt(x * 4 + it / 16 / 4, z * 4 + it % 16 / 4)
    }

    fun column(localX: Int, localZ: Int) = columns[localX * 16 + localZ]

    fun blockX(localX: Int) = (x * 16 + localX).toDouble()

    fun blockZ(localZ: Int) = (z * 16 + localZ).toDouble()
}

/** Fills a chunk's solid ground with each column's stone. Made once per world seed by [TerrainShape.filler]. */
fun interface ShapeFiller {
    fun fill(chunk: ChunkContext, primer: Primer)
}

/** The height or density function of a body: which decides where ground is. */
sealed interface TerrainShape {
    val type: Type

    fun filler(seed: Long): ShapeFiller

    enum class Type(private val id: String, val codec: () -> MapCodec<out TerrainShape>) : StringRepresentable {
        HILLS("hills", { Hills.CODEC }),
        GALACTICRAFT("galacticraft", { Galacticraft.CODEC }),
        DENSITY("density", { Density.CODEC });

        override fun getSerializedName() = id
    }

    companion object {
        val CODEC: Codec<TerrainShape> = StringRepresentable.fromEnum { Type.entries.toTypedArray() }
            .dispatch("type", { it.type }, { it.codec() })
    }
}

/** A noise sampled at [frequency] and scaled to [amplitude] blocks. */
data class Wave(val frequency: Double, val amplitude: Double) {
    companion object {
        val CODEC: Codec<Wave> = RecordCodecBuilder.create { i ->
            i.group(Codec.DOUBLE.fieldOf("frequency").forGetter(Wave::frequency), Codec.DOUBLE.fieldOf("amplitude").forGetter(Wave::amplitude))
                .apply(i, ::Wave)
        }
    }
}

/**
 * The Moon's ChunkProviderMoon: [low] and [high] hills, blended by a third noise as (noise + [mixOffset]) * [mixScale].
 * The Moon samples that noise at frequency 0, so a world is all low hills, all high hills or one fixed blend of both.
 */
data class Hills(val midHeight: Int, val low: Wave, val high: Wave, val mixFrequency: Double, val mixOffset: Double, val mixScale: Double) : TerrainShape {
    override val type get() = TerrainShape.Type.HILLS

    override fun filler(seed: Long): ShapeFiller {
        val random = Random(seed)
        val lowNoise = GradientNoise(random.nextLong(), 4)
        val highNoise = GradientNoise(random.nextLong(), 4)
        val mixNoise = GradientNoise(random.nextLong(), 1)
        val fixedMix = if (mixFrequency == 0.0) (mixNoise.sample(0.0, 0.0, 0.0) + mixOffset) * mixScale else null
        return ShapeFiller { chunk, primer ->
            for (x in 0..15) for (z in 0..15) {
                val bx = chunk.blockX(x)
                val bz = chunk.blockZ(z)
                val mix = fixedMix ?: ((mixNoise.sample(bx, bz, mixFrequency) + mixOffset) * mixScale)
                val height = when {
                    mix < 0 -> lowNoise.sample(bx, bz, low.frequency) * low.amplitude
                    mix > 1 -> highNoise.sample(bx, bz, high.frequency) * high.amplitude
                    else -> lerp(lowNoise.sample(bx, bz, low.frequency) * low.amplitude, highNoise.sample(bx, bz, high.frequency) * high.amplitude, mix)
                }
                primer.fill(x, z, midHeight + height, chunk.column(x, z).stone)
            }
        }
    }

    companion object {
        val CODEC: MapCodec<Hills> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                Codec.INT.fieldOf("mid_height").forGetter(Hills::midHeight),
                Wave.CODEC.fieldOf("low").forGetter(Hills::low),
                Wave.CODEC.fieldOf("high").forGetter(Hills::high),
                Codec.DOUBLE.fieldOf("mix_frequency").forGetter(Hills::mixFrequency),
                Codec.DOUBLE.fieldOf("mix_offset").forGetter(Hills::mixOffset),
                Codec.DOUBLE.fieldOf("mix_scale").forGetter(Hills::mixScale),
            ).apply(i, ::Hills)
        }
    }
}

/**
 * Galacticraft's planet height field (ChunkProviderSpace, as AsmodeusCore's ChunkProviderSpaceLakes ran it): base
 * terrain scaled by [height], small hills by [smallFeatures], ridged mountains by [mountains] and valleys by [valleys],
 * switched between by three slow filter noises, around [midHeight] plus the biome's base height.
 */
data class Galacticraft(val midHeight: Int, val height: Double, val smallFeatures: Double, val mountains: Double, val valleys: Double) : TerrainShape {
    override val type get() = TerrainShape.Type.GALACTICRAFT

    override fun filler(seed: Long): ShapeFiller {
        val random = lakesGradientRandom(seed)
        val base = FloatGradientNoise(random.nextLong(), 4)
        val small = FloatGradientNoise(random.nextLong(), 4)
        val mountain = FloatGradientNoise(random.nextLong(), 4)
        val valley = FloatGradientNoise(random.nextLong(), 2)
        val featureFilter = FloatGradientNoise(random.nextLong(), 1)
        val largeFilter = FloatGradientNoise(random.nextLong(), 1)
        val smallFilter = FloatGradientNoise(random.nextLong(), 1)
        return ShapeFiller { chunk, primer ->
            for (x in 0..15) for (z in 0..15) {
                val bx = chunk.blockX(x)
                val bz = chunk.blockZ(z)
                val biome = chunk.column(x, z)
                val baseHeight = base.sample(bx, bz, 0.015) * height + biome.baseHeight
                val smallHill = small.sample(bx, bz, 0.01) * smallFeatures
                val ridge = abs(mountain.sample(bx, bz, 0.01)).toDouble()
                val dip = abs(valley.sample(bx, bz, 0.01)).toDouble()
                val mountainHeight = lerp(smallHill, ridge * mountains, fade((ridge * 2).coerceIn(0.0, 1.0)))
                val valleyHeight = lerp(smallHill, dip * valleys - valleys + 9, fade(((dip + 2) * 4).coerceIn(0.0, 1.0)))
                var offset = lerp(valleyHeight, mountainHeight, fade(largeFilter.sample(bx, bz, 0.001).toDouble() * 8))
                offset = lerp(smallHill, offset, smallFilter.sample(bx, bz, 0.005).toDouble() * 8 - 0.5)
                offset = lerp(baseHeight, offset, featureFilter.sample(bx, bz, 0.01).toDouble() * 4)
                primer.fill(x, z, midHeight + offset, biome.stone)
            }
        }
    }

    companion object {
        val CODEC: MapCodec<Galacticraft> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                Codec.INT.fieldOf("mid_height").forGetter(Galacticraft::midHeight),
                Codec.DOUBLE.fieldOf("height").forGetter(Galacticraft::height),
                Codec.DOUBLE.fieldOf("small_features").forGetter(Galacticraft::smallFeatures),
                Codec.DOUBLE.fieldOf("mountains").forGetter(Galacticraft::mountains),
                Codec.DOUBLE.fieldOf("valleys").forGetter(Galacticraft::valleys),
            ).apply(i, ::Galacticraft)
        }
    }
}

/**
 * The density terrain used on Venus and Titan: 3D octave noise on a 4 by 8 by 4 grid minus a falloff
 * around a height blended from the biomes' base height and variation. [depthScale] and [depthDivisor] shape the 2D
 * depth noise, [variationScale] multiplies the variation. With [blendLimits] the two limit noises are blended by the
 * main noise as vanilla did; without it only one limit noise is used, as on Venus. Ground is where the density exceeds
 * a 2D gradient noise times [floorNoise].
 */
data class Density(
    val depthScale: Double,
    val depthDivisor: Double,
    val variationScale: Double,
    val blendLimits: Boolean,
    val floorNoise: Double,
) : TerrainShape {
    override val type get() = TerrainShape.Type.DENSITY

    override fun filler(seed: Long): ShapeFiller {
        val random = Random(seed)
        val depth: LegacyDensityNoise
        val minLimit: LegacyDensityNoise
        val maxLimit: LegacyDensityNoise
        val main: LegacyDensityNoise
        if (blendLimits) {
            LegacyDensityNoise.skip(random, 14)
            depth = LegacyDensityNoise(random, 16)
            random.nextLong()
            LegacyDensityNoise.skip(random, 8)
            minLimit = LegacyDensityNoise(random, 16)
            maxLimit = LegacyDensityNoise(random, 16)
            main = LegacyDensityNoise(random, 8)
            LegacyDensityNoise.skip(random, 4)
        } else {
            minLimit = LegacyDensityNoise(random, 16)
            maxLimit = LegacyDensityNoise(random, 16)
            main = LegacyDensityNoise(random, 8)
            LegacyDensityNoise.skip(random, 14)
            depth = LegacyDensityNoise(random, 16)
            LegacyDensityNoise.skip(random, 8)
        }
        val floor = GradientNoise(random.nextLong(), 4)
        return ShapeFiller { chunk, primer ->
            val grid = densityGrid(chunk, minLimit, maxLimit, main, depth)
            for (x in 0..15) for (z in 0..15) {
                val threshold = if (floorNoise == 0.0) 0.0 else floor.sample(chunk.blockX(x), chunk.blockZ(z), 0.014999999664723873) * floorNoise
                val stone = chunk.column(x, z).stone
                for (y in 0 until Primer.HEIGHT) {
                    if (grid.at(x, y, z) > threshold) primer[x, y, z] = stone
                }
            }
        }
    }

    private fun densityGrid(chunk: ChunkContext, minLimit: LegacyDensityNoise, maxLimit: LegacyDensityNoise, main: LegacyDensityNoise,
        depth: LegacyDensityNoise): DoubleArray {
        val grid = DoubleArray(5 * 5 * 33)
        val depthValues = depth.grid(chunk.x * 4, chunk.z * 4, 5, 1, 5, depthScale, 1.0, depthScale)
        val minimum = if (blendLimits) minLimit.grid(chunk.x * 4, chunk.z * 4, 5, 33, 5, LIMIT, LIMIT, LIMIT) else null
        val maximum = maxLimit.grid(chunk.x * 4, chunk.z * 4, 5, 33, 5, LIMIT, LIMIT, LIMIT)
        val mainValues = if (blendLimits) main.grid(chunk.x * 4, chunk.z * 4, 5, 33, 5, MAIN_XZ, MAIN_Y, MAIN_XZ) else null
        for (ax in 0..4) for (az in 0..4) {
            val gx = chunk.x * 4 + ax
            val gz = chunk.z * 4 + az
            val center = chunk.biomeAt(gx, gz)
            var variation = 0f
            var height = 0f
            var weight = 0f
            for (ox in -2..2) for (oz in -2..2) {
                val biome = chunk.biomeAt(gx + ox, gz + oz)
                var factor = PARABOLIC[ox + 2 + (oz + 2) * 5] / (biome.baseHeight + 2f)
                if (biome.baseHeight > center.baseHeight) factor /= 2f
                variation += biome.heightVariation * factor
                height += biome.baseHeight * factor
                weight += factor
            }
            variation = variation / weight * 0.9f + 0.1f
            height = (height / weight * 4f - 1f) / 8f
            var depthNoise = depthValues[ax * 5 + az] / depthDivisor
            if (depthNoise < 0) depthNoise = -depthNoise * 0.3
            depthNoise = depthNoise * 3 - 2
            depthNoise = if (depthNoise < 0) (depthNoise / 2).coerceAtLeast(-1.0) / 1.4 / 2 else depthNoise.coerceAtMost(1.0) / 8
            val center8 = 8.5 + (height + depthNoise * 0.2) * 8.5 / 8 * 4
            for (ay in 0..32) {
                var falloff = (ay - center8) * 12 * 128 / 256 / (variation * variationScale)
                if (falloff < 0) falloff *= 4
                val index = (ax * 5 + az) * 33 + ay
                val limit = if (minimum != null && mainValues != null) {
                    val mainValue = (mainValues[index] / 10 + 1) / 2
                    Mth.clampedLerp(minimum[index] / 512, maximum[index] / 512, mainValue)
                } else {
                    maximum[index] / 1024
                }
                var value = limit - falloff
                if (ay > 29) {
                    val top = ((ay - 29) / 3f).toDouble()
                    value = value * (1 - top) - 10 * top
                }
                grid[(ax * 5 + az) * 33 + ay] = value
            }
        }
        return grid
    }

    /** Trilinear interpolation of the 5 by 33 by 5 grid at a chunk-local block. */
    private fun DoubleArray.at(x: Int, y: Int, z: Int): Double {
        val cx = x shr 2
        val cz = z shr 2
        val cy = y shr 3
        val fx = (x and 3) / 4.0
        val fz = (z and 3) / 4.0
        val fy = (y and 7) / 8.0
        fun corner(dx: Int, dy: Int, dz: Int) = this[((cx + dx) * 5 + cz + dz) * 33 + cy + dy]
        return Mth.lerp3(fx, fy, fz, corner(0, 0, 0), corner(1, 0, 0), corner(0, 1, 0), corner(1, 1, 0), corner(0, 0, 1), corner(1, 0, 1), corner(0, 1, 1),
            corner(1, 1, 1))
    }

    companion object {
        private const val LIMIT = 684.412
        private const val MAIN_XZ = 8.555150000000001
        private const val MAIN_Y = 4.277575000000001
        private val PARABOLIC = FloatArray(25) { 10f / sqrt(((it % 5 - 2) * (it % 5 - 2) + (it / 5 - 2) * (it / 5 - 2)) + 0.2f) }

        val CODEC: MapCodec<Density> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                Codec.DOUBLE.fieldOf("depth_scale").forGetter(Density::depthScale),
                Codec.DOUBLE.fieldOf("depth_divisor").forGetter(Density::depthDivisor),
                Codec.DOUBLE.fieldOf("variation_scale").forGetter(Density::variationScale),
                Codec.BOOL.fieldOf("blend_limits").forGetter(Density::blendLimits),
                Codec.DOUBLE.optionalFieldOf("floor_noise", 0.0).forGetter(Density::floorNoise),
            ).apply(i, ::Density)
        }
    }
}

/** Clamped lerp: [a] below t = 0, [b] above t = 1. */
private fun lerp(a: Double, b: Double, t: Double) = when {
    t < 0 -> a
    t > 1 -> b
    else -> a + (b - a) * t
}

private fun fade(t: Double) = t * t * t * (t * (t * 6 - 15) + 10)
