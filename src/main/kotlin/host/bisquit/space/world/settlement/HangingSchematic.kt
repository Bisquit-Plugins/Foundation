package host.bisquit.space.world.settlement

import host.bisquit.space.BisquitSpace
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerEntity
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.decoration.HangingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

class HangingSchematic(type: EntityType<out HangingSchematic>, level: Level) : HangingEntity(type, level) {
    var schematic: Int
        get() = entityData.get(SCHEMATIC)
        set(value) { entityData.set(SCHEMATIC, value) }
    fun attach(position: BlockPos, facing: Direction, variant: Int) {
        pos = position
        schematic = variant
        setDirection(facing)
    }
    override fun defineSynchedData(builder: SynchedEntityData.Builder) { builder.define(SCHEMATIC, 0) }
    override fun calculateBoundingBox(position: BlockPos, facing: Direction): AABB {
        val center = Vec3.atCenterOf(position).relative(facing, -0.46875).relative(facing.counterClockWise, 0.5).relative(Direction.UP, 0.5)
        return AABB.ofSize(center, if (facing.axis == Direction.Axis.X) 0.0625 else 2.0, 2.0, if (facing.axis == Direction.Axis.Z) 0.0625 else 2.0)
    }
    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        tag.putInt("Schematic", schematic)
        tag.putByte("Facing", direction.get2DDataValue().toByte())
    }
    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        schematic = tag.getInt("Schematic").coerceIn(0, 1)
        setDirection(Direction.from2DDataValue(tag.getByte("Facing").toInt()))
    }
    override fun getAddEntityPacket(serverEntity: ServerEntity) = ClientboundAddEntityPacket(this, direction.get3DDataValue(), pos)
    override fun recreateFromPacket(packet: ClientboundAddEntityPacket) {
        super.recreateFromPacket(packet)
        setDirection(Direction.from3DDataValue(packet.data))
    }
    override fun trackingPosition(): Vec3 = Vec3.atLowerCornerOf(pos)
    override fun getPickResult() = ItemStack(BuiltInRegistries.ITEM.get(BisquitSpace.id(if (schematic == 0) "buggy_schematic" else "tier_2_rocket_schematic")))
    override fun dropItem(breaker: Entity?) {
        if (!level().gameRules.getBoolean(GameRules.RULE_DOENTITYDROPS) || breaker is Player && breaker.hasInfiniteMaterials()) return
        playSound(SoundEvents.PAINTING_BREAK, 1f, 1f)
        spawnAtLocation(pickResult, 0f)
    }
    override fun playPlacementSound() = playSound(SoundEvents.PAINTING_PLACE, 1f, 1f)
    companion object { private val SCHEMATIC = SynchedEntityData.defineId(HangingSchematic::class.java, EntityDataSerializers.INT) }
}
