package host.bisquit.space.tool

import host.bisquit.space.BisquitSpace
import host.bisquit.space.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderSet
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.network.PacketDistributor
import java.util.WeakHashMap
import kotlin.math.atan2

/** Compass heading in radians relative to the player's yaw, with zero pointing straight ahead. */
fun dungeonDirection(position: Vec3, target: BlockPos, yaw: Float): Double =
    atan2(-(target.x + 0.5 - position.x), target.z + 0.5 - position.z) - Math.toRadians(yaw.toDouble())

class DungeonFinderItem(properties: Properties) : Item(properties) {
    private data class Located(val dimension: ResourceKey<Level>, val origin: BlockPos, val target: BlockPos?)
    private val locations = WeakHashMap<ServerPlayer, Located>()

    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slot: Int, selected: Boolean) {
        val player = entity as? ServerPlayer ?: return
        if (player.tickCount % (if (selected) 10 else 30) != 0) return
        val serverLevel = player.serverLevel()
        val previous = locations[player]
        val origin = player.blockPosition()
        val located = if (previous != null && previous.dimension == level.dimension() && ChunkPos(previous.origin) == ChunkPos(origin)) previous else {
            val body = level.celestialBody?.key()?.location()?.path
            val key = ResourceKey.create(Registries.STRUCTURE, BisquitSpace.id("${body}_dungeon"))
            val structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key).orElse(null)
            val target = structure?.let {
                serverLevel.chunkSource.generator.findNearestMapStructure(serverLevel, HolderSet.direct<Structure>(it), origin, 100, false)?.first
            }
            Located(level.dimension(), origin, target).also { locations[player] = it }
        }
        PacketDistributor.sendToPlayer(player, DungeonTargetPayload(level.dimension().location(), located.target))
    }
}
