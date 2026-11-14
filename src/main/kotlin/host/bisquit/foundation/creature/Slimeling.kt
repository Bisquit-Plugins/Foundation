package host.bisquit.foundation.creature

import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.mob.Breathless
import host.bisquit.foundation.mob.evolvedJumpPower
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.*
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.*
import net.minecraft.world.entity.ai.goal.target.*
import net.minecraft.world.entity.animal.Animal
import net.minecraft.world.entity.animal.horse.Horse
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.monster.Ghast
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.neoforged.neoforge.event.EventHooks
import net.neoforged.neoforge.fluids.FluidType
import kotlin.math.floor
import kotlin.math.sqrt

class Slimeling(type: EntityType<out Slimeling>, level: Level) : TamableAnimal(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    val cargo = SlimelingInventory(this)
    var growth: Int
        get() = entityData.get(GROWTH)
        set(value) {
            entityData.set(GROWTH, value.coerceIn(0, MAX_GROWTH))
            updateAttributes()
        }
    var color: Int
        get() = entityData.get(COLOR)
        set(value) { entityData.set(COLOR, value and 0xffffff) }
    var strength: Float
        get() = entityData.get(STRENGTH)
        set(value) {
            entityData.set(STRENGTH, value.coerceIn(0.05f, 1f))
            updateAttributes()
        }
    var kills: Int
        get() = entityData.get(KILLS)
        set(value) { entityData.set(KILLS, value) }
    var ownerName: String
        get() = entityData.get(OWNER_NAME)
        set(value) { entityData.set(OWNER_NAME, value) }
    val favoriteFood get() = BuiltInRegistries.ITEM.byId(entityData.get(FOOD))
    val growthScale get() = 0.5f + growth.toFloat() / MAX_GROWTH * 0.5f
    internal var feedingCredit = 0
        private set

    init {
        if (!level.isClientSide) {
            color = EGG_COLORS[random.nextInt(EGG_COLORS.size)]
            randomizeFood()
        }
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(GROWTH, 0)
        builder.define(COLOR, 0xff0000)
        builder.define(STRENGTH, 0.05f)
        builder.define(KILLS, 0)
        builder.define(OWNER_NAME, "")
        builder.define(FOOD, BuiltInRegistries.ITEM.getId(Items.GOLD_INGOT))
    }

    override fun registerGoals() {
        goalSelector.addGoal(1, FloatGoal(this))
        goalSelector.addGoal(2, object : SitWhenOrderedToGoal(this) {
            override fun canUse() = isTame && !isInWaterOrBubble && owner?.let {
                !(distanceToSqr(it) < 144.0 && it.lastHurtByMob != null) && isOrderedToSit
            } == true
        })
        goalSelector.addGoal(3, LeapAtTargetGoal(this, 0.4f))
        goalSelector.addGoal(4, MeleeAttackGoal(this, 1.0, true))
        goalSelector.addGoal(5, FollowOwnerGoal(this, 1.0, 10f, 2f))
        goalSelector.addGoal(6, BreedGoal(this, 1.0))
        goalSelector.addGoal(7, RandomStrollGoal(this, 1.0))
        goalSelector.addGoal(9, LookAtPlayerGoal(this, Player::class.java, 8f))
        goalSelector.addGoal(9, RandomLookAroundGoal(this))
        targetSelector.addGoal(1, OwnerHurtByTargetGoal(this))
        targetSelector.addGoal(2, OwnerHurtTargetGoal(this))
        targetSelector.addGoal(3, HurtByTargetGoal(this).setAlertOthers())
        targetSelector.addGoal(4, NonTameRandomTargetGoal(this, Mob::class.java, false) {
            BuiltInRegistries.ENTITY_TYPE.getKey(it.type).toString() == "foundation:sludgeling"
        })
    }

    override fun onSyncedDataUpdated(accessor: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(accessor)
        if (accessor == GROWTH) refreshDimensions()
    }

    private fun randomizeFood() {
        entityData.set(FOOD, BuiltInRegistries.ITEM.getId(FOODS[random.nextInt(FOODS.size)]))
    }

    private fun updateAttributes() {
        getAttribute(Attributes.MAX_HEALTH)?.baseValue = if (isTame) 20.001 + 30.0 * growth / MAX_GROWTH else 8.0
        getAttribute(Attributes.ATTACK_DAMAGE)?.baseValue = (if (isTame) 5.0 else 2.0) * strength
    }

    override fun applyTamingSideEffects() = updateAttributes()
    override fun getOwner(): LivingEntity? = super.getOwner() ?: ownerName.takeIf { it.isNotEmpty() }?.let { name ->
        level().players().firstOrNull { it.name.string == name }
    }
    override fun isOwnedBy(entity: LivingEntity) = ownerUUID == entity.uuid || owner === entity
    override fun canDrownInFluidType(type: FluidType) = false
    override fun isFood(stack: ItemStack) = false
    override fun getJumpPower() = evolvedJumpPower(0.48, 0.28)
    override fun isBaby() = growth < MAX_GROWTH * 0.33f
    override fun getAgeScale() = growthScale

    override fun tick() {
        super.tick()
        if (!level().isClientSide) {
            if (tickCount % 2 == 0 && growth < MAX_GROWTH) growth++
            if (ownerName.isEmpty()) owner?.let { ownerName = it.name.string }
        }
    }

    fun toggleSitting() {
        isOrderedToSit = !isOrderedToSit
        setInSittingPose(isOrderedToSit)
        navigation.stop()
        target = null
        jumping = false
    }

    override fun mobInteract(player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        if (!isTame && stack.`is`(Items.SLIME_BALL)) {
            if (!level().isClientSide) {
                stack.consume(1, player)
                if (random.nextInt(3) == 0 && !EventHooks.onAnimalTame(this, player)) {
                    tame(player)
                    ownerName = player.name.string
                    navigation.stop()
                    target = null
                    isOrderedToSit = true
                    setInSittingPose(true)
                    health = 20f
                    level().broadcastEntityEvent(this, 7.toByte())
                } else level().broadcastEntityEvent(this, 6.toByte())
            }
            return InteractionResult.sidedSuccess(level().isClientSide)
        }
        if (!isTame) return super.mobInteract(player, hand)
        if (!level().isClientSide) {
            if (!isOwnedBy(player) && stack.`is`(favoriteFood)) {
                player.displayClientMessage(Component.translatable("gui.slimeling.chat.wrong_player"), true)
            } else if (isOwnedBy(player) && stack.`is`(favoriteFood)) {
                stack.shrink(1)
                feedingCredit = 1200
                if (random.nextInt(3) == 0) randomizeFood()
                if (player is ServerPlayer) CreatureNetwork.openStats(player, this, true)
            } else {
                if (player is ServerPlayer) CreatureNetwork.openStats(player, this, false)
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide)
    }

    internal fun feed(action: SlimelingAction, player: Player) {
        if (feedingCredit <= 0 || !isOwnedBy(player)) return
        val applied = when (action) {
            SlimelingAction.GROW -> if (growth < MAX_GROWTH) { growth += 5000; true } else false
            SlimelingAction.BREED -> if (!isBaby && !isInLove) { setInLove(player); true } else false
            SlimelingAction.STRENGTHEN -> if (strength < 1f) { strength += 0.1f; true } else false
            SlimelingAction.HEAL -> if (health < floor(maxHealth)) { heal(5f); true } else false
            else -> false
        }
        if (applied) feedingCredit = 0
    }

    override fun canMate(partner: Animal) = partner !== this && isTame && isInLove &&
        partner is Slimeling && partner.isTame && !partner.isOrderedToSit && partner.isInLove

    override fun getBreedOffspring(level: ServerLevel, partner: AgeableMob): Slimeling? {
        if (partner !is Slimeling) return null
        return CreatureFeature.slimeling.get().create(level)?.apply {
            color = SlimelingColors.mix(this@Slimeling.color, partner.color)
            ownerUUID = this@Slimeling.ownerUUID
            ownerName = this@Slimeling.ownerName
            setTame(ownerUUID != null, true)
        }
    }

    override fun wantsToAttack(target: LivingEntity, owner: LivingEntity): Boolean =
        target !is Creeper && target !is Ghast && !(target is Slimeling && target.isTame && target.ownerUUID == owner.uuid) &&
            !(target is Player && owner is Player && !owner.canHarmPlayer(target)) && !(target is Horse && target.isTamed)

    override fun doHurtTarget(target: Entity) = target.hurt(damageSources().mobAttack(this), (if (isTame) 5f else 2f) * strength)

    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (isInvulnerableTo(source)) return false
        isOrderedToSit = false
        return super.hurt(source, if (source.entity != null && source.entity !is Player) (amount + 1f) / 2f else amount)
    }

    override fun killedEntity(level: ServerLevel, victim: LivingEntity): Boolean {
        kills++
        return super.killedEntity(level, victim)
    }

    override fun dropCustomDeathLoot(level: ServerLevel, source: DamageSource, recentlyHit: Boolean) {
        super.dropCustomDeathLoot(level, source, recentlyHit)
        for (slot in 0 until cargo.containerSize) {
            val stack = cargo.removeItemNoUpdate(slot)
            if (!stack.isEmpty) spawnAtLocation(stack)
        }
    }

    override fun getHurtSound(source: DamageSource) = SoundEvents.SLIME_BLOCK_STEP
    override fun getDeathSound() = ModSounds.ENTITY_SLIME_DEATH.get()
    override fun getVoicePitch() = if (isDeadOrDying) 0.8f else 1.1f
    override fun getName(): Component = customName ?: Component.translatable("gui.message.unnamed.name")

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        tag.putInt("Growth", growth)
        tag.putInt("Color", color)
        tag.putFloat("Strength", strength)
        tag.putInt("Kills", kills)
        tag.putString("FavoriteFood", BuiltInRegistries.ITEM.getKey(favoriteFood).toString())
        tag.putString("OwnerName", ownerName)
        tag.put("Cargo", cargo.save(registryAccess()))
        tag.putInt("FeedingCredit", feedingCredit)
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        growth = tag.getInt("Growth")
        if (tag.contains("Color")) color = tag.getInt("Color")
        strength = tag.getFloat("Strength")
        kills = tag.getInt("Kills")
        ResourceLocation.tryParse(tag.getString("FavoriteFood"))?.let {
            val item = BuiltInRegistries.ITEM.get(it)
            if (item in FOODS) entityData.set(FOOD, BuiltInRegistries.ITEM.getId(item))
        }
        ownerName = tag.getString("OwnerName")
        cargo.load(tag.getList("Cargo", 10), registryAccess())
        feedingCredit = tag.getInt("FeedingCredit")
        updateAttributes()
    }

    companion object {
        const val MAX_GROWTH = 100000
        val EGG_COLORS = listOf(0xff0000, 0x0000ff, 0xffff00)
        private val GROWTH = SynchedEntityData.defineId(Slimeling::class.java, EntityDataSerializers.INT)
        private val COLOR = SynchedEntityData.defineId(Slimeling::class.java, EntityDataSerializers.INT)
        private val FOOD = SynchedEntityData.defineId(Slimeling::class.java, EntityDataSerializers.INT)
        private val STRENGTH = SynchedEntityData.defineId(Slimeling::class.java, EntityDataSerializers.FLOAT)
        private val KILLS = SynchedEntityData.defineId(Slimeling::class.java, EntityDataSerializers.INT)
        private val OWNER_NAME = SynchedEntityData.defineId(Slimeling::class.java, EntityDataSerializers.STRING)
        private val FOODS = listOf(Items.GOLD_INGOT, Items.FLINT_AND_STEEL, Items.BAKED_POTATO, Items.STONE_SWORD,
            Items.GUNPOWDER, Items.WOODEN_HOE, Items.EMERALD, Items.COD, Items.REPEATER, Items.OAK_BOAT)
        fun attributes() = createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.ATTACK_DAMAGE, 0.1)
    }
}

