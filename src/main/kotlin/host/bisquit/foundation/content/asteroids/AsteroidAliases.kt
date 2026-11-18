package host.bisquit.foundation.content.asteroids

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.registries.RegisterEvent

/** Keeps saved walkway and steel decoration blocks and stacks after their ids were renamed */
@EventBusSubscriber(modid = Foundation.ID)
object AsteroidAliases {
    private val renamed = mapOf(
        "walkway_wire" to "heavy_aluminum_wire_walkway",
        "walkway_pipe" to "fluid_pipe_walkway",
        "asteroid_decoration" to "steel_decoration_block",
        "dark_decoration_slab" to "steel_decoration_slab",
        "dark_decoration_stairs" to "steel_decoration_stairs",
        "dark_decoration_wall" to "steel_decoration_wall",
    )

    @SubscribeEvent
    fun register(event: RegisterEvent) {
        if (event.registryKey == Registries.BLOCK || event.registryKey == Registries.ITEM) {
            renamed.forEach { (old, new) -> event.registry.addAlias(Foundation.id(old), Foundation.id(new)) }
        }
    }
}
