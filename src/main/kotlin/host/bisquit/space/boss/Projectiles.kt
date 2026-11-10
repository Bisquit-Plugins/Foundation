package host.bisquit.space.boss

import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.Fireball
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.ProjectileDeflection
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.entity.projectile.ThrowableProjectile
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.level.Level
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.event.EventHooks

class TntProjectile(type: EntityType<out TntProjectile>, level: Level) : Fireball(type, level) {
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
            level().explode(this, x, y, z, 1f, false, Level.ExplosionInteraction.MOB)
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

class IceSpike(type: EntityType<out IceSpike>, level: Level) : ThrowableProjectile(type, level) {
    override fun defineSynchedData(builder: SynchedEntityData.Builder) {}
    override fun getDefaultGravity() = 0.0003

    override fun tick() {
        super.tick()
        if (level().isClientSide && tickCount > 2) repeat(tickCount.coerceAtMost(20)) {
            level().addParticle(ParticleTypes.ITEM_SNOWBALL, x, y, z, random.nextGaussian() * 0.0025 * tickCount,
                random.nextDouble() * 0.025 * tickCount.coerceAtMost(25), random.nextGaussian() * 0.0025 * tickCount)
        }
    }

    override fun onHit(result: HitResult) {
        if (level().isClientSide) return
        if (result is EntityHitResult) {
            val shooter = owner as? LivingEntity
            val victim = result.entity
            victim.hurt(if (shooter != null) damageSources().mobAttack(shooter) else damageSources().thrown(this, owner), 10f)
            if (victim is Player) victim.addEffect(MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120))
        } else discard()
    }
}
