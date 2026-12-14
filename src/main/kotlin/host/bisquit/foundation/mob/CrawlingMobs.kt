package host.bisquit.foundation.mob

import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.*
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForgeMod
import net.neoforged.neoforge.fluids.FluidType

class Sludgeling(type: EntityType<out Sludgeling>, level: Level) : Monster(type, level), Breathless {
    override val canBreatheWithoutOxygen = true

    override fun registerGoals() {
        goalSelector.addGoal(1, MeleeAttackGoal(this, 0.25, true))
        targetSelector.addGoal(1, NearestAttackableTargetGoal(this, Player::class.java, 10, false, true, null))
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, LivingEntity::class.java, 10, false, true) { it, _ ->
            it is EvolvedZombie || it is EvolvedSkeleton || it is EvolvedSpider || it is EvolvedCreeper
        })
    }

    override fun canDrownInFluidType(type: FluidType) = type != NeoForgeMod.WATER_TYPE.value() && super.canDrownInFluidType(type)
    override fun getMovementEmission() = MovementEmission.NONE
    override fun getAmbientSound() = SoundEvents.SILVERFISH_AMBIENT
    override fun getHurtSound(source: DamageSource) = SoundEvents.SILVERFISH_HURT
    override fun getDeathSound() = SoundEvents.SILVERFISH_DEATH
    override fun playStepSound(pos: BlockPos, state: BlockState) = playSound(SoundEvents.SILVERFISH_STEP, 0.15f, 1f)

    override fun tick() {
        yBodyRot = yRot
        super.tick()
    }

    companion object {
        fun attributes() = createMonsterAttributes().add(Attributes.MAX_HEALTH, 7.0).add(Attributes.MOVEMENT_SPEED, 1.0)
    }
}

class Juicer(type: EntityType<out Juicer>, level: Level) : Monster(type, level), Breathless {
    override val canBreatheWithoutOxygen = true

    override fun registerGoals() {
        goalSelector.addGoal(4, MeleeAttackGoal(this, 1.0, true))
        goalSelector.addGoal(5, RandomStrollGoal(this, 0.8))
        goalSelector.addGoal(6, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(6, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, HurtByTargetGoal(this))
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, Player::class.java, true))
    }

    override fun canDrownInFluidType(type: FluidType) = type != NeoForgeMod.WATER_TYPE.value() && super.canDrownInFluidType(type)
    override fun getMovementEmission() = MovementEmission.NONE
    override fun getAmbientSound() = SoundEvents.SPIDER_AMBIENT
    override fun getHurtSound(source: DamageSource) = SoundEvents.SPIDER_HURT
    override fun getDeathSound() = SoundEvents.SPIDER_DEATH
    override fun getVoicePitch() = super.getVoicePitch() + 0.4f
    override fun playStepSound(pos: BlockPos, state: BlockState) = playSound(SoundEvents.SPIDER_STEP, 0.15f, 1f)
    override fun makeStuckInBlock(state: BlockState, speed: Vec3) {}

    companion object {
        fun attributes() = createMonsterAttributes().add(Attributes.MOVEMENT_SPEED, 0.3f.toDouble())
    }
}
