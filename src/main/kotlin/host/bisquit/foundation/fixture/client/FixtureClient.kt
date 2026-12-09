package host.bisquit.foundation.fixture.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fixture.*
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.utility.PainterBlockEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.color.block.BlockTintSource
import net.minecraft.client.particle.ParticleProvider
import net.minecraft.client.renderer.block.BlockAndTintGetter
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.minecraft.util.ARGB
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent
import net.neoforged.neoforge.common.NeoForge

object FixtureClient {
    private val unpainted = intArrayOf(-1, -1, -1)

    /** The nearest painter's glass colors, read once per client tick so chunk meshing never searches painters. */
    @Volatile
    private var paint = unpainted

    /** Vacuum glass takes the nearest painter's color for its kind (plain, clear or strong), else its own base color. */
    private class GlassTint(private val type: Int, private val base: Int) : BlockTintSource {
        override fun color(state: BlockState) = ARGB.opaque(paint[type].takeIf { it >= 0 } ?: base)
    }

    /** A fallen meteor glows hot orange and cools toward white as it loses heat. */
    private object MeteorTint : BlockTintSource {
        override fun color(state: BlockState) = tint(0)
        override fun colorInWorld(state: BlockState, level: BlockAndTintGetter, pos: BlockPos) =
            tint((level.getBlockEntity(pos) as? MeteorBlockEntity)?.heat ?: 0)

        private fun tint(heat: Int): Int {
            val cold = 200 - heat * 200 / MeteorBlockEntity.MAX_HEAT
            return ARGB.color(255, (198 + cold).coerceAtMost(255), (108 + cold).coerceAtMost(255), (58 + cold).coerceAtMost(255))
        }
    }

    fun register(bus: IEventBus) {
        NeoForge.EVENT_BUS.addListener(::onTick)
        bus.addListener { event: RegisterParticleProvidersEvent ->
            event.registerSpecial(FixtureParticles.GAS.get(), ParticleProvider<GeyserParticle> { options, level, x, y, z, dx, dy, dz, _ ->
                GeyserGasParticle(level, x, y, z, dx, dy, dz, options)
            })
        }
        bus.addListener { event: RegisterMenuScreensEvent -> event.register(FixtureMachines.COMPRESSOR_MENU.get(), ::AdvancedCompressorScreen) }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(FixtureEntities.PANEL.get(), ::PanelRenderer)
            event.registerBlockEntityRenderer(FixtureEntities.CRYSTAL.get()) { CrystalRenderer() }
            event.registerBlockEntityRenderer(FixtureMachines.DISH.get()) { DishRenderer() }
        }
        bus.addListener { event: RegisterColorHandlersEvent.BlockTintSources ->
            for (glass in BuiltInRegistries.BLOCK.filterIsInstance<VacuumGlassBlock>()) {
                val id = BuiltInRegistries.BLOCK.getKey(glass).path
                val type = when { "strong" in id -> 2; "clear" in id -> 1; else -> 0 }
                event.register(listOf(GlassTint(type, if (id.startsWith("tin_")) 0xFFFFFF else 0xFAFAF7)), glass)
            }
            event.register(listOf(MeteorTint), BuiltInRegistries.BLOCK.getValue(Foundation.id("fallen_meteor")))
        }
        bus.addListener { event: AddClientReloadListenersEvent ->
            event.addListener(Foundation.id("dish_meshes"), ResourceManagerReloadListener { DishMeshes.clear() })
        }
    }

    private fun onTick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        val world = client.level
        val player = client.player
        if (world == null || player == null) { paint = unpainted; return }
        val painter = PainterBlockEntity.nearest(world, player.blockPosition())
        val next = painter?.let { intArrayOf(it.glass, it.clearGlass, it.strongGlass) } ?: unpainted
        if (!next.contentEquals(paint)) paint = next
        GeyserEmitters.tick(world, player.blockPosition())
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