internal object SlimelingColors {
    private val angles = listOf(-110.0, -30.0, 0.0, 60.0, 120.0, 180.0, 215.0, 250.0, 330.0, 360.0, 420.0, 480.0)
    private val wheel = listOf(0x0000ff, 0xff00ff, 0xff0000, 0xffa000, 0xffff00, 0x00ff00,
        0x00ffff, 0x0000ff, 0xff00ff, 0xff0000, 0xffa000, 0xffff00)

    private fun channel(color: Int, shift: Int) = (color shr shift and 255).toDouble()
    private fun distance(first: Int, second: Int): Double = sqrt(listOf(0, 8, 16).sumOf {
        val difference = channel(first, it) - channel(second, it)
        difference * difference
    })

    private fun interpolate(values: List<Double>, index: Int, mu: Double): Double {
        val y0 = values[index + 1]
        val y1 = values[index]
        val y2 = values[index - 1]
        val y3 = values[index - 2]
        val a3 = y3 - y2 - y0 + y1
        val a2 = y0 - y1 - a3
        return a3 * mu * mu * mu + a2 * mu * mu + (y2 - y0) * mu + y1
    }

    private fun hue(color: Int): Double {
        val max = listOf(0, 8, 16).maxOf { channel(color, it) }
        if (max == 0.0) return 0.0
        val normalized = listOf(0, 8, 16).fold(0) { result, shift ->
            result or ((channel(color, shift) * 255.0 / max).toInt() shl shift)
        }
        val nearest = (2..9).minBy { distance(wheel[it], normalized) }
        val previous = distance(wheel[nearest - 1], normalized)
        val next = distance(wheel[nearest + 1], normalized)
        val hue = if (previous < next) interpolate(angles, nearest,
            distance(wheel[nearest], normalized) / distance(wheel[nearest - 1], wheel[nearest]))
        else interpolate(angles, nearest + 1, next / distance(wheel[nearest + 1], wheel[nearest]))
        return (hue + 360.0) % 360.0
    }

    fun mix(first: Int, second: Int): Int {
        var a = hue(first)
        var b = hue(second)
        if (a - b > 180.0) b += 360.0
        if (b - a > 180.0) a += 360.0
        val mixed = (a + b) / 2.0 % 360.0
        val index = (2..9).first { mixed <= angles[it] }
        val mu = (angles[index] - mixed) / (angles[index] - angles[index - 1])
        return listOf(0, 8, 16).fold(0) { result, shift ->
            result or (interpolate(wheel.map { channel(it, shift) }, index, mu).toInt().coerceIn(0, 255) shl shift)
        }
    }
}
