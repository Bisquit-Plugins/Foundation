package host.bisquit.foundation.world.asteroids

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.resources.RegistryFileCodec
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.block.state.BlockState
import java.util.Random
import kotlin.math.pow

/** One datapack's asteroid palette and distribution, referenced by a dimension's generator. */
data class AsteroidField(
    val biome: Holder<Biome>,
    val geometry: FieldGeometry,
    val rock: BlockState,
    val fill: BlockState,
    val cores: List<AsteroidMaterial>,
    val shells: List<AsteroidMaterial>,
    val hollowShell: AsteroidMaterial,
    val debris: Debris,
    val interior: Interior,
    val litAir: BlockState,
) {
    val palette get() = buildSet {
        add(rock); add(fill); add(litAir)
        addAll(cores.map(AsteroidMaterial::block)); addAll(shells.map(AsteroidMaterial::block))
        add(hollowShell.block); add(debris.block); addAll(debris.ores.map(DebrisOre::block))
        addAll(interior.blocks)
    }

    companion object {
        val CODEC: Codec<AsteroidField> = RecordCodecBuilder.create { i ->
            i.group(
                Biome.CODEC.fieldOf("biome").forGetter(AsteroidField::biome),
                FieldGeometry.CODEC.fieldOf("geometry").forGetter(AsteroidField::geometry),
                BlockState.CODEC.fieldOf("rock").forGetter(AsteroidField::rock),
                BlockState.CODEC.fieldOf("fill").forGetter(AsteroidField::fill),
                AsteroidMaterial.CODEC.listOf().fieldOf("cores").forGetter(AsteroidField::cores),
                AsteroidMaterial.CODEC.listOf().fieldOf("shells").forGetter(AsteroidField::shells),
                AsteroidMaterial.CODEC.fieldOf("hollow_shell").forGetter(AsteroidField::hollowShell),
                Debris.CODEC.fieldOf("debris").forGetter(AsteroidField::debris),
                Interior.CODEC.fieldOf("interior").forGetter(AsteroidField::interior),
                BlockState.CODEC.fieldOf("lit_air").forGetter(AsteroidField::litAir),
            ).apply(i, ::AsteroidField)
        }.validate { field ->
            if (field.cores.isEmpty() || field.shells.isEmpty() || field.interior.flowers.isEmpty())
                DataResult.error { "Cores, shells and flowers must not be empty" }
            else DataResult.success(field)
        }
        val HOLDER_CODEC: Codec<Holder<AsteroidField>> = RegistryFileCodec.create(AsteroidFields.FIELDS, CODEC)
    }
}

/** Upper radius and height bounds are exclusive, matching the random draws. */
data class FieldGeometry(
    val minRadius: Int, val maxRadius: Int, val minY: Int, val maxY: Int,
    val chance: Int, val skew: Int, val shellChance: Int, val hollowChance: Int,
    val minHollowRadius: Int, val minHollow: Float, val maxHollow: Float,
) {
    companion object {
        val CODEC: Codec<FieldGeometry> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.intRange(1, 32).fieldOf("min_radius").forGetter(FieldGeometry::minRadius),
                Codec.intRange(2, 33).fieldOf("max_radius").forGetter(FieldGeometry::maxRadius),
                Codec.intRange(0, 255).fieldOf("min_y").forGetter(FieldGeometry::minY),
                Codec.intRange(1, 256).fieldOf("max_y").forGetter(FieldGeometry::maxY),
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("chance").forGetter(FieldGeometry::chance),
                Codec.intRange(0, 16).fieldOf("skew").forGetter(FieldGeometry::skew),
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("shell_chance").forGetter(FieldGeometry::shellChance),
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("hollow_chance").forGetter(FieldGeometry::hollowChance),
                Codec.intRange(1, 33).fieldOf("min_hollow_radius").forGetter(FieldGeometry::minHollowRadius),
                Codec.floatRange(0f, 1f).fieldOf("min_hollow").forGetter(FieldGeometry::minHollow),
                Codec.floatRange(0f, 1f).fieldOf("max_hollow").forGetter(FieldGeometry::maxHollow),
            ).apply(i, ::FieldGeometry)
        }.validate { g ->
            if (g.minRadius >= g.maxRadius || g.minY >= g.maxY || g.minHollow > g.maxHollow ||
                g.minY - g.maxRadius - g.skew - 2 < 0 || g.maxY + g.maxRadius + g.skew + 2 > 256)
                DataResult.error { "Invalid asteroid bounds or bounds outside y 0..255" }
            else DataResult.success(g)
        }
    }
}

