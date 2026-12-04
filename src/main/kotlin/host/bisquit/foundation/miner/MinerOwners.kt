package host.bisquit.foundation.miner

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.MinerCounts
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.nbt.Tag
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.saveddata.SavedData
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.util.INBTSerializable
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import java.util.UUID

data class OwnedMiner(val dimension: ResourceLocation, val chunk: Long, val creative: Boolean)

class MinerOwnerData : INBTSerializable<CompoundTag> {
    val miners = linkedMapOf<UUID, OwnedMiner>()
    val count get() = miners.values.count { !it.creative } + MinerCounts.adjustment(this)

    override fun serializeNBT(provider: HolderLookup.Provider) = CompoundTag().apply {
        put("Miners", ListTag().apply {
            for ((id, miner) in miners) add(CompoundTag().apply {
                putUUID("Id", id)
                putString("Dimension", miner.dimension.toString())
                putLong("Chunk", miner.chunk)
                putBoolean("Creative", miner.creative)
            })
        })
    }

    override fun deserializeNBT(provider: HolderLookup.Provider, tag: CompoundTag) {
        miners.clear()
        for (entry in tag.getList("Miners", 10)) {
            val data = entry as? CompoundTag ?: continue
            val dimension = ResourceLocation.tryParse(data.getString("Dimension")) ?: continue
            if (data.hasUUID("Id")) miners[data.getUUID("Id")] = OwnedMiner(dimension, data.getLong("Chunk"), data.getBoolean("Creative"))
        }
    }
}

/** Miners destroyed while their owner was offline, by owner. */
private class LostMiners : SavedData() {
    private val byOwner = mutableMapOf<UUID, MutableSet<UUID>>()

    fun add(owner: UUID, miner: UUID) {
        byOwner.getOrPut(owner, ::mutableSetOf) += miner
        setDirty()
    }

    fun take(owner: UUID): Set<UUID> = byOwner.remove(owner).orEmpty().also { if (it.isNotEmpty()) setDirty() }

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider) = tag.apply {
        for ((owner, miners) in byOwner) put(owner.toString(), ListTag().apply { miners.forEach { add(NbtUtils.createUUID(it)) } })
    }

    companion object {
        private val FACTORY = Factory(::LostMiners, { tag, _ ->
            LostMiners().apply {
                for (key in tag.allKeys) {
                    val owner = runCatching { UUID.fromString(key) }.getOrNull() ?: continue
                    byOwner[owner] = tag.getList(key, Tag.TAG_INT_ARRAY.toInt()).mapTo(mutableSetOf(), NbtUtils::loadUUID)
                }
            }
        })

        fun of(level: ServerLevel): LostMiners = level.server.overworld().dataStorage.computeIfAbsent(FACTORY, "foundation_lost_miners")
    }
}

object MinerOwners {
    val LIMIT get() = AdminConfig.minerLimit.get()
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)
    val DATA = attachments.register("astro_miners") { -> AttachmentType.serializable(::MinerOwnerData).copyOnDeath().build() }

    fun register(bus: IEventBus) = attachments.register(bus)

    fun remember(player: ServerPlayer, miner: AstroMiner) {
        val miners = player.getData(DATA).miners
        val record = OwnedMiner(miner.level().dimension().location(), miner.chunkPosition().toLong(), miner.spawnedInCreative)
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
        LostMiners.of(player.serverLevel()).take(player.uuid).forEach(miners::remove)
        for ((id, record) in miners) {
            val level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, record.dimension)) ?: continue
            MinerTickets.wake(level, id, record.chunk)
        }
    }

    fun logout(event: PlayerEvent.PlayerLoggedOutEvent) {
        val player = event.entity as? ServerPlayer ?: return
        for ((id, record) in player.getData(DATA).miners) {
            val level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, record.dimension)) ?: continue
            val miner = level.getEntity(id) as? AstroMiner
            if (miner != null) {
                remember(player, miner)
                miner.goOffline()
            } else MinerTickets.release(level, id)
        }
    }
}
