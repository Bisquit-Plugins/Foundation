package host.bisquit.foundation.boss

import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.progress.ProgressTriggers
import net.minecraft.core.UUIDUtil
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.BossEvent
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.FloatGoal
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal
import net.minecraft.world.entity.ai.goal.RandomStrollGoal
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.monster.RangedAttackMob
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.arrow.Arrow
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin
import java.util.UUID

class SkeletonBoss(type: EntityType<out SkeletonBoss>, level: Level) :
    Boss(type, level, 1, "tier_1_dungeon_key", BossEvent.BossBarColor.GREEN), RangedAttackMob {
    var throwTimer: Int
        get() = entityData.get(THROW_TIMER)
        private set(value) { entityData.set(THROW_TIMER, value) }
    var postThrowDelay: Int
        get() = entityData.get(THROW_DELAY)
        private set(value) { entityData.set(THROW_DELAY, value) }
    private var thrownId: UUID? = null

    init {
        getAttribute(Attributes.MOVEMENT_SPEED)?.baseValue = 0.25 + 0.075 * (level.difficulty.id - 1).coerceAtLeast(0)
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(THROW_TIMER, 0)
        builder.define(THROW_DELAY, 20)
    }

    override fun registerGoals() {
        goalSelector.addGoal(1, FloatGoal(this))
        goalSelector.addGoal(2, BossRangedGoal(this, 10f))
        goalSelector.addGoal(2, RandomStrollGoal(this, 1.0))
        goalSelector.addGoal(3, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(3, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, HurtByTargetGoal(this))
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, Player::class.java, false, true))
    }

    override fun isInWater() = false
    @Suppress("OVERRIDE_DEPRECATION")
    override fun isPushedByFluid() = false
    override fun getDeathSound() = SoundEvents.EMPTY
    override fun playHurtSound(source: DamageSource) = playSound(ModSounds.ENTITY_OOH.get(), soundVolume, voicePitch + 1f)

    override fun aiStep() {
        super.aiStep()
        (level() as? ServerLevel)?.players()?.forEach { if (!it.isSpectator && it.distanceToSqr(this) < 400.0) ProgressTriggers.moonBossFound(it) }
        if (level().isClientSide || !isAlive || isNoAi) return
        if (throwTimer > 0) throwTimer--
        if (postThrowDelay > 0) postThrowDelay--
        if (throwTimer == 0 && isVehicle) {
            thrownId = firstPassenger?.uuid
            ejectPassengers()
            postThrowDelay = 20
        }
        if (postThrowDelay == 18) {
            thrownId?.let { (level() as? ServerLevel)?.getEntity(it) }?.let { passenger ->
                var away = passenger.position().subtract(position()).multiply(1.0, 0.0, 1.0)
                if (away.lengthSqr() < 0.0001) away = Vec3(random.nextDouble() - 0.5, 0.0, random.nextDouble() - 0.5)
                val motion = passenger.deltaMovement.scale(0.5).add(away.normalize().scale(2.4)).add(0.0, 0.48, 0.0)
                passenger.deltaMovement = Vec3(motion.x, motion.y.coerceAtMost(0.4), motion.z)
                passenger.needsSync = true
                broadcastBossSound(SoundEvents.ARROW_SHOOT, 0.2f)
            }
            thrownId = null
        }
        if (throwTimer == 0 && postThrowDelay == 0 && !isVehicle) {
            val player = target as? Player ?: return
            if (boundingBox.inflate(0.2).intersects(player.boundingBox) && player.startRiding(this, true, true)) {
                throwTimer = 40
                broadcastBossSound(ModSounds.ENTITY_BOSSLAUGH.get(), 0.2f)
            }
        }
    }

    override fun positionRider(passenger: Entity, move: Entity.MoveFunction) {
        if (!hasPassenger(passenger)) return
        val yaw = yHeadRot * Math.PI / 180.0
        move.accept(passenger, x - sin(yaw), y + bbHeight * 0.75 + 2 * cos((throwTimer + postThrowDelay) * 0.05), z + cos(yaw))
    }

    override fun performRangedAttack(target: LivingEntity, velocity: Float) {
        if (isVehicle) return
        val arrow = Arrow(level(), this, ItemStack(Items.ARROW), null)
        val delta = target.position().subtract(arrow.position())
        arrow.shoot(delta.x, target.y + target.bbHeight / 3 - arrow.y + delta.horizontalDistance() * 0.2,
            delta.z, 1.6f, (14 - level().difficulty.id * 4).toFloat())
        playSound(SoundEvents.SKELETON_SHOOT, 1f, 1f / (random.nextFloat() * 0.4f + 0.8f))
        level().addFreshEntity(arrow)
    }

    override fun dropExtraLoot(level: ServerLevel, source: DamageSource) {
        dropBow(level)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putInt("ThrowTimer", throwTimer)
        output.putInt("ThrowDelay", postThrowDelay)
        output.storeNullable("Thrown", UUIDUtil.CODEC, thrownId)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        throwTimer = input.getIntOr("ThrowTimer", 0)
        postThrowDelay = input.getIntOr("ThrowDelay", 0)
        thrownId = input.read("Thrown", UUIDUtil.CODEC).orElse(null)
    }

    companion object {
        private val THROW_TIMER = SynchedEntityData.defineId(SkeletonBoss::class.java, EntityDataSerializers.INT)
        private val THROW_DELAY = SynchedEntityData.defineId(SkeletonBoss::class.java, EntityDataSerializers.INT)
    }
}
