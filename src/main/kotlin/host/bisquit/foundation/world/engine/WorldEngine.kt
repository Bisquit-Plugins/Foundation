package host.bisquit.foundation.world.engine

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DataPackRegistryEvent
import net.neoforged.neoforge.registries.DeferredRegister

/**
 * The height-field chunk generator and its dimensions. A planet is a [Planet] data file plus vanilla dimension,
 * dimension type and biome JSON.
 */
object WorldEngine : Feature {
    val PLANETS: ResourceKey<Registry<Planet>> = ResourceKey.createRegistryKey(Foundation.id("world_engine"))

    private val generators = DeferredRegister.create(Registries.CHUNK_GENERATOR, Foundation.ID)
    private val biomeSources = DeferredRegister.create(Registries.BIOME_SOURCE, Foundation.ID)
    private val features = DeferredRegister.create(Registries.FEATURE, Foundation.ID)

    override fun register(modBus: IEventBus) {
        generators.register("world_engine") { -> WorldEngineGenerator.CODEC }
        biomeSources.register("world_engine") { -> PlanetBiomeSource.CODEC }
        generators.register(modBus)
        biomeSources.register(modBus)
        features.register("mars_egg") { -> MarsEggFeature }
        features.register("enceladus_crystal") { -> EnceladusCrystalFeature(clustered = false) }
        features.register("enceladus_crystal_cluster") { -> EnceladusCrystalFeature(clustered = true) }
        features.register("triton_striped_geyser") { -> TritonStripedGeyserFeature }
        features.register(modBus)
        modBus.addListener { event: DataPackRegistryEvent.NewRegistry -> event.dataPackRegistry(PLANETS, Planet.CODEC) }
    }

    override val gameTests: List<Class<*>> get() = listOf(WorldEngineGameTests::class.java)
}
