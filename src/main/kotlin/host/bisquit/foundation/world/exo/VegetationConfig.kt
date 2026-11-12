package host.bisquit.foundation.world.exo

import com.mojang.serialization.Codec
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration

/** Per-chunk attempt counts and one-in-N chances from each biome's decorator. */
internal data class VegetationConfig(val attempts: Map<String, Int>) : FeatureConfiguration {
    operator fun get(name: String) = attempts.getValue(name)

    companion object {
        val CODEC: Codec<VegetationConfig> = Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 256))
            .xmap(::VegetationConfig, VegetationConfig::attempts).fieldOf("attempts").codec()
    }
}
