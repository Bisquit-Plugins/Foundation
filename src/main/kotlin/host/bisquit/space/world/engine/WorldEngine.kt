package host.bisquit.space.world.engine

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DataPackRegistryEvent
import net.neoforged.neoforge.registries.DeferredRegister

/**
 * The height-field chunk generator behind the GalaxySpace planets that used World Engine in 1.12, and those
 * planets' dimensions. A planet is a [Planet] data file plus vanilla dimension, dimension type and biome JSON.
 */
object WorldEngine : Feature {
    val PLANETS: ResourceKey<Registry<Planet>> = ResourceKey.createRegistryKey(BisquitSpace.id("world_engine"))

    private val generators = DeferredRegister.create(Registries.CHUNK_GENERATOR, BisquitSpace.ID)
    private val biomeSources = DeferredRegister.create(Registries.BIOME_SOURCE, BisquitSpace.ID)

    override fun register(modBus: IEventBus) {
        generators.register("world_engine") { -> WorldEngineGenerator.CODEC }
        biomeSources.register("world_engine") { -> PlanetBiomeSource.CODEC }
        generators.register(modBus)
        biomeSources.register(modBus)
        modBus.addListener { event: DataPackRegistryEvent.NewRegistry -> event.dataPackRegistry(PLANETS, Planet.CODEC) }
    }

    override val gameTests: List<Class<*>> get() = listOf(WorldEngineGameTests::class.java)
}
