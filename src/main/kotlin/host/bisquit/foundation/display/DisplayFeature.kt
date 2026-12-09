package host.bisquit.foundation.display

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.display.client.DisplayClient
import host.bisquit.foundation.display.test.DisplayGameTests
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.registries.DeferredRegister

object DisplayFeature : Feature {
    private val entities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    val SCREEN = entities.register("display_screen") { ->
        BlockEntityType.Builder.of(::DisplayBlockEntity, BuiltInRegistries.BLOCK.getValue(Foundation.id("display_screen"))).build(null)
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        modBus.addListener(DisplayNetwork::register)
        if (FMLEnvironment.getDist().isClient) DisplayClient.register(modBus)
    }

    override val gameTests = listOf(DisplayGameTests::class.java)
}
