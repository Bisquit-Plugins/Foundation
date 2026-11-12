package host.bisquit.space.fluid

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.fluid.client.FluidClient
import host.bisquit.space.fluid.client.FluidStorageClient
import host.bisquit.space.fluid.pipe.FluidPipes
import host.bisquit.space.fluid.test.FluidGameTests
import host.bisquit.space.fluid.test.FluidPipeGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent

object FluidFeature : Feature {
    override val gameTests = listOf(FluidGameTests::class.java, FluidPipeGameTests::class.java)

    override fun register(modBus: IEventBus) {
        SpaceFluids.register(modBus)
        FluidPipes.register(modBus)
        if (FMLEnvironment.dist.isClient) FluidStorageClient.register(modBus)
        CanisterItem.components.register(modBus)
        modBus.addListener(CanisterItem::registerCapabilities)
        modBus.addListener(FluidData::gather)
        modBus.addListener(FluidData::packs)
        modBus.addListener(::creativeContents)
        if (FMLEnvironment.dist.isClient) FluidClient.register(modBus)
    }

    private fun creativeContents(event: BuildCreativeModeTabContentsEvent) {
        if (event.tabKey.location() != BisquitSpace.id("items")) return
        event.accept(CanisterItem.emptyCanister())
        SpaceFluids.all.mapNotNull { it.bucket }.forEach { event.accept(it.get()) }
    }
}