data class AsteroidMaterial(val block: BlockState, val weight: Int, val thickness: Double) {
    companion object {
        val CODEC: Codec<AsteroidMaterial> = RecordCodecBuilder.create { i ->
            i.group(
                BlockState.CODEC.fieldOf("block").forGetter(AsteroidMaterial::block),
                Codec.intRange(1, 1000).fieldOf("weight").forGetter(AsteroidMaterial::weight),
                Codec.doubleRange(0.0, 1.0).fieldOf("thickness").forGetter(AsteroidMaterial::thickness),
            ).apply(i, ::AsteroidMaterial)
        }
    }
}

/** Size biases the weighted list towards its earlier entries for larger asteroids. */
internal fun List<AsteroidMaterial>.choose(random: Random, radius: Int): AsteroidMaterial {
    val total = sumOf(AsteroidMaterial::weight)
    var index = if (total < 10) random.nextInt(total) else (total * random.nextDouble().pow((radius + 5) * 0.05)).toInt()
    return first { material -> (index < material.weight).also { if (!it) index -= material.weight } }
}

data class DebrisOre(val block: BlockState, val chance: Int) {
    companion object {
        val CODEC: Codec<DebrisOre> = RecordCodecBuilder.create { i ->
            i.group(
                BlockState.CODEC.fieldOf("block").forGetter(DebrisOre::block),
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("chance").forGetter(DebrisOre::chance),
            ).apply(i, ::DebrisOre)
        }
    }
}

data class Debris(val block: BlockState, val ores: List<DebrisOre>) {
    companion object {
        val CODEC: Codec<Debris> = RecordCodecBuilder.create { i ->
            i.group(
                BlockState.CODEC.fieldOf("block").forGetter(Debris::block),
                DebrisOre.CODEC.listOf().fieldOf("ores").forGetter(Debris::ores),
            ).apply(i, ::Debris)
        }
    }
}

data class Interior(
    val air: BlockState, val dirt: BlockState, val grass: BlockState, val light: BlockState,
    val log: BlockState, val leaves: BlockState, val tallGrass: BlockState, val flowers: List<BlockState>,
    val water: BlockState, val lava: BlockState, val lakeStone: BlockState,
) {
    val blocks get() = listOf(air, dirt, grass, light, log, leaves, tallGrass, water, lava, lakeStone) + flowers

    companion object {
        val CODEC: Codec<Interior> = RecordCodecBuilder.create { i ->
            i.group(
                BlockState.CODEC.fieldOf("air").forGetter(Interior::air),
                BlockState.CODEC.fieldOf("dirt").forGetter(Interior::dirt),
                BlockState.CODEC.fieldOf("grass").forGetter(Interior::grass),
                BlockState.CODEC.fieldOf("light").forGetter(Interior::light),
                BlockState.CODEC.fieldOf("log").forGetter(Interior::log),
                BlockState.CODEC.fieldOf("leaves").forGetter(Interior::leaves),
                BlockState.CODEC.fieldOf("tall_grass").forGetter(Interior::tallGrass),
                BlockState.CODEC.listOf().fieldOf("flowers").forGetter(Interior::flowers),
                BlockState.CODEC.fieldOf("water").forGetter(Interior::water),
                BlockState.CODEC.fieldOf("lava").forGetter(Interior::lava),
                BlockState.CODEC.fieldOf("lake_stone").forGetter(Interior::lakeStone),
            ).apply(i, ::Interior)
        }
    }
}
