package host.bisquit.space.fluid.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.fluid.CanisterItem
import host.bisquit.space.fluid.SpaceFluids
import net.minecraft.client.renderer.ItemBlockRenderTypes
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.item.ItemProperties
import net.minecraft.core.registries.BuiltInRegistries
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent

object FluidClient {
    fun register(bus: IEventBus) {
        bus.addListener(::extensions)
        bus.addListener(::setup)
    }

    private fun extensions(event: RegisterClientExtensionsEvent) {
        SpaceFluids.all.forEach { fluid ->
            event.registerFluidType(object : IClientFluidTypeExtensions {
                override fun getStillTexture() = BisquitSpace.id(fluid.still)
                override fun getFlowingTexture() = BisquitSpace.id(fluid.flowingTexture)
                override fun getTintColor() = -1
            }, fluid.type.get())
        }
    }

    private fun setup(event: FMLClientSetupEvent) {
        event.enqueueWork {
            SpaceFluids.all.forEach { fluid ->
                ItemBlockRenderTypes.setRenderLayer(fluid.source.get(), RenderType.translucent())
                ItemBlockRenderTypes.setRenderLayer(fluid.flowing.get(), RenderType.translucent())
                fluid.canisterId?.let { id ->
                    ItemProperties.register(BuiltInRegistries.ITEM.get(BisquitSpace.id(id)), BisquitSpace.id("fill")) { stack, _, _,
                        _ -> CanisterItem.fillFraction(stack) }
                }
            }
        }
    }
}
