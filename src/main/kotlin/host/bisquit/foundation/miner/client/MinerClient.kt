package host.bisquit.foundation.miner.client

import host.bisquit.foundation.miner.AstroMiner
import host.bisquit.foundation.miner.MinerFeature
import host.bisquit.foundation.miner.MinerMachines
import host.bisquit.foundation.miner.MinerState
import net.minecraft.client.Minecraft
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.common.NeoForge
import java.util.UUID

internal object MinerClient {
    private val sounds = mutableMapOf<UUID, MinerSound>()

    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent -> event.register(MinerMachines.MENU.get(), ::MinerScreen) }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerEntityRenderer(MinerFeature.MINER.get(), ::MinerRenderer)
            event.registerBlockEntityRenderer(MinerMachines.BASE.get()) { MinerBaseRenderer() }
        }
        bus.addListener { event: RegisterClientReloadListenersEvent ->
            event.registerReloadListener(ResourceManagerReloadListener { MinerModels.clear() })
        }
        NeoForge.EVENT_BUS.addListener(::tick)
    }

    private fun tick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        sounds.entries.removeIf { it.value.isStopped }
        val level = client.level
        if (level == null) {
            sounds.values.forEach(MinerSound::finish)
            sounds.clear()
            return
        }
        for (entity in level.entitiesForRendering()) {
            if (entity !is AstroMiner || entity.displayState.id < MinerState.ATBASE.id || entity.isRemoved) continue
            if (entity.uuid !in sounds) {
                val sound = MinerSound(entity)
                sounds[entity.uuid] = sound
                client.soundManager.play(sound)
            }
        }
    }
}
