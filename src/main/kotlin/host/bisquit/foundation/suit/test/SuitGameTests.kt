package host.bisquit.foundation.suit.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.creature.CreatureFeature
import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.gsmachine.GsModification
import host.bisquit.foundation.gsmachine.SuitModule
import host.bisquit.foundation.oxygen.test.testEnvironment
import host.bisquit.foundation.suit.*
import host.bisquit.foundation.survival.*
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.animal.Cow
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object SuitGameTests {
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun advancedBattery(helper: GameTestHelper) = battery(helper, "advanced_battery", 60000)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun modernBattery(helper: GameTestHelper) = battery(helper, "modern_battery", 120000)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun extraBattery(helper: GameTestHelper) = battery(helper, "extra_battery", 180000)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun ultimateBattery(helper: GameTestHelper) = battery(helper, "ultimate_battery", 300000)

    private fun battery(helper: GameTestHelper, id: String, capacity: Int) {
        val stack = stack(id)
        val storage = requireNotNull(stack.getCapability(Capabilities.EnergyStorage.ITEM))
        helper.assertTrue(storage.maxEnergyStored == gj(capacity), "$id must store $capacity gJ")
        helper.assertTrue(!stack.isDamageableItem, "Battery charge must not use durability")
        helper.assertTrue(storage.receiveEnergy(Int.MAX_VALUE, true) == gj(200) && storage.energyStored == 0,
            "Simulation must respect the old transfer rate without changing charge")
        repeat(capacity / 200 + 1) { storage.receiveEnergy(Int.MAX_VALUE, false) }
        helper.assertTrue(storage.energyStored == gj(capacity), "The battery must charge to capacity")
        helper.assertTrue(storage.extractEnergy(Int.MAX_VALUE, true) == gj(200) && storage.energyStored == gj(capacity),
            "Simulated extraction must preserve charge")
        repeat(capacity / 200 + 1) { storage.extractEnergy(Int.MAX_VALUE, false) }
        helper.assertTrue(storage.energyStored == 0 && storage.extractEnergy(1, false) == 0, "The battery must discharge without going below zero")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun nightvisionUsesInstalledComponentAndStopsWithoutEnergy(helper: GameTestHelper) {
        val player = player(helper)
        val helmet = module("space_suit_head", "nightvision")
        player.setItemSlot(EquipmentSlot.HEAD, helmet)
        helmet.set(EnergyFeature.ENERGY, gj(4))
        player.tickCount = 20
        SuitFeature.tick(player)
        helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "A powered installed nightvision module must work")
        helper.assertTrue(energy(helmet) == 0, "Nightvision must consume 4 gJ once per second")
        player.tickCount++
        SuitFeature.tick(player)
        helper.assertFalse(player.hasEffect(MobEffects.NIGHT_VISION), "An exhausted module must stop applying its effect")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun conflictingAndWrongSlotModulesCannotRun(helper: GameTestHelper) {
        val helmet = module("space_suit_head", "sensor", "nightvision", "speed")
        helper.assertTrue(modules(helmet).count { it == SuitModule.SENSOR || it == SuitModule.NIGHTVISION } == 1,
            "Conflicting vision modules must not both be active")
        helper.assertFalse(SuitModule.SPEED in modules(helmet), "Leg modules must never run in a helmet")
        val expanded = module("space_suit_chestplate", "energy", "protection")
        helper.assertTrue(modules(expanded).size == 1, "Energy and protection must conflict")
        helper.assertTrue(requireNotNull(expanded.getCapability(Capabilities.EnergyStorage.ITEM)).maxEnergyStored == gj(180000),
            "The energy module must expand heavy suit capacity")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun heavySuitPassesSurvivalChecks(helper: GameTestHelper) {
        val player = player(helper)
        suitSlots.zip(listOf("head", "chest", "legs", "feet")).forEach { (slot, id) -> player.setItemSlot(slot, stack("space_suit_$id")) }
        helper.assertTrue(protectedFromPressure(player), "Survival's pressure check must recognize the heavy suit")
        helper.assertTrue(Protection.wearsFullSet(player, Protection.RADIATION_PROOF), "Survival's radiation check must recognize the heavy suit")
        player.addEffect(MobEffectInstance(SurvivalFeature.radiation, 100))
        RadiationRules.tick(player, testEnvironment(breathable = true).copy(radiation = true), SurvivalState(radiation = 58))
        helper.assertFalse(player.hasEffect(SurvivalFeature.radiation), "Survival itself must remove radiation sickness for the full suit")
        player.setItemSlot(EquipmentSlot.HEAD, stack("space_suit_light_head"))
        helper.assertFalse(protectedFromPressure(player), "A light helmet must not give pressure protection")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun jetpackRequiresHeldJumpAndEnergy(helper: GameTestHelper) {
        val player = player(helper)
        val jetpack = stack("jetpack")
        player.setItemSlot(EquipmentSlot.CHEST, jetpack)
        jetpack.set(EnergyFeature.ENERGY, gj(100))
        SuitKeys(1, 0).apply(player)
        SuitFeature.tick(player)
        helper.assertTrue(player.deltaMovement.y > 0 && energy(jetpack) < gj(100), "Holding jump must lift the player and spend energy")
        helper.assertTrue(player.mayFly(), "Powered thrust must be exempt from vanilla's floating kick")
        player.deltaMovement = Vec3.ZERO
        SuitKeys(0, 0).apply(player)
        SuitFeature.tick(player)
        helper.assertTrue(player.deltaMovement == Vec3.ZERO, "Releasing jump must stop thrust")
        helper.assertFalse(player.mayFly(), "Stopping thrust must revoke the jetpack's flight permission")
        SuitKeys(1, 0).apply(player)
        jetpack.set(EnergyFeature.ENERGY, 0)
        SuitFeature.tick(player)
        helper.assertTrue(player.deltaMovement == Vec3.ZERO, "An empty jetpack must not lift the player")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun tabletsTreatRadiationWithoutImmediatelyRemovingSickness(helper: GameTestHelper) {
        val player = player(helper)
        val tablets = stack("antiradiation_tablets")
        player.setItemInHand(InteractionHand.MAIN_HAND, tablets)
        player.setData(SurvivalFeature.state, SurvivalState(radiation = 58))
        player.addEffect(MobEffectInstance(SurvivalFeature.radiation, 100))
        tablets.item.use(helper.level, player, InteractionHand.MAIN_HAND)
        helper.assertTrue(player.hasEffect(SurvivalFeature.radiation), "Tablets must leave sickness until radiation protection clears it")
        helper.assertTrue(tablets.isEmpty && player.hasEffect(SuitFeature.ANTIRADIATION), "A tablet must provide ten seconds of treatment")
        SuitFeature.ANTIRADIATION.get().applyEffectTick(player, 0)
        helper.assertTrue(player.getData(SurvivalFeature.state).radiation == 57, "Treatment must remove one radiation level each second")
        helper.assertTrue(player.hasEffect(SurvivalFeature.radiation), "Treatment must not remove sickness while radiation is still high")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun passiveModulesWorkWithoutChargingDisabledSuit(helper: GameTestHelper) {
        val player = player(helper)
        val helmet = module("space_suit_head", "autofeeding")
        helmet.set(SuitFeature.ENABLED, false)
        helmet.set(EnergyFeature.ENERGY, gj(20))
        player.setItemSlot(EquipmentSlot.HEAD, helmet)
        player.foodData.foodLevel = 10
        player.inventory.setItem(1, ItemStack(Items.APPLE))
        player.tickCount = 20
        SuitFeature.tick(player)
        helper.assertTrue(player.foodData.foodLevel > 10, "Autofeeding must work while the suit toggle is off")
        helper.assertTrue(energy(helmet) == gj(20), "A disabled suit must not charge for a passive module")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun schematicBoxAndEmergencyKitsUnpackTheirOldContents(helper: GameTestHelper) {
        for ((id, kit) in listOf("schematic_box" to Kit.SCHEMATICS, "advanced_emergency_kit" to Kit.EMERGENCY, "colonist_kit" to Kit.COLONIST)) {
            val player = player(helper)
            val box = stack(id)
            player.setItemInHand(InteractionHand.MAIN_HAND, box)
            box.item.use(helper.level, player, InteractionHand.MAIN_HAND)
            helper.assertTrue(box.isEmpty, "$id must be consumed")
            kit.contents.groupingBy { it }.eachCount().forEach { (content, count) ->
                helper.assertTrue(player.inventory.items.filter { it.`is`(item(content)) }.sumOf { it.count } == count, "$id must contain $count $content")
            }
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun cagePreservesAndReleasesAnAnimal(helper: GameTestHelper) {
        val player = player(helper)
        val cage = stack("animal_cage")
        val animal = helper.spawnWithNoFreeWill(EntityType.COW, BlockPos(6, 2, 6))
        animal.customName = Component.literal("Passenger")
        player.setItemInHand(InteractionHand.MAIN_HAND, cage)
        cage.item.interactLivingEntity(cage, player, animal, InteractionHand.MAIN_HAND)
        helper.assertTrue(animal.isRemoved && data(cage).contains("entityData"), "The cage must capture the animal's data")
        val tooltip = mutableListOf<Component>()
        cage.item.appendHoverText(cage, Item.TooltipContext.of(helper.level), tooltip, TooltipFlag.NORMAL)
        helper.assertTrue(tooltip.any { it.string.contains(EntityType.COW.description.string) && it.string.contains("Passenger") },
            "The tooltip must name the stored animal")
        val pos = helper.absolutePos(BlockPos(7, 1, 7))
        cage.item.useOn(UseOnContext(player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)))
        helper.assertFalse(data(cage).contains("entityData"), "Releasing the cow must empty the cage")
        helper.assertTrue(cage.damageValue == 1 && cage.maxDamage == 64, "Releasing must use one of the cage's 64 durability")
        val released = helper.level.getEntitiesOfClass(Cow::class.java, AABB(pos.above()))
        helper.assertTrue(released.any { it.customName?.string == "Passenger" }, "The released cow must preserve its name")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun creativeCageKeepsTheAnimal(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        val cage = stack("animal_cage")
        player.setItemInHand(InteractionHand.MAIN_HAND, cage)
        val first = helper.spawnWithNoFreeWill(EntityType.CAT, BlockPos(6, 2, 6))
        val second = helper.spawnWithNoFreeWill(EntityType.CAT, BlockPos(8, 2, 8))
        player.interactOn(first, InteractionHand.MAIN_HAND)
        player.interactOn(second, InteractionHand.MAIN_HAND)
        helper.assertTrue(first.isRemoved && data(player.mainHandItem).contains("entityData"), "A creative player's cage must hold the animal it took")
        helper.assertTrue(!second.isRemoved, "A full cage must leave other animals alone")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun gasExtractorFillsCanisterAndRemovesGas(helper: GameTestHelper) {
        val player = player(helper)
        val extractor = stack("gas_extractor")
        extractor.set(EnergyFeature.ENERGY, gj(100))
        player.inventory.setItem(1, CanisterItem.emptyCanister())
        val pos = BlockPos(6, 2, 6)
        helper.setBlock(pos, requireNotNull(SpaceFluids.NATURAL_GAS.block).get())
        helper.assertTrue((extractor.item as GasExtractorItem).extract(player, extractor, helper.absolutePos(pos)), "The extractor must collect natural gas")
        val handler = CanisterItem.Handler(player.inventory.getItem(1))
        helper.assertTrue(handler.getFluidInTank(0).amount == 200, "The canister must receive 200 mB")
        helper.assertTrue(helper.getBlockState(pos).isAir && energy(extractor) == 0, "Extraction must remove gas and spend 100 gJ")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun scannerCountsBlocksAndConsumesEnergy(helper: GameTestHelper) {
        val player = player(helper)
        val scanner = stack("geo_scanner")
        scanner.set(EnergyFeature.ENERGY, gj(1000))
        val pos = BlockPos(7, 4, 7)
        helper.setBlock(pos, Blocks.DIAMOND_ORE)
        val lines = (scanner.item as GeologicalScannerItem).scan(player, scanner, helper.absolutePos(pos))
        helper.assertTrue(lines.any { "x1" in it.string }, "The scanner must count the ore in its five-block cube")
        helper.assertTrue(energy(scanner) == gj(1000) - gj(20), "One distinct block must cost 20 gJ")
        listOf(Blocks.STONE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.COAL_ORE, Blocks.DIRT).forEachIndexed { index, block ->
            helper.setBlock(pos.offset(index % 3 - 1, 1, index / 3), block)
        }
        scanner.set(EnergyFeature.ENERGY, gj(100))
        (scanner.item as GeologicalScannerItem).scan(player, scanner, helper.absolutePos(pos))
        helper.assertTrue(energy(scanner) == 0, "A scan costing more than the remaining charge must drain that charge")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun bucketCollectsIce(helper: GameTestHelper) {
        val player = player(helper)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(Items.BUCKET))
        val pos = helper.absolutePos(BlockPos(6, 2, 6))
        helper.level.setBlockAndUpdate(pos, Blocks.ICE.defaultBlockState())
        val event = PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false))
        fillIceBucket(event)
        helper.assertTrue(event.isCanceled && helper.level.getBlockState(pos).isAir, "A bucket must collect the ice block")
        helper.assertTrue(player.inventory.items.any { it.`is`(item("ice_bucket")) }, "Collecting ice must return an ice bucket")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun plasmaToolCoolsAndConsumesAReplacementCell(helper: GameTestHelper) {
        val player = player(helper)
        val pickaxe = stack("plasma_pickaxe")
        update(pickaxe) { it.putFloat("plasma_heat", 20f) }
        helper.assertTrue(pickaxe.item.getDestroySpeed(pickaxe, Blocks.STONE.defaultBlockState()) == 0f, "An overheated pickaxe must stop mining")
        pickaxe.damageValue = pickaxe.maxDamage - 10
        player.inventory.setItem(1, stack("filled_plasma_cell"))
        player.tickCount = 20
        tickPlasma(pickaxe, helper.level, player)
        helper.assertTrue(plasmaHeat(pickaxe) < 20f && pickaxe.damageValue == 0, "The tool must cool and refill from a plasma cell")
        helper.assertTrue(player.inventory.items.any { it.`is`(item("empty_plasma_cell")) }, "Refilling must return an empty cell")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun wolfThermalSuitPreventsExtremeTemperatureDamage(helper: GameTestHelper) {
        val bare = helper.spawnWithNoFreeWill(CreatureFeature.astroWolf.get(), BlockPos(6, 2, 6))
        val suited = helper.spawnWithNoFreeWill(CreatureFeature.astroWolf.get(), BlockPos(8, 2, 8))
        suited.gear.setItem(1, stack("wolf_thermal_suit"))
        bare.tickCount = 20
        suited.tickCount = 20
        val before = bare.health
        val protected = suited.health
        val cold = testEnvironment(temperature = -1f, breathable = true)
        tickWolfThermal(bare, cold)
        tickWolfThermal(suited, cold)
        helper.assertTrue(bare.health < before, "An unequipped astro wolf must take thermal damage")
        helper.assertTrue(suited.health == protected, "The wolf thermal suit must prevent thermal damage")
        helper.succeed()
    }

    private fun player(helper: GameTestHelper): Player = helper.makeMockPlayer(GameType.SURVIVAL).apply {
        moveTo(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(4, 2, 4))))
    }

    private fun module(id: String, vararg modules: String) = stack(id).apply {
        set(GsModification.MODULES.get(), modules.toList())
        set(SuitFeature.ENABLED, true)
    }
}
