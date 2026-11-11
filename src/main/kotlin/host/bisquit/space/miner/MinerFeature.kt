package host.bisquit.space.miner

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.miner.client.MinerClient
import host.bisquit.space.miner.test.MinerGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent
import net.neoforged.neoforge.registries.DeferredRegister

/** The astro miner and its base. */
object MinerFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, BisquitSpace.ID)
    val MINER = entities.register("astro_miner") { ->
        EntityType.Builder.of(::AstroMiner, MobCategory.MISC).sized(2.6f, 1.8f).fireImmune()
            .clientTrackingRange(80 / 16).updateInterval(1).build("bisquitspace:astro_miner")
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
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
        if (FMLEnvironment.dist.isClient) MinerClient.register(modBus)
    }

    override val gameTests = listOf(MinerGameTests::class.java)
}
