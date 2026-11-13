package host.bisquit.foundation.tool

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.space.celestialBody
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderSet
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.Level
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.network.PacketDistributor
import java.util.WeakHashMap
import kotlin.math.atan2

/** Compass heading in radians relative to the player's yaw, with zero pointing straight ahead. */
fun dungeonDirection(position: Vec3, target: BlockPos, yaw: Float): Double =
    atan2(-(target.x + 0.5 - position.x), target.z + 0.5 - position.z) - Math.toRadians(yaw.toDouble())

class DungeonFinderItem(properties: Properties) : Item(properties) {
    private data class Located(val regions: List<FinderRegion>, val target: BlockPos?)
    private class PlayerLocations {
        val dimensions = mutableMapOf<ResourceKey<Level>, Located>()
        var lastSearch = Long.MIN_VALUE
        var sent: DungeonTargetPayload? = null
    }
    private val locations = WeakHashMap<ServerPlayer, PlayerLocations>()

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)
    }

    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slot: Int, selected: Boolean) {
        val player = entity as? ServerPlayer ?: return
        if (player.tickCount % (if (selected) 10 else 30) != 0) return
        val serverLevel = player.serverLevel()
        val cache = locations.getOrPut(player, ::PlayerLocations)
        val previous = cache.dimensions[level.dimension()]
        val origin = player.blockPosition()
        val body = level.celestialBody?.key()?.location()?.path
        val key = ResourceKey.create(Registries.STRUCTURE, Foundation.id("${body}_dungeon"))
        val structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key).orElse(null)
        val placements = structure?.let { serverLevel.chunkSource.generatorState.getPlacementsForStructure(it) }.orEmpty()
        val regions = placements.mapNotNull { placement ->
            (placement as? RandomSpreadStructurePlacement)?.let { finderRegion(origin, it.spacing()) }
        }.takeIf { placements.size == 1 && it.size == 1 } ?: listOf(finderRegion(origin, 1))
        val now = player.server.overworld().gameTime
        val located = if (previous != null && previous.regions == regions ||
            cache.lastSearch != Long.MIN_VALUE && now - cache.lastSearch < 20) previous else {
            val target = structure?.let {
                serverLevel.chunkSource.generator.findNearestMapStructure(serverLevel, HolderSet.direct<Structure>(it), origin, 100, false)?.first
            }
            cache.lastSearch = now
            Located(regions, target).also { cache.dimensions[level.dimension()] = it }
        }
        val payload = DungeonTargetPayload(level.dimension().location(), located?.target)
        if (cache.sent != payload) {
            PacketDistributor.sendToPlayer(player, payload)
            cache.sent = payload
        }
    }
}

internal data class FinderRegion(val spacing: Int, val x: Int, val z: Int)

/** Every random-spread search ring visits the same candidates until a placement region boundary is crossed. */
internal fun finderRegion(origin: BlockPos, spacing: Int) = FinderRegion(spacing,
    Math.floorDiv(origin.x shr 4, spacing), Math.floorDiv(origin.z shr 4, spacing))
