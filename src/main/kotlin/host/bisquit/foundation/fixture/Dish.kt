package host.bisquit.foundation.fixture

import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.oxygen.PartialSealableBlock
import host.bisquit.foundation.power.PowerMultiblock
import host.bisquit.foundation.power.PowerPart
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import kotlin.math.abs

class DishBlock(properties: Properties) : MachineBlock(properties, FixtureMachines.DISH), PartialSealableBlock {
    override fun isSealed(level: BlockGetter, pos: BlockPos, state: BlockState, face: Direction) = true
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult) =
        if (MachineBlock.isWrench(stack)) ItemInteractionResult.sidedSuccess(level.isClientSide) else super.useItemOn(stack, state, level, pos, player,
            hand, hit)
    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (!level.isClientSide) super.getTicker(level, state, type)
        else if (type == FixtureMachines.DISH.get()) BlockEntityTicker { _, _, _, entity -> (entity as? DishBlockEntity)?.clientTick() } else null
    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos) = PowerMultiblock.canPlace(level, pos, dishParts(pos))

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, oldState, moving)
        if (!level.isClientSide && !oldState.`is`(this) && PowerMultiblock.canPlace(level, pos, dishParts(pos))) PowerMultiblock.place(level, pos,
            dishParts(pos))
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!level.isClientSide && !newState.`is`(this)) PowerMultiblock.clear(level, pos, dishParts(pos))
        super.onRemove(state, level, pos, newState, moving)
    }
}

fun dishParts(pos: BlockPos) = buildList {
    for (y in 1..8) {
        val radius = when (y) { 1, 2, 3 -> 0; 4, 5 -> 1; 6, 7 -> 3; else -> 2 }
        for (x in -radius..radius) for (z in -radius..radius) {
            if (radius >= 2 && abs(x) + abs(z) == radius * 2) continue
            add(PowerPart(pos.offset(x, y, z), MultiblockType.DISH_LARGE))
        }
    }
}

/** The dish accepts a battery but has no wired input and consumes no power while tracking. */
class DishBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(FixtureMachines.DISH.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(100))
    override val inventory = slots(batterySlot())
    override val batterySlot = 0
    override val redstoneControl = false
    var targetAngle by saved(0f)
    var currentAngle by saved(0f)
    var rotationTicks = 0L
        private set
    fun clientTick() { rotationTicks++ }

    override fun tick() {
        val world = level ?: return
        val celestial = world.getTimeOfDay(1f)
        val angle = ((celestial + if (celestial < 0.7845194f) 1f - 0.7845194f else -0.7845194f) * 360f) % 360f
        targetAngle = when {
            angle > 30f && angle < 150f -> targetAngle - (targetAngle - angle) / 20f
            !world.isDay || world.isRaining || world.isThundering -> 257.5f
            angle < 50f -> 50f
            angle > 150f -> 150f
            else -> targetAngle
        }
        currentAngle += (targetAngle - currentAngle) / 20f
    }
}
