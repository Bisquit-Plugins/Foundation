package host.bisquit.space.crafting

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.core.blocks.MultiblockPartBlock
import host.bisquit.space.content.core.blocks.MultiblockType
import host.bisquit.space.machine.MachineBlock
import host.bisquit.space.machine.MachineBlockEntity
import host.bisquit.space.machine.MachineFamily
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.InteractionResult
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent

object Workbenches : MachineFamily() {
    val RECIPES = recipeType<NasaWorkbenchRecipe>("nasa_workbench")
    val SERIALIZER = recipeSerializer("nasa_workbench", NasaWorkbenchRecipe.CODEC, NasaWorkbenchRecipe.STREAM_CODEC)
    val BLOCK_ENTITY = blockEntity("nasa_workbench", ::WorkbenchBlockEntity, "nasa_workbench", "compact_nasa_workbench")

    fun menuFor(id: Int, inventory: Inventory, pos: BlockPos, page: SchematicPage): WorkbenchMenu? =
        if (UnlockedSchematics.of(inventory.player).canOpen(page)) WorkbenchMenu(id, inventory, pos, page) else null

    fun open(player: Player, pos: BlockPos, page: SchematicPage = UnlockedSchematics.of(player).available.first()): Boolean {
        if (!UnlockedSchematics.of(player).canOpen(page) || player.level().getBlockEntity(pos) !is WorkbenchBlockEntity) return false
        if (!player.level().isClientSide) player.openMenu(
            SimpleMenuProvider({ id, inventory, _ -> menuFor(id, inventory, pos, page) }, page.title),
            { buffer -> buffer.writeBlockPos(pos); buffer.writeResourceLocation(page.id) },
        )
        return true
    }

    internal fun interactWithPart(event: PlayerInteractEvent.RightClickBlock) {
        if (!isPart(event.level.getBlockState(event.pos))) return
        val main = offsets.firstNotNullOfOrNull { offset ->
            (event.level.getBlockEntity(event.pos.subtract(offset)) as? WorkbenchBlockEntity)?.takeIf { !it.compact }
        } ?: return
        open(event.entity, main.blockPos)
        event.cancellationResult = InteractionResult.sidedSuccess(event.level.isClientSide)
        event.isCanceled = true
    }

    internal val offsets = buildList {
        for (y in 1..2) for (x in -1..1) for (z in -1..1) {
            if (kotlin.math.abs(x) != 1 || kotlin.math.abs(z) != 1) add(BlockPos(x, y, z))
        }
        add(BlockPos(0, 3, 0))
    }

    internal fun isPart(state: BlockState) = state.block is MultiblockPartBlock &&
        state.getValue(MultiblockPartBlock.TYPE) == MultiblockType.NASA_WORKBENCH
}

class WorkbenchBlock(properties: Properties, val compact: Boolean) : MachineBlock(properties, Workbenches.BLOCK_ENTITY) {
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        Workbenches.open(player, pos)
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        super.setPlacedBy(level, pos, state, placer, stack)
        if (!level.isClientSide) (level.getBlockEntity(pos) as? WorkbenchBlockEntity)?.createParts()
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!state.`is`(newState.block)) (level.getBlockEntity(pos) as? WorkbenchBlockEntity)?.removeParts()
        super.onRemove(state, level, pos, newState, moving)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        if (compact) super.getShape(state, level, pos, context) else SHAPE

    private companion object {
        val SHAPE: VoxelShape = Block.box(0.0, 0.0, 0.0, 16.0, 22.4, 16.0)
    }
}

class WorkbenchBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(Workbenches.BLOCK_ENTITY.get(), pos, state) {
    val compact get() = (blockState.block as? WorkbenchBlock)?.compact == true
    private var assembled by saved(false)

    internal fun createParts() {
        val level = level ?: return
        if (compact || assembled) return
        val positions = Workbenches.offsets.map(worldPosition::offset)
        if (positions.any { level.isOutsideBuildHeight(it) || !level.getBlockState(it).canBeReplaced() }) {
            level.destroyBlock(worldPosition, true)
            return
        }
        val part = BuiltInRegistries.BLOCK.get(BisquitSpace.id("multiblock_part")).defaultBlockState()
            .setValue(MultiblockPartBlock.TYPE, MultiblockType.NASA_WORKBENCH)
        positions.forEach { level.setBlockAndUpdate(it, part) }
        assembled = true
    }

    internal fun removeParts() {
        val level = level ?: return
        if (!assembled || compact) return
        Workbenches.offsets.map(worldPosition::offset).filter { Workbenches.isPart(level.getBlockState(it)) }
            .forEach { level.removeBlock(it, false) }
    }

    override fun tick() {
        if (compact) return
        if (!assembled) createParts()
        else if (Workbenches.offsets.any { !Workbenches.isPart(level?.getBlockState(worldPosition.offset(it)) ?: return) }) {
            level?.destroyBlock(worldPosition, true)
        }
    }
}
