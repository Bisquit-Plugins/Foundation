package host.bisquit.space.creature

import host.bisquit.space.mob.Breathless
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

class AstroWolf(type: EntityType<out AstroWolf>, level: Level) : Wolf(type, level), Breathless {
    val gear = AstroWolfInventory().apply { addListener { syncGear() } }
    val mask: ItemStack get() = if (level().isClientSide) entityData.get(MASK) else gear.getItem(0)
    val thermalSuit: ItemStack get() = if (level().isClientSide) entityData.get(SUIT) else gear.getItem(1)
    val tank: ItemStack get() = if (level().isClientSide) entityData.get(TANK) else gear.getItem(2)
    override val canBreatheWithoutOxygen get() = gear.canPlaceItem(0, mask) && gear.canPlaceItem(2, tank) &&
        tank.isDamageableItem && tank.damageValue < tank.maxDamage

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(MASK, ItemStack.EMPTY)
        builder.define(SUIT, ItemStack.EMPTY)
        builder.define(TANK, ItemStack.EMPTY)
    }

    private fun syncGear() {
        if (level().isClientSide) return
        entityData.set(MASK, gear.getItem(0).copy())
        entityData.set(SUIT, gear.getItem(1).copy())
        entityData.set(TANK, gear.getItem(2).copy())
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
        return super.mobInteract(player, hand)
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
