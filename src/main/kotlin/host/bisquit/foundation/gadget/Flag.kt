package host.bisquit.foundation.gadget

import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.SoundType
import host.bisquit.foundation.race.SpaceRaces

class Flag(type: EntityType<out Flag>, level: Level) : Entity(type, level) {
    var ownerName: String
        get() = entityData.get(OWNER)
        set(value) { entityData.set(OWNER, value) }
    var facingAngle: Int
        get() = entityData.get(ANGLE)
        set(value) { entityData.set(ANGLE, value) }
    private var decoded: FlagDesign? = null
    var design: FlagDesign
        get() = decoded ?: FlagDesign.load(entityData.get(DESIGN)).also { decoded = it }
        set(value) { entityData.set(DESIGN, value.save()) }
    var indestructible = false

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(OWNER, "")
        builder.define(ANGLE, -1)
        builder.define(DAMAGE, 0f)
        builder.define(DESIGN, FlagDesign.DEFAULT.save())
    }

    override fun onSyncedDataUpdated(key: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(key)
        if (key == DESIGN) decoded = null
    }

    override fun tick() {
        super.tick()
        val world = level() as? ServerLevel
        if (world != null && (tickCount - 1) % 20 == 0) {
            val current = SpaceRaces.data(world).all
                .firstOrNull { ownerName in it.members.values }?.flag ?: FlagDesign.DEFAULT
            if (design != current) design = current
        }
        if (level().isEmptyBlock(blockPosition().below())) deltaMovement = deltaMovement.add(0.0, -0.02, 0.0)
        move(MoverType.SELF, deltaMovement)
    }

    override fun isPickable() = true
    override fun canBeCollidedWith() = true
    override fun isPushable() = false
    override fun getMovementEmission() = MovementEmission.NONE
    override fun getPickResult() = ItemStack(gadgetItem("flag"))
    override fun broadcastToPlayer(player: ServerPlayer) =
        super.broadcastToPlayer(player) && player.position().subtract(position()).horizontalDistanceSqr() <= 150.0 * 150

    override fun interact(player: Player, hand: InteractionHand): InteractionResult {
        if (!level().isClientSide) facingAngle += 3
        return InteractionResult.sidedSuccess(level().isClientSide)
    }

    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (isInvulnerableTo(source)) return false
        if (level().isClientSide || isRemoved || indestructible) return true
        markHurt()
        val damage = entityData.get(DAMAGE) + amount * 10
        entityData.set(DAMAGE, damage)
        playSound(SoundType.METAL.breakSound, SoundType.METAL.volume, SoundType.METAL.pitch + 1f)
        val creative = (source.entity as? Player)?.abilities?.instabuild == true
        if (creative || damage > 40f) {
            ejectPassengers()
            discard()
            if (!creative) spawnAtLocation(pickResult)
        }
        return true
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        tag.putString("Owner", ownerName)
        tag.putInt("Angle", facingAngle)
        tag.putBoolean("Indestructible", indestructible)
        tag.put("Design", entityData.get(DESIGN))
        tag.putFloat("Damage", entityData.get(DAMAGE))
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        ownerName = tag.getString("Owner")
        facingAngle = tag.getInt("Angle")
        indestructible = tag.getBoolean("Indestructible")
        design = FlagDesign.load(tag.getCompound("Design"))
        entityData.set(DAMAGE, tag.getFloat("Damage"))
    }

    companion object {
        private val OWNER = SynchedEntityData.defineId(Flag::class.java, EntityDataSerializers.STRING)
        private val ANGLE = SynchedEntityData.defineId(Flag::class.java, EntityDataSerializers.INT)
        private val DAMAGE = SynchedEntityData.defineId(Flag::class.java, EntityDataSerializers.FLOAT)
        private val DESIGN = SynchedEntityData.defineId(Flag::class.java, EntityDataSerializers.COMPOUND_TAG)
    }
}
