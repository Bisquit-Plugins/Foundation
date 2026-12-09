package host.bisquit.foundation.display

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.display.client.DisplayClient
import io.netty.buffer.ByteBuf
import net.minecraft.core.BlockPos
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.ChunkPos
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import kotlin.jvm.optionals.getOrNull

/** RGB of one changed [region] of the map image; a full image is 371,712 bytes, below the 1,048,576-byte payload limit. */
internal data class DisplayMapPayload(val dimension: Identifier, val pos: BlockPos, val width: Int, val height: Int,
    val region: MapRegion, val rgb: ByteArray) : CustomPacketPayload {
    override fun type() = TYPE
    val valid get() = region.x >= 0 && region.y >= 0 && region.width > 0 && region.height > 0 &&
        region.x + region.width <= DisplayMap.SIZE && region.y + region.height <= DisplayMap.SIZE &&
        rgb.size == region.width * region.height * 3
    companion object {
        val TYPE = CustomPacketPayload.Type<DisplayMapPayload>(Foundation.id("display_map"))
        val CODEC: StreamCodec<FriendlyByteBuf, DisplayMapPayload> = StreamCodec.of(
            { buffer, data ->
                buffer.writeIdentifier(data.dimension)
                buffer.writeBlockPos(data.pos)
                buffer.writeVarInt(data.width)
                buffer.writeVarInt(data.height)
                buffer.writeVarInt(data.region.x)
                buffer.writeVarInt(data.region.y)
                buffer.writeVarInt(data.region.width)
                buffer.writeVarInt(data.region.height)
                buffer.writeByteArray(data.rgb)
            },
            { buffer -> DisplayMapPayload(buffer.readIdentifier(), buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt(),
                MapRegion(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()),
                buffer.readByteArray(DisplayMap.IMAGE_BYTES)) },
        )
    }
}

internal data class RequestDisplayMap(val pos: BlockPos) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<RequestDisplayMap>(Foundation.id("request_display_map"))
        val CODEC: StreamCodec<ByteBuf, RequestDisplayMap> = BlockPos.STREAM_CODEC.map(::RequestDisplayMap, RequestDisplayMap::pos)
    }
}

internal object DisplayNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToClient(DisplayMapPayload.TYPE, DisplayMapPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.getDist().isClient) DisplayClient.receive(payload)
        }
        registrar.playToServer(RequestDisplayMap.TYPE, RequestDisplayMap.CODEC) { payload, context ->
            val player = context.player() as? ServerPlayer ?: return@playToServer
            val level = player.level()
            if (!player.isAlive || !level.isLoaded(payload.pos) || !payload.pos.closerToCenterThan(player.position(), (DisplayBlockEntity.VIEW_DISTANCE + DisplayBlockEntity.MAX_SIZE).toDouble())) return@playToServer
            if (player !in level.chunkSource.chunkMap.getPlayers(ChunkPos.containing(payload.pos), false)) return@playToServer
            val screen = level.getBlockEntity(payload.pos) as? DisplayBlockEntity ?: return@playToServer
            if (screen.isCorner && screen.channel == 1 && screen.mapPixels != null) {
                val key = "foundation:display_request"
                val now = level.server.overworld().gameTime
                if (player.persistentData.getLong(key).getOrNull()?.let { now - it < 20 } == true) return@playToServer
                player.persistentData.putLong(key, now)
                sendMap(screen, player)
            }
        }
    }

    fun sendMap(screen: DisplayBlockEntity, player: ServerPlayer? = null, region: MapRegion = DisplayMap.FULL) {
        val level = screen.level as? ServerLevel ?: return
        val pixels = screen.mapPixels ?: return
        val payload = DisplayMapPayload(level.dimension().identifier(), screen.blockPos, screen.width, screen.height, region,
            DisplayMap.encode(pixels, region))
        if (player == null) PacketDistributor.sendToPlayersTrackingChunk(level, ChunkPos.containing(screen.blockPos), payload)
        else PacketDistributor.sendToPlayer(player, payload)
    }
}
