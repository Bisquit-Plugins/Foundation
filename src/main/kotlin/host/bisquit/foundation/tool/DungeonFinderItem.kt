package host.bisquit.foundation.tool

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.space.celestialBody
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.level.Level
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.levelgen.structure.StructureCheckResult
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.network.PacketDistributor
import java.util.Optional
import java.util.WeakHashMap
import java.util.function.Consumer
import kotlin.jvm.optionals.getOrNull
import kotlin.math.abs
import kotlin.math.atan2

/** Compass heading in radians relative to the player's yaw, with zero pointing straight ahead. */
fun dungeonDirection(position: Vec3, target: BlockPos, yaw: Float): Double =
    atan2(-(target.x + 0.5 - position.x), target.z + 0.5 - position.z) - Math.toRadians(yaw.toDouble())

class DungeonFinderItem(properties: Properties) : Item(properties) {
    private data class Located(val region: FinderRegion, val target: BlockPos?)
    private class PlayerLocations {
        val dimensions = mutableMapOf<ResourceKey<Level>, Located>()
        var lastSearch = Long.MIN_VALUE
        var sent: DungeonTargetPayload? = null
    }
    private class Dungeon(val structure: Structure, val placement: RandomSpreadStructurePlacement)
    private val locations = WeakHashMap<ServerPlayer, PlayerLocations>()
    private val dungeons = WeakHashMap<ServerLevel, Optional<Dungeon>>()

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>,
        flag: TooltipFlag) {
        tooltip.accept(Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC))
    }

    override fun inventoryTick(stack: ItemStack, level: ServerLevel, entity: Entity, slot: EquipmentSlot?) {
        val player = entity as? ServerPlayer ?: return
        if (player.tickCount % (if (slot == EquipmentSlot.MAINHAND) 10 else 30) != 0) return
        val serverLevel = player.level()
        val cache = locations.getOrPut(player, ::PlayerLocations)
        val previous = cache.dimensions[level.dimension()]
        val origin = player.blockPosition()
        val dungeon = dungeons.getOrPut(serverLevel) { Optional.ofNullable(dungeon(serverLevel)) }.getOrNull()
        val region = finderRegion(origin, dungeon?.placement?.spacing() ?: 1)
        val now = serverLevel.server.overworld().gameTime
        val located = if (previous != null && previous.region == region ||
            cache.lastSearch != Long.MIN_VALUE && now - cache.lastSearch < 20) previous else {
            cache.lastSearch = now
            Located(region, dungeon?.let { nearestStart(serverLevel, it, origin) }).also { cache.dimensions[level.dimension()] = it }
        }
        val payload = DungeonTargetPayload(level.dimension().identifier(), located?.target)
        if (cache.sent != payload) {
            PacketDistributor.sendToPlayer(player, payload)
            cache.sent = payload
        }
    }

    private fun dungeon(level: ServerLevel): Dungeon? {
        val body = level.celestialBody?.key()?.identifier()?.path ?: return null
        val structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
            .get(ResourceKey.create(Registries.STRUCTURE, Foundation.id("${body}_dungeon"))).getOrNull() ?: return null
        val placement = level.chunkSource.generatorState.getPlacementsForStructure(structure).singleOrNull() as? RandomSpreadStructurePlacement
            ?: return null
        return Dungeon(structure.value(), placement)
    }

    /**
     * The start vanilla's map-structure search would return, walking the same rings in the same order, but a candidate
     * whose chunk is not generated yet counts once the structure check says it would start there, instead of generating it.
     */
    private fun nearestStart(level: ServerLevel, dungeon: Dungeon, origin: BlockPos): BlockPos? {
        val seed = level.chunkSource.generatorState.levelSeed
        val spacing = dungeon.placement.spacing()
        val x = origin.x shr 4
        val z = origin.z shr 4
        for (radius in 0..SEARCH_RADIUS) for (dx in -radius..radius) for (dz in -radius..radius) {
            if (abs(dx) != radius && abs(dz) != radius) continue
            val chunk = dungeon.placement.getPotentialStructureChunk(seed, x + spacing * dx, z + spacing * dz)
            if (level.structureManager().checkStructurePresence(chunk, dungeon.structure, dungeon.placement, false) != StructureCheckResult.START_NOT_PRESENT)
                return dungeon.placement.getLocatePos(chunk)
        }
        return null
    }

    private companion object { const val SEARCH_RADIUS = 100 }
}

internal data class FinderRegion(val spacing: Int, val x: Int, val z: Int)

/** Every random-spread search ring visits the same candidates until a placement region boundary is crossed. */
internal fun finderRegion(origin: BlockPos, spacing: Int) = FinderRegion(spacing,
    Math.floorDiv(origin.x shr 4, spacing), Math.floorDiv(origin.z shr 4, spacing))
