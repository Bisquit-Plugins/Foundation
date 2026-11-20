package host.bisquit.foundation.crafting

import host.bisquit.foundation.content.core.blocks.MultiblockPartBlock
import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.power.PowerMultiblock
import host.bisquit.foundation.power.PowerPart
import net.minecraft.core.BlockPos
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
import kotlin.math.abs

object Workbenches : MachineFamily() {
    val RECIPES = recipeType<RocketAssemblerRecipe>("rocket_assembler")
    val SERIALIZER = recipeSerializer("rocket_assembler", RocketAssemblerRecipe.CODEC, RocketAssemblerRecipe.STREAM_CODEC)
    val BLOCK_ENTITY = blockEntity("rocket_assembler", ::WorkbenchBlockEntity, "rocket_assembler", "compact_rocket_assembler")

    fun menuFor(id: Int, inventory: Inventory, pos: BlockPos, page: SchematicPage): WorkbenchMenu? =
        if (UnlockedSchematics.of(inventory.player).canOpen(page)) WorkbenchMenu(id, inventory, pos, page) else null

    fun open(player: Player, pos: BlockPos, page: SchematicPage = UnlockedSchematics.of(player).available.first()): Boolean {
        if (!UnlockedSchematics.of(player).canOpen(page)) return false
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
            if (abs(x) != 1 || abs(z) != 1) add(BlockPos(x, y, z))
        }
        add(BlockPos(0, 3, 0))
    }

    internal fun isPart(state: BlockState) = state.hasProperty(MultiblockPartBlock.TYPE) &&
        state.getValue(MultiblockPartBlock.TYPE) == MultiblockType.ROCKET_ASSEMBLER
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
        if (positions.any { !level.hasChunkAt(it) }) return
        if (positions.any { level.isOutsideBuildHeight(it) || !level.getBlockState(it).canBeReplaced() }) {
            level.destroyBlock(worldPosition, true)
            return
        }
        PowerMultiblock.place(level, worldPosition, positions.map { PowerPart(it, MultiblockType.ROCKET_ASSEMBLER) })
        assembled = true
    }

    internal fun removeParts() {
        val level = level ?: return
        if (!assembled || compact) return
        PowerMultiblock.clear(level, worldPosition, Workbenches.offsets.map { PowerPart(worldPosition.offset(it), MultiblockType.ROCKET_ASSEMBLER) })
    }

    private var validated = false

    /** Removing a part destroys the workbench itself, so assembled parts are only rechecked after loading and as a slow fallback. */
    override fun tick() {
        val level = level ?: return
        if (compact || assembled && validated && ticks % 100 != 0L) return
        if (Workbenches.offsets.any { !level.hasChunkAt(worldPosition.offset(it)) }) return
        if (!assembled) createParts()
        else if (Workbenches.offsets.any { !Workbenches.isPart(level.getBlockState(worldPosition.offset(it))) }) level.destroyBlock(worldPosition, true)
        validated = true
    }
}
