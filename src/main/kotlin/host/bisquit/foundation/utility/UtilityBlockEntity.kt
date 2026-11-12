package host.bisquit.foundation.utility

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import host.bisquit.foundation.machine.renderUpdatePacket
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import java.util.function.Supplier

abstract class UtilityBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) : BlockEntity(type, pos, state) {
    open fun tick() {}
    open fun broken() {}

    fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag()
    override fun getUpdatePacket() = renderUpdatePacket()
}

open class UtilityBlock(properties: Properties, private val type: Supplier<out BlockEntityType<out UtilityBlockEntity>>) :
    Block(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity? = type.get().create(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (type !== this.type.get()) null else BlockEntityTicker { _, _, _, entity -> (entity as? UtilityBlockEntity)?.tick() }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!state.`is`(newState.block) && !level.isClientSide) (level.getBlockEntity(pos) as? UtilityBlockEntity)?.broken()
        super.onRemove(state, level, pos, newState, moving)
    }
}
