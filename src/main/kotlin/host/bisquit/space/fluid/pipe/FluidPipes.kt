package host.bisquit.space.fluid.pipe

import host.bisquit.space.BisquitSpace
import host.bisquit.space.fluid.tank.FluidTankBlockEntity
import host.bisquit.space.fluid.tank.TankSpills
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.registries.DeferredRegister

object FluidPipes {
    private val types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BisquitSpace.ID)
    val PIPE = types.register("fluid_pipe") { ->
        BlockEntityType.Builder.of(::FluidPipeBlockEntity, *listOf("fluid_pipe", "pull_fluid_pipe", "sealable_fluid_pipe")
            .map { BuiltInRegistries.BLOCK.get(BisquitSpace.id(it)) }.toTypedArray()).build(null)
    }
    val TANK = types.register("fluid_tank") { ->
        BlockEntityType.Builder.of(::FluidTankBlockEntity, BuiltInRegistries.BLOCK.get(BisquitSpace.id("fluid_tank"))).build(null)
    }

    fun register(bus: IEventBus) {
        types.register(bus)
        bus.addListener(::capabilities)
        bus.addListener(FluidContentsPayload::register)
        TankSpills.register()
    }

    private fun capabilities(event: RegisterCapabilitiesEvent) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PIPE.get()) { pipe, side ->
            if (side == null || pipe.connects(side)) pipe.handler else null
        }
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANK.get()) { tank, _ -> tank }
    }
}
