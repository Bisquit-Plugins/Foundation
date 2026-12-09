package host.bisquit.foundation.utility

import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.power.PowerMultiblock
import host.bisquit.foundation.power.PowerPart
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.stats.Stats
import net.minecraft.util.Mth
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.AbstractBedBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import java.util.UUID

class CryogenicBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.CRYOGENIC_CHAMBER) {
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
    init { registerDefaultState(stateDefinition.any().setValue(FacingBlock.FACING, Direction.NORTH)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(FacingBlock.FACING) }
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? =
        if (PowerMultiblock.canPlace(context.level, context.clickedPos, parts(context.clickedPos))) defaultBlockState().setValue(FacingBlock.FACING,
            context.horizontalDirection.opposite) else null
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, old: BlockState, moving: Boolean) {
        if (!level.isClientSide && !old.`is`(this) && PowerMultiblock.canPlace(level, pos, parts(pos))) PowerMultiblock.place(level, pos, parts(pos))
    }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = Shapes.block()
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? CryogenicBlockEntity)?.sleep(player)
        return InteractionResult.SUCCESS
    }

    companion object {
        fun parts(pos: BlockPos) = (1..2).map { PowerPart(pos.above(it), MultiblockType.CRYO_CHAMBER) }
    }
}

/**
 * Vanilla only lets players sleep in beds, so the chamber puts its sleeper to sleep itself and keeps them asleep
 * through [CryogenicSleep.onContinue].
 */
class CryogenicBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.CRYOGENIC_CHAMBER.get(), pos, state) {
    var occupied = false
        private set
    private var sleeper: UUID? = null

    override fun onLoad() {
        super.onLoad()
        val world = level as? ServerLevel ?: return
        val parts = CryogenicBlock.parts(worldPosition)
        if (PowerMultiblock.canPlace(world, worldPosition, parts)) PowerMultiblock.place(world, worldPosition, parts)
    }

    fun setOccupied(value: Boolean, by: Entity? = null) {
        occupied = value
        sleeper = if (value) by?.uuid else null
        sync()
    }

    fun sleep(player: Player): Boolean {
        val level = level as? ServerLevel ?: return false
        if (player.isSleeping || !player.isAlive || level.dimension() == Level.NETHER) return false
        if (occupied) {
            player.sendOverlayMessage(Component.translatable("block.minecraft.bed.occupied"))
            return false
        }
        val cooldown = player.getData(UtilityFeature.cryoCooldown)
        if (cooldown > 0 && !player.isCreative) {
            player.sendSystemMessage(Component.translatable("gui.foundation.cryogenic.cant_use", cooldown / 20))
            return false
        }
        if (player.isPassenger) player.stopRiding()
        player.teleportTo(worldPosition.x + 0.5, worldPosition.y + 1.9, worldPosition.z + 0.5)
        player.setPose(Pose.SLEEPING)
        player.setSleepingPos(worldPosition)
        player.deltaMovement = Vec3.ZERO
        (player as? ServerPlayer)?.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST))
        setOccupied(true, player)
        level.updateSleepingPlayerList()
        return true
    }

    /** Occupation starts in [sleep] and ends when the sleeper wakes; this only catches a sleeper that vanished without waking. */
    override fun tick() {
        val level = level as? ServerLevel ?: return
        if (!occupied) return
        val player = sleeper?.let(level::getEntity) as? Player
        if (player == null || !player.isSleeping || player.sleepingPos.orElse(null) != worldPosition) setOccupied(false)
    }

    override fun broken() {
        val level = level ?: return
        level.players().filter { it.sleepingPos.orElse(null) == worldPosition }.forEach { it.stopSleepInBed(true, true) }
        PowerMultiblock.clear(level, worldPosition, CryogenicBlock.parts(worldPosition))
    }
    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putBoolean("Occupied", occupied)
    }
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        occupied = input.getBooleanOr("Occupied", false)
    }
}

internal object CryogenicSleep {
    fun onTick(event: PlayerTickEvent.Post) {
        val player = event.entity
        if (player.level().isClientSide) return
        val cooldown = player.getData(UtilityFeature.cryoCooldown)
        if (cooldown > 0) player.setData(UtilityFeature.cryoCooldown, cooldown - 1)
    }

    fun onContinue(event: CanContinueSleepingEvent) {
        val entity = event.entity
        val pos = entity.sleepingPos.orElse(null) ?: return
        if (entity.level().getBlockEntity(pos) is CryogenicBlockEntity) event.setContinueSleeping(true)
    }

    /** A full sleep heals and starts the cooldown; the sleeper steps out in front of the chamber, as from a bed. */
    fun onWake(event: PlayerWakeUpEvent) {
        val player = event.entity
        val level = player.level()
        val pos = player.sleepingPos.orElse(null) ?: return
        if (level.isClientSide) return
        val chamber = level.getBlockEntity(pos) as? CryogenicBlockEntity ?: return
        chamber.setOccupied(false)
        val front = level.getBlockState(pos).getOptionalValue(FacingBlock.FACING).orElse(Direction.NORTH)
        val standUp = AbstractBedBlock.findStandUpPosition(player.type, level, pos, front, player.yRot)
            .orElseGet { Vec3(pos.x + 0.5, pos.y + 1.1, pos.z + 0.5) }
        val look = Vec3.atBottomCenterOf(pos).subtract(standUp).normalize()
        player.setPos(standUp)
        player.yRot = Mth.wrapDegrees(Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG - 90.0).toFloat()
        player.xRot = 0f
        if (!event.wakeImmediately() && !event.updateLevel()) {
            player.heal(5f)
            if (!player.isCreative) player.setData(UtilityFeature.cryoCooldown, 6000)
        }
    }
}
