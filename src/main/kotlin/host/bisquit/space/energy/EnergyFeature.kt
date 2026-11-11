package host.bisquit.space.energy

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.energy.test.EnergyGameTests
import host.bisquit.space.energy.wire.WireBlock
import host.bisquit.space.energy.wire.WireGrid
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.util.ExtraCodecs
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.level.ChunkEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.registries.DeferredRegister

/** Energy storage, wires and energy networks, all in Forge Energy. */
object EnergyFeature : Feature {
    private val components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BisquitSpace.ID)

    /** FE stored in an item such as a [BatteryItem]. */
    val ENERGY = components.registerComponentType<Int>("energy") {
        it.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    }

    override fun register(modBus: IEventBus) {
        components.register(modBus)
        modBus.addListener(::registerCapabilities)
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Load -> WireGrid.onChunk(event.level, event.chunk.pos) }
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Unload -> WireGrid.onChunk(event.level, event.chunk.pos) }
        NeoForge.EVENT_BUS.addListener { event: LevelEvent.Unload -> WireGrid.onUnload(event.level) }
        NeoForge.EVENT_BUS.addListener { event: LevelTickEvent.Post -> WireGrid.tickEnd(event.level) }
    }

    private fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        event.registerBlock(
            Capabilities.EnergyStorage.BLOCK,
            { level, pos, state, _, side -> WireBlock.energy(level, pos, state, side) },
            *BuiltInRegistries.BLOCK.filterIsInstance<WireBlock>().toTypedArray(),
        )
        val batteries = BuiltInRegistries.ITEM.filterIsInstance<BatteryItem>()
        batteries.forEach { battery -> event.registerItem(Capabilities.EnergyStorage.ITEM, { stack, _ -> battery.storage(stack) }, battery) }
        BuiltInRegistries.ITEM.filterIsInstance<InfiniteBatteryItem>().forEach { battery ->
            event.registerItem(Capabilities.EnergyStorage.ITEM, { _, _ -> battery.storage }, battery)
        }
    }

    override val gameTests = listOf(EnergyGameTests::class.java)
}
