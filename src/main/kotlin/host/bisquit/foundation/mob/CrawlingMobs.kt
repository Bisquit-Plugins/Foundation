package host.bisquit.foundation.mob

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.QueenMinion
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.*
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.ai.navigation.PathNavigation
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForgeMod
import net.neoforged.neoforge.fluids.FluidType
import kotlin.math.abs

class Sludgeling(type: EntityType<out Sludgeling>, level: Level) : Monster(type, level), Breathless {
    override val canBreatheWithoutOxygen = true

    override fun registerGoals() {
        goalSelector.addGoal(1, MeleeAttackGoal(this, 0.25, true))
        goalSelector.addGoal(4, MeleeAttackGoal(this, 1.0, false))
        targetSelector.addGoal(1, NearestAttackableTargetGoal(this, Player::class.java, 10, false, true, null))
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, LivingEntity::class.java, 10, false, true) {
            it is EvolvedZombie || it is EvolvedSkeleton || it is EvolvedSpider || it is EvolvedCreeper
        })
        targetSelector.addGoal(3, NearestAttackableTargetGoal(this, LivingEntity::class.java, 200, false, true) {
            BuiltInRegistries.ENTITY_TYPE.getKey(it.type) == Foundation.id("slimeling")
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

class Juicer(type: EntityType<out Juicer>, level: Level) : Monster(type, level), Breathless, QueenMinion {
    override val canBreatheWithoutOxygen = true
    private var jumpTarget: BlockPos? = null
    private var jumpCooldown = random.nextInt(200) + 50

    override var hanging: Boolean
        get() = entityData.get(FALLING)
        set(value) { entityData.set(FALLING, value) }
    var falling: Boolean
        get() = entityData.get(FALLING)
        private set(value) { entityData.set(FALLING, value) }

    init {
        moveControl = CeilingMoveControl(this)
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(HANGING, false)
        builder.define(FALLING, false)
    }

    override fun createNavigation(level: Level): PathNavigation = CeilingNavigation(this, level)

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

    override fun aiStep() {
        if (hanging) setOnGround(true)
        super.aiStep()
        if (!level().isClientSide && jumpTarget == null) {
            if (jumpCooldown > 0) jumpCooldown-- else if (!findJumpTarget()) jumpCooldown = 20
        }
        if (hanging) deltaMovement = deltaMovement.multiply(1.0, 0.0, 1.0)
    }

    override fun move(type: MoverType, movement: Vec3) {
        super.move(type, movement)
        if (hanging) setOnGround(true)
    }

    private fun isDungeonBrick(pos: BlockPos): Boolean {
        val id = BuiltInRegistries.BLOCK.getKey(level().getBlockState(pos).block)
        return id == Foundation.id("venus_dungeon_bricks_1") || id == Foundation.id("venus_dungeon_bricks_2")
    }

    private fun findJumpTarget(): Boolean {
        val support = BlockPos.containing(x, y + if (hanging) 1.0 else -0.5, z)
        if (!isDungeonBrick(support)) return false
        val hit = level().clip(ClipContext(position(), position().add(0.0, if (hanging) -10.0 else 10.0, 0.0), ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, this))
        if (hit.type != HitResult.Type.BLOCK || !isDungeonBrick(hit.blockPos)) return false
        jumpTarget = if (hanging) hit.blockPos else hit.blockPos.below()
        falling = true
        return true
    }

    override fun tick() {
        super.tick()
        if (level().isClientSide) return
        val destination = jumpTarget ?: return
        val difference = Vec3(destination.x - x + 0.5, destination.y - y + 0.6, destination.z - z + 0.5)
        deltaMovement = Vec3((difference.x / 2).coerceIn(-0.2123, 0.2123), (difference.y / 2).coerceIn(-0.2123, 0.2123),
            (difference.z / 2).coerceIn(-0.2123, 0.2123))
        val ascending = difference.y > 0
        val arrived = difference.y != 0.0 && abs(destination.y - (y + deltaMovement.y)) < if (ascending) 0.4 else 0.8
        if (arrived) {
            setPos(destination.x + 0.5, destination.y + if (ascending) 0.2 else 1.0, destination.z + 0.5)
            jumpTarget = null
            falling = false
            jumpCooldown = random.nextInt(180) + 60
            hanging = ascending
        } else hanging = false
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        tag.putInt("JumpCooldown", jumpCooldown)
        tag.putBoolean("Hanging", hanging)
        jumpTarget?.let { tag.putLong("JumpTarget", it.asLong()) }
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        jumpCooldown = tag.getInt("JumpCooldown")
        hanging = tag.getBoolean("Hanging")
        jumpTarget = if (tag.contains("JumpTarget")) BlockPos.of(tag.getLong("JumpTarget")) else null
        falling = jumpTarget != null || tag.getBoolean("Hanging")
    }

    companion object {
        private val HANGING = SynchedEntityData.defineId(Juicer::class.java, EntityDataSerializers.BOOLEAN)
        private val FALLING = SynchedEntityData.defineId(Juicer::class.java, EntityDataSerializers.BOOLEAN)
        fun attributes() = createMonsterAttributes().add(Attributes.MOVEMENT_SPEED, 0.3f.toDouble())
    }
}
