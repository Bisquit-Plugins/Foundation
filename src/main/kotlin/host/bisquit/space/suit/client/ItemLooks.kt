package host.bisquit.space.suit.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.gs.items.GsGeneralItems
import host.bisquit.space.suit.plasmaHeat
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
                ItemProperties.register(item.get(), BisquitSpace.id("heat")) { stack, _, entity, _ ->
                    if (entity is Player && (entity.mainHandItem === stack || entity.offhandItem === stack) &&
                        plasmaHeat(stack) >= maxHeat
                    ) 1f else 0f
                }
            }
        }
    }
}
