package host.bisquit.foundation.content.venus

import host.bisquit.foundation.core.block.FacingBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty

internal class GeothermalBlock(properties: Properties) : FacingBlock(properties) {
    init { registerDefaultState(defaultBlockState().setValue(ACTIVE, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(ACTIVE)
    }
    companion object { val ACTIVE = BooleanProperty.create("active") }
}
