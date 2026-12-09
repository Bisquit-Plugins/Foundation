package host.bisquit.foundation.boss

import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityReference
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.ProjectileDeflection
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.EventHooks
import net.neoforged.neoforge.event.tick.EntityTickEvent

/**
 * Launches [projectile] as 1.12 did: still on its first tick, then accelerating 0.1 per tick along [direction]. Vanilla
 * accelerates along the current motion, so only the first push is needed, given in [finishBossFireballLaunch].
 */
internal fun prepareBossFireball(projectile: AbstractHurtingProjectile, direction: Vec3) {
    val acceleration = direction.normalize().scale(0.1)
    projectile.persistentData.putDouble("foundation:launch_x", acceleration.x)
    projectile.persistentData.putDouble("foundation:launch_y", acceleration.y)
    projectile.persistentData.putDouble("foundation:launch_z", acceleration.z)
    projectile.deltaMovement = Vec3.ZERO
}

internal fun finishBossFireballLaunch(event: EntityTickEvent.Post) {
    (event.entity as? AbstractHurtingProjectile)?.let(::finishLaunch)
}

private fun finishLaunch(projectile: AbstractHurtingProjectile) {
    val tag = projectile.persistentData
    if (!tag.contains("foundation:launch_x")) return
    if (!projectile.isRemoved && projectile.deltaMovement == Vec3.ZERO) {
        projectile.deltaMovement = Vec3(tag.getDoubleOr("foundation:launch_x", 0.0), tag.getDoubleOr("foundation:launch_y", 0.0),
            tag.getDoubleOr("foundation:launch_z", 0.0)).scale(if (projectile.isInWater) 0.8f.toDouble() else 0.95f.toDouble())
    }
    tag.remove("foundation:launch_x")
    tag.remove("foundation:launch_y")
    tag.remove("foundation:launch_z")
}

class TntProjectile(type: EntityType<out TntProjectile>, level: Level) : Fireball(type, level) {
    internal fun launch(direction: Vec3) =
        prepareBossFireball(this, direction.add(random.nextGaussian() * 0.4, random.nextGaussian() * 0.4, random.nextGaussian() * 0.4))

    override fun tick() {
        super.tick()
        finishLaunch(this)
    }

    override fun shouldBurn() = false
    override fun isOnFire() = false
    override fun isPickable() = true

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float): Boolean {
        val attacker = source.entity ?: return false
        if (isInvulnerableToBase(source)) return false
        return deflect(ProjectileDeflection.AIM_DEFLECT, attacker, EntityReference.of(attacker), true, 1.0)
    }

    override fun onHit(result: HitResult) {
        super.onHit(result)
        if (!level().isClientSide) {
            level().explode(null, x, y, z, 1f, false, Level.ExplosionInteraction.MOB)
            discard()
        }
    }

    override fun onHitEntity(result: EntityHitResult) {
        val server = level() as? ServerLevel ?: return
        val victim = result.entity
        if (victim !is Creeper) {
            val damage = 6f + 3f * (level().difficulty.id - 1).coerceAtLeast(0)
            victim.hurtServer(server, damageSources().fireball(this, getOwner()), damage)
        }
    }
}

class WebShot(type: EntityType<out WebShot>, level: Level) : Projectile(type, level) {
    override fun defineSynchedData(builder: SynchedEntityData.Builder) {}

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putInt("Age", tickCount)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        tickCount = input.getIntOr("Age", 0)
    }

    override fun tick() {
        super.tick()
        val result = ProjectileUtil.getHitResultOnMoveVector(this, ::canHitEntity)
        if (result.type != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, result)) hitTargetOrDeflectSelf(result)
        setPos(position().add(deltaMovement))
        updateRotation()
        applyEffectsFromBlocks()
        if (tickCount > 1000) discard()
    }

    override fun onHit(result: HitResult) {
        if (level().isClientSide) return
        if (result is EntityHitResult) {
            val victim = result.entity
            val shooter = getOwner()
            if (victim == shooter || victim is Player && victim.abilities.invulnerable) return
            if (victim is Player && shooter is Player && !shooter.canHarmPlayer(victim)) return
            if (victim is LivingEntity) {
                victim.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 180, 2, true, true))
                discard()
            } else deltaMovement = deltaMovement.scale(-0.1)
        } else discard()
    }

    override fun shouldRenderAtSqrDistance(distance: Double): Boolean {
        val range = boundingBox.size * 640
        return distance < range * range
    }
}
