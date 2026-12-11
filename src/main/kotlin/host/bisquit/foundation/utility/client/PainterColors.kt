package host.bisquit.foundation.utility.client

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.SpaceGlassBlock
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.utility.PainterBlockEntity
import host.bisquit.foundation.utility.UtilityFeature
import net.minecraft.client.Minecraft
import net.minecraft.client.core.registries.ClientRegistries
import net.minecraft.client.color.block.BlockTintSource
import net.minecraft.client.color.item.ItemTintSource
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.ARGB
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent
import net.neoforged.neoforge.registries.RegisterEvent

/** The local player's paint: glass by kind from their palette, lighting panels in their panel color. */
internal object PainterColors {
    private var colors = listOf(-1, -1, -1)
    private var panelColor = 0xF0F0E0

    private fun paint(kind: Int?) = ARGB.opaque(kind?.let(colors::get) ?: panelColor)

    private object Blocks : BlockTintSource {
        override fun color(state: BlockState) = paint(PainterBlockEntity.glassType(state.block))
    }

    /** `foundation:painter`: an item's own dye, else the paint of its kind. */
    private object Items : ItemTintSource {
        val CODEC: MapCodec<Items> = MapCodec.unit(this)
        override fun calculate(stack: ItemStack, level: ClientLevel?, owner: LivingEntity?) =
            stack.get(DataComponents.DYED_COLOR)?.rgb()?.let(ARGB::opaque) ?: paint(PainterBlockEntity.glassType(stack))
        override fun type() = CODEC
    }

    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterColorHandlersEvent.BlockTintSources ->
            val blocks = BuiltInRegistries.BLOCK.filter { it is SpaceGlassBlock || PainterBlockEntity.isLightingPanel(it) }
            event.register(listOf(Blocks), *blocks.toTypedArray())
        }
        bus.addListener { event: RegisterEvent -> event.register(ClientRegistries.ITEM_TINT_SOURCE_TYPE, Foundation.id("painter")) { Items.CODEC } }
    }

    fun tick(client: Minecraft) {
        val player = client.player ?: return
        val nextColors = player.getData(PlayerFeature.glassPalette).colors
        val nextPanel = player.getData(UtilityFeature.panelColor)
        if (nextColors == colors && nextPanel == panelColor) return
        colors = nextColors
        panelColor = nextPanel
        client.levelExtractor.allChanged()
    }
}
