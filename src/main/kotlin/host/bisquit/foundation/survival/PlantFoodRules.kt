package host.bisquit.foundation.survival

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.environment
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.Environment
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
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
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.level.ChunkEvent
import net.neoforged.neoforge.event.level.LevelEvent
import java.util.WeakHashMap

internal object PlantFoodRules {
    private val chunks = WeakHashMap<ServerLevel, MutableSet<ChunkPos>>()
    private val spaceFood: TagKey<Item> = TagKey.create(Registries.ITEM, Foundation.id("space_food"))

    fun register() {
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Load ->
            (event.level as? ServerLevel)?.let { chunks.getOrPut(it, ::linkedSetOf).add(event.chunk.pos) }
        }
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Unload ->
            (event.level as? ServerLevel)?.let { chunks[it]?.remove(event.chunk.pos) }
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

    fun tickPlants(player: Player, environment: Environment?) {
        val world = player.level() as? ServerLevel ?: return
        if (!AdminConfig.enableOxygenForPlantsAndFoods.get() || environment == null || environment.atmosphere.breathable ||
            Atmosphere.Gas.OXYGEN in environment.atmosphere.gases) return
        val temperature = environment.thermalModifier(world)
        val thermal = temperature > 2f || temperature < -1.2f
        for (chunk in chunks[world].orEmpty().toList()) {
            if (!world.shouldTickBlocksAt(chunk.toLong())) continue
            val x = chunk.minBlockX + world.random.nextInt(16)
            val z = chunk.minBlockZ + world.random.nextInt(16)
            var pos = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos(x, 0, z))
            var scanned = 0
            while (scanned++ < pos.y) {
                if (world.getBlockState(pos).isAir) {
                    if (world.random.nextInt(8) == 0) pos = pos.below()
                    continue
                }
                decayPlant(world, pos, thermal)
                pos = pos.below()
            }
        }
    }

    fun decayPlant(world: Level, pos: BlockPos, thermal: Boolean) {
        val state = world.getBlockState(pos)
        if (!state.`is`(BlockTags.LEAVES) && (state.block !is BushBlock || state.`is`(Blocks.DEAD_BUSH))) return
        val air = Breathability.sourcedAir(world, AABB(pos))
        if (air == Air.CONDITIONED || !thermal && air == Air.BREATHABLE) return
        val replacement = if (state.`is`(BlockTags.LEAVES)) BuiltInRegistries.BLOCK.get(Foundation.id("dry_leaves"))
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
