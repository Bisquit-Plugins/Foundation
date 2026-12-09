package host.bisquit.foundation.creature

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.BatteryItem
import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.mob.Breathless
import host.bisquit.foundation.mob.MobEntities
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import net.minecraft.core.component.DataComponents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries

import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.AgeableMob
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.LightningBolt
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.ai.goal.*
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.npc.InventoryCarrier
import net.minecraft.world.entity.npc.villager.AbstractVillager
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.SpawnEggItem
import net.minecraft.world.item.trading.ItemCost
import net.minecraft.world.item.trading.MerchantOffer
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.SimpleFluidContent
import java.util.Optional
import java.util.UUID

class AlienVillager(type: EntityType<out AlienVillager>, level: Level) : AbstractVillager(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    private var restockDelay = 0
    private val warningTimes = mutableMapOf<UUID, Long>()
    private var villageCheck = 0
    internal var village: Village? = null
        private set

    init { setCanPickUpLoot(true) }

    override fun registerGoals() {
        (navigation as? GroundPathNavigation)?.setCanOpenDoors(true)
        goalSelector.addGoal(0, FloatGoal(this))
        goalSelector.addGoal(1, AvoidEntityGoal(this, Zombie::class.java, 8f, 0.6, 0.6))
        goalSelector.addGoal(1, TradeWithPlayerGoal(this))
        goalSelector.addGoal(1, LookAtTradingPlayerGoal(this))
        goalSelector.addGoal(2, MoveIndoorsGoal(this))
        goalSelector.addGoal(3, RestrictOpenDoorGoal(this))
        goalSelector.addGoal(4, OpenDoorGoal(this, true))
        goalSelector.addGoal(5, MoveTowardsRestrictionGoal(this, 0.6))
        goalSelector.addGoal(9, InteractGoal(this, Player::class.java, 3f, 1f))
        goalSelector.addGoal(9, RandomStrollGoal(this, 0.6))
        goalSelector.addGoal(10, LookAtPlayerGoal(this, Mob::class.java, 8f))
    }

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun mobInteract(player: Player, hand: InteractionHand): InteractionResult {
        if (!isAlive || isTrading || isBaby || player.isShiftKeyDown || player.getItemInHand(hand).item is SpawnEggItem) {
            return super.mobInteract(player, hand)
        }
        if (!level().isClientSide) {
            if (player.getData(PlayerFeature.gear)[GearSlot.FREQUENCY_MODULE].isEmpty) {
                val last = warningTimes[player.uuid]
                if (last == null || level().gameTime - last >= 20) {
                    player.sendSystemMessage(Component.translatableWithFallback("gui.village.warning.no_freq_mod",
                        "You need a Frequency Module to communicate with the villagers."))
                    warningTimes[player.uuid] = level().gameTime
                }
                return InteractionResult.CONSUME
            }
            tradingPlayer = player
            openTradingScreen(player, displayName, 1)
        }
        return InteractionResult.SUCCESS
    }

    override fun updateTrades(level: ServerLevel) {
        val trades = offers ?: return
        fun item(id: String) = BuiltInRegistries.ITEM.getValue(Foundation.id(id))
        fun price(min: Int, max: Int) = min + random.nextInt(max - min + 1)
        fun sell(id: String, min: Int, max: Int, damage: Int = 0) {
            val result = ItemStack(item(id)).apply {
                // A canister is empty at damage 1001, a battery at damage 100.
                when (val item = this.item) {
                    is CanisterItem -> set(CanisterItem.CONTENTS, SimpleFluidContent.copyOf(FluidStack(item.fluid.source.get(), 1001 - damage)))
                    is BatteryItem -> set(EnergyFeature.ENERGY, item.capacity * (100 - damage) / 100)
                    else -> if (isDamageableItem) damageValue = damage
                }
            }
            trades.add(MerchantOffer(ItemCost(item("lunar_sapphire"), price(min, max)), result, 7, 1, 0f))
        }
        fun exchange(input: String, count: Int, min: Int, max: Int, output: String, damage: Int? = null) {
            val cost = ItemCost(item(input), count).let { cost ->
                if (damage == null) cost else cost.withComponents { it.expect(DataComponents.DAMAGE, damage) }
            }
            trades.add(MerchantOffer(cost, Optional.of(ItemCost(item("lunar_sapphire"), price(min, max))),
                ItemStack(item(output)), 7, 1, 0f))
        }
        exchange("tier_2_rocket_schematic", 1, 40, 55, "schematic_box")
        sell("oxygen_mask", 1, 2)
        sell("light_oxygen_tank", 3, 4, 235)
        sell("oxygen_gear", 3, 4)
        sell("fuel_canister", 3, 4, 317)
        sell("parachute", 1, 2)
        sell("battery", 2, 4, 58)
        val emptyCanister = ItemCost(item("oil_canister"), 1).withComponents { it.expect(CanisterItem.CONTENTS.get(), SimpleFluidContent.EMPTY) }
        trades.add(MerchantOffer(emptyCanister, Optional.of(ItemCost(item("lunar_sapphire"))), ItemStack(item("dehydrated_carrot")), 7, 1, 0f))
        sell("basic_wafer", 3, 4)
        exchange("buggy_schematic", 1, 3, 5, "tier_2_rocket_schematic")
        exchange("tier_2_rocket_schematic", 1, 3, 5, "buggy_schematic")
        exchange("tin_ingot", 2, 1, 1, "compressed_tin")
        exchange("copper_ingot", 2, 1, 1, "compressed_copper")
        trades.add(MerchantOffer(ItemCost(Items.JUNGLE_SAPLING, price(11, 39)), ItemStack(item("lunar_sapphire")), 7, 1, 0f))
    }

    override fun rewardTradeXp(offer: MerchantOffer) {
        playSound(SoundEvents.VILLAGER_YES, 1f, voicePitch)
        var experience = 3 + random.nextInt(4)
        if (offer.uses == 1 || random.nextInt(5) == 0) {
            restockDelay = 40
            experience += 5
        }
        if (offer.shouldRewardExp()) level().addFreshEntity(ExperienceOrb(level(), x, y + 0.5, z, experience))
    }

    override fun customServerAiStep(level: ServerLevel) {
        if (--villageCheck <= 0) {
            villageCheck = 70 + random.nextInt(50)
            village = Village.around(level, blockPosition(), village)
            village?.let { setHomeTo(it.center, it.radius) } ?: clearHome()
        }
        super.customServerAiStep(level)
    }

    override fun setLastHurtByMob(attacker: LivingEntity?) {
        super.setLastHurtByMob(attacker)
        if (village != null && attacker is Player && isAlive) level().broadcastEntityEvent(this, 13)
    }

    override fun handleEntityEvent(id: Byte) = when (id.toInt()) {
        13 -> addParticlesAroundSelf(ParticleTypes.ANGRY_VILLAGER)
        14 -> addParticlesAroundSelf(ParticleTypes.HAPPY_VILLAGER)
        else -> super.handleEntityEvent(id)
    }

    override fun aiStep() {
        super.aiStep()
        if (!level().isClientSide && !isTrading && restockDelay > 0 && --restockDelay == 0) {
            val trades = getOffers()
            trades.indices.forEach { index ->
                val offer = trades[index]
                if (offer.isOutOfStock) trades[index] = MerchantOffer(offer.itemCostA, offer.itemCostB, offer.result.copy(),
                    offer.uses, offer.maxUses + random.nextInt(6) + random.nextInt(6) + 2, offer.xp, offer.priceMultiplier)
            }
            if (village != null) level().broadcastEntityEvent(this, 14)
            addEffect(MobEffectInstance(MobEffects.REGENERATION, 200))
        }
    }

    override fun thunderHit(level: ServerLevel, lightning: LightningBolt) {
        if (!isAlive) return
        val witch = MobEntities.EVOLVED_WITCH.get().create(level, EntitySpawnReason.CONVERSION) ?: return
        witch.snapTo(x, y, z, yRot, xRot)
        witch.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.CONVERSION, null)
        witch.isNoAi = isNoAi
        witch.customName = customName
        witch.isCustomNameVisible = isCustomNameVisible
        level.addFreshEntity(witch)
        discard()
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putInt("RestockDelay", restockDelay)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        restockDelay = input.getIntOr("RestockDelay", 0)
    }

    override fun getBreedOffspring(level: ServerLevel, partner: AgeableMob) =
        CreatureFeature.alienVillager.get().create(level, EntitySpawnReason.BREEDING)
    override fun wantsToPickUp(level: ServerLevel, stack: ItemStack) =
        stack.item in listOf(Items.BREAD, Items.POTATO, Items.CARROT, Items.WHEAT, Items.WHEAT_SEEDS)
    override fun pickUpItem(level: ServerLevel, entity: ItemEntity) = InventoryCarrier.pickUpItem(level, this, this, entity)
    override fun showProgressBar() = false
    override fun removeWhenFarAway(distance: Double) = false
    override fun getVoicePitch() = (random.nextFloat() - random.nextFloat()) * 0.2f + 0.5f
    override fun getAmbientSound() = if (isTrading) SoundEvents.VILLAGER_TRADE else SoundEvents.VILLAGER_AMBIENT
    override fun getHurtSound(source: DamageSource) = SoundEvents.VILLAGER_HURT
    override fun getDeathSound() = SoundEvents.VILLAGER_DEATH
}
