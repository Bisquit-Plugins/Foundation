package host.bisquit.foundation.boss

import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.Fireball
import net.minecraft.world.entity.projectile.LargeFireball
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.ProjectileDeflection
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.level.Level
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.EventHooks
import net.neoforged.neoforge.event.tick.EntityTickEvent

internal fun prepareBossFireball(fireball: LargeFireball, direction: Vec3) {
    val acceleration = direction.normalize().scale(0.1)
    fireball.persistentData.putDouble("foundation:launch_x", acceleration.x)
    fireball.persistentData.putDouble("foundation:launch_y", acceleration.y)
    fireball.persistentData.putDouble("foundation:launch_z", acceleration.z)
    fireball.deltaMovement = Vec3.ZERO
}

internal fun finishBossFireballLaunch(event: EntityTickEvent.Post) {
    val fireball = event.entity as? LargeFireball ?: return
    val tag = fireball.persistentData
    if (!tag.contains("foundation:launch_x")) return
    if (!fireball.isRemoved && fireball.deltaMovement == Vec3.ZERO) {
        fireball.deltaMovement = Vec3(tag.getDouble("foundation:launch_x"), tag.getDouble("foundation:launch_y"),
            tag.getDouble("foundation:launch_z")).scale(if (fireball.isInWater) 0.8f.toDouble() else 0.95f.toDouble())
    }
    tag.remove("foundation:launch_x")
    tag.remove("foundation:launch_y")
    tag.remove("foundation:launch_z")
}

class TntProjectile(type: EntityType<out TntProjectile>, level: Level) : Fireball(type, level) {
    private var acceleration: Vec3? = null
    private var deflected = false

    internal fun launch(direction: Vec3) {
        acceleration = direction.add(random.nextGaussian() * 0.4, random.nextGaussian() * 0.4, random.nextGaussian() * 0.4).normalize().scale(0.1)
        deltaMovement = Vec3.ZERO
    }

    override fun tick() {
        val movement = deltaMovement
        deflected = false
        super.tick()
        acceleration?.let { if (!isRemoved && !deflected) deltaMovement = movement.add(it).scale((if (isInWater) liquidInertia else inertia).toDouble()) }
    }

    override fun onDeflection(entity: Entity?, byPlayer: Boolean) {
        super.onDeflection(entity, byPlayer)
        acceleration = deltaMovement.normalize().scale(0.1)
        deflected = true
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        acceleration?.let {
            tag.putDouble("AccelerationX", it.x)
            tag.putDouble("AccelerationY", it.y)
            tag.putDouble("AccelerationZ", it.z)
        }
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        acceleration = if (tag.contains("AccelerationX")) Vec3(tag.getDouble("AccelerationX"), tag.getDouble("AccelerationY"),
            tag.getDouble("AccelerationZ")) else null
    }

    override fun shouldBurn() = false
    override fun isOnFire() = false
    override fun isPickable() = true

    override fun hurt(source: DamageSource, amount: Float): Boolean {
        val attacker = source.entity ?: return false
        if (isInvulnerableTo(source)) return false
        return deflect(ProjectileDeflection.AIM_DEFLECT, attacker, attacker, true)
    }

    override fun onHit(result: HitResult) {
        super.onHit(result)
        if (!level().isClientSide) {
            level().explode(null, x, y, z, 1f, false, Level.ExplosionInteraction.MOB)
            discard()
        }
    }

    override fun onHitEntity(result: EntityHitResult) {
        val victim = result.entity
        if (!level().isClientSide && victim !is Creeper) {
            val damage = 6f + 3f * (level().difficulty.id - 1).coerceAtLeast(0)
            victim.hurt(damageSources().fireball(this, owner), damage)
        }
    }
}

class WebShot(type: EntityType<out WebShot>, level: Level) : Projectile(type, level) {
    override fun defineSynchedData(builder: SynchedEntityData.Builder) {}

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        tag.putInt("Age", tickCount)
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        tickCount = tag.getInt("Age")
    }

    override fun tick() {
        super.tick()
        val result = ProjectileUtil.getHitResultOnMoveVector(this, ::canHitEntity)
        if (result.type != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, result)) hitTargetOrDeflectSelf(result)
        setPos(position().add(deltaMovement))
        updateRotation()
        checkInsideBlocks()
        if (tickCount > 1000) discard()
    }

    override fun onHit(result: HitResult) {
        if (level().isClientSide) return
        if (result is EntityHitResult) {
            val victim = result.entity
            if (victim == owner || victim is Player && victim.abilities.invulnerable) return
            val shooter = owner
            if (victim is Player && shooter is Player && !shooter.canHarmPlayer(victim)) return
            if (victim is LivingEntity) {
                victim.addEffect(MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 180, 2, true, true))
                discard()
            } else deltaMovement = deltaMovement.scale(-0.1)
        } else discard()
    }

    override fun shouldRenderAtSqrDistance(distance: Double): Boolean {
        val range = boundingBox.size * 640
        return distance < range * range
    }
}

