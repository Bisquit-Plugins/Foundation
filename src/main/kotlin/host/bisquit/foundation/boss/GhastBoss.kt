package host.bisquit.foundation.boss

import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.BossEvent
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.control.MoveControl
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.player.Player
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import java.util.EnumSet
import kotlin.math.atan2
import kotlin.math.ceil

class GhastBoss(type: EntityType<out GhastBoss>, level: Level) :
    FlyingBoss(type, level, 5, "dungeon_key_tier_5", BossEvent.BossBarColor.RED) {
    var attacking: Boolean
        get() = entityData.get(ATTACKING)
        private set(value) { entityData.set(ATTACKING, value) }

    init { moveControl = FlightControl() }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(ATTACKING, false)
    }

    override fun registerGoals() {
        goalSelector.addGoal(2, RandomFlightGoal())
        goalSelector.addGoal(2, LookGoal())
        goalSelector.addGoal(3, FireballGoal())
        targetSelector.addGoal(1, NearestAttackableTargetGoal(this, Player::class.java, 10, true, false, null))
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float): Boolean {
        val reflected = source.directEntity is LargeFireball && source.entity is Player
        return super.hurtServer(level, source, if (reflected) 5f else amount)
    }

    override fun isInvulnerableTo(level: ServerLevel, source: DamageSource): Boolean {
        if (source.directEntity is LargeFireball && source.entity is Player) return isInvulnerable
        return super.isInvulnerableTo(level, source)
    }

    override fun getAmbientSound() = SoundEvents.GHAST_AMBIENT
    override fun getHurtSound(source: DamageSource) = SoundEvents.GHAST_HURT
    override fun getDeathSound() = SoundEvents.GHAST_DEATH

    override fun aiStep() {
        super.aiStep()
        if (level().isClientSide) repeat(5) {
            level().addParticle(ParticleTypes.FLAME, x + (random.nextDouble() * 2 - 1) * bbWidth,
                y - 2 + random.nextDouble() * bbHeight, z + (random.nextDouble() * 2 - 1) * bbWidth, 0.0, 0.1, 0.0)
        }
    }

    fun spitFireball() {
        val victim = target ?: return
        val view = getViewVector(1f)
        val origin = Vec3(x + view.x * 4, y + bbHeight / 2 + 0.5, z + view.z * 4)
        val direction = Vec3(victim.x, victim.y + victim.bbHeight / 2, victim.z).subtract(origin)
        val aim = direction.add(random.nextGaussian() * 0.4, random.nextGaussian() * 0.4, random.nextGaussian() * 0.4)
        val fireball = LargeFireball(level(), this, aim, 2)
        prepareBossFireball(fireball, aim)
        fireball.setPos(origin)
        level().addFreshEntity(fireball)
        if (random.nextInt(6) == 0) target = null
    }

    private inner class RandomFlightGoal : Goal() {
        init { flags = EnumSet.of(Flag.MOVE) }
        override fun canUse(): Boolean {
            val distance = Vec3(moveControl.wantedX, moveControl.wantedY, moveControl.wantedZ).distanceToSqr(position())
            return !moveControl.hasWanted() || distance < 1 || distance > 3600
        }
        override fun canContinueToUse() = false
        override fun start() {
            moveControl.setWantedPosition(x + (random.nextFloat() * 2 - 1) * 16,
                y + (random.nextFloat() * 2 - 1) * 16, z + (random.nextFloat() * 2 - 1) * 16, 1.0)
        }
    }

    private inner class LookGoal : Goal() {
        init { flags = EnumSet.of(Flag.LOOK) }
        override fun canUse() = true
        override fun requiresUpdateEveryTick() = true
        override fun tick() {
            val victim = target
            val direction = if (victim != null && distanceToSqr(victim) < 4096) victim.position().subtract(position()) else deltaMovement
            yRot = (-atan2(direction.x, direction.z) * 180 / Math.PI).toFloat()
            yBodyRot = yRot
        }
    }

    private inner class FireballGoal : Goal() {
        private var timer = 0
        override fun canUse() = target != null
        override fun requiresUpdateEveryTick() = true
        override fun start() { timer = 0 }
        override fun stop() { attacking = false }
        override fun tick() {
            val victim = target ?: return
            if (distanceToSqr(victim) < 4096 && sensing.hasLineOfSight(victim)) {
                timer++
                lookControl.setLookAt(victim, 10f, maxHeadXRot.toFloat())
                if (timer == 10) playSound(SoundEvents.GHAST_WARN, 10f, voicePitch)
                if (timer == 20) {
                    playSound(SoundEvents.GHAST_SHOOT, 10f, voicePitch)
                    spitFireball()
                    timer = -40
                }
            } else if (timer > 0) timer--
            attacking = timer > 10
        }
    }

    private inner class FlightControl : MoveControl<GhastBoss>(this@GhastBoss) {
        private var cooldown = 0
        override fun tick() {
            if (operation != Operation.MOVE_TO || cooldown-- > 0) return
            cooldown += random.nextInt(5) + 2
            val delta = Vec3(wantedX - x, wantedY - y, wantedZ - z)
            val step = delta.normalize()
            var bounds = boundingBox
            repeat((ceil(delta.length()).toInt() - 1).coerceAtLeast(0)) {
                bounds = bounds.move(step)
                if (!level().noCollision(this@GhastBoss, bounds)) {
                    operation = Operation.WAIT
                    return
                }
            }
            deltaMovement = deltaMovement.add(step.scale(0.1))
        }
    }

    companion object {
        private val ATTACKING = SynchedEntityData.defineId(GhastBoss::class.java, EntityDataSerializers.BOOLEAN)
    }
}
