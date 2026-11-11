package host.bisquit.space.display

import host.bisquit.space.core.Feature
import host.bisquit.space.BisquitSpace
import host.bisquit.space.display.client.DisplayClient
import host.bisquit.space.display.test.DisplayGameTests
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.registries.DeferredRegister

/** The display screen block and what it shows: world maps, celestial bodies and telemetry. */
object DisplayFeature : Feature {
    private val entities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BisquitSpace.ID)
    val SCREEN = entities.register("display_screen") { ->
        BlockEntityType.Builder.of(::DisplayBlockEntity, BuiltInRegistries.BLOCK.get(BisquitSpace.id("display_screen"))).build(null)
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        modBus.addListener(DisplayNetwork::register)
        if (FMLEnvironment.dist.isClient) DisplayClient.register(modBus)
    }

    override val gameTests = listOf(DisplayGameTests::class.java)
}
