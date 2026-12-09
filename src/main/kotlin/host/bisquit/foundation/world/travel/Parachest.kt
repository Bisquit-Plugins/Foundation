package host.bisquit.foundation.world.travel

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Container
import net.minecraft.world.Containers
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.animal.Cat
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * A rocket's contents falling to its owner under a parachute of their parachute's [color], at 0.35 blocks a tick.
 * On the ground it becomes a [ParachestBlock] at the nearest free spot, or spills its items if there is none.
 */
class Parachest(type: EntityType<Parachest>, level: Level) : Entity(type, level) {
    val hold = CargoHold()

    var color: DyeColor
        get() = DyeColor.byId(entityData.get(COLOR).toInt())
        set(value) = entityData.set(COLOR, value.id.toByte())

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(COLOR, DyeColor.WHITE.id.toByte())
    }

    override fun tick() {
        super.tick()
        if (onGround() && !level().isClientSide) {
            land()
            return
        }
        deltaMovement = Vec3(0.0, -0.35, 0.0)
        move(MoverType.SELF, deltaMovement)
    }

    private fun land() {
        val base = blockPosition()
        val spots = (0 until 100).asSequence().map { base.above(it) } + (1..4).asSequence().flatMap { size ->
            sequence { for (x in -size..size) for (y in -size..size) for (z in -size..size) yield(base.offset(x, y, z)) }
        }
        if (spots.none(::placeAt)) hold.items.removeAllItems().forEach { spawnAtLocation(it) }
        discard()
    }

    private fun placeAt(pos: BlockPos): Boolean {
        if (!level().getBlockState(pos).canBeReplaced()) return false
        val block = BuiltInRegistries.BLOCK.getValue(ParachestBlock.ID)
        if (!level().setBlockAndUpdate(pos, block.defaultBlockState().setValue(ParachestBlock.COLOR, color))) return false
        (level().getBlockEntity(pos) as? ParachestBlockEntity)?.hold?.copyFrom(hold)
        return true
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        hold.load(tag.getCompound("Hold"), registryAccess())
        color = DyeColor.byId(tag.getInt("Color"))
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        tag.put("Hold", CompoundTag().also { hold.save(it, registryAccess()) })
        tag.putInt("Color", color.id)
    }

    companion object {
        private val COLOR: EntityDataAccessor<Byte> = SynchedEntityData.defineId(Parachest::class.java, EntityDataSerializers.BYTE)
    }
}

/** The landed parachest: a chest of its rocket's contents with a fuel tank, drawn with its parachute's [COLOR]. */
class ParachestBlock(properties: Properties) : FacingBlock(properties), EntityBlock {
    init {
        registerDefaultState(defaultBlockState().setValue(COLOR, DyeColor.RED))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(COLOR)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = defaultBlockState().setValue(FACING, context.horizontalDirection)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (player !is ServerPlayer) return InteractionResult.SUCCESS
        val chest = level.getBlockEntity(pos) as? ParachestBlockEntity ?: return InteractionResult.PASS
        val above = pos.above()
        val blocked = level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN) ||
            level.getEntitiesOfClass(Cat::class.java, AABB(above)).any { it.isInSittingPose }
        if (!blocked) CargoMenu.open(player, name, chest.hold) { Container.stillValidBlockEntity(chest, it) }
        return InteractionResult.CONSUME
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, movedByPiston: Boolean) {
        if (!state.`is`(newState.block)) (level.getBlockEntity(pos) as? ParachestBlockEntity)?.let { Containers.dropContents(level, pos, it.hold.items) }
        super.onRemove(state, level, pos, newState, movedByPiston)
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState) = ParachestBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type != Travel.parachestBlock.get()) null else BlockEntityTicker { _, _, _,
            chest -> (chest as ParachestBlockEntity).hold.fillCanister() }

    companion object {
        val ID = Foundation.id("parachest")
        val COLOR: EnumProperty<DyeColor> = EnumProperty.create("color", DyeColor::class.java)
        private val SHAPE = box(1.0, 0.0, 1.0, 15.0, 14.0, 15.0)
    }
}

class ParachestBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(Travel.parachestBlock.get(), pos, state) {
    private var viewers = 0
    val hold = CargoHold(::setChanged) { change ->
        viewers = (viewers + change).coerceAtLeast(0)
        val sound = when {
            change > 0 && viewers == 1 -> SoundEvents.CHEST_OPEN
            change < 0 && viewers == 0 -> SoundEvents.CHEST_CLOSE
            else -> null
        }
        sound?.let { level?.playSound(null, blockPos, it, SoundSource.BLOCKS, 0.5f, (level?.random?.nextFloat() ?: 0f) * 0.1f + 0.9f) }
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        hold.save(tag, registries)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        hold.load(tag, registries)
    }
}
