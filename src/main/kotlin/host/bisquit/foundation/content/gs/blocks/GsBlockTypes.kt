package host.bisquit.foundation.content.gs.blocks

import host.bisquit.foundation.core.block.FacingBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.util.ParticleUtils
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

/** A full-width block that is only [height] pixels tall: solar mini-panels, pads, landing pads. */
open class SlabShapedBlock(properties: Properties, height: Double) : Block(properties) {
    private val shape = box(0.0, 0.0, 0.0, 16.0, height, 16.0)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = shape
}

/** A 4 pixel pad whose top lights up while it holds energy (energy pad, gravitation module). */
class ActivePadBlock(properties: Properties) : SlabShapedBlock(properties, 4.0) {
    init {
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(ACTIVE)
    }

    companion object {
        val ACTIVE: BooleanProperty = BooleanProperty.create("active")
    }
}

/** A storage cluster whose front shows how full it is, in [FILL] steps of 1/16. */
class StorageModuleBlock(properties: Properties) : FacingBlock(properties) {
    init {
        registerDefaultState(defaultBlockState().setValue(FILL, 0))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(FILL)
    }

    companion object {
        val FILL: IntegerProperty = IntegerProperty.create("fill", 0, 16)
    }
}

/** The filler parts of an assembled 5x5 advanced landing pad. Edge parts are one pixel thinner. */
class LandingPadPartBlock(properties: Properties) : SlabShapedBlock(properties, 3.0) {
    init {
        registerDefaultState(stateDefinition.any().setValue(EDGE, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(EDGE)
    }

    /** Inner parts are drawn a pixel taller than the edge ring, so their sides show above the edge. */
    override fun getOcclusionShape(state: BlockState, level: BlockGetter, pos: BlockPos): VoxelShape =
        if (state.getValue(EDGE)) EDGE_SHAPE else INNER_SHAPE

    companion object {
        val EDGE: BooleanProperty = BooleanProperty.create("edge")
        private val EDGE_SHAPE = box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0)
        private val INNER_SHAPE = box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0)
    }
}

/** Leaves that never decay and drip water in the rain. */
class DryLeavesBlock(properties: Properties) : Block(properties) {
    override fun getDrops(state: BlockState, params: LootParams.Builder): MutableList<ItemStack> {
        val silk = params.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH)
        val tool = params.getOptionalParameter(LootContextParams.TOOL) ?: ItemStack.EMPTY
        return if (tool.getEnchantmentLevel(silk) > 0) mutableListOf(ItemStack(this)) else super.getDrops(state, params)
    }

    override fun getLightBlock(state: BlockState, level: BlockGetter, pos: BlockPos) = 1

    override fun skipRendering(state: BlockState, adjacent: BlockState, direction: Direction) = adjacent.`is`(this)

    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        val below = pos.below()
        if (level.isRainingAt(pos.above()) && !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && random.nextInt(15) == 1) {
            ParticleUtils.spawnParticleBelow(level, pos, random, ParticleTypes.DRIPPING_WATER)
        }
    }
}
