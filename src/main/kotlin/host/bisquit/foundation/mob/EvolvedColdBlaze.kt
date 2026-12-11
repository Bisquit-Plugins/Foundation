package host.bisquit.foundation.mob

import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.*
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import java.util.EnumSet

class EvolvedColdBlaze(type: EntityType<out EvolvedColdBlaze>, level: Level) : Monster(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    private var heightOffset = 0.5f
    private var heightOffsetTicks = 0

    init { xpReward = 10 }

    override fun registerGoals() {
        goalSelector.addGoal(4, IceSpikeAttackGoal(this))
        goalSelector.addGoal(5, MoveTowardsRestrictionGoal(this, 1.0))
        goalSelector.addGoal(7, WaterAvoidingRandomStrollGoal(this, 1.0, 0f))
        goalSelector.addGoal(8, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(8, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, HurtByTargetGoal(this).setAlertOthers())
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, Player::class.java, true))
    }

    override fun getAmbientSound() = SoundEvents.BLAZE_AMBIENT
    override fun getHurtSound(source: DamageSource) = SoundEvents.BLAZE_HURT
    override fun getDeathSound() = SoundEvents.BLAZE_DEATH
    override fun causeFallDamage(distance: Double, multiplier: Float, source: DamageSource) = false
    override fun isSensitiveToWater() = true

    override fun aiStep() {
        if (!onGround() && deltaMovement.y < 0) deltaMovement = deltaMovement.multiply(1.0, 0.6, 1.0)
        if (level().isClientSide) {
            if (random.nextInt(14) == 0 && !isSilent) SoundEvents.SNOW.stepSound().ifPresent {
                level().playLocalSound(x, y, z, it.value(), soundSource, 0.15f, 1f, false)
            }
            repeat(2) { level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.5), randomY, getRandomZ(0.5), 0.0, 0.0, 0.0) }
        }
        super.aiStep()
    }

    override fun customServerAiStep(level: ServerLevel) {
        if (--heightOffsetTicks <= 0) {
            heightOffsetTicks = 100
            heightOffset = 0.5f + random.nextGaussian().toFloat() * 3f
        }
        target?.let {
            if (it.eyeY > eyeY + heightOffset) {
                deltaMovement = deltaMovement.add(0.0, (0.3f - deltaMovement.y) * 0.3f, 0.0)
                needsSync = true
            }
        }
        super.customServerAiStep(level)
    }

    companion object {
        fun attributes() = createMonsterAttributes()
            .add(Attributes.ATTACK_DAMAGE, 6.0)
            .add(Attributes.MOVEMENT_SPEED, 0.23f.toDouble())
            .add(Attributes.FOLLOW_RANGE, 48.0)
    }
}

private class IceSpikeAttackGoal(private val blaze: EvolvedColdBlaze) : Goal() {
    private var attackStep = 0
    private var attackTime = 0

    init { flags = EnumSet.of(Flag.MOVE, Flag.LOOK) }
    override fun canUse() = blaze.target?.isAlive == true
    override fun start() { attackStep = 0 }
    override fun requiresUpdateEveryTick() = true

    override fun tick() {
        val target = blaze.target ?: return
        attackTime--
        val distance = blaze.distanceToSqr(target)
        if (distance < 4) {
            if (attackTime <= 0) {
                attackTime = 20
                blaze.doHurtTarget(getServerLevel(blaze), target)
            }
            blaze.moveControl.setWantedPosition(target.x, target.y, target.z, 1.0)
        } else if (distance < blaze.getAttributeValue(Attributes.FOLLOW_RANGE).let { it * it }) {
            if (attackTime <= 0) {
                attackStep++
                attackTime = when {
                    attackStep == 1 -> 60
                    attackStep <= 4 -> 6
                    else -> { attackStep = 0; 100 }
                }
                if (attackStep > 1) {
                    blaze.level().levelEvent(null, 1018, blaze.blockPosition(), 0)
                    val spike = IceSpike(MobEntities.ICE_SPIKE.get(), blaze.level())
                    spike.setOwner(blaze)
                    spike.setPos(blaze.x, blaze.y + blaze.bbHeight / 2 + 1.2, blaze.z)
                    spike.shootFromRotation(blaze, blaze.xRot, blaze.yHeadRot, 0f, 0.8f, 1f)
                    blaze.level().addFreshEntity(spike)
                }
            }
            blaze.lookControl.setLookAt(target, 10f, 10f)
        } else {
            blaze.navigation.stop()
            blaze.moveControl.setWantedPosition(target.x, target.y, target.z, 1.0)
        }
    }
}
