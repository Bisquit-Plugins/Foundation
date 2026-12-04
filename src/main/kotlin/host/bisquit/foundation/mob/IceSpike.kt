package host.bisquit.foundation.mob

import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.ThrowableProjectile
import net.minecraft.world.level.Level
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult

class IceSpike(type: EntityType<out IceSpike>, level: Level) : ThrowableProjectile(type, level) {
    override fun defineSynchedData(builder: SynchedEntityData.Builder) {}
    override fun getDefaultGravity() = 0.0003

    override fun tick() {
        super.tick()
        if (!level().isClientSide && tickCount > MAX_AGE) discard()
        if (level().isClientSide && tickCount > 2) {
            repeat(minOf(20, tickCount)) {
                level().addParticle(ParticleTypes.ITEM_SNOWBALL, x, y, z,
                    random.nextGaussian() * 0.0025 * tickCount,
                    random.nextDouble() * 0.025 * minOf(25, tickCount),
                    random.nextGaussian() * 0.0025 * tickCount)
            }
        }
    }

    override fun onHitEntity(hit: EntityHitResult) {
        if (level().isClientSide) return
        val attacker = owner as? LivingEntity
        val source = if (attacker != null) damageSources().mobAttack(attacker) else damageSources().thrown(this, owner)
        hit.entity.hurt(source, 10f)
        (hit.entity as? Player)?.addEffect(MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120))
        discard()
    }

    override fun onHitBlock(hit: BlockHitResult) {
        super.onHitBlock(hit)
        if (!level().isClientSide) discard()
    }

    private companion object {
        const val MAX_AGE = 200
    }
}
