package host.bisquit.foundation.creature

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.PickaxeItem
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import java.util.UUID

class SlimelingEggBlock(val color: Int) : Block(Properties.of().mapColor(MapColor.STONE).strength(0.75f)
    .requiresCorrectToolForDrops().noOcclusion()), EntityBlock {
    init { registerDefaultState(stateDefinition.any().setValue(BROKEN, false)) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(BROKEN) }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = SlimelingEggEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type != CreatureFeature.egg.get()) null else BlockEntityTicker { _, _, _, egg ->
            if (egg is SlimelingEggEntity) egg.tick()
        }

    fun beginHatch(level: Level, pos: BlockPos, player: Player, delay: Int = 0): Boolean {
        val state = level.getBlockState(pos)
        if (state.getValue(BROKEN)) return false
        if (!level.isClientSide) {
            val egg = level.getBlockEntity(pos) as? SlimelingEggEntity ?: return false
            egg.owner = player.uuid
            egg.ownerName = player.name.string
            egg.timeToHatch = level.random.nextInt(30 + delay) + delay
            egg.setChanged()
            level.setBlock(pos, state.setValue(BROKEN, true), 3)
        }
        return true
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult) =
        if (beginHatch(level, pos, player, 20)) InteractionResult.sidedSuccess(level.isClientSide) else InteractionResult.PASS

    override fun onDestroyedByPlayer(state: BlockState, level: Level, pos: BlockPos, player: Player, willHarvest: Boolean, fluid: FluidState): Boolean {
        if (player.isCreative || player.mainHandItem.item is PickaxeItem) return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid)
        beginHatch(level, pos, player)
        return false
    }

    override fun playerDestroy(level: Level, player: Player, pos: BlockPos, state: BlockState, entity: BlockEntity?, tool: ItemStack) {
        if (tool.item !is PickaxeItem) return
        super.playerDestroy(level, player, pos, state.setValue(BROKEN, false), entity, tool)
    }

    companion object {
        val BROKEN: BooleanProperty = BooleanProperty.create("broken")
        private val SHAPE = box(4.0, 0.0, 4.0, 12.0, 10.0, 12.0)
    }
}

class SlimelingEggEntity(pos: BlockPos, state: BlockState) : BlockEntity(CreatureFeature.egg.get(), pos, state) {
    var timeToHatch = -1
    var owner: UUID? = null
    var ownerName = ""

    fun tick() {
        val world = level ?: return
        if (world.isClientSide || timeToHatch < 0) return
        if (timeToHatch > 0) {
            timeToHatch--
            setChanged()
            return
        }
        val player = owner ?: return
        val block = blockState.block as? SlimelingEggBlock ?: return
        val pet = CreatureFeature.slimeling.get().create(world) ?: return
        pet.color = block.color
        pet.ownerUUID = player
        pet.ownerName = ownerName
        pet.setTame(true, true)
        pet.health = 20f
        pet.moveTo(blockPos.x + 0.5, blockPos.y + 1.0, blockPos.z + 0.5, 0f, 0f)
        if (world.addFreshEntity(pet)) world.removeBlock(blockPos, false)
    }

    override fun saveAdditional(tag: CompoundTag, provider: HolderLookup.Provider) {
        super.saveAdditional(tag, provider)
        tag.putInt("TimeToHatch", timeToHatch)
        owner?.let { tag.putUUID("Owner", it) }
        tag.putString("OwnerName", ownerName)
    }

    override fun loadAdditional(tag: CompoundTag, provider: HolderLookup.Provider) {
        super.loadAdditional(tag, provider)
        timeToHatch = if (tag.contains("TimeToHatch")) tag.getInt("TimeToHatch") else -1
        owner = if (tag.hasUUID("Owner")) tag.getUUID("Owner") else null
        ownerName = tag.getString("OwnerName")
    }
}
