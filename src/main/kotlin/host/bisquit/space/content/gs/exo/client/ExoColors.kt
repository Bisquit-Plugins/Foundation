package host.bisquit.space.content.gs.exo.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.gs.exo.Barnards
import host.bisquit.space.content.gs.exo.TauCeti
import net.minecraft.client.renderer.BiomeColors
import net.minecraft.world.level.GrassColor
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent

/** Tints planet grass with the biome grass colour and the violet foliage of Barnarda C with its fixed colour. */
@EventBusSubscriber(modid = BisquitSpace.ID, value = [Dist.CLIENT])
object ExoColors {
    private const val VIOLET = 0xFF985CFF.toInt()
    private val grass get() = listOf(Barnards.GRASS, Barnards.GRASS_1, TauCeti.GRASS)

    @SubscribeEvent
    fun blockColors(event: RegisterColorHandlersEvent.Block) {
        event.register(
            { _, level, pos, _ -> if (level != null && pos != null) BiomeColors.getAverageGrassColor(level, pos) else GrassColor.getDefaultColor() },
            *grass.map { it.get() }.toTypedArray(),
        )
        event.register({ _, _, _, _ -> VIOLET }, Barnards.LEAVES.get(), Barnards.WATER_GRASS.get())
    }

    @SubscribeEvent
    fun itemColors(event: RegisterColorHandlersEvent.Item) {
        event.register({ _, _ -> GrassColor.get(0.5, 1.0) }, *grass.toTypedArray())
        event.register({ _, _ -> VIOLET }, Barnards.LEAVES)
    }
}
