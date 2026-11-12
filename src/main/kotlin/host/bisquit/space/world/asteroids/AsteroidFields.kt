package host.bisquit.space.world.asteroids

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.world.asteroids.test.AsteroidFieldTests
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DataPackRegistryEvent
import net.neoforged.neoforge.registries.DeferredRegister

/** The void dimensions filled with floating asteroids: Asteroids and the Kuiper Belt. */
object AsteroidFields : Feature {
    val FIELDS: ResourceKey<Registry<AsteroidField>> = ResourceKey.createRegistryKey(BisquitSpace.id("asteroid_field"))
    private val generators = DeferredRegister.create(Registries.CHUNK_GENERATOR, BisquitSpace.ID)

    override fun register(modBus: IEventBus) {
        generators.register("asteroid_field") { -> AsteroidFieldGenerator.CODEC }
        generators.register(modBus)
        modBus.addListener { event: DataPackRegistryEvent.NewRegistry -> event.dataPackRegistry(FIELDS, AsteroidField.CODEC) }
    }

    override val gameTests: List<Class<*>> get() = listOf(AsteroidFieldTests::class.java)
}
