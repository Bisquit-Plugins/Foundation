package host.bisquit.foundation.fluid

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.core.datagen.ExtraTags
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.fluid.client.FluidStorageClient
import host.bisquit.foundation.fluid.pipe.FluidPipes
import host.bisquit.foundation.fluid.test.FluidGameTests
import host.bisquit.foundation.fluid.test.FluidPipeGameTests
import net.minecraft.tags.BlockTags
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent

object FluidFeature : Feature {
    override val gameTests = listOf(FluidGameTests::class.java, FluidPipeGameTests::class.java)

    override fun register(modBus: IEventBus) {
        SpaceFluids.register(modBus)
        FluidPipes.register(modBus)
        if (FMLEnvironment.getDist().isClient) FluidStorageClient.register(modBus)
        CanisterItem.components.register(modBus)
        ExtraTags.block(BlockTags.WASHED_AWAY_BY_FLUIDS, *SpaceFluids.all.filter { it.block != null }.map { it.id }.toTypedArray())
        modBus.addListener(CanisterItem::registerCapabilities)
        modBus.addListener(FluidData::gather)
        modBus.addListener(FluidData::packs)
        modBus.addListener(::creativeContents)
        if (FMLEnvironment.getDist().isClient) FluidClient.register(modBus)
    }

    private fun creativeContents(event: BuildCreativeModeTabContentsEvent) {
        if (event.tabKey.identifier() != Foundation.id("items")) return
        event.accept(CanisterItem.emptyCanister())
        SpaceFluids.all.mapNotNull { it.bucket }.forEach { event.accept(it.get()) }
    }
}
