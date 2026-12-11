package host.bisquit.foundation.miner.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.miner.AstroMiner
import host.bisquit.foundation.miner.MinerFeature
import host.bisquit.foundation.miner.MinerMachines
import host.bisquit.foundation.miner.MinerState
import net.minecraft.client.Minecraft
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent
import java.util.UUID

internal object MinerClient {
    private val sounds = mutableMapOf<UUID, MinerSound>()
    private val miners = mutableSetOf<AstroMiner>()

    fun register(bus: IEventBus) {
        ClientRegistration.screens(bus) { event -> event.register(MinerMachines.MENU.get(), ::MinerScreen) }
        ClientRegistration.renderers(bus) { event ->
            event.registerEntityRenderer(MinerFeature.MINER.get(), ::MinerRenderer)
            event.registerBlockEntityRenderer(MinerMachines.BASE.get()) { MinerBaseRenderer() }
        }
        bus.addListener { event: AddClientReloadListenersEvent ->
            event.addListener(Foundation.id("miner_models"), ResourceManagerReloadListener { MinerModels.clear() })
        }
        bus.addListener { event: RegisterRenderPipelinesEvent ->
            event.registerDynamicPipelines { registrar, _ -> registrar.registerVariant(MinerModels.EFFECT, MinerModels::effectPipeline) }
        }
        NeoForge.EVENT_BUS.addListener(::tick)
        NeoForge.EVENT_BUS.addListener { event: EntityJoinLevelEvent ->
            val miner = event.entity
            if (miner is AstroMiner && event.level.isClientSide) miners += miner
        }
        NeoForge.EVENT_BUS.addListener { event: EntityLeaveLevelEvent -> if (event.level.isClientSide) miners.remove(event.entity) }
    }

    private fun tick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        sounds.entries.removeIf { it.value.isStopped }
        val level = client.level
        miners.removeIf { it.isRemoved || it.level() !== level }
        if (level == null) {
            sounds.values.forEach(MinerSound::finish)
            sounds.clear()
            return
        }
        for (entity in miners) {
            if (entity.displayState.id < MinerState.ATBASE.id) continue
            if (entity.uuid !in sounds) {
                val sound = MinerSound(entity)
                sounds[entity.uuid] = sound
                client.soundManager.play(sound)
            }
        }
    }
}
