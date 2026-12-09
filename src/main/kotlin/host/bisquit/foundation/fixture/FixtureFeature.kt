package host.bisquit.foundation.fixture

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.fixture.client.FixtureClient
import host.bisquit.foundation.fixture.test.FixtureGameTests
import host.bisquit.foundation.fluid.pipe.FluidPipes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

object FixtureFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)
    val panelBases = attachments.register("lighting_panel_bases") { -> AttachmentType.builder { -> emptyMap<String,
        BlockState>() }.serialize(Codec.unboundedMap(Codec.STRING, BlockState.CODEC).fieldOf("bases")).copyOnDeath().build() }
    override val gameTests = listOf(FixtureGameTests::class.java)
    override fun register(modBus: IEventBus) {
        FixtureEntities.register(modBus)
        FixtureParticles.register(modBus)
        attachments.register(modBus)
        FixtureMachines.register(modBus)
        modBus.addListener(FixtureMachines::registerCapabilities)
        modBus.addListener { event: BlockEntityTypeAddBlocksEvent -> event.modify(FluidPipes.PIPE.get(),
            BuiltInRegistries.BLOCK.getValue(Foundation.id("fluid_pipe_walkway"))) }
        NeoForge.EVENT_BUS.addListener(FixtureTorches::placed)
        if (FMLEnvironment.getDist().isClient) FixtureClient.register(modBus)
    }
}

object FixtureEntities {
    private val types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    val METEOR = types.register("fallen_meteor") { -> BlockEntityType(::MeteorBlockEntity, block("fallen_meteor")) }
    val PANEL = types.register("lighting_panel") { -> BlockEntityType(::LightingPanelEntity, *listOf("square_lighting_panel",
        "spotlight_lighting_panel", "linear_lighting_panel", "dark_lighting_panel", "dark_diagonal_lighting_panel").map(::block).toTypedArray()) }
    val SPOUT = types.register("venus_vapor_spout") { -> BlockEntityType(::VaporSpoutEntity, block("venus_vapor_spout")) }
    val CRYSTAL = types.register("enceladus_crystal") { -> BlockEntityType(::CrystalBlockEntity, block("enceladus_crystal")) }
    private fun block(id: String) = BuiltInRegistries.BLOCK.getValue(Foundation.id(id))
    fun register(bus: IEventBus) = types.register(bus)
}
