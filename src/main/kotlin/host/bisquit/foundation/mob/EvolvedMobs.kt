package host.bisquit.foundation.mob

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.space.celestialBody
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.Difficulty
import net.minecraft.world.DifficultyInstance
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.SpawnGroupData
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.*
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.animal.feline.Ocelot
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.monster.Enderman
import net.minecraft.world.entity.monster.Witch
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton
import net.minecraft.world.entity.monster.skeleton.Skeleton
import net.minecraft.world.entity.monster.spider.Spider
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.ServerLevelAccessor
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import kotlin.math.sqrt

internal val Level.mobDifficulty: Int
    get() = when (difficulty) {
        Difficulty.HARD -> 2
        Difficulty.NORMAL -> 1
        else -> 0
    }

internal fun LivingEntity.evolvedJumpPower(base: Double, minimum: Double): Float {
    val gravity = level().celestialBody?.value()?.environment?.gravity?.toDouble() ?: 1.0
    val factor = sqrt(1.0 / gravity).coerceIn(0.75, 2.5)
    return (base / factor).coerceAtLeast(minimum).toFloat() + jumpBoostPower
}

class EvolvedZombie(type: EntityType<out EvolvedZombie>, level: Level) : Zombie(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    override fun convertsInWater() = false
    override fun getJumpPower() = evolvedJumpPower(0.48, 0.24)

    init {
        val difficulty = level.mobDifficulty
        getAttribute(Attributes.MOVEMENT_SPEED)?.baseValue = 0.26 + 0.04 * difficulty
        getAttribute(Attributes.ATTACK_DAMAGE)?.baseValue = 3.0 + difficulty
        getAttribute(Attributes.FOLLOW_RANGE)?.baseValue = 16.0 + 2.0 * difficulty
    }

    companion object {
        fun attributes() = createAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.JUMP_STRENGTH, 0.48)
    }
}

class EvolvedSkeleton(type: EntityType<out EvolvedSkeleton>, level: Level) : Skeleton(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    override fun getJumpPower() = evolvedJumpPower(0.45, 0.24)

    companion object {
        fun attributes() = AbstractSkeleton.createAttributes()
            .add(Attributes.MAX_HEALTH, 25.0)
            .add(Attributes.MOVEMENT_SPEED, 0.35f.toDouble())
            .add(Attributes.JUMP_STRENGTH, 0.45)
    }
}

class EvolvedSpider(type: EntityType<out EvolvedSpider>, level: Level) : Spider(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    override fun getJumpPower() = evolvedJumpPower(0.52, 0.26)

    init {
        val difficulty = level.mobDifficulty
        getAttribute(Attributes.MOVEMENT_SPEED)?.baseValue = 0.3 + 0.05 * difficulty
        getAttribute(Attributes.ATTACK_DAMAGE)?.baseValue = 2.0 + difficulty
    }

    override fun finalizeSpawn(level: ServerLevelAccessor, difficulty: DifficultyInstance, reason: EntitySpawnReason, data: SpawnGroupData?): SpawnGroupData? {
        val group = super.finalizeSpawn(level, difficulty, reason, data)
        passengers.toList().forEach {
            it.stopRiding()
            it.discard()
        }
        if (random.nextInt(100) == 0) {
            MobEntities.EVOLVED_SKELETON.get().create(level.level, reason)?.let { skeleton ->
                skeleton.snapTo(x, y, z, yRot, 0f)
                skeleton.finalizeSpawn(level, difficulty, reason, null)
                skeleton.startRiding(this)
            }
        }
        return group
    }

    companion object {
        fun attributes() = createAttributes().add(Attributes.MAX_HEALTH, 22.0).add(Attributes.JUMP_STRENGTH, 0.52)
    }
}

class EvolvedCreeper(type: EntityType<out EvolvedCreeper>, level: Level) : Creeper(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    override fun getJumpPower() = evolvedJumpPower(0.45, 0.22)

    override fun registerGoals() {
        goalSelector.addGoal(1, FloatGoal(this))
        goalSelector.addGoal(2, SwellGoal(this))
        goalSelector.addGoal(3, AvoidEntityGoal(this, Ocelot::class.java, 6f, 1.0, 1.2))
        goalSelector.addGoal(4, MeleeAttackGoal(this, 1.0, false))
        goalSelector.addGoal(5, RandomStrollGoal(this, 0.8))
        goalSelector.addGoal(6, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(6, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, NearestAttackableTargetGoal(this, Player::class.java, true))
        targetSelector.addGoal(2, HurtByTargetGoal(this))
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(BABY, false)
    }

    override fun isBaby() = entityData.get(BABY)

    override fun setBaby(baby: Boolean) {
        entityData.set(BABY, baby)
        if (!level().isClientSide) {
            getAttribute(Attributes.MOVEMENT_SPEED)?.let { speed ->
                speed.removeModifier(BABY_SPEED.id)
                if (baby) speed.addTransientModifier(BABY_SPEED)
            }
        }
        refreshDimensions()
    }

    override fun onSyncedDataUpdated(key: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(key)
        if (key == BABY) refreshDimensions()
    }

    override fun getBaseExperienceReward(level: ServerLevel) =
        super.getBaseExperienceReward(level).let { if (isBaby) it * 5 / 2 else it }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putBoolean("IsBaby", isBaby)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        isBaby = input.getBooleanOr("IsBaby", false)
    }

    companion object {
        private val BABY = SynchedEntityData.defineId(EvolvedCreeper::class.java, EntityDataSerializers.BOOLEAN)
        private val BABY_SPEED = AttributeModifier(Foundation.id("baby_creeper_speed"), 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
        fun attributes() = createAttributes().add(Attributes.MAX_HEALTH, 25.0).add(Attributes.JUMP_STRENGTH, 0.45)
    }
}

class EvolvedEnderman(type: EntityType<out EvolvedEnderman>, level: Level) : Enderman(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
}

class EvolvedWitch(type: EntityType<out EvolvedWitch>, level: Level) : Witch(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
}
