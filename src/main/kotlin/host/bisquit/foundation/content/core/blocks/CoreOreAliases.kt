package host.bisquit.foundation.content.core.blocks

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.registries.RegisterEvent

/** Keeps saved copper ore blocks and stacks after replacing the duplicate with vanilla copper ore */
@EventBusSubscriber(modid = Foundation.ID)
object CoreOreAliases {
    @SubscribeEvent
    fun register(event: RegisterEvent) {
        if (event.registryKey == Registries.BLOCK || event.registryKey == Registries.ITEM) {
            event.registry.addAlias(Foundation.id("copper_ore"), ResourceLocation.withDefaultNamespace("copper_ore"))
        }
    }
}
