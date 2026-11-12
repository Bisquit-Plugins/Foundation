package host.bisquit.foundation.dungeon

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.BlockState

class DungeonSpawnerBlock(val tier: DungeonTier) : BaseEntityBlock(
    Properties.of().strength(-1f, 200000f).noCollission().noOcclusion().noLootTable(),
) {
    override fun codec(): MapCodec<DungeonSpawnerBlock> = simpleCodec { DungeonSpawnerBlock(tier) }
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = DungeonSpawnerBlockEntity(pos, state)
    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>) =
        if (level.isClientSide) null else createTickerHelper(type, DungeonFeature.SPAWNER.get()) { _, _, _, entity -> entity.serverTick() }
}
