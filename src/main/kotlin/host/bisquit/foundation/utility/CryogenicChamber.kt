package host.bisquit.foundation.utility

import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.power.PowerMultiblock
import host.bisquit.foundation.power.PowerPart
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent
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
        return InteractionResult.sidedSuccess(level.isClientSide)
    }
    @Suppress("WRONG_TYPE_FOR_JAVA_OVERRIDE")
    override fun isBed(state: BlockState, level: BlockGetter, pos: BlockPos, sleeper: LivingEntity?) = true
    override fun getBedDirection(state: BlockState, level: LevelReader, pos: BlockPos) = state.getValue(FacingBlock.FACING)
    override fun setBedOccupied(state: BlockState, level: Level, pos: BlockPos, sleeper: LivingEntity, occupied: Boolean) {
        (level.getBlockEntity(pos) as? CryogenicBlockEntity)?.setOccupied(occupied, sleeper)
    }

    companion object {
        fun parts(pos: BlockPos) = (1..2).map { PowerPart(pos.above(it), MultiblockType.CRYO_CHAMBER) }
    }
}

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
            player.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"), true)
            return false
        }
        val cooldown = player.getData(UtilityFeature.cryoCooldown)
        if (cooldown > 0 && !player.isCreative) {
            player.sendSystemMessage(Component.translatable("gui.foundation.cryogenic.cant_use", cooldown / 20))
            return false
        }
        val spawn = (player as? ServerPlayer)?.let { Respawn(it.respawnDimension, it.respawnPosition, it.respawnAngle, it.isRespawnForced) }
        val result = player.startSleepInBed(worldPosition)
        if (player is ServerPlayer && spawn != null) player.setRespawnPosition(spawn.dimension, spawn.pos, spawn.angle, spawn.forced, false)
        if (result.left().isPresent) return false
        player.teleportTo(worldPosition.x + 0.5, worldPosition.y + 1.9, worldPosition.z + 0.5)
        level.updateSleepingPlayerList()
        return true
    }

    /** Occupation starts and ends through the bed hooks; this only catches a sleeper that vanished without waking. */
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
    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) { super.saveAdditional(tag, registries); tag.putBoolean("Occupied",
        occupied) }
    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) { super.loadAdditional(tag,
        registries); occupied = tag.getBoolean("Occupied") }

    private data class Respawn(val dimension: ResourceKey<Level>, val pos: BlockPos?, val angle: Float, val forced: Boolean)
}

internal object CryogenicSleep {
    fun onStart(event: CanPlayerSleepEvent) {
        if (event.state.block !is CryogenicBlock) return
        val player = event.entity
        event.problem = when {
            player.isSleeping || !player.isAlive -> Player.BedSleepingProblem.OTHER_PROBLEM
            player.level().dimension() == Level.NETHER -> Player.BedSleepingProblem.NOT_POSSIBLE_HERE
            !player.isCreative && player.getData(UtilityFeature.cryoCooldown) > 0 -> Player.BedSleepingProblem.NOT_POSSIBLE_NOW
            else -> null
        }
    }

    fun onTick(event: PlayerTickEvent.Post) {
        val player = event.entity
        if (player.level().isClientSide) return
        val cooldown = player.getData(UtilityFeature.cryoCooldown)
        if (cooldown > 0) player.setData(UtilityFeature.cryoCooldown, cooldown - 1)
    }

    fun onContinue(event: CanContinueSleepingEvent) {
        val entity = event.entity
        val pos = entity.sleepingPos.orElse(null) ?: return
        val chamber = entity.level().getBlockEntity(pos) as? CryogenicBlockEntity ?: return
        event.setContinueSleeping(true)
        if (!entity.level().isClientSide && !chamber.occupied) chamber.setOccupied(true, entity)
    }

    fun onWake(event: PlayerWakeUpEvent) {
        val player = event.entity
        val level = player.level()
        val pos = player.sleepingPos.orElse(null) ?: return
        if (level.isClientSide || level.getBlockEntity(pos) !is CryogenicBlockEntity) return
        if (!event.wakeImmediately() && !event.updateLevel()) {
            player.heal(5f)
            if (!player.isCreative) player.setData(UtilityFeature.cryoCooldown, 6000)
        }
    }
}
