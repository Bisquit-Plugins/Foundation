package host.bisquit.foundation.miner

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.MinerCounts
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.util.ValueIOSerializable
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import java.util.UUID

data class OwnedMiner(val dimension: Identifier, val chunk: Long, val creative: Boolean)

class MinerOwnerData : ValueIOSerializable {
    val miners = linkedMapOf<UUID, OwnedMiner>()
    val count get() = miners.values.count { !it.creative } + MinerCounts.adjustment(this)

    override fun serialize(output: ValueOutput) {
        val list = output.list("Miners", ENTRY)
        miners.forEach { (id, miner) -> list.add(id to miner) }
    }

    override fun deserialize(input: ValueInput) {
        miners.clear()
        input.listOrEmpty("Miners", ENTRY).forEach { (id, miner) -> miners[id] = miner }
    }

    private companion object {
        val ENTRY: Codec<Pair<UUID, OwnedMiner>> = RecordCodecBuilder.create { instance ->
            instance.group(
                UUIDUtil.CODEC.fieldOf("Id").forGetter { it.first },
                Identifier.CODEC.fieldOf("Dimension").forGetter { it.second.dimension },
                Codec.LONG.fieldOf("Chunk").forGetter { it.second.chunk },
                Codec.BOOL.fieldOf("Creative").forGetter { it.second.creative },
            ).apply(instance) { id, dimension, chunk, creative -> id to OwnedMiner(dimension, chunk, creative) }
        }
    }
}

/** Miners destroyed while their owner was offline, by owner. */
private class LostMiners(private val byOwner: MutableMap<UUID, MutableSet<UUID>> = mutableMapOf()) : SavedData() {
    fun add(owner: UUID, miner: UUID) {
        byOwner.getOrPut(owner, ::mutableSetOf) += miner
        setDirty()
    }

    fun take(owner: UUID): Set<UUID> = byOwner.remove(owner).orEmpty().also { if (it.isNotEmpty()) setDirty() }

    companion object {
        private val CODEC: Codec<LostMiners> = Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC.listOf()).xmap(
            { saved -> LostMiners(saved.mapValuesTo(mutableMapOf()) { it.value.toMutableSet() }) },
            { lost -> lost.byOwner.mapValues { it.value.toList() } },
        )
        private val TYPE = SavedDataType(Foundation.id("lost_miners"), ::LostMiners, CODEC)

        fun of(level: ServerLevel): LostMiners = level.server.overworld().dataStorage.computeIfAbsent(TYPE)
    }
}

object MinerOwners {
    val LIMIT get() = AdminConfig.minerLimit.get()
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)
    val DATA = attachments.register("astro_miners") { -> AttachmentType.serializable { -> MinerOwnerData() }.copyOnDeath().build() }

    fun register(bus: IEventBus) = attachments.register(bus)

    fun remember(player: ServerPlayer, miner: AstroMiner) {
        val miners = player.getData(DATA).miners
        val record = OwnedMiner(miner.level().dimension().identifier(), miner.chunkPosition().pack(), miner.spawnedInCreative)
        if (miners[miner.uuid] != record) miners[miner.uuid] = record
    }

    /** Drops a destroyed miner from its owner's records, at once if the owner is online or else at their next login. */
    fun forget(level: ServerLevel, ownerId: UUID?, owner: ServerPlayer?, miner: UUID) {
        if (owner != null) owner.getData(DATA).miners.remove(miner)
        else if (ownerId != null) LostMiners.of(level).add(ownerId, miner)
    }

    fun login(event: PlayerEvent.PlayerLoggedInEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val miners = player.getData(DATA).miners
        LostMiners.of(player.level()).take(player.uuid).forEach(miners::remove)
        for ((id, record) in miners) {
            val level = player.level().server.getLevel(ResourceKey.create(Registries.DIMENSION, record.dimension)) ?: continue
            MinerTickets.wake(level, id, record.chunk)
        }
    }

    fun logout(event: PlayerEvent.PlayerLoggedOutEvent) {
        val player = event.entity as? ServerPlayer ?: return
        for ((id, record) in player.getData(DATA).miners) {
            val level = player.level().server.getLevel(ResourceKey.create(Registries.DIMENSION, record.dimension)) ?: continue
            val miner = level.getEntity(id) as? AstroMiner
            if (miner != null) {
                remember(player, miner)
                miner.goOffline()
            } else MinerTickets.release(level, id)
        }
    }
}
