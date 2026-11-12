package host.bisquit.foundation.world.asteroids

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.asteroids.test.AsteroidFieldTests
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DataPackRegistryEvent
import net.neoforged.neoforge.registries.DeferredRegister

/** The void dimensions filled with floating asteroids: Asteroids and the Kuiper Belt. */
object AsteroidFields : Feature {
    val FIELDS: ResourceKey<Registry<AsteroidField>> = ResourceKey.createRegistryKey(Foundation.id("asteroid_field"))
    private val generators = DeferredRegister.create(Registries.CHUNK_GENERATOR, Foundation.ID)

    override fun register(modBus: IEventBus) {
        generators.register("asteroid_field") { -> AsteroidFieldGenerator.CODEC }
        generators.register(modBus)
        modBus.addListener { event: DataPackRegistryEvent.NewRegistry -> event.dataPackRegistry(FIELDS, AsteroidField.CODEC) }
    }

    override val gameTests: List<Class<*>> get() = listOf(AsteroidFieldTests::class.java)
}
