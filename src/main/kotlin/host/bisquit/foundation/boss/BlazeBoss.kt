package host.bisquit.foundation.boss

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.IceSpike
import host.bisquit.foundation.mob.MobEntities
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries

import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.DamageTypeTags
import net.minecraft.tags.ItemTags
import net.minecraft.world.BossEvent
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import java.util.EnumSet

class BlazeBoss(type: EntityType<out BlazeBoss>, level: Level) :
    Boss(type, level, 4, "dungeon_key_tier_4", BossEvent.BossBarColor.BLUE) {
    private var summoned = false

    override fun registerGoals() {
        goalSelector.addGoal(4, IceAttackGoal())
        goalSelector.addGoal(5, MoveTowardsRestrictionGoal(this, 1.0))
        goalSelector.addGoal(7, WaterAvoidingRandomStrollGoal(this, 1.0, 0f))
        goalSelector.addGoal(8, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(8, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, HurtByTargetGoal(this).setAlertOthers())
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, Player::class.java, true))
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float): Boolean {
        if (source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount)
        if (isInvulnerable) return false
        val player = source.entity as? Player
        if (player != null && player.mainHandItem.isEmpty) return false
        val damage = if (player?.mainHandItem?.`is`(ItemTags.SWORDS) == true || amount > 3) 3f else 0f
        return super.hurtServer(level, source, damage)
    }

    override fun isInWater() = false
    @Suppress("OVERRIDE_DEPRECATION")
    override fun isPushedByFluid() = false
    override fun getAmbientSound() = SoundEvents.BLAZE_AMBIENT
    override fun getHurtSound(source: DamageSource) = SoundEvents.BLAZE_HURT
    override fun getDeathSound() = SoundEvents.BLAZE_DEATH

    override fun aiStep() {
        super.aiStep()
        if (level().isClientSide) {
            repeat(5) {
                level().addParticle(ParticleTypes.SNOWFLAKE, x + (random.nextDouble() * 2 - 1) * bbWidth,
                    y + random.nextDouble() * bbHeight, z + (random.nextDouble() * 2 - 1) * bbWidth, 0.0, 0.0, 0.0)
            }
        } else if (isAlive && health <= maxHealth / 2 && !summoned) {
            summoned = true
            repeat(4) {
                val minion = BuiltInRegistries.ENTITY_TYPE.getOptional(Foundation.id("evolved_cold_blaze")).orElse(null)
                    ?.create(level(), EntitySpawnReason.MOB_SUMMONED)
                if (minion != null) {
                    minion.setPos(x + random.nextFloat(), y, z + random.nextFloat())
                    level().addFreshEntity(minion)
                }
            }
            heal(maxHealth / 4)
            (level() as? ServerLevel)?.sendParticles(ParticleTypes.BUBBLE,
                x, y + 1, z, 50, 0.2, 0.3, 0.2, 0.1)
        }
    }

    fun fireSpike(pitch: Float = xRot, yaw: Float = yHeadRot, height: Double = 1.6, pitchOffset: Float = 1f) {
        val spike = IceSpike(MobEntities.ICE_SPIKE.get(), level())
        spike.setOwner(this)
        spike.setPos(x, y + bbHeight / 2 + height, z)
        spike.shootFromRotation(this, pitch, yaw, pitchOffset, 0.8f, 1f)
        level().addFreshEntity(spike)
    }

    override fun tickDeath() {
        val before = deathTime
        super.tickDeath()
        if (!level().isClientSide && deathTime != before && deathTime % 2 == 0) {
            fireSpike(xRot + tickCount % 40, yHeadRot + random.nextInt(360), 1.5, 0f)
        }
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putBoolean("Summoned", summoned)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        summoned = input.getBooleanOr("Summoned", false)
    }

    private inner class IceAttackGoal : Goal() {
        private var step = 0
        private var cooldown = 0
        init { flags = EnumSet.of(Flag.MOVE, Flag.LOOK) }
        override fun canUse() = target?.isAlive == true
        override fun requiresUpdateEveryTick() = true
        override fun start() { step = 0 }

        override fun tick() {
            val victim = target ?: return
            cooldown--
            val distance = distanceToSqr(victim)
            if (distance < 4) {
                if (cooldown <= 0) {
                    cooldown = 20
                    doHurtTarget(getServerLevel(level()), victim)
                }
                moveControl.setWantedPosition(victim.x, victim.y, victim.z, 1.0)
            } else if (distance < getAttributeValue(Attributes.FOLLOW_RANGE).let { it * it }) {
                lookControl.setLookAt(victim, 10f, 60f)
                if (cooldown <= 0) {
                    step++
                    when {
                        step == 1 -> cooldown = 40
                        step <= 4 -> cooldown = 6
                        else -> { cooldown = 40; step = 0 }
                    }
                    if (step > 1) {
                        level().levelEvent(null, 1018, blockPosition(), 0)
                        fireSpike()
                    }
                }
            } else {
                navigation.stop()
                moveControl.setWantedPosition(victim.x, victim.y, victim.z, 1.0)
            }
        }
    }
}
