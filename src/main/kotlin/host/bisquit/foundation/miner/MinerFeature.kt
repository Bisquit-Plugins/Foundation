package host.bisquit.foundation.miner

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.miner.client.MinerClient
import host.bisquit.foundation.miner.test.MinerGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

object MinerFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    private val serializers = DeferredRegister.create(NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, Foundation.ID)
    val MINER = entities.register("astro_miner") { id ->
        EntityType.Builder.of(::AstroMiner, MobCategory.MISC).sized(2.6f, 1.8f).fireImmune()
            .clientTrackingRange(80 / 16).updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE, id))
    }

    init { serializers.register("mined_blocks") { -> MinedBlocks.SERIALIZER } }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        serializers.register(modBus)
        MinerMachines.register(modBus)
        MinerMachines.types.register(modBus)
        MinerOwners.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            MinerMachines.registerCapabilities(event)
            MinerMachines.registerDockCapabilities(event)
        }
        modBus.addListener { event: RegisterTicketControllersEvent -> event.register(MinerTickets.controller) }
        MinerRules.registerTags()
        NeoForge.EVENT_BUS.addListener(MinerOwners::login)
        NeoForge.EVENT_BUS.addListener(MinerOwners::logout)
        if (FMLEnvironment.getDist().isClient) MinerClient.register(modBus)
    }

    override val gameTests = listOf(MinerGameTests::class.java)
}
