package host.bisquit.space.fluid

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.level.material.FluidState
import net.neoforged.neoforge.fluids.BaseFlowingFluid

class FluidSource(properties: BaseFlowingFluid.Properties) : BaseFlowingFluid.Source(properties) {
    override fun canBeReplacedWith(state: FluidState, level: BlockGetter, pos: BlockPos, fluid: Fluid, direction: Direction) = false
}

class FluidFlowing(properties: BaseFlowingFluid.Properties) : BaseFlowingFluid.Flowing(properties) {
    override fun canBeReplacedWith(state: FluidState, level: BlockGetter, pos: BlockPos, fluid: Fluid, direction: Direction) = false
}
