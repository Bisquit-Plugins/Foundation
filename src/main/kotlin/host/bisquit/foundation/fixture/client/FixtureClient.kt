package host.bisquit.foundation.fixture.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fixture.*
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.utility.PainterBlockEntity
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.minecraft.world.entity.player.Inventory
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent
import net.minecraft.client.particle.ParticleProvider

object FixtureClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterParticleProvidersEvent -> event.registerSpecial(FixtureParticles.GAS.get(), ParticleProvider { options,
            level, x, y, z, dx, dy, dz -> GeyserGasParticle(level, x, y, z, dx, dy, dz, options) }) }
        bus.addListener { event: RegisterMenuScreensEvent -> event.register(FixtureMachines.COMPRESSOR_MENU.get(), ::AdvancedCompressorScreen) }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(FixtureEntities.PANEL.get()) { PanelRenderer() }
            event.registerBlockEntityRenderer(FixtureEntities.CRYSTAL.get()) { CrystalRenderer() }
            event.registerBlockEntityRenderer(FixtureMachines.DISH.get()) { DishRenderer() }
        }
        bus.addListener { event: RegisterColorHandlersEvent.Block ->
            event.register({ state, _, _, _ ->
                val client = Minecraft.getInstance()
                val player = client.player
                val world = client.level
                val id = BuiltInRegistries.BLOCK.getKey(state.block).path
                val type = when { "strong" in id -> 2; "clear" in id -> 1; else -> 0 }
                val paint = if (world != null && player != null) PainterBlockEntity.nearest(world, player.blockPosition())?.glassColor(type) ?: -1 else -1
                if (paint >= 0) paint else if (id.startsWith("tin_")) 0xFFFFFF else 0xFAFAF7
            }, *BuiltInRegistries.BLOCK.filterIsInstance<VacuumGlassBlock>().toTypedArray())
            event.register({ _, level, pos, _ ->
                val heat = if (level != null && pos != null) (level.getBlockEntity(pos) as? MeteorBlockEntity)?.heat ?: 0 else 0
                val cold = 200 - heat * 200 / MeteorBlockEntity.MAX_HEAT
                (255 shl 24) or ((198 + cold).coerceAtMost(255) shl 16) or ((108 + cold).coerceAtMost(255) shl 8) or (58 + cold).coerceAtMost(255)
            }, BuiltInRegistries.BLOCK.get(Foundation.id("fallen_meteor")))
        }
        bus.addListener { event: RegisterColorHandlersEvent.Item ->
            event.register({ stack, _ -> stack.get(DataComponents.DYED_COLOR)?.rgb() ?: 0xFFFFFF },
                *BuiltInRegistries.BLOCK.filterIsInstance<VacuumGlassBlock>().toTypedArray())
        }
        bus.addListener { event: RegisterClientReloadListenersEvent -> event.registerReloadListener(ResourceManagerReloadListener { DishMeshes.clear() }) }
    }
}

private class AdvancedCompressorScreen(menu: MachineMenu<AdvancedCompressor>, inventory: Inventory, title: Component) :
    MachineScreen<AdvancedCompressor>(menu, inventory, title, guiTexture("electric_ingot_compressor"), height = 199) {
    init {
        energyGauge(18, 96, 176, 30, iconX = 4, iconY = 95, iconU = 176, iconV = 37)
        batteryInfo(55, 75)
        gauge(77, 38, 176, 13, 54, 17) { machine.progress.toFloat() / machine.processTime }
        sprite(101, 30, 176, 0, 15, 13) { machine.progress > machine.processTime / 2 }
        inventoryLabelY = imageHeight - 93
    }
}
