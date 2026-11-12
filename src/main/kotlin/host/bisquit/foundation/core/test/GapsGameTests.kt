package host.bisquit.foundation.core.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.rocket.LandingPadBlockEntity
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.rocket.RocketFeature
import host.bisquit.foundation.vehicle.VehicleFeature
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.chat.Style
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.Rarity
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object GapsGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun galacticraftItemsUseSpaceRarity(helper: GameTestHelper) {
        for (id in listOf("oxygen_mask", "tier_3_rocket", "coal_generator")) {
            val stack = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
            helper.assertTrue(stack.rarity == SpaceRarity.SPACE, "$id must have the Space rarity")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun reachableContentAlreadyHasRegistrationsAndLoot(helper: GameTestHelper) {
        for (id in listOf("dehydrated_apple", "dehydrated_carrot", "dehydrated_melon", "dehydrated_potato", "pluto_subgrunt")) {
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(Foundation.id(id)), "Missing legacy content $id")
        }
        val pluto = BuiltInRegistries.BLOCK.get(Foundation.id("pluto_subgrunt"))
        helper.assertTrue(pluto !== Blocks.AIR, "Pluto subsurface rock must be registered")
        helper.assertTrue(helper.level.server.reloadableRegistries().getLootTable(pluto.lootTable) !== LootTable.EMPTY, "Pluto rock needs loot")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun craftedTanksBatteriesAndCanistersStartEmpty(helper: GameTestHelper) {
        val tank = craft(helper, "light_oxygen_tank", 1, 3, listOf("minecraft:lime_wool", "tin_canister", "compressed_copper"))
        helper.assertTrue(tank.get(DataComponents.DAMAGE) == 900, "Crafted light tank must start with 900 oxygen missing")
        val battery = craft(helper, "battery", 3, 3, listOf(
            "", "compressed_tin", "", "compressed_tin", "minecraft:redstone", "compressed_tin",
            "compressed_tin", "minecraft:coal", "compressed_tin",
        ))
        helper.assertTrue(battery.count == 2 && battery.getOrDefault(EnergyFeature.ENERGY, 0) == 0, "Crafting must produce two discharged batteries")
        val canister = craft(helper, "oil_canister", 3, 3, listOf(
            "compressed_tin", "compressed_steel", "compressed_tin", "compressed_tin", "minecraft:glass", "compressed_tin",
            "compressed_tin", "tin_canister", "compressed_tin",
        ))
        helper.assertTrue(!canister.has(CanisterItem.CONTENTS) && CanisterItem.fillFraction(canister) == 0f,
            "Crafted canister must remove the default full oil contents")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun refillRequiresTheListedTankAndCanisterStates(helper: GameTestHelper) {
        val tank = stack("heavy_oxygen_tank").apply { damageValue = 2700 }
        val canister = stack("liquid_oxygen_canister").apply {
            set(CanisterItem.CONTENTS, SimpleFluidContent.copyOf(FluidStack(SpaceFluids.LIQUID_OXYGEN.source.get(), 250)))
        }
        val input = CraftingInput.of(2, 1, listOf(canister, tank))
        val holder = helper.level.recipeManager.getRecipeFor(RecipeType.CRAFTING, input, helper.level).orElseThrow()
        helper.assertTrue(holder.id() == Foundation.id("heavy_oxygen_tank_2"), "Listed LOX and empty tank must match the refill recipe")
        helper.assertTrue(holder.value().assemble(input, helper.level.registryAccess()).get(DataComponents.DAMAGE) == 0,
            "Refill must produce a full oxygen tank")
        tank.damageValue = 2699
        helper.assertTrue(!holder.value().matches(input, helper.level), "Refill must reject a different tank state")
        tank.damageValue = 2700
        canister.set(CanisterItem.CONTENTS, SimpleFluidContent.copyOf(FluidStack(SpaceFluids.LIQUID_OXYGEN.source.get(), 249)))
        helper.assertTrue(!holder.value().matches(input, helper.level), "Refill must reject insufficient LOX")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun storageRecipeRejectsChargedBatteries(helper: GameTestHelper) {
        val grid = List(9) { stack(if (it in 3..5) "battery" else "compressed_steel") }
        val input = CraftingInput.of(3, 3, grid)
        val holder = helper.level.recipeManager.getRecipeFor(RecipeType.CRAFTING, input, helper.level).orElseThrow()
        helper.assertTrue(holder.id() == Foundation.id("energy_storage_module"), "Empty batteries must craft storage")
        grid[4].set(EnergyFeature.ENERGY, 1)
        helper.assertTrue(!holder.value().matches(input, helper.level), "Charged batteries must not match an empty battery ingredient")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun glassMetadataOneBecomesTheTinFramedBlock(helper: GameTestHelper) {
        for (glass in listOf("vacuum_glass", "clear_vacuum_glass", "strong_vacuum_glass")) {
            val result = craft(helper, "tin_$glass", 3, 3, List(9) { if (it in listOf(0, 2, 6, 8)) "tin_decoration_block_2" else glass })
            helper.assertTrue(result.`is`(stack("tin_$glass").item) && result.count == 5, "Legacy glass metadata 1 must produce five tin-framed blocks")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun advancedPadFuelsRoverAndPrefersRocket(helper: GameTestHelper) {
        val center = BlockPos(5, 1, 5)
        PadKind.ADVANCED.area(center).forEach { helper.setBlock(it, PadKind.ADVANCED.single) }
        val absolute = helper.absolutePos(center)
        val pad = helper.level.getBlockEntity(absolute) as LandingPadBlockEntity
        val handler = requireNotNull(helper.level.getCapability(Capabilities.FluidHandler.BLOCK, absolute.west(2), Direction.WEST))
        val rover = helper.spawn(VehicleFeature.rover.get(), Vec3(5.5, 1.1875, 5.5))
        helper.assertTrue(pad.dockedVehicle === rover && pad.accepts(rover), "Advanced pad must dock the parked rover")
        val fuel = FluidStack(SpaceFluids.FUEL.source.get(), 3000)
        helper.assertTrue(handler.fill(fuel, FluidAction.SIMULATE) == 3000 && rover.fuelAmount == 0, "Pad must simulate filling the rover")
        helper.assertTrue(handler.fill(fuel, FluidAction.EXECUTE) == 3000 && rover.fuelAmount == 3000, "Fuel through a pad part must reach the rover")
        val rocket = helper.spawn(RocketFeature.rocket.get(), Vec3(5.5, 1.1875, 5.5))
        rocket.load(stack("rocket_tier_5"))
        helper.assertTrue(handler.fill(FluidStack(SpaceFluids.FUEL.source.get(), 100), FluidAction.EXECUTE) == 100 && rocket.fuel == 100,
            "Rocket tank must take priority over the rover")
        rocket.discard()
        rover.fuelTank.drain(1, FluidAction.EXECUTE)
        helper.setBlock(center.offset(2, 0, 2), Blocks.AIR)
        helper.assertTrue(handler.fill(fuel, FluidAction.EXECUTE) == 0, "Cached handler must stop filling after the pad splits")
        rover.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun spaceRarityIsAnExtendedBlueRarity(helper: GameTestHelper) {
        val stack = ItemStack(Items.STICK).apply { set(DataComponents.RARITY, SpaceRarity.SPACE) }
        helper.assertTrue(Rarity.getExtensionInfo().extended() && stack.rarity == SpaceRarity.SPACE, "ItemStack must report the extended Space rarity")
        helper.assertTrue(stack.rarity.styleModifier.apply(Style.EMPTY).color?.value == ChatFormatting.BLUE.color, "Space rarity must use Galacticraft blue")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun naturalGasPoisonsOnlyPlayersWithoutTankOxygen(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val gas = requireNotNull(SpaceFluids.NATURAL_GAS.block).get()
        val tank = stack("light_oxygen_tank")
        player.getData(PlayerFeature.gear)[GearSlot.LEFT_TANK] = tank
        gas.defaultBlockState().entityInside(helper.level, helper.absolutePos(BlockPos(5, 1, 5)), player)
        helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS) && !player.hasEffect(MobEffects.POISON) && tank.damageValue == 1,
            "Tank oxygen must prevent gas poisoning and consume one unit every ten ticks")
        tank.damageValue = tank.maxDamage
        gas.defaultBlockState().entityInside(helper.level, helper.absolutePos(BlockPos(5, 1, 5)), player)
        helper.assertTrue(player.hasEffect(MobEffects.POISON), "Empty oxygen tanks must not protect from gas")
        helper.succeed()
    }

    private fun stack(id: String) = if (id.isEmpty()) ItemStack.EMPTY else ItemStack(BuiltInRegistries.ITEM.get(
        if (':' in id) ResourceLocation.parse(id) else Foundation.id(id),
    ))

    private fun craft(helper: GameTestHelper, id: String, width: Int, height: Int, grid: List<String>): ItemStack {
        val input = CraftingInput.of(width, height, grid.map(::stack))
        val holder = helper.level.recipeManager.getRecipeFor(RecipeType.CRAFTING, input, helper.level, Foundation.id(id)).orElseThrow()
        helper.assertTrue(holder.id() == Foundation.id(id), "Expected recipe $id, matched ${holder.id()}")
        return holder.value().assemble(input, helper.level.registryAccess())
    }
}
