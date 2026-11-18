package host.bisquit.foundation.content.gs.items

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.registries.RegisterEvent

/** Keeps saved chest and legs armor stacks after their ids moved to the vanilla chestplate and leggings names */
@EventBusSubscriber(modid = Foundation.ID)
object GsArmorAliases {
    private val renamed = listOf("cobalt", "space_suit", "space_suit_light").flatMap { set ->
        listOf("${set}_chest" to "${set}_chestplate", "${set}_legs" to "${set}_leggings")
    }

    @SubscribeEvent
    fun register(event: RegisterEvent) {
        if (event.registryKey == Registries.ITEM) {
            renamed.forEach { (old, new) -> event.registry.addAlias(Foundation.id(old), Foundation.id(new)) }
        }
    }
}
