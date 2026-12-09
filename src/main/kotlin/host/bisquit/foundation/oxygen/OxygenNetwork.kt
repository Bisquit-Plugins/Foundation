package host.bisquit.foundation.oxygen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.tool.SensorGlassesItem
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.entity.EquipmentSlot
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import java.util.WeakHashMap

data class LeakTracePayload(val sealer: BlockPos, val route: List<BlockPos>) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<LeakTracePayload>(Foundation.id("leak_trace"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, LeakTracePayload> {
            override fun encode(buffer: RegistryFriendlyByteBuf, value: LeakTracePayload) {
                buffer.writeBlockPos(value.sealer)
                require(value.route.size <= OxygenNetwork.MAX_ROUTE)
                buffer.writeVarInt(value.route.size)
                value.route.forEach(buffer::writeBlockPos)
            }

            override fun decode(buffer: RegistryFriendlyByteBuf): LeakTracePayload {
                val sealer = buffer.readBlockPos()
                val size = buffer.readVarInt()
                require(size in 0..OxygenNetwork.MAX_ROUTE)
                return LeakTracePayload(sealer, List(size) { buffer.readBlockPos() })
            }
        }
    }
}

object OxygenNetwork {
    const val TRACE_RANGE = 96.0
    const val MAX_ROUTE = 90
    var receiveTrace: (LeakTracePayload) -> Unit = {}
    /** The trace each player's client holds; clients keep a trace until replaced, so unchanged ones are not resent. */
    private val sentTraces = WeakHashMap<ServerPlayer, Pair<Identifier, LeakTracePayload>>()

    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1").playToClient(LeakTracePayload.TYPE, LeakTracePayload.CODEC) { payload, _ -> receiveTrace(payload) }
    }

    internal fun sendTraces(level: ServerLevel, sealers: Set<OxygenSealer>) {
        for (player in level.players()) {
            if (player.getItemBySlot(EquipmentSlot.HEAD).item !is SensorGlassesItem) continue
            val nearest = sealers.asSequence().filter { !it.isRemoved && it.blockPos.distToCenterSqr(player.position()) < TRACE_RANGE * TRACE_RANGE }
                .minByOrNull { it.blockPos.distToCenterSqr(player.position()) }
                ?.takeIf { player in level.chunkSource.chunkMap.getPlayers(ChunkPos.containing(it.blockPos), false) }
            val payload = if (nearest != null) LeakTracePayload(nearest.blockPos, if (nearest.sealed) emptyList() else nearest.leakTrace.take(MAX_ROUTE))
                else sentTraces[player]?.second?.copy(route = emptyList()) ?: continue
            val snapshot = level.dimension().identifier() to payload
            if (sentTraces.put(player, snapshot) != snapshot) PacketDistributor.sendToPlayer(player, payload)
        }
    }
}
