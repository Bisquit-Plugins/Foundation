package host.bisquit.space.fixture

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus
import host.bisquit.space.BisquitSpace
import host.bisquit.space.fluid.pipe.FluidPipes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import net.neoforged.neoforge.attachment.AttachmentType
import com.mojang.serialization.Codec
import net.minecraft.world.level.block.state.BlockState

/** Functional blocks that belong to no larger system: vacuum glass, grating, lighting panels, geysers, torches that need oxygen, and others. */
object FixtureFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, BisquitSpace.ID)
    val panelBases = attachments.register("lighting_panel_bases") { -> AttachmentType.builder { -> emptyMap<String, BlockState>() }.serialize(Codec.unboundedMap(Codec.STRING, BlockState.CODEC)).copyOnDeath().build() }
    override val gameTests = listOf(host.bisquit.space.fixture.test.FixtureGameTests::class.java)
    override fun register(modBus: IEventBus) {
        FixtureEntities.register(modBus)
        FixtureParticles.register(modBus)
        attachments.register(modBus)
        FixtureMachines.register(modBus)
        modBus.addListener { event: net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent ->
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, FixtureMachines.COMPRESSOR.get()) { machine, side -> machine.sidedItems(side) }
            FixtureMachines.registerCapabilities(event)
        }
        modBus.addListener { event: BlockEntityTypeAddBlocksEvent -> event.modify(FluidPipes.PIPE.get(), BuiltInRegistries.BLOCK.get(BisquitSpace.id("walkway_pipe"))) }
        NeoForge.EVENT_BUS.addListener(FixtureTorches::placed)
        if (FMLEnvironment.dist.isClient) host.bisquit.space.fixture.client.FixtureClient.register(modBus)
    }
}

object FixtureEntities {
    private val types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BisquitSpace.ID)
    val METEOR = types.register("fallen_meteor") { -> BlockEntityType.Builder.of(::MeteorBlockEntity, block("fallen_meteor")).build(null) }
    val PANEL = types.register("lighting_panel") { -> BlockEntityType.Builder.of(::LightingPanelEntity, *listOf("square_lighting_panel", "spotlight_lighting_panel", "linear_lighting_panel", "dark_lighting_panel", "dark_diagonal_lighting_panel").map(::block).toTypedArray()).build(null) }
    val SPOUT = types.register("venus_vapor_spout") { -> BlockEntityType.Builder.of(::VaporSpoutEntity, block("venus_vapor_spout")).build(null) }
    val CRYSTAL = types.register("enceladus_crystal") { -> BlockEntityType.Builder.of(::CrystalBlockEntity, block("enceladus_crystal")).build(null) }
    private fun block(id: String) = BuiltInRegistries.BLOCK.get(BisquitSpace.id(id))
    fun register(bus: IEventBus) = types.register(bus)
}
