package host.bisquit.foundation.creature.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.*
import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.mob.MobEntities
import host.bisquit.foundation.oxygen.environment
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.celestialBodies
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object CreatureGameTests {
    @GameTest(template = "empty")
    @JvmStatic
    fun alienRequiresCommunicationGearAndConvertsInLightning(helper: GameTestHelper) {
        val villager = helper.spawnWithNoFreeWill(CreatureFeature.alienVillager.get(), 4, 2, 4)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        villager.interact(player, InteractionHand.MAIN_HAND)
        helper.assertTrue(!villager.isTrading, "Alien trading requires an equipped frequency module")
        player.getData(PlayerFeature.gear)[GearSlot.FREQUENCY_MODULE] = ItemStack(creatureItem("frequency_module"))
        villager.interact(player, InteractionHand.MAIN_HAND)
        helper.assertTrue(villager.tradingPlayer === player, "Frequency gear must allow communication")
        villager.customName = Component.literal("Test alien")
        villager.isNoAi = true
        val lightning = requireNotNull(EntityType.LIGHTNING_BOLT.create(helper.level))
        villager.thunderHit(helper.level, lightning)
        val witch = helper.getEntities(MobEntities.EVOLVED_WITCH.get(), BlockPos(4, 2, 4), 2.0).single()
        helper.assertTrue(villager.isRemoved && witch.isNoAi && witch.customName?.string == "Test alien",
            "Lightning must produce an evolved witch with the alien's name and AI state")
        witch.discard()
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun astroWolfConsumesAirAndFood(helper: GameTestHelper) {
        val wolf = helper.spawnWithNoFreeWill(CreatureFeature.astroWolf.get(), 4, 2, 4)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(Items.BONE))
        wolf.random.setSeed(0)
        wolf.mobInteract(player, InteractionHand.MAIN_HAND)
        helper.assertTrue(wolf.isTame && wolf.health == 20f && wolf.maxHealth == 35f, "Taming must heal to twenty health with a maximum of thirty-five")
        wolf.health = 10f
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(Items.BEEF, 2))
        wolf.mobInteract(player, InteractionHand.MAIN_HAND)
        helper.assertTrue(wolf.health == 13f && player.mainHandItem.count == 1, "Raw beef must heal the old three health")
        val environment = requireNotNull(helper.level.registryAccess().celestialBodies.getHolderOrThrow(CelestialBodies.MOON).value().environment)
            .copy(temperature = 2f, thermalSwing = 0f)
        wolf.gear.setItem(0, ItemStack(creatureItem("oxygen_mask")))
        wolf.gear.setItem(2, ItemStack(creatureItem("light_oxygen_tank")))
        wolf.tickCount = 40
        val before = wolf.health
        wolf.tickSpaceGear(environment, false)
        helper.assertTrue(wolf.tank.damageValue == 1 && wolf.health < before,
            "Vacuum must drain the tank and extreme temperature must hurt an unprotected wolf")
        wolf.gear.setItem(1, ItemStack(creatureItem("wolf_thermal_suit")))
        val protectedHealth = wolf.health
        wolf.tickSpaceGear(environment, true)
        helper.assertTrue(wolf.tank.damageValue == 1 && wolf.health == protectedHealth,
            "Breathable air must preserve oxygen and a suit must prevent thermal damage")
        wolf.discard()
        helper.succeed()
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    @JvmStatic
    fun alienRestockingRetainsUsesAndRegenerates(helper: GameTestHelper) {
        val villager = helper.spawnWithNoFreeWill(CreatureFeature.alienVillager.get(), 4, 2, 4)
        val offer = villager.getOffers()[0]
        villager.notifyTrade(offer)
        val unusedOffer = villager.getOffers()[1]
        unusedOffer.setToOutOfStock()
        val oldMaximum = unusedOffer.maxUses
        helper.runAfterDelay(45) {
            helper.assertTrue(offer.uses == 1 && villager.getOffers()[1].maxUses > oldMaximum && !villager.getOffers()[1].isOutOfStock,
                "Restocking must extend exhausted trades without resetting other uses")
            helper.assertTrue(villager.getOffers().size == 28 && villager.hasEffect(MobEffects.REGENERATION),
                "Restocking must append the legacy trade list and grant regeneration")
            villager.discard()
            helper.succeed()
        }
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 300)
    @JvmStatic
    fun roofedWoodenDoorBecomesTheVillagersHome(helper: GameTestHelper) {
        for (x in 0..15) for (z in 0..15) helper.setBlock(x, 1, z, Blocks.STONE)
        val door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
        helper.setBlock(8, 2, 8, door)
        helper.setBlock(8, 3, 8, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER))
        for (z in 9..13) helper.setBlock(8, 4, z, Blocks.STONE)
        val villager = helper.spawn(CreatureFeature.alienVillager.get(), 8, 2, 5)
        val home = VillageDoor(helper.absolutePos(BlockPos(8, 2, 8)), Direction.SOUTH)
        helper.succeedWhen {
            helper.assertTrue(villager.village?.doors == listOf(home), "The door's roofed south side must be its inside: ${villager.village?.doors}")
            helper.assertTrue(villager.hasRestriction() && villager.restrictCenter == home.pos, "The villager must keep to its village")
        }
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun creaturesAndAttributes(helper: GameTestHelper) {
        val villager = helper.spawn(CreatureFeature.alienVillager.get(), 1, 2, 1)
        val wolf = helper.spawn(CreatureFeature.astroWolf.get(), 3, 2, 1)
        helper.assertTrue(villager.maxHealth == 20f, "Alien villager health must be 20")
        helper.assertTrue(wolf.maxHealth == 8f, "Wild astro wolf health must be 8")
        wolf.setTame(true, true)
        helper.assertTrue(wolf.maxHealth == 35f, "Tamed astro wolf health must be 35")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun galaxySpaceTrades(helper: GameTestHelper) {
        val villager = helper.spawn(CreatureFeature.alienVillager.get(), 1, 2, 1)
        val offers = villager.getOffers()
        helper.assertTrue(offers.size == 14, "Expected all 14 GalaxySpace trades")
        val outputs = listOf("schematic_box", "oxygen_mask", "light_oxygen_tank", "oxygen_gear", "fuel_canister", "parachute",
            "battery", "dehydrated_carrot", "basic_wafer", "tier_2_rocket_schematic", "buggy_schematic", "compressed_tin", "compressed_copper",
                "lunar_sapphire")
        val ranges = listOf(40..55, 1..2, 3..4, 3..4, 3..4, 1..2, 2..4, 1..1, 3..4, 3..5, 3..5, 1..1, 1..1, 11..39)
        val inputs = mapOf(0 to "tier_2_rocket_schematic", 7 to "oil_canister", 9 to "buggy_schematic", 10 to "tier_2_rocket_schematic",
            11 to "tin_ingot", 12 to "copper_ingot")
        offers.forEachIndexed { index, offer ->
            helper.assertTrue(offer.result.`is`(creatureItem(outputs[index])), "Wrong result for trade $index")
            val count = if (index in inputs) offer.costB.count else offer.costA.count
            helper.assertTrue(count in ranges[index], "Wrong price range for trade $index")
            if (index in inputs) {
                helper.assertTrue(offer.costA.`is`(creatureItem(inputs.getValue(index))) && offer.costB.`is`(creatureItem("lunar_sapphire")),
                    "Wrong exchange inputs $index")
            } else helper.assertTrue(offer.costA.`is`(if (index == 13) Items.JUNGLE_SAPLING else creatureItem("lunar_sapphire")), "Wrong currency $index")
        }
        helper.assertTrue(offers[2].result.damageValue == 235 && CanisterItem.fillFraction(offers[4].result) == 0.684f &&
                offers[6].result.getOrDefault(EnergyFeature.ENERGY, 0) > 0,
            "Equipment trades must preserve the old charge levels")
        helper.assertTrue(offers[11].costA.count == 2 && offers[12].costA.count == 2, "Compressed metals cost two ingots")
        val restored = requireNotNull(CreatureFeature.alienVillager.get().create(helper.level))
        restored.load(villager.saveWithoutId(CompoundTag()))
        helper.assertTrue(restored.getOffers().size == offers.size, "Trades must survive save/load")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun wolfGearSlots(helper: GameTestHelper) {
        val wolf = helper.spawn(CreatureFeature.astroWolf.get(), 1, 2, 1)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        wolf.tame(player)
        val menu = CreatureMenu(1, player.inventory, wolf)
        val ids = listOf("oxygen_mask", "wolf_thermal_suit", "heavy_oxygen_tank")
        ids.forEachIndexed { correct, id ->
            val stack = ItemStack(creatureItem(id))
            for (slot in 0..2) {
                helper.assertTrue(menu.slots[slot].mayPlace(stack) == (slot == correct), "Incorrect gear menu rule $id/$slot")
                helper.assertTrue(wolf.gear.canPlaceItem(slot, stack) == (slot == correct), "Incorrect inventory rule $id/$slot")
            }
            menu.slots[correct].safeInsert(stack.copyWithCount(2))
            helper.assertTrue(wolf.gear.getItem(correct).count == 1, "Equipment is limited to one item")
        }
        helper.assertTrue(wolf.canBreatheWithoutOxygen, "Equipped wolf must breathe")
        wolf.gear.getItem(2).damageValue = wolf.gear.getItem(2).maxDamage
        wolf.gear.setChanged()
        helper.assertTrue(!wolf.canBreatheWithoutOxygen, "Empty tank must not provide oxygen")
        wolf.gear.setItem(2, ItemStack(creatureItem("infinite_oxygen")))
        helper.assertTrue(wolf.canBreatheWithoutOxygen, "Infinite oxygen must be usable")
        val restored = requireNotNull(CreatureFeature.astroWolf.get().create(helper.level))
        restored.load(wolf.saveWithoutId(CompoundTag()))
        helper.assertTrue(restored.canBreatheWithoutOxygen && restored.maxHealth == 35f, "Wolf equipment and health must survive save/load")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun wolfGearEquipsByRightClick(helper: GameTestHelper) {
        val wolf = helper.spawnWithNoFreeWill(CreatureFeature.astroWolf.get(), 4, 2, 4)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        wolf.tame(player)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(creatureItem("wolf_thermal_suit"), 2))
        wolf.mobInteract(player, InteractionHand.MAIN_HAND)
        helper.assertTrue(wolf.thermalSuit.count == 1 && player.mainHandItem.count == 1, "Right-clicking must equip one suit")
        wolf.mobInteract(player, InteractionHand.MAIN_HAND)
        helper.assertTrue(wolf.thermalSuit.count == 1 && player.mainHandItem.count == 1, "An occupied slot must not take another suit")
        helper.succeed()
    }
}
