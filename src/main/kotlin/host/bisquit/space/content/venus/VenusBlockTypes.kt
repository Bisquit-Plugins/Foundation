package host.bisquit.space.content.venus

import host.bisquit.space.core.block.FacingBlock
import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

internal class VenusShapeBlock(properties: Properties, private val shape: VoxelShape) : Block(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = shape
}

internal class VenusFacingBlock(properties: Properties, private val shape: VoxelShape) : FacingBlock(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = shape
}

internal class GeothermalBlock(properties: Properties) : FacingBlock(properties) {
    init { registerDefaultState(defaultBlockState().setValue(ACTIVE, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(ACTIVE)
    }
    companion object { val ACTIVE = BooleanProperty.create("active") }
}
