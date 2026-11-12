package host.bisquit.foundation.gsmachine

import host.bisquit.foundation.content.gs.blocks.ActivePadBlock
import host.bisquit.foundation.content.gs.blocks.StorageModuleBlock
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.phys.shapes.CollisionContext
import java.util.function.Supplier

class GsPadBlock(properties: Properties, entity: Supplier<out BlockEntityType<out MachineBlockEntity>>) : MachineBlock(properties.noOcclusion(), entity) {
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(ActivePadBlock.ACTIVE)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE

    private companion object {
        val SHAPE = box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0)
    }
}

class ModernStorageBlock(properties: Properties) : MachineBlock(properties, GsUtility.STORAGE) {
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(StorageModuleBlock.FILL)
    }
}

class HydroponicFarmBlock(properties: Properties) : MachineBlock(properties, GsHydroponics.FARM) {
    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos) = !level.getBlockState(pos.below(3)).`is`(this)
}
