package host.bisquit.foundation.gadget

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.world.physics.gravityScale
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.Mth
import net.minecraft.world.entity.EntityDimensions
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.monster.Enderman
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.EntityHitResult

class MeteorChunk(type: EntityType<out MeteorChunk>, level: Level) : EmbeddedProjectile(type, level) {
    var hot: Boolean
        get() = entityData.get(HOT)
        set(value) { entityData.set(HOT, value) }
    var thrown: Boolean
        get() = entityData.get(THROWN)
        set(value) { entityData.set(THROWN, value) }
    private val spinPitch = random.nextFloat() * 20 - 10
    private val spinYaw = random.nextFloat() * 20 - 10
    private var age = 0
    override val pickupItem get() = ItemStack(gadgetItem("meteor_chunk"))

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(HOT, false)
        builder.define(THROWN, false)
    }

    override fun getDimensions(pose: Pose): EntityDimensions =
        if (thrown) EntityDimensions.scalable(0.5f, 0.5f) else super.getDimensions(pose)

    override fun onSyncedDataUpdated(accessor: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(accessor)
        if (accessor == THROWN) refreshDimensions()
    }

    override fun tick() {
        super.tick()
        if (!level().isClientSide && (++age > 400 || isInWater)) {
            hot = false
            clearFire()
        }
    }

    override fun flightTick() {
        traceFlight()
        if (isRemoved || stuck) return
        setPos(position().add(deltaMovement))
        xRot += 1f + spinPitch
        yRot += spinYaw
        bubbles()
        deltaMovement = deltaMovement.scale(if (isInWater) 0.8 else 0.99)
            .add(0.0, -0.08 * gravityScale(level()), 0.0)
        applyEffectsFromBlocks()
    }

    override fun onHitEntity(hit: EntityHitResult) {
        val level = level() as? ServerLevel ?: return
        val target = hit.entity
        if (hot && target !is Enderman) target.igniteForSeconds(2f)
        if (target.hurtServer(level, damageSources().thrown(this, getOwner() ?: this),
            Mth.ceil(deltaMovement.length() * if (AdminConfig.hardMode.get()) 3.2 else 1.6).toFloat())) {
            if (target is LivingEntity) target.arrowCount++
            if (target !is Enderman) discard()
        } else {
            deltaMovement = deltaMovement.scale(-0.10000000149011612)
            yRot += 180f
            yRotO += 180f
            airTicks = 0
        }
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putBoolean("Hot", hot)
        output.putBoolean("Thrown", thrown)
        output.putInt("Age", age)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        hot = input.getBooleanOr("Hot", false)
        thrown = input.getBooleanOr("Thrown", false)
        age = input.getIntOr("Age", 0)
    }

    companion object {
        private val HOT = SynchedEntityData.defineId(MeteorChunk::class.java, EntityDataSerializers.BOOLEAN)
        private val THROWN = SynchedEntityData.defineId(MeteorChunk::class.java, EntityDataSerializers.BOOLEAN)
    }
}
