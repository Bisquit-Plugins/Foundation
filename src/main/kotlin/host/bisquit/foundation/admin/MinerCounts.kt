package host.bisquit.foundation.admin

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.miner.MinerOwnerData
import host.bisquit.foundation.miner.MinerOwners
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import java.util.WeakHashMap

/** The counter can be corrected without deleting ownership records or waking fictitious miners. */
object MinerCounts {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)
    private val adjustment = attachments.register("miner_count_adjustment") { ->
        AttachmentType.builder { -> 0 }.serialize(Codec.INT.fieldOf("value")).copyOnDeath().build()
    }
    private val owners = WeakHashMap<MinerOwnerData, Int>()

    fun register(modBus: IEventBus) = attachments.register(modBus)

    fun adjustment(data: MinerOwnerData) = owners[data] ?: 0

    fun set(player: ServerPlayer, count: Int) {
        val data = player.getData(MinerOwners.DATA)
        val correction = count - data.miners.values.count { !it.creative }
        player.setData(adjustment, correction)
        owners[data] = correction
    }

    fun onLogin(event: PlayerEvent.PlayerLoggedInEvent) = bind(event.entity as? ServerPlayer)

    fun onClone(event: PlayerEvent.Clone) = bind(event.entity as? ServerPlayer)

    private fun bind(player: ServerPlayer?) {
        if (player != null) owners[player.getData(MinerOwners.DATA)] = player.getData(adjustment)
    }
}
