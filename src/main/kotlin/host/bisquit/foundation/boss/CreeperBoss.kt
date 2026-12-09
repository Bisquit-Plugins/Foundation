package host.bisquit.foundation.boss

import host.bisquit.foundation.core.registry.ModSounds
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.BossEvent
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.goal.FloatGoal
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal
import net.minecraft.world.entity.ai.goal.RandomStrollGoal
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.monster.RangedAttackMob
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3

class CreeperBoss(type: EntityType<out CreeperBoss>, level: Level) :
    Boss(type, level, 2, "tier_2_dungeon_key", BossEvent.BossBarColor.YELLOW), RangedAttackMob {
    val headsRemaining get() = when {
        health <= 0 -> 0
        health <= maxHealth / 3 -> 1
        health <= maxHealth * 2 / 3 -> 2
        else -> 3
    }

    override fun registerGoals() {
        goalSelector.addGoal(1, FloatGoal(this))
        goalSelector.addGoal(2, BossRangedGoal(this, 20f))
        goalSelector.addGoal(2, RandomStrollGoal(this, 1.0))
        goalSelector.addGoal(3, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(3, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, HurtByTargetGoal(this))
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, Player::class.java, 10, true, false, null))
    }

    private fun isFireball(source: DamageSource) = source.`is`(DamageTypes.FIREBALL) || source.`is`(DamageTypes.UNATTRIBUTED_FIREBALL)

    override fun isInvulnerableTo(level: ServerLevel, source: DamageSource): Boolean {
        if (isFireball(source)) return isInvulnerable && !source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)
        return super.isInvulnerableTo(level, source)
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float) =
        (isFireball(source) || source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, amount)
    override fun getAmbientSound() = null
    override fun getDeathSound() = SoundEvents.EMPTY
    override fun playHurtSound(source: DamageSource) = playSound(ModSounds.ENTITY_OUCH.get(), soundVolume, voicePitch - 0.15f)
    override fun deathSoundTick() = 1
    override fun deathSoundPitch() = voicePitch - 0.1f

    override fun performRangedAttack(target: LivingEntity, velocity: Float) {
        level().levelEvent(null, 1024, blockPosition(), 0)
        val origin = Vec3(x, y + 5.5, z)
        val aim = Vec3(target.x, target.y + target.eyeHeight * 0.5, target.z).subtract(origin)
        val projectile = TntProjectile(BossFeature.TNT.get(), level())
        projectile.setOwner(this)
        projectile.setPos(origin)
        projectile.launch(aim.scale(0.5))
        level().addFreshEntity(projectile)
    }

    override fun dropExtraLoot(level: ServerLevel, source: DamageSource) {
        dropBow(level)
    }
}
