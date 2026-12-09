package host.bisquit.foundation.world.exo

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import net.minecraft.world.level.levelgen.feature.Feature

/** Per-chunk attempt counts and one-in-N chances from each biome's decorator, the `attempts` of a plants feature. */
internal data class VegetationConfig(val attempts: Map<String, Int>) {
    operator fun get(name: String) = attempts.getValue(name)

    companion object {
        private val CODEC: MapCodec<VegetationConfig> = Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 256))
            .xmap(::VegetationConfig, VegetationConfig::attempts).fieldOf("attempts")

        /** One feature type per decorator kind, each reading its `attempts`. */
        fun <K, F : Feature> codecs(kinds: List<K>, feature: (K, VegetationConfig) -> F, attempts: (F) -> VegetationConfig): Map<K, MapCodec<F>> =
            kinds.associateWith { kind -> CODEC.xmap({ feature(kind, it) }, attempts) }
    }
}

/** A feature whose shape is fixed in code: its data file names only its type. */
internal abstract class FixedFeature : Feature {
    private val codec: MapCodec<FixedFeature> = MapCodec.unit(this)

    override fun codec() = codec
}
