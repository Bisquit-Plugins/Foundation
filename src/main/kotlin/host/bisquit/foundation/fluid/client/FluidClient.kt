package host.bisquit.foundation.fluid.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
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
                override fun getStillTexture() = Foundation.id(fluid.still)
                override fun getFlowingTexture() = Foundation.id(fluid.flowingTexture)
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
                    ItemProperties.register(BuiltInRegistries.ITEM.get(Foundation.id(id)), Foundation.id("fill")) { stack, _, _,
                        _ -> CanisterItem.fillFraction(stack) }
                }
            }
        }
    }
}
