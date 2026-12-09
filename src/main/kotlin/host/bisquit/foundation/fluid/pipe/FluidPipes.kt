package host.bisquit.foundation.fluid.pipe

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.decoratedSealablePipes
import host.bisquit.foundation.fluid.tank.FluidTankBlockEntity
import host.bisquit.foundation.fluid.tank.TankSpills
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.Level
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.registries.DeferredRegister

object FluidPipes {
    private val types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    val PIPE = types.register("fluid_pipe") { ->
        BlockEntityType.Builder.of(::FluidPipeBlockEntity, *(listOf("fluid_pipe", "pull_fluid_pipe", "sealable_fluid_pipe") + decoratedSealablePipes)
            .map { BuiltInRegistries.BLOCK.getValue(Foundation.id(it)) }.toTypedArray()).build(null)
    }
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    val TANK = types.register("fluid_tank") { ->
        BlockEntityType.Builder.of(::FluidTankBlockEntity, BuiltInRegistries.BLOCK.getValue(Foundation.id("fluid_tank"))).build(null)
    }

    fun register(bus: IEventBus) {
        types.register(bus)
        bus.addListener(::capabilities)
        bus.addListener(FluidContentsPayload::register)
        TankSpills.register()
        NeoForge.EVENT_BUS.addListener { event: LevelTickEvent.Post -> if (!event.level.isClientSide) FluidNetwork.tickEnd(event.level) }
        NeoForge.EVENT_BUS.addListener { event: LevelEvent.Unload ->
            (event.level as? Level)?.let(FluidNetwork::clear)
        }
    }

    private fun capabilities(event: RegisterCapabilitiesEvent) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PIPE.get()) { pipe, side ->
            if (side == null || pipe.connects(side)) pipe.handler else null
        }
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANK.get()) { tank, _ -> tank }
    }
}
