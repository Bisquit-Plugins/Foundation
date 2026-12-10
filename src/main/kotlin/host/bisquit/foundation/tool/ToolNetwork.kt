package host.bisquit.foundation.tool

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.tool.client.ToolClient
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.Vec3
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

internal data class ChecklistPayload(val state: ChecklistState, val open: Boolean = false) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<ChecklistPayload>(Foundation.id("checklist"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, ChecklistPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf): ChecklistPayload {
                val open = buffer.readBoolean()
                val count = buffer.readVarInt()
                require(count in 0..256)
                return ChecklistPayload(ChecklistState(List(count) { buffer.readUtf(128) }.toSet()), open)
            }
            override fun encode(buffer: RegistryFriendlyByteBuf, value: ChecklistPayload) {
                buffer.writeBoolean(value.open)
                buffer.writeVarInt(value.state.checked.size)
                value.state.checked.sorted().forEach { buffer.writeUtf(it, 128) }
            }
        }
    }
}

internal data class DungeonTargetPayload(val dimension: Identifier, val target: BlockPos?) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<DungeonTargetPayload>(Foundation.id("dungeon_target"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, DungeonTargetPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf) = DungeonTargetPayload(buffer.readIdentifier(),
                if (buffer.readBoolean()) buffer.readBlockPos() else null)
            override fun encode(buffer: RegistryFriendlyByteBuf, value: DungeonTargetPayload) {
                buffer.writeIdentifier(value.dimension)
                buffer.writeBoolean(value.target != null)
                value.target?.let(buffer::writeBlockPos)
            }
        }
    }
}

/** Prints to append to a chunk (or to replace its list when [replace]), and grounds whose prints were removed. */
internal data class FootprintsPayload(
    val dimension: Identifier,
    val chunk: Long,
    val prints: List<Footprint>,
    val removed: List<BlockPos> = emptyList(),
    val replace: Boolean = false,
) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<FootprintsPayload>(Foundation.id("footprints"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, FootprintsPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf): FootprintsPayload {
                val dimension = buffer.readIdentifier()
                val chunk = buffer.readLong()
                val replace = buffer.readBoolean()
                val count = buffer.readVarInt()
                require(count in 0..65536)
                val prints = List(count) {
                    Footprint(Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), buffer.readFloat(), buffer.readLong(), buffer.readBlockPos())
                }
                val removedCount = buffer.readVarInt()
                require(removedCount in 0..65536)
                return FootprintsPayload(dimension, chunk, prints, List(removedCount) { buffer.readBlockPos() }, replace)
            }
            override fun encode(buffer: RegistryFriendlyByteBuf, value: FootprintsPayload) {
                buffer.writeIdentifier(value.dimension)
                buffer.writeLong(value.chunk)
                buffer.writeBoolean(value.replace)
                buffer.writeVarInt(value.prints.size)
                value.prints.forEach {
                    buffer.writeDouble(it.position.x)
                    buffer.writeDouble(it.position.y)
                    buffer.writeDouble(it.position.z)
                    buffer.writeFloat(it.rotation)
                    buffer.writeLong(it.created)
                    buffer.writeBlockPos(it.ground)
                }
                buffer.writeVarInt(value.removed.size)
                value.removed.forEach(buffer::writeBlockPos)
            }
        }
    }
}

internal fun registerToolPayloads(event: RegisterPayloadHandlersEvent) {
    val registrar = event.registrar("1")
    registrar.playBidirectional(
        ChecklistPayload.TYPE,
        ChecklistPayload.CODEC,
        { payload, context ->
            val player = context.player()
            if (player.isAlive && !player.isSpectator && payload.state.checked.size <= 256 &&
                payload.state.checked.all { it.length <= 128 } &&
                (player.mainHandItem.item is PrelaunchChecklistItem || player.offhandItem.item is PrelaunchChecklistItem)) {
                val keys = checklistSections(player.level()).flatMap { section -> listOf(section.id) + section.entries.map { "${section.id}.$it" } }.toSet()
                val stack = if (player.mainHandItem.item is PrelaunchChecklistItem) player.mainHandItem else player.offhandItem
                saveChecklist(stack, ChecklistState(payload.state.checked.intersect(keys)))
            }
        },
        { payload, _ ->
            if (FMLEnvironment.getDist().isClient) ToolClient.checklist(payload)
        },
    )
    registrar.playToClient(DungeonTargetPayload.TYPE, DungeonTargetPayload.CODEC) { payload, _ ->
        if (FMLEnvironment.getDist().isClient) ToolClient.dungeon(payload)
    }
    registrar.playToClient(FootprintsPayload.TYPE, FootprintsPayload.CODEC) { payload, _ ->
        if (FMLEnvironment.getDist().isClient) ToolClient.footprints(payload)
    }
}
