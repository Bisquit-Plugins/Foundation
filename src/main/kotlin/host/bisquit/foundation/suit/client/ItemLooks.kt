package host.bisquit.foundation.suit.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.gs.items.GsGeneralItems
import host.bisquit.foundation.suit.plasmaHeat
import net.minecraft.client.renderer.item.ItemProperties
import net.minecraft.world.entity.player.Player
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent

internal object ItemLooks {
    fun setup(event: FMLClientSetupEvent) {
        event.enqueueWork {
            listOf(
                GsGeneralItems.PLASMA_SWORD to 20f,
                GsGeneralItems.PLASMA_AXE to 50f,
                GsGeneralItems.PLASMA_PICKAXE to 20f,
            ).forEach { (item, maxHeat) ->
                ItemProperties.register(item.get(), Foundation.id("heat")) { stack, _, entity, _ ->
                    if (entity is Player && (entity.mainHandItem === stack || entity.offhandItem === stack) &&
                        plasmaHeat(stack) >= maxHeat
                    ) 1f else 0f
                }
            }
        }
    }
}
