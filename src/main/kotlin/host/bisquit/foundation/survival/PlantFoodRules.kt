package host.bisquit.foundation.survival

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.environment
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.Environment
import net.minecraft.ChatFormatting
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.level.ChunkEvent
import net.neoforged.neoforge.event.level.LevelEvent
import java.util.WeakHashMap
import kotlin.math.floor
import kotlin.math.ln

internal object PlantFoodRules {
    private const val SLICES = 20
    private val LN_STAY = ln(7.0 / 8.0)

    private class Chunks {
        val loaded = LongLinkedOpenHashSet()
        var snapshot = LongArray(0)
    }

    private val chunks = WeakHashMap<ServerLevel, Chunks>()
    private val spaceFood: TagKey<Item> = TagKey.create(Registries.ITEM, Foundation.id("space_food"))

    fun register() {
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Load ->
            (event.level as? ServerLevel)?.let { chunks.getOrPut(it, ::Chunks).loaded.add(event.chunk.pos.toLong()) }
        }
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Unload ->
            (event.level as? ServerLevel)?.let { chunks[it]?.loaded?.remove(event.chunk.pos.toLong()) }
        }
        NeoForge.EVENT_BUS.addListener { event: LevelEvent.Unload -> chunks.remove(event.level) }
        NeoForge.EVENT_BUS.addListener { event: PlayerInteractEvent.RightClickItem ->
            if (foodBlocked(event.entity, event.itemStack)) {
                event.isCanceled = true
                event.cancellationResult = InteractionResult.FAIL
            }
        }
        NeoForge.EVENT_BUS.addListener { event: PlayerInteractEvent.RightClickBlock ->
            if (foodBlocked(event.entity, event.itemStack)) {
                event.isCanceled = true
                event.cancellationResult = InteractionResult.FAIL
            }
        }
    }

    fun foodBlocked(player: Player, stack: ItemStack, environment: Environment? = player.level().environment): Boolean {
        if (player.level().isClientSide || player.isCreative || !AdminConfig.enableOxygenForPlantsAndFoods.get() ||
            environment == null || environment.atmosphere.breathable || !stack.has(DataComponents.FOOD) || stack.`is`(spaceFood)) return false
        if (Breathability.sourcedAir(player.level(), headBounds(player)) != Air.NONE) return false
        player.sendSystemMessage(Component.translatable("message.foundation.food_needs_oxygen").withStyle(ChatFormatting.DARK_RED))
        return true
    }

    /**
     * Each tick of a space level without oxygen, every ticking chunk has one random column walked down from its top
     * for plants to dry out, as GalaxySpace did for one player. The chunks are split into [SLICES] groups that take
     * turns, each walking [SLICES] columns, so the rate per chunk stays the same however many players are online.
     */
    fun tickPlants(world: ServerLevel, environment: Environment?) {
        if (environment == null || environment.atmosphere.breathable || Atmosphere.Gas.OXYGEN in environment.atmosphere.gases ||
            !AdminConfig.enableOxygenForPlantsAndFoods.get() || world.players().isEmpty()) return
        val tracked = chunks[world] ?: return
        val slice = (world.gameTime % SLICES).toInt()
        if (slice == 0) tracked.snapshot = tracked.loaded.toLongArray()
        val temperature = environment.thermalModifier(world)
        val thermal = temperature > 2f || temperature < -1.2f
        val snapshot = tracked.snapshot
        for (index in slice until snapshot.size step SLICES) {
            val chunk = snapshot[index]
            if (!world.shouldTickBlocksAt(chunk)) continue
            repeat(SLICES) { walkColumn(world, ChunkPos.getX(chunk) shl 4, ChunkPos.getZ(chunk) shl 4, thermal) }
        }
    }

    /**
     * Walks down from the top of a random column with a step budget of the current height, stopping at the first solid
     * block that is not a plant. Every plant on the way is checked; each air block uses up a geometric number of steps
     * (one in eight moves on), the cost of the original loop rolling a die per step, without reading the block again.
     */
    private fun walkColumn(world: ServerLevel, minX: Int, minZ: Int, thermal: Boolean) {
        val random = world.random
        val pos = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos(minX + random.nextInt(16), 0, minZ + random.nextInt(16)))
            .mutable()
        var scanned = 0
        while (scanned < pos.y) {
            val state = world.getBlockState(pos)
            if (state.isAir) {
                scanned += 1 + floor(ln(1.0 - random.nextDouble()) / LN_STAY).toInt()
                if (scanned > pos.y) return
            } else {
                scanned++
                if (decays(state)) decayPlant(world, pos.immutable(), thermal, state) else if (state.isSolid) return
            }
            pos.move(Direction.DOWN)
        }
    }

    private fun decays(state: BlockState) = state.`is`(BlockTags.LEAVES) || state.block is BushBlock && !state.`is`(Blocks.DEAD_BUSH)

    fun decayPlant(world: Level, pos: BlockPos, thermal: Boolean, state: BlockState = world.getBlockState(pos)) {
        if (!decays(state)) return
        val air = Breathability.sourcedAir(world, AABB(pos))
        if (air == Air.CONDITIONED || !thermal && air == Air.BREATHABLE) return
        val replacement = if (state.`is`(BlockTags.LEAVES)) BuiltInRegistries.BLOCK.getValue(Foundation.id("dry_leaves"))
            else if (world.getBlockState(pos.below()).isCollisionShapeFullBlock(world, pos.below())) Blocks.DEAD_BUSH else Blocks.AIR
        world.setBlockAndUpdate(pos, replacement.defaultBlockState())
    }
}

internal fun headBounds(player: Player): AABB {
    val radius = minOf(player.bbWidth, player.bbHeight) / 2.0
    val padding = if (BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(player.blockPosition()).block) == Foundation.id("air_lock_seal"))
        .75 else 0.0
    val eye = player.eyePosition
    return AABB(eye.x - radius - padding, eye.y - radius, eye.z - radius - padding,
        eye.x + radius + padding, eye.y + radius, eye.z + radius + padding)
}
