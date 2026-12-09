package host.bisquit.foundation.content.gs.exo.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.gs.exo.Barnards
import host.bisquit.foundation.content.gs.exo.TauCeti
import net.minecraft.client.color.block.BlockTintSources
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent

/** Tints planet grass with the biome grass colour and the violet foliage of Barnarda C with its fixed colour; items are tinted in `items/`. */
@EventBusSubscriber(modid = Foundation.ID, value = [Dist.CLIENT])
object ExoColors {
    private const val VIOLET = 0xFF985CFF.toInt()

    @SubscribeEvent
    fun blockColors(event: RegisterColorHandlersEvent.BlockTintSources) {
        event.register(listOf(BlockTintSources.grass()), Barnards.GRASS.get(), Barnards.GRASS_1.get(), TauCeti.GRASS.get())
        event.register(listOf(BlockTintSources.constant(VIOLET)), Barnards.LEAVES.get(), Barnards.WATER_GRASS.get())
    }
}
