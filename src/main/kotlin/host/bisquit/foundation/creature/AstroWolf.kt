package host.bisquit.foundation.creature

import host.bisquit.foundation.mob.Breathless
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.environment
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.survival.HazardDamage
import host.bisquit.foundation.survival.Protection
import host.bisquit.foundation.survival.thermalModifier
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.AgeableMob
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.animal.Wolf
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import kotlin.math.abs

class AstroWolf(type: EntityType<out AstroWolf>, level: Level) : Wolf(type, level), Breathless {
    val gear = AstroWolfInventory().apply { addListener { syncGear() } }
    val mask: ItemStack get() = if (level().isClientSide) entityData.get(MASK) else gear.getItem(0)
    val thermalSuit: ItemStack get() = if (level().isClientSide) entityData.get(SUIT) else gear.getItem(1)
    val tank: ItemStack get() = if (level().isClientSide) entityData.get(TANK) else gear.getItem(2)
    override val canBreatheWithoutOxygen get() = gear.canPlaceItem(0, mask) && gear.canPlaceItem(2, tank) &&
        Protection.hasOxygen(tank)

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(MASK, ItemStack.EMPTY)
        builder.define(SUIT, ItemStack.EMPTY)
        builder.define(TANK, ItemStack.EMPTY)
    }

    private fun syncGear() {
        if (level().isClientSide) return
        listOf(MASK, SUIT, TANK).forEachIndexed { slot, key ->
            val stack = gear.getItem(slot)
            if (!ItemStack.matches(stack, entityData.get(key))) entityData.set(key, stack.copy())
        }
    }

    override fun tick() {
        super.tick()
        if (!level().isClientSide && tickCount % 20 == 0) {
            tickSpaceGear(level().environment, tickCount % 40 != 0 || Breathability.isBreathable(level(), eyePosition))
        }
    }

    internal fun tickSpaceGear(environment: Environment?, breathable: Boolean) {
        if (environment == null) return
        if (tickCount % 20 == 0 && abs(environment.thermalModifier(level())) >= 1f && thermalSuit.isEmpty) {
            hurt(damageSources().source(HazardDamage.THERMAL), 0.2f)
        }
        if (tickCount % 40 == 0 && !breathable && canBreatheWithoutOxygen) {
            if (!tank.`is`(Protection.INFINITE_OXYGEN)) {
                tank.damageValue++
                gear.setChanged()
            }
        }
    }

    override fun applyTamingSideEffects() {
        getAttribute(Attributes.MAX_HEALTH)?.baseValue = if (isTame) 35.0 else 8.0
        getAttribute(Attributes.ATTACK_DAMAGE)?.baseValue = 4.0
    }

    override fun mobInteract(player: Player, hand: InteractionHand): InteractionResult {
        if (isTame && player.isShiftKeyDown) {
            if (player is ServerPlayer && isOwnedBy(player)) CreatureMenu.open(player, this)
            return InteractionResult.sidedSuccess(level().isClientSide)
        }
        val stack = player.getItemInHand(hand)
        val slot = (0..2).firstOrNull { gear.canPlaceItem(it, stack) && listOf(mask, thermalSuit, tank)[it].isEmpty }
        if (isTame && ownerUUID == player.uuid && slot != null) {
            if (!level().isClientSide) gear.setItem(slot, stack.consumeAndReturn(1, player))
            return InteractionResult.sidedSuccess(level().isClientSide)
        }
        if (isTame && isFood(stack) && health < 35f) {
            if (!level().isClientSide) {
                heal(stack.getFoodProperties(this)?.nutrition()?.toFloat() ?: 0f)
                stack.consume(1, player)
            }
            return InteractionResult.sidedSuccess(level().isClientSide)
        }
        val wasTame = isTame
        return super.mobInteract(player, hand).also {
            if (!wasTame && isTame) health = 20f
        }
    }

    override fun getBreedOffspring(level: ServerLevel, partner: AgeableMob): AstroWolf? =
        CreatureFeature.astroWolf.get().create(level)?.apply {
            ownerUUID = this@AstroWolf.ownerUUID
            setTame(ownerUUID != null, true)
        }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        tag.put("SpaceGear", gear.save(registryAccess()))
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        gear.load(tag.getList("SpaceGear", 10), registryAccess())
        applyTamingSideEffects()
    }

    override fun dropCustomDeathLoot(level: ServerLevel, source: DamageSource, recentlyHit: Boolean) {
        super.dropCustomDeathLoot(level, source, recentlyHit)
        for (slot in 0..2) {
            val stack = gear.removeItemNoUpdate(slot)
            if (!stack.isEmpty) spawnAtLocation(stack)
        }
    }

    companion object {
        private val MASK = SynchedEntityData.defineId(AstroWolf::class.java, EntityDataSerializers.ITEM_STACK)
        private val SUIT = SynchedEntityData.defineId(AstroWolf::class.java, EntityDataSerializers.ITEM_STACK)
        private val TANK = SynchedEntityData.defineId(AstroWolf::class.java, EntityDataSerializers.ITEM_STACK)
    }
}
