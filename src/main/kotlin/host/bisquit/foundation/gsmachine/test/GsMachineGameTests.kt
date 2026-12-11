package host.bisquit.foundation.gsmachine.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.content.gs.blocks.GsMachines
import host.bisquit.foundation.content.oxygenCapacity
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.gsmachine.*
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineRecipe
import host.bisquit.foundation.machine.test.MachineGameTests
import host.bisquit.foundation.rocket.RocketEngine
import host.bisquit.foundation.rocket.RocketFeature
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.crafting.Ingredient
import host.bisquit.foundation.energy.energyHandler
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import java.util.Optional
import net.minecraft.core.registries.BuiltInRegistries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.item.FallingBlockEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import kotlin.math.abs

object GsMachineGameTests {
    @GameTest
    @JvmStatic
    fun processingUpgradeChangesRefreshTransferLimits(helper: GameTestHelper) {
        val machines = listOf(
            GsMachines.ASSEMBLY_MACHINE.get() to 2,
            GsMachines.ADVANCED_ROCKET_ASSEMBLER.get() to 3,
            GsMachines.UNIVERSAL_RECYCLER.get() to 5,
            GsMachines.GAS_COLLECTOR.get() to 3,
            GsMachines.LIQUID_EXTRACTOR.get() to 3,
            GsMachines.LIQUID_SEPARATOR.get() to 4,
            GsMachines.GRAVITATION_MODULE.get() to 1,
            GsMachines.RADIATION_STABILISER.get() to 1,
            GsMachines.PLANET_SHIELD.get() to 1,
        )
        for ((block, upgrade) in machines) {
            helper.setBlock(POS, block)
            val machine = helper.getBlockEntity(POS, MachineBlockEntity::class.java)
            val inventory = requireNotNull(machine.inventory)
            val energy = requireNotNull(machine.energy)
            when (machine) {
                is AssemblyBlockEntity -> {
                    val id = if (machine.rocket) "rocket_assembling/tier_4_0" else "assembling/module_smallcanister"
                    val recipe = recipe(helper, id) as AssemblyRecipe
                    recipe.inputs.forEachIndexed { index, cell -> inventory[machine.inputSlots.first + index] = sample(cell) }
                }
                is RecyclerBlockEntity -> inventory[1] = ItemStack(Items.PACKED_ICE)
                is GasCollectorBlockEntity -> inventory[2] = ItemStack(item("atmospheric_valve"))
                is LiquidSeparatorBlockEntity -> machine.fluidTank.fill(FluidStack(Fluids.WATER, 1000))
            }
            val input = requireNotNull(machine.energyFor(requireNotNull(machine.powerInputFace).of(machine.facing)))
            var base = 0
            for (module in listOf(null, "module_speed", "module_energy", null)) {
                inventory[upgrade] = module?.let { ItemStack(item(it)) } ?: ItemStack.EMPTY
                energy.stored = energy.capacity / 2
                machine.serverTick()
                val rate = machine.energyUsage
                helper.assertTrue(energy.maxExtract == rate && simulate { input.insert(Int.MAX_VALUE, it) } == rate * 5 / 2,
                    "${block.descriptionId}: transfer limits must follow $module while processing")
                if (module == null && base == 0) base = rate
                else if (module == null) helper.assertTrue(rate == base, "Removing upgrades must restore the original transfer limits")
            }
            helper.setBlock(POS, Blocks.AIR)
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun spectatorCannotRefundSuitModules(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.MODIFICATION_TABLE.get())
        val table = helper.getBlockEntity(POS, ModificationTableBlockEntity::class.java)
        val player = AdminGameTests.mockPlayer(helper)
        table.inventory[0] = ItemStack(item("space_suit_feet")).apply { set(GsModification.MODULES.get(), listOf(SuitModule.STEPASSIST.key)) }
        player.containerMenu = GsModification.MENU.open(1, player.inventory, table)
        player.setGameMode(GameType.SPECTATOR)
        MachineGameTests.deliverPacket(player, MachineAction(table.blockPos, SuitModule.STEPASSIST.ordinal))
        helper.assertTrue(SuitModule.STEPASSIST.key in installedModules(table.inventory[0]) && player.inventory.countItem(Items.SLIME_BALL) == 0,
            "Spectator packets must neither remove modules nor refund materials")
        player.setGameMode(GameType.SURVIVAL)
        MachineGameTests.deliverPacket(player, MachineAction(table.blockPos, Int.MAX_VALUE))
        helper.assertTrue(SuitModule.STEPASSIST.key in installedModules(table.inventory[0]), "Invalid module indexes must be ignored")
        MachineGameTests.deliverPacket(player, MachineAction(table.blockPos, SuitModule.STEPASSIST.ordinal))
        helper.assertTrue(installedModules(table.inventory[0]).isEmpty() && player.inventory.countItem(Items.SLIME_BALL) == 4,
            "A valid removal must still refund exactly its materials")
        helper.succeed()
    }

    private val POS = BlockPos(7, 1, 7)

    private fun recipe(helper: GameTestHelper, id: String) =
        helper.level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, Foundation.id(id))).orElse(null)?.value()

    /** One item an assembling cell accepts, or nothing for an empty cell. */
    private fun sample(cell: Optional<Ingredient>): ItemStack = cell.map { ItemStack(it.items().findFirst().orElseThrow()) }.orElse(ItemStack.EMPTY)

    @GameTest
    @JvmStatic
    fun assemblerRepairsTwoMatchingTools(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.ASSEMBLY_MACHINE.get())
        val machine = helper.getBlockEntity(POS, AssemblyBlockEntity::class.java)
        machine.inventory[6] = ItemStack(Items.IRON_PICKAXE).apply { damageValue = 200 }
        machine.inventory[7] = ItemStack(Items.IRON_PICKAXE).apply { damageValue = 150 }
        repeat(200) { machine.energy.stored = machine.energy.capacity; machine.serverTick() }
        val output = machine.inventory[1]
        helper.assertTrue(output.`is`(Items.IRON_PICKAXE) && output.damageValue == 88,
            "Repair must combine remaining durability with the original five percent bonus")
        helper.assertTrue(machine.inventory[6].isEmpty && machine.inventory[7].isEmpty, "Repair must consume both tools")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyLegacyMachineRecipeLoads(helper: GameTestHelper) {
        for (id in machineRecipeIds) {
            val holder = recipe(helper, id)
            helper.assertTrue(holder != null, "Missing machine recipe $id")
            val type = when (id.substringBefore('/')) {
                "assembling" -> GsRecipes.ASSEMBLING.get()
                "recycling" -> GsRecipes.RECYCLING.get()
                else -> GsRecipes.ROCKET_ASSEMBLING.get()
            }
            helper.assertTrue(holder?.type === type, "$id has the wrong recipe type")
            (holder as? MachineRecipe<*>)?.ingredients?.forEach { ingredient ->
                helper.assertTrue(ingredient.items().findAny().isPresent, "$id has an ingredient with no registered items")
            }
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun assemblerConsumesIngredientsAndEnergy(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.ASSEMBLY_MACHINE.get())
        val machine = helper.getBlockEntity(POS, AssemblyBlockEntity::class.java)
        val recipe = recipe(helper, "assembling/module_smallcanister") as AssemblyRecipe
        recipe.inputs.forEachIndexed { index, cell -> machine.inventory[6 + index] = sample(cell) }
        machine.energy.stored = machine.energy.capacity
        repeat(200) { machine.serverTick() }
        helper.assertTrue(machine.inventory[1].`is`(item("module_smallcanister")), "Assembler must craft the legacy small canister recipe")
        helper.assertTrue(machine.inputSlots.all { machine.inventory[it].isEmpty }, "Assembler must consume every ingredient")
        helper.assertTrue(machine.energy.stored < machine.energy.capacity - 100 * machine.energyUsage, "Assembler must spend energy while processing")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun assemblerShiftClickRoutesBatteryAndUpgradeBeforeGrid(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.ASSEMBLY_MACHINE.get())
        val machine = helper.getBlockEntity(POS, AssemblyBlockEntity::class.java)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.inventory.setItem(9, ItemStack(item("battery")))
        player.inventory.setItem(10, ItemStack(item("module_speed")))
        val menu = GsProcessing.ASSEMBLER_MENU.open(0, player.inventory, machine)
        val firstPlayerSlot = menu.slots.size - 36
        menu.quickMoveStack(player, firstPlayerSlot)
        menu.quickMoveStack(player, firstPlayerSlot + 1)
        helper.assertTrue(machine.inventory[0].`is`(item("battery")), "Shift-click must put a battery in the power slot")
        helper.assertTrue(machine.inventory[2].`is`(item("module_speed")), "Shift-click must put an upgrade in an upgrade slot")
        helper.assertTrue(machine.inputSlots.all { machine.inventory[it].isEmpty }, "Power and upgrades must not be routed into the recipe grid")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun recyclerProducesItemsAndRetainsFluidRecipeData(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.UNIVERSAL_RECYCLER.get())
        val machine = helper.getBlockEntity(POS, RecyclerBlockEntity::class.java)
        machine.inventory[1] = ItemStack(item("dolomite_crystal"))
        machine.energy.stored = machine.energy.capacity
        repeat(130) { machine.serverTick() }
        helper.assertTrue(machine.inventory[3].`is`(item("dolomite_meal")) && machine.inventory[3].count == 6, "A dolomite crystal must produce six meal")
        helper.assertTrue(machine.inventory[1].isEmpty, "Recycler must consume its input")
        helper.assertTrue(machine.energy.stored < machine.energy.capacity, "Recycling must use energy")
        val packedIce = recipe(helper, "recycling/packed_ice") as RecyclingRecipe
        helper.assertTrue(packedIce.fluid.amount == 500 && packedIce.fluid.id == "minecraft:water", "The 500 mB water result must remain in recipe data")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun rocketAssemblerUsesItsComponentGrid(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.ADVANCED_ROCKET_ASSEMBLER.get())
        val machine = helper.getBlockEntity(POS, AssemblyBlockEntity::class.java)
        val recipe = recipe(helper, "rocket_assembling/tier_4_0") as AssemblyRecipe
        recipe.inputs.forEachIndexed { index, cell -> machine.inventory[9 + index] = sample(cell) }
        var used = 0
        repeat(720) {
            machine.energy.stored = machine.energy.capacity
            machine.serverTick()
            used += machine.energy.capacity - machine.energy.stored
        }
        helper.assertTrue(machine.inventory[1].`is`(item("rocket_tier_4")), "The tier 4 rocket recipe must craft")
        helper.assertTrue(machine.inputSlots.all { machine.inventory[it].isEmpty }, "Rocket parts must be consumed")
        helper.assertTrue(used > 700 * machine.energyUsage, "Rocket assembly must spend energy")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun modernStorageReceivesAndSuppliesThroughItsSides(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.MODERN_STORAGE_MODULE.get())
        val machine = helper.getBlockEntity(POS, ModernStorageBlockEntity::class.java)
        val input = checkNotNull(helper.level.getCapability(Capabilities.Energy.BLOCK, machine.blockPos, Face.LEFT.of(machine.facing)))
        val output = checkNotNull(helper.level.getCapability(Capabilities.Energy.BLOCK, machine.blockPos, Face.RIGHT.of(machine.facing)))
        val received = transact { input.insert(1000, it) }
        helper.assertTrue(received > 0 && transact { input.extract(1000, it) } == 0, "Storage input must only receive")
        val extracted = transact { output.extract(1000, it) }
        helper.assertTrue(extracted == received && machine.energy.stored == 0, "Output must discharge the received energy")
        helper.assertTrue(transact { output.insert(1000, it) } == 0, "Storage output must only extract")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun energyPadChargesPlayersButNotMobs(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.ENERGY_PAD.get())
        val machine = helper.getBlockEntity(POS, EnergyPadBlockEntity::class.java)
        val zombie = helper.spawn(EntityTypes.ZOMBIE, POS)
        zombie.isNoAi = true
        zombie.setPos(Vec3.atBottomCenterOf(machine.blockPos).add(0.0, 0.25, 0.0))
        zombie.setItemSlot(EquipmentSlot.CHEST, ItemStack(item("battery")))
        machine.energy.stored = machine.energy.capacity
        machine.serverTick()
        val battery = checkNotNull(zombie.getItemBySlot(EquipmentSlot.CHEST).energyHandler)
        helper.assertTrue(battery.amountAsInt == 0, "A mob must not receive power from the pad")
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack(item("battery")))
        helper.assertTrue(machine.chargeStanding(player), "A player's equipment must charge from the pad")
        helper.assertTrue(checkNotNull(player.getItemBySlot(EquipmentSlot.CHEST).energyHandler).amountAsInt > 0,
            "The player's worn battery must gain charge")
        helper.assertTrue(machine.energy.stored < machine.energy.capacity, "Charging must draw from the pad")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun modificationTableInstallsRemovesAndRejectsWrongModules(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.MODIFICATION_TABLE.get())
        val table = helper.getBlockEntity(POS, ModificationTableBlockEntity::class.java)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        table.inventory[0] = ItemStack(item("space_suit_feet"))
        player.inventory.setItem(0, ItemStack(Items.SLIME_BALL, 4))
        helper.assertTrue(table.toggleModule(player, SuitModule.STEPASSIST), "Step assist must install on heavy boots")
        helper.assertTrue("stepassist" in installedModules(table.inventory[0]), "Installed modules must be stored in the suit component")
        helper.assertTrue(player.inventory.countItem(Items.SLIME_BALL) == 0, "Installing must consume the four required slime balls")
        helper.assertFalse(table.toggleModule(player, SuitModule.SENSOR), "A head module cannot install on boots")
        helper.assertTrue(table.toggleModule(player, SuitModule.STEPASSIST), "An installed module must be removable")
        helper.assertTrue(installedModules(table.inventory[0]).isEmpty() && player.inventory.countItem(Items.SLIME_BALL) == 4,
            "Removal must restore materials and free the socket")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun stackedHydroponicFarmGrowsAndHarvests(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.HYDROPONIC_BASE.get())
        helper.setBlock(POS.above(), GsMachines.HYDROPONIC_FARM.get())
        val base = helper.getBlockEntity(POS, HydroponicBaseBlockEntity::class.java)
        base.inventory[1] = ItemStack(Items.WATER_BUCKET)
        base.inventory[2] = ItemStack(Items.WHEAT_SEEDS)
        base.water = 15000
        repeat(HydroponicBaseBlockEntity.PROCESS_TIME) {
            base.energy.stored = base.energy.capacity
            base.serverTick()
        }
        helper.assertTrue(base.moduleLevel == 1, "One stacked farm must be discovered")
        helper.assertTrue(base.inventory[3].`is`(Items.WHEAT) && base.inventory[2].isEmpty, "The farm must grow wheat and consume its seed")
        helper.assertTrue(base.inventory[9].`is`(Items.WHEAT_SEEDS), "Wheat must also yield seeds")
        helper.assertTrue(base.water < 15000 && base.energy.stored < base.energy.capacity, "Growing must consume stored water and energy")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun eachHydroponicTimerHarvestsOnlyItsFarm(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.HYDROPONIC_BASE.get())
        repeat(2) { helper.setBlock(POS.above(it + 1), GsMachines.HYDROPONIC_FARM.get()) }
        val base = helper.getBlockEntity(POS, HydroponicBaseBlockEntity::class.java)
        base.water = 15000
        base.energy.stored = base.energy.capacity
        base.serverTick()
        base.inventory[2] = ItemStack(Items.WHEAT_SEEDS, 3)
        base.inventory[4] = ItemStack(Items.CARROT, 3)
        base.progress0 = HydroponicBaseBlockEntity.PROCESS_TIME - 1
        base.progress1 = 50
        base.serverTick()
        helper.assertTrue(base.inventory[2].count == 2 && base.inventory[3].`is`(Items.WHEAT) && base.inventory[4].count == 3 &&
            base.inventory[5].isEmpty, "A completed timer must harvest only its own farm, once")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun hydroponicsNeverOverfillOrOvergrow(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.HYDROPONIC_BASE.get())
        helper.setBlock(POS.above(), GsMachines.HYDROPONIC_FARM.get())
        val base = helper.getBlockEntity(POS, HydroponicBaseBlockEntity::class.java)
        val farm = helper.getBlockEntity(POS.above(), HydroponicFarmBlockEntity::class.java)
        base.water = 15000
        base.energy.stored = base.energy.capacity
        base.serverTick()
        base.inventory[2] = ItemStack(Items.CARROT, 3)
        base.inventory[3] = ItemStack(Items.CARROT, 62)
        base.progress0 = HydroponicBaseBlockEntity.PROCESS_TIME - 1
        base.serverTick()
        helper.assertTrue(base.inventory[3].count == 62 && base.inventory[2].count == 3, "A harvest that may not fit must not run")
        base.inventory[3] = ItemStack.EMPTY
        base.inventory[8] = ItemStack(Items.BONE_MEAL, 4)
        base.progress0 = HydroponicBaseBlockEntity.PROCESS_TIME - 101
        base.energy.stored = base.energy.capacity
        base.serverTick()
        helper.assertTrue(base.progress0 == HydroponicBaseBlockEntity.PROCESS_TIME - 1 && base.inventory[8].count == 3,
            "Bone meal must not push growth past the harvest")
        helper.assertTrue(farm.plantState?.getValue(CropBlock.AGE) == 6, "The farm must render a valid crop stage")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun gravitationModuleLeavesVanillaDimensionsUnchanged(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.GRAVITATION_MODULE.get())
        val machine = helper.getBlockEntity(POS, AreaBlockEntity::class.java)
        val zombie = helper.spawn(EntityTypes.ZOMBIE, POS.above())
        zombie.isNoAi = true
        val gravity = checkNotNull(zombie.getAttribute(Attributes.GRAVITY))
        val original = gravity.value
        machine.energy.stored = machine.energy.capacity
        machine.serverTick()
        helper.assertTrue(gravity.value == original, "Gravitation modules must not affect entities in the vanilla Overworld")
        machine.energy.stored = 0
        machine.serverTick()
        helper.assertTrue(abs(gravity.value - original) < 0.000001, "Unpowered gravitation must restore the original attribute")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun gravitationDoesNotOverrideAnOverworldZeroMultiplier(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.GRAVITATION_MODULE.get())
        val machine = helper.getBlockEntity(POS, AreaBlockEntity::class.java)
        val zombie = helper.spawn(EntityTypes.ZOMBIE, POS.above())
        zombie.isNoAi = true
        val gravity = checkNotNull(zombie.getAttribute(Attributes.GRAVITY))
        val celestial = AttributeModifier(Foundation.id("celestial_gravity"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
        gravity.addOrUpdateTransientModifier(celestial)
        machine.energy.stored = machine.energy.capacity
        machine.serverTick()
        helper.assertTrue(gravity.value == 0.0, "An unrelated zero multiplier must remain effective outside a space dimension")
        machine.energy.stored = 0
        machine.serverTick()
        helper.assertTrue(gravity.value == 0.0 && gravity.getModifier(celestial.id()) == celestial, "Losing power must restore the exact celestial modifier")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun recipeLookupsAreRememberedUntilAnInputChanges(helper: GameTestHelper) {
        val memo = RecipeMemo<AssemblyRecipe>()
        var lookups = 0
        fun lookup(stack: ItemStack) = memo.get(helper.level, listOf(stack)) { lookups++; null }
        val stack = ItemStack(Items.IRON_INGOT, 2)
        lookup(stack)
        lookup(stack)
        helper.assertTrue(lookups == 1, "An unchanged input must reuse the remembered miss")
        stack.grow(1)
        lookup(stack)
        helper.assertTrue(lookups == 2, "Resizing an input in place must look again")
        lookup(stack.copy())
        helper.assertTrue(lookups == 3, "Replacing an input must look again")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun radiationProtectionContractsWithItsBubbleAfterPowerStops(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.RADIATION_STABILISER.get())
        val machine = helper.getBlockEntity(POS, AreaBlockEntity::class.java)
        helper.assertFalse(isRadiationShielded(helper.level, machine.blockPos), "An unpowered stabiliser must not protect")
        machine.energy.stored = machine.energy.capacity
        repeat(100) { machine.serverTick() }
        helper.assertTrue(isRadiationShielded(helper.level, machine.blockPos), "A powered stabiliser must report its bubble as shielded")
        helper.assertFalse(isRadiationShielded(helper.level, machine.blockPos.offset(5, 0, 0)), "Protection must stop at the bubble boundary")
        machine.energy.stored = 0
        machine.serverTick()
        helper.assertTrue(isRadiationShielded(helper.level, machine.blockPos), "The contracting bubble must still protect its interior")
        repeat(30) { machine.serverTick() }
        helper.assertFalse(isRadiationShielded(helper.level, machine.blockPos), "Protection must end when the bubble has contracted completely")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun modificationTableRejectsConflictsInEitherOrderAndUpgradesExtractor(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.MODIFICATION_TABLE.get())
        val table = helper.getBlockEntity(POS, ModificationTableBlockEntity::class.java)
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        for ((first, second) in listOf(SuitModule.WATER_BREATHING to SuitModule.SENSOR,
            SuitModule.SENSOR to SuitModule.WATER_BREATHING, SuitModule.NIGHTVISION to SuitModule.SENSOR,
            SuitModule.SENSOR to SuitModule.NIGHTVISION, SuitModule.ENERGY to SuitModule.PROTECTION,
            SuitModule.PROTECTION to SuitModule.ENERGY)) {
            table.inventory[0] = ItemStack(item("space_suit_head"))
            helper.assertTrue(table.toggleModule(player, first), "The first module must install")
            helper.assertFalse(table.toggleModule(player, second), "Conflicting modules must be rejected in both orders")
        }
        table.inventory[0] = ItemStack(item("gas_extractor"))
        helper.assertTrue(table.toggleModule(player, SuitModule.ENERGY), "The extractor must accept its energy module")
        val storage = checkNotNull(table.inventory[0].energyHandler)
        helper.assertTrue(storage.capacityAsInt == gj(18000), "Installed energy must expand extractor capacity")
        helper.assertFalse(table.toggleModule(player, SuitModule.SENSOR), "The extractor only accepts energy")
        helper.assertTrue(table.toggleModule(player, SuitModule.ENERGY), "The extractor upgrade must be removable")
        helper.assertTrue(checkNotNull(table.inventory[0].energyHandler).capacityAsInt == gj(6000),
            "Removing energy must restore extractor capacity")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun modificationTableInstallsTankAndRocketModules(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.MODIFICATION_TABLE.get())
        val table = helper.getBlockEntity(POS, ModificationTableBlockEntity::class.java)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        table.inventory[0] = ItemStack(item("oxygen_tank_4"))
        player.inventory.add(ItemStack(item("oxygen_tank_epp_1")).apply { damageValue = 20 })
        helper.assertTrue(table.toggleModule(player, SuitModule.EPP), "Any oxygen fill level of EPP tank must install the module")
        helper.assertTrue("epp" in installedModules(table.inventory[0]), "The tank upgrade must persist on the tank")
        helper.assertTrue(table.toggleModule(player, SuitModule.EPP), "The EPP module must be removable")
        val returned = player.inventory.nonEquipmentItems.first { it.`is`(item("oxygen_tank_epp_1")) }
        helper.assertTrue(returned.damageValue == returned.oxygenCapacity, "Removing EPP must return an empty tank")
        for ((id, module, engine) in listOf(
            Triple("rocket_tier_4", SuitModule.ION_ENGINE, RocketEngine.ION_ENGINE),
            Triple("rocket_tier_5", SuitModule.ION_ENGINE, RocketEngine.ION_ENGINE),
            Triple("rocket_tier_6", SuitModule.SUBLIGHT_ENGINE, RocketEngine.SUBLIGHT_ENGINE))) {
            table.inventory[0] = ItemStack(item(id))
            player.inventory.add(module.material())
            helper.assertTrue(table.toggleModule(player, module), "The correct engine must install on $id")
            helper.assertTrue(table.inventory[0].get(RocketFeature.engine.get()) == engine, "Installed engines must be used by the rocket")
            helper.assertFalse(table.toggleModule(player, SuitModule.ENERGY), "Rockets must reject suit modules")
            helper.assertTrue(table.toggleModule(player, module), "Engine removal must succeed")
            helper.assertTrue(table.inventory[0].get(RocketFeature.engine.get()) == RocketEngine.FUEL_ENGINE, "Engine removal must restore the fuel engine")
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun planetShieldInterceptsFallingMeteors(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.PLANET_SHIELD.get())
        val shield = helper.getBlockEntity(POS, AreaBlockEntity::class.java)
        shield.energy.stored = shield.energy.capacity
        shield.serverTick()
        shield.bubbleSize = 10f
        val meteor = FallingBlockEntity.fall(helper.level, helper.absolutePos(POS.above(7)),
            BuiltInRegistries.BLOCK.getValue(Foundation.id("fallen_meteor")).defaultBlockState())
        helper.succeedWhen { helper.assertTrue(meteor.isRemoved, "A powered planet shield must intercept a falling meteor before impact") }
    }
}
