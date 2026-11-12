package host.bisquit.space.content.mars

import com.mojang.serialization.MapCodec
import host.bisquit.space.core.block.FacingBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.util.valueproviders.UniformInt
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.DropExperienceBlock
import net.minecraft.world.level.block.FallingBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape

private fun LootParams.Builder.enchantmentLevel(enchantment: ResourceKey<Enchantment>): Int {
    val holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment)
    return getParameter(LootContextParams.TOOL).getEnchantmentLevel(holder)
}

/** Keeps the one-or-two desh drop rule independent of vanilla ore fortune multipliers. */
class DeshOreBlock(properties: Properties) : DropExperienceBlock(UniformInt.of(2, 5), properties) {
    override fun getDrops(state: BlockState, params: LootParams.Builder): List<ItemStack> =
        super.getDrops(state, params).map { stack ->
            if (params.enchantmentLevel(Enchantments.SILK_TOUCH) > 0) ItemStack(this, stack.count)
            else stack.apply {
                val fortune = params.enchantmentLevel(Enchantments.FORTUNE)
                count = if (fortune > 0 && params.level.random.nextFloat() < fortune * 0.29f - 0.25f) 2 else 1
            }
        }
}

class MarsStoneBlock(properties: Properties) : Block(properties) {
    override fun getDrops(state: BlockState, params: LootParams.Builder): List<ItemStack> =
        super.getDrops(state, params).map { stack ->
            if (params.enchantmentLevel(Enchantments.SILK_TOUCH) > 0) ItemStack(this, stack.count) else stack
        }
}

class ShapedFacingBlock(properties: Properties, private val shape: VoxelShape) : FacingBlock(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = shape
}

class SlimelingEggBlock : Block(Properties.of().mapColor(MapColor.STONE).strength(0.75f).requiresCorrectToolForDrops().noOcclusion()) {
    init {
        registerDefaultState(stateDefinition.any().setValue(BROKEN, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(BROKEN)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    companion object {
        val BROKEN: BooleanProperty = BooleanProperty.create("broken")
        private val SHAPE = box(4.0, 0.0, 4.0, 12.0, 10.0, 12.0)
    }
}

class CreeperEggBlock : FallingBlock(Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1f, 0f).noOcclusion()) {
    override fun codec(): MapCodec<CreeperEggBlock> = CODEC
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE
    override fun getDestroyProgress(state: BlockState, player: Player, level: BlockGetter, pos: BlockPos): Float =
        if (player.mainHandItem.`is`(MarsItems.STICKY_DESH_PICKAXE.get())) 0.2f else super.getDestroyProgress(state, player, level, pos)

    override fun canHarvestBlock(state: BlockState, level: BlockGetter, pos: BlockPos, player: Player) =
        player.mainHandItem.`is`(MarsItems.STICKY_DESH_PICKAXE.get())

    override fun getDrops(state: BlockState, params: LootParams.Builder): List<ItemStack> =
        if (params.getParameter(LootContextParams.TOOL).`is`(MarsItems.STICKY_DESH_PICKAXE.get())) super.getDrops(state, params) else emptyList()

    companion object {
        private val CODEC = MapCodec.unit(::CreeperEggBlock)
        private val SHAPE = box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0)
    }
}

class MarsBossSpawnerBlock : Block(Properties.of().mapColor(MapColor.STONE).strength(1000000f, 200000f).noCollission().noOcclusion()) {
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = Shapes.empty()
}

class CavernousVineBlock : Block(Properties.of().mapColor(MapColor.PLANT).strength(0.1f).sound(SoundType.GRASS).noCollission().noOcclusion().randomTicks().lightLevel { 15 }) {
    init {
        registerDefaultState(stateDefinition.any().setValue(SEGMENT, 0))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(SEGMENT)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? =
        if (context.clickedFace == Direction.DOWN && canSurvive(defaultBlockState(), context.level, context.clickedPos)) defaultBlockState() else null

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos): Boolean {
        val above = level.getBlockState(pos.above())
        return above.`is`(this) || above.isSolid
    }

    override fun updateShape(state: BlockState, direction: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState =
        if (direction == Direction.UP && !canSurvive(state, level, pos)) Blocks.AIR.defaultBlockState() else state

    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (!level.isEmptyBlock(pos.below()) || !level.isEmptyBlock(pos.below(2))) return
        var length = 0
        var cursor = pos
        while (level.getBlockState(cursor).`is`(this)) {
            length++
            cursor = cursor.above()
        }
        level.setBlockAndUpdate(pos.below(), defaultBlockState().setValue(SEGMENT, length % 3))
    }

    /**
     * Dimmer the further down the vine. The light engine asks from its own thread with the whole level: a blocking
     * chunk lookup there deadlocks the server, so the column is read from the chunk as the light engine sees it.
     */
    override fun getLightEmission(state: BlockState, level: BlockGetter, pos: BlockPos): Int {
        val column = if (level is Level) level.chunkSource.getChunkForLighting(SectionPos.blockToSectionCoord(pos.x), SectionPos.blockToSectionCoord(pos.z)) ?: return 15
        else level
        var length = 0
        var cursor = pos
        while (length < 5 && column.getBlockState(cursor).`is`(this)) {
            length++
            cursor = cursor.below()
        }
        return (19 - length * 4).coerceAtLeast(0)
    }

    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity) {
        if (entity !is LivingEntity || entity is Player && entity.abilities.flying) return
        entity.deltaMovement = entity.deltaMovement.multiply(1.0, 0.0, 1.0).add(0.0, 0.06, 0.0)
        entity.yRot += 0.4f
        if (!level.isClientSide) entity.addEffect(MobEffectInstance(MobEffects.POISON, 5, 20))
    }

    override fun isLadder(state: BlockState, level: LevelReader, pos: BlockPos, entity: LivingEntity) = true

    override fun getDrops(state: BlockState, params: LootParams.Builder): List<ItemStack> =
        if (params.getParameter(LootContextParams.TOOL).`is`(Items.SHEARS)) listOf(ItemStack(this)) else emptyList()

    companion object {
        val SEGMENT: IntegerProperty = IntegerProperty.create("segment", 0, 2)
    }
}
