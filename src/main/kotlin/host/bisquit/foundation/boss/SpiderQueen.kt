package host.bisquit.foundation.boss

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.UUIDUtil
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.BossEvent
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal
import net.minecraft.world.entity.ai.goal.RandomStrollGoal
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class SpiderQueen(type: EntityType<out SpiderQueen>, level: Level) :
    Boss(type, level, 3, "tier_3_dungeon_key", BossEvent.BossBarColor.PURPLE) {
    var burrowedCount: Int
        get() = entityData.get(BURROWED)
        private set(value) { entityData.set(BURROWED, value) }
    var shouldEvade = false
        private set
    private var rangedCooldown = 0
    private var repath = 0
    private val children = mutableListOf<UUID>()
    private val childPositions = mutableMapOf<UUID, BlockPos>()
    private val defeatedChildren = mutableSetOf<UUID>()


    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(BURROWED, -1)
    }

    override fun registerGoals() {
        goalSelector.addGoal(4, object : MeleeAttackGoal(this, 1.0, true) {
            override fun canUse() = !shouldEvade && super.canUse()
            override fun canContinueToUse() = !shouldEvade && super.canContinueToUse()
        })
        goalSelector.addGoal(5, RandomStrollGoal(this, 0.8))
        goalSelector.addGoal(6, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(6, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, HurtByTargetGoal(this))
        targetSelector.addGoal(2, NearestAttackableTargetGoal(this, Player::class.java, true))
    }

    override fun tick() {
        super.tick()
        val server = level() as? ServerLevel ?: return
        if (!isAlive || isNoAi) return
        if (!shouldEvade) {
            val victim = target ?: return
            lookControl.setLookAt(victim, 30f, 30f)
            rangedCooldown--
            val distance = distanceTo(victim)
            if (rangedCooldown == 0 && position().distanceToSqr(victim.position().add(0.0, victim.bbHeight / 3.0, 0.0)) > 25) {
                fireWeb(victim)
                rangedCooldown = (distance / 5 * 40 + 20).toInt()
            } else if (rangedCooldown < 0) rangedCooldown = (distance / 5 * 40 + 20).toInt()
            return
        }
        val room = spawner?.roomBounds ?: return endEvade()
        val dx = room.center.x - x
        val dz = room.center.z - z
        val dy = room.maxY - y
        val speed = getAttributeValue(Attributes.MOVEMENT_SPEED)
        deltaMovement = Vec3((dx / 2).coerceIn(-speed, speed), deltaMovement.y, (dz / 2).coerceIn(-speed, speed))
        if (--repath <= 0) {
            navigation.moveTo(room.center.x, y, room.center.z, speed)
            repath = 10
        }
        if (abs(dx) < 0.1 && abs(dz) < 0.1) {
            deltaMovement = Vec3(deltaMovement.x, dy.coerceAtMost(0.2), deltaMovement.z)
            if (abs(dy) - bbHeight < 1.1 && abs(y - yo) < 0.05) {
                if (burrowedCount >= 0 && tickCount % 20 == 0 && children.size < MAX_CHILDREN) {
                    val child = BuiltInRegistries.ENTITY_TYPE.getOptional(Foundation.id("juicer")).orElse(null)
                        ?.create(server, EntitySpawnReason.MOB_SUMMONED)
                    if (child != null) {
                        val angle = random.nextDouble() * Math.PI * 2
                        child.setPos(x + 3 * sin(angle), y + 0.2, z + 3 * cos(angle))
                        if (child is QueenMinion) child.hanging = true
                        if (server.addFreshEntity(child)) {
                            children += child.uuid
                            childPositions[child.uuid] = child.blockPosition()
                        }
                    }
                }
                burrowedCount = (burrowedCount + 1).coerceAtMost(20)
            }
        }
        children.forEach { id ->
            val child = server.getEntity(id)
            if (child != null) {
                childPositions[id] = child.blockPosition()
                if (!child.isAlive) defeatedChildren.add(id)
            } else if (childPositions[id]?.let { server.hasChunkAt(it) && server.areEntitiesLoaded(ChunkPos.pack(it)) } == true) {
                defeatedChildren.add(id)
            }
        }
        if (children.size >= MAX_CHILDREN && children.all { it in defeatedChildren }) endEvade()
    }

    private fun endEvade() {
        children.clear()
        childPositions.clear()
        defeatedChildren.clear()
        shouldEvade = false
        burrowedCount = -1
    }

    fun fireWeb(target: LivingEntity) {
        val web = WebShot(BossFeature.WEB.get(), level())
        web.setOwner(this)
        val direction = target.position().subtract(position())
        val horizontal = direction.horizontalDistance()
        val offset = direction.multiply(1.0, 0.0, 1.0).normalize()
        web.setPos(x + offset.x, eyeY - 0.1, z + offset.z)
        web.shoot(direction.x, target.y + target.bbHeight / 3 - web.y + horizontal * 0.2,
            direction.z, 0.8f, (14 - level().difficulty.id * 4).toFloat())
        playSound(SoundEvents.ARROW_SHOOT, 1f, 1f / (random.nextFloat() * 0.4f + 0.8f))
        level().addFreshEntity(web)
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float): Boolean {
        val before = health
        val result = super.hurtServer(level, source, amount)
        if (result && isAlive && (before >= maxHealth / 3 && health < maxHealth / 3 ||
                before >= maxHealth * 2 / 3 && health < maxHealth * 2 / 3)) shouldEvade = true
        return result
    }

    override fun isInvulnerableTo(level: ServerLevel, source: DamageSource) =
        burrowedCount >= 0 && !source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source)
    @Suppress("OVERRIDE_DEPRECATION")
    override fun canBeAffected(effect: MobEffectInstance) = effect.effect != MobEffects.POISON && super.canBeAffected(effect)
    override fun makeStuckInBlock(state: BlockState, motion: Vec3) {
        if (!state.`is`(Blocks.COBWEB)) super.makeStuckInBlock(state, motion)
    }
    override fun getAmbientSound() = SoundEvents.SPIDER_AMBIENT
    override fun getHurtSound(source: DamageSource) = SoundEvents.SPIDER_HURT
    override fun getDeathSound() = SoundEvents.SPIDER_DEATH
    override fun deathSoundTick() = -1
    override fun getVoicePitch() = (random.nextFloat() - random.nextFloat()) * 0.1f + 0.4f
    override fun getSoundVolume() = 5f
    override fun playStepSound(pos: BlockPos, state: BlockState) { playSound(SoundEvents.SPIDER_STEP, 0.5f, 0.5f) }

    override fun dropExtraLoot(level: ServerLevel, source: DamageSource) {
        val count = random.nextInt(3) + random.nextInt(lootLevel + 1)
        if (count > 0) spawnAtLocation(level, ItemStack(Items.STRING, count))
        if (killedByPlayer && (random.nextInt(3) == 0 || random.nextInt(lootLevel + 1) > 0)) spawnAtLocation(level, Items.SPIDER_EYE)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putBoolean("ShouldEvade", shouldEvade)
        output.putInt("Burrowed", burrowedCount)
        output.list("Children", UUIDUtil.CODEC).also { list -> children.forEach(list::add) }
        output.child("ChildPositions").also { positions -> childPositions.forEach { (id, pos) -> positions.putLong(id.toString(), pos.asLong()) } }
        output.list("DefeatedChildren", UUIDUtil.CODEC).also { list -> defeatedChildren.forEach(list::add) }
        output.putInt("RangedCooldown", rangedCooldown)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        shouldEvade = input.getBooleanOr("ShouldEvade", false)
        burrowedCount = input.getIntOr("Burrowed", -1)
        children.clear()
        childPositions.clear()
        defeatedChildren.clear()
        input.listOrEmpty("Children", UUIDUtil.CODEC).stream().forEach { children += it }
        val positions = input.childOrEmpty("ChildPositions")
        children.forEach { id -> positions.getLong(id.toString()).ifPresent { childPositions[id] = BlockPos.of(it) } }
        input.listOrEmpty("DefeatedChildren", UUIDUtil.CODEC).stream().forEach { defeatedChildren += it }
        rangedCooldown = input.getIntOr("RangedCooldown", 0)
    }

    companion object {
        private const val MAX_CHILDREN = 6
        private val BURROWED = SynchedEntityData.defineId(SpiderQueen::class.java, EntityDataSerializers.INT)
    }
}
