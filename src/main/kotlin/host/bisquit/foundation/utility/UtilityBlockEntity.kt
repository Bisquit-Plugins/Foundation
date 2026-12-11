package host.bisquit.foundation.utility

import host.bisquit.foundation.machine.renderUpdatePacket
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderGetter
import net.minecraft.nbt.CompoundTag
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

    /** Runs on the server when the block is replaced by another block. */
    open fun broken() {}

    fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) = broken()
    override fun getUpdateTag(registries: HolderGetter.Provider) = CompoundTag()
    override fun getUpdatePacket() = renderUpdatePacket()
}

open class UtilityBlock(properties: Properties, private val type: Supplier<out BlockEntityType<out UtilityBlockEntity>>) :
    Block(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity? = type.get().create(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (type !== this.type.get()) null else BlockEntityTicker { _, _, _, entity -> (entity as? UtilityBlockEntity)?.tick() }
}
