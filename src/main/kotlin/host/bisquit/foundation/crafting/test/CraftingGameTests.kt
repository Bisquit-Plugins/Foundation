package host.bisquit.foundation.crafting.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.crafting.CircuitFabricatorBlockEntity
import host.bisquit.foundation.crafting.CircuitInput
import host.bisquit.foundation.crafting.CraftingFeature
import host.bisquit.foundation.crafting.CraftingRecipeIds
import host.bisquit.foundation.crafting.Fabricators
import host.bisquit.foundation.crafting.SchematicPages
import host.bisquit.foundation.crafting.UnlockedSchematics
import host.bisquit.foundation.crafting.WorkbenchBlockEntity
import host.bisquit.foundation.crafting.WorkbenchInput
import host.bisquit.foundation.crafting.WorkbenchMenu
import host.bisquit.foundation.crafting.Workbenches
import host.bisquit.foundation.energy.gj
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.ProblemReporter
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.level.GameType
import net.neoforged.neoforge.attachment.AttachmentHolder
import host.bisquit.foundation.machine.transact
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.crafting.DataComponentIngredient
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerEvent

object CraftingGameTests {
    @GameTest
    @JvmStatic
    fun unopenedSchematicMenuCannotUnlock(helper: GameTestHelper) {
        helper.setBlock(POS, BuiltInRegistries.BLOCK.getValue(Foundation.id("compact_rocket_assembler")))
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val pos = helper.absolutePos(POS)
        player.setPos(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)
        val menu = checkNotNull(Workbenches.menuFor(1, player.inventory, pos, SchematicPages.add))
        menu.matrix.setItem(0, stack("tier_2_rocket_schematic"))
        helper.assertFalse(menu.clickMenuButton(player, WorkbenchMenu.UNLOCK), "Buttons for an unopened menu must be ignored")
        helper.assertTrue(menu.matrix.getItem(0).count == 1 &&
            !UnlockedSchematics.of(player).canOpen(checkNotNull(SchematicPages.find(Foundation.id("tier_2_rocket")))),
            "A forged button must preserve the schematic and unlock state")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun rocketCraftingModesSelectCompletePageSets(helper: GameTestHelper) {
        fun page(name: String) = checkNotNull(SchematicPages.find(Foundation.id(name)))
        helper.assertTrue(page("tier_2_rocket_gc").enabledFor(false) && page("tier_3_rocket_gc").enabledFor(false),
            "Simple crafting must restore both Galacticraft rocket pages")
        helper.assertTrue(!page("tier_2_rocket").enabledFor(false) && !page("rocket_cone").enabledFor(false),
            "Simple crafting must hide advanced component pages")
        helper.assertTrue(page("tier_2_rocket").enabledFor(true) && !page("tier_2_rocket_gc").enabledFor(true),
            "Advanced crafting must replace Galacticraft tier two")
        helper.assertTrue(page("oxygen_tank").enabledFor(false), "The oxygen tank schematic remains available in either mode")
        helper.succeed()
    }

    private val POS = BlockPos(3, 1, 3)

    @GameTest
    @JvmStatic
    fun circuitRecipesMatchLegacyTags(helper: GameTestHelper) {
        val recipe = helper.level.recipeAccess().recipeMap().byType(Fabricators.RECIPES.get())
            .first { it.id().identifier().path == "circuit_fabricating/basic_wafer" }.value()
        val inputs = listOf(ItemStack(Items.DIAMOND), stack("raw_silicon"), stack("raw_silicon"), ItemStack(Items.REDSTONE), ItemStack(Items.REDSTONE_TORCH))
        helper.assertTrue(recipe.matches(CircuitInput(inputs), helper.level), "Ordinary ingredients must match")
        inputs[0].set(DataComponents.CUSTOM_NAME, Component.literal("Named diamond"))
        helper.assertFalse(recipe.matches(CircuitInput(inputs), helper.level), "Extra item tags must prevent circuit fabrication")
        inputs[0].remove(DataComponents.CUSTOM_NAME)
        inputs[0].set(DataComponents.CUSTOM_DATA, CustomData.of(CompoundTag().apply { putBoolean("NoPlacing", true) }))
        helper.assertTrue(recipe.matches(CircuitInput(inputs), helper.level), "The legacy LevelUp NoPlacing-only tag is ignored")
        helper.succeed()
    }

    @GameTest(timeoutTicks = 100)
    @JvmStatic
    fun fabricatorRematchesWhenAMissGetsItsLastInput(helper: GameTestHelper) {
        helper.setBlock(POS, BuiltInRegistries.BLOCK.getValue(Foundation.id("circuit_fabricator")))
        val machine = helper.getBlockEntity(POS, CircuitFabricatorBlockEntity::class.java)
        machine.energy.stored = machine.energy.capacity
        machine.inventory[1] = ItemStack(Items.DIAMOND)
        machine.inventory[2] = stack("raw_silicon")
        machine.inventory[3] = stack("raw_silicon")
        machine.inventory[4] = ItemStack(Items.REDSTONE)
        helper.startSequence().thenIdle(5).thenExecute {
            helper.assertTrue(machine.progress == 0, "Four of five ingredients must not start fabricating")
            machine.inventory[5] = ItemStack(Items.REDSTONE_TORCH)
        }.thenWaitUntil { helper.assertTrue(machine.progress > 0, "Adding the last ingredient must start fabricating") }.thenSucceed()
    }

    @GameTest(timeoutTicks = 400)
    @JvmStatic
    fun fabricatorsMakeWafersAndUseEnergy(helper: GameTestHelper) {
        val machines = listOf("circuit_fabricator", "advanced_circuit_fabricator").mapIndexed { index, id ->
            val pos = POS.offset(index * 2, 0, 0)
            helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(Foundation.id(id)))
            helper.getBlockEntity(pos, CircuitFabricatorBlockEntity::class.java).apply {
                energy.stored = energy.capacity
                inventory[1] = ItemStack(Items.DIAMOND)
                inventory[2] = stack("raw_silicon")
                inventory[3] = stack("raw_silicon")
                inventory[4] = ItemStack(Items.REDSTONE)
                inventory[5] = ItemStack(Items.REDSTONE_TORCH)
                if (advanced) (7..10).forEach { inventory[it] = stack("module_speed") }
            }
        }
        helper.succeedWhen {
            machines.forEach { machine ->
                helper.assertTrue(machine.inventory[6].`is`(stack("basic_wafer").item) && machine.inventory[6].count == 3,
                    "The old ingredients must make three basic wafers")
                helper.assertTrue((1..5).all { machine.inventory[it].isEmpty }, "Fabricating must consume all five ingredients")
                helper.assertTrue(machine.energy.capacity - machine.energy.stored >= gj(if (machine.advanced) 10000 else 5900),
                    "Fabricating must draw the legacy amount of power")
            }
        }
    }

    @GameTest
    @JvmStatic
    fun everyCraftingRecipeLoads(helper: GameTestHelper) {
        val recipes = helper.level.recipeAccess().recipeMap()
        val circuits = recipes.byType(Fabricators.RECIPES.get()).map { it.id().identifier().path }.toSet()
        val workbench = recipes.byType(Workbenches.RECIPES.get()).map { it.id().identifier().path }.toSet()
        helper.assertTrue(circuits == CraftingRecipeIds.CIRCUIT_FABRICATING.toSet(),
            "Missing or unexpected circuit recipes: ${CraftingRecipeIds.CIRCUIT_FABRICATING.toSet() - circuits}")
        helper.assertTrue(workbench == CraftingRecipeIds.ROCKET_ASSEMBLER.toSet(),
            "Missing or unexpected workbench recipes: ${CraftingRecipeIds.ROCKET_ASSEMBLER.toSet() - workbench}")
        helper.assertTrue(circuits.size == 6 && workbench.size == 31, "All six circuit and 31 workbench recipes must load")
        recipes.byType(Workbenches.RECIPES.get()).forEach { holder ->
            val recipe = holder.value()
            val page = SchematicPages.find(recipe.page)
            helper.assertTrue(page != null && recipe.inputs.keys.all { index -> page.slots.any { it.index == index } },
                "${holder.id()} uses an unknown page or slot")
            helper.assertTrue(!recipe.result.isEmpty && recipe.inputs.values.all { !it.isEmpty }, "${holder.id()} contains a missing item")
            val input = WorkbenchInput(recipe.page, List(checkNotNull(page).matrixSize) { index -> recipe.inputs[index]?.let(::example) ?: ItemStack.EMPTY })
            helper.assertTrue(recipe.matches(input, helper.level), "${holder.id()} must match its declared ingredients and components")
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun tierOneRocketCargoAndConsumption(helper: GameTestHelper) {
        helper.setBlock(POS, BuiltInRegistries.BLOCK.getValue(Foundation.id("compact_rocket_assembler")))
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val pos = helper.absolutePos(POS)
        player.setPos(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)
        for (chests in listOf(false, true)) {
            val menu = checkNotNull(Workbenches.menuFor(0, player.inventory, pos, SchematicPages.first))
            menu.matrix.setItem(1, stack("nose_cone"))
            (2..9).forEach { menu.matrix.setItem(it, stack("heavy_plating")) }
            listOf(10, 11, 13, 14).forEach { menu.matrix.setItem(it, stack("rocket_fins")) }
            menu.matrix.setItem(12, stack("tier_1_rocket_engine"))
            if (chests) (15..17).forEach { menu.matrix.setItem(it, ItemStack(Items.CHEST)) }
            val expected = stack(if (chests) "tier_1_cargo_rocket" else "tier_1_rocket")
            helper.assertTrue(menu.slots[0].item.`is`(expected.item), "Three chests must select the cargo-only rocket; no chests must select the basic rocket")
            val crafted = menu.quickMoveStack(player, 0)
            helper.assertTrue(crafted.`is`(expected.item), "Shift-click must take the displayed rocket")
            helper.assertTrue(menu.matrix.isEmpty && menu.slots[0].item.isEmpty, "Taking a rocket must consume the parts and clear the result")
            helper.assertTrue(menu.quickMoveStack(player, 0).isEmpty, "An empty matrix must not produce a second rocket")
            helper.assertTrue(player.inventory.countItem(expected.item) == 1, "Exactly one rocket must reach the player")
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun schematicUnlockGatesTierTwo(helper: GameTestHelper) {
        helper.setBlock(POS, BuiltInRegistries.BLOCK.getValue(Foundation.id("compact_rocket_assembler")))
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val pos = helper.absolutePos(POS)
        player.setPos(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)
        val tierTwo = checkNotNull(SchematicPages.find(Foundation.id("tier_2_rocket")))
        helper.assertTrue(Workbenches.menuFor(0, player.inventory, pos, tierTwo) == null, "The tier 2 page must be locked initially")
        val add = checkNotNull(Workbenches.menuFor(0, player.inventory, pos, SchematicPages.add))
        player.containerMenu = add
        helper.assertTrue(!add.slots[0].mayPlace(ItemStack(Items.STONE)), "The add page must reject ordinary items")
        add.matrix.setItem(0, stack("tier_2_rocket_schematic"))
        helper.assertTrue(add.clickMenuButton(player, WorkbenchMenu.UNLOCK), "The unlock button must accept the tier 2 schematic")
        helper.assertTrue(add.matrix.getItem(0).isEmpty, "Unlocking must consume exactly one schematic")
        helper.assertTrue(Workbenches.menuFor(0, player.inventory, pos, tierTwo) != null, "The unlocked tier 2 page must open")
        add.matrix.setItem(0, stack("tier_2_rocket_schematic"))
        helper.assertTrue(!add.clickMenuButton(player, WorkbenchMenu.UNLOCK) && add.matrix.getItem(0).count == 1,
            "A schematic for a page already unlocked must not be consumed")
        add.quickMoveStack(player, 0)
        helper.assertTrue(player.inventory.countItem(stack("tier_2_rocket_schematic").item) == 1, "Unused schematics must be removable from the add page")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun schematicsSurviveSavingAndDeath(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val tierTwo = checkNotNull(SchematicPages.find(Foundation.id("tier_2_rocket")))
        UnlockedSchematics.unlock(player, tierTwo)
        val registries = helper.level.registryAccess()
        val saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries).also(player::saveWithoutId).buildResult()
        helper.assertTrue(saved.getCompoundOrEmpty(AttachmentHolder.ATTACHMENTS_NBT_KEY).contains("foundation:unlocked_schematics"),
            "The earned schematic list must be saved on the player")
        val loaded = AdminGameTests.mockPlayer(helper)
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved))
        helper.assertTrue(UnlockedSchematics.of(loaded).canOpen(tierTwo), "Loading the attachment must restore earned pages")
        val respawned = AdminGameTests.mockPlayer(helper)
        NeoForge.EVENT_BUS.post(PlayerEvent.Clone(respawned, loaded, true))
        helper.assertTrue(UnlockedSchematics.of(respawned).canOpen(tierTwo), "Death must preserve schematics without keepInventory")
        respawned.setData(CraftingFeature.schematics, UnlockedSchematics())
        helper.assertTrue(UnlockedSchematics.of(loaded).canOpen(tierTwo), "Respawned players must have an independent list")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun fabricatorAutomationBalancesSilicon(helper: GameTestHelper) {
        helper.setBlock(POS, BuiltInRegistries.BLOCK.getValue(Foundation.id("circuit_fabricator")))
        val capability = checkNotNull(helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(POS), Direction.UP))
        val machine = helper.getBlockEntity(POS, CircuitFabricatorBlockEntity::class.java)
        machine.inventory[2] = stack("raw_silicon").copyWithCount(4)
        val silicon = ItemResource.of(stack("raw_silicon"))
        helper.assertTrue(transact { capability.insert(2, silicon, 1, it) } == 1 && machine.inventory[3].count == 1 && machine.inventory[2].count == 4,
            "Automation must fill the emptier silicon slot")
        val bottom = checkNotNull(helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(POS), Direction.DOWN))
        helper.assertTrue(transact { bottom.insert(ItemResource.of(Items.DIAMOND), 1, it) } == 0, "The bottom must only expose output")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun workbenchPartsFollowMainBlock(helper: GameTestHelper) {
        helper.setBlock(POS, BuiltInRegistries.BLOCK.getValue(Foundation.id("rocket_assembler")))
        val machine = helper.getBlockEntity(POS, WorkbenchBlockEntity::class.java)
        machine.createParts()
        helper.assertTrue(Workbenches.offsets.all { Workbenches.isPart(helper.level.getBlockState(helper.absolutePos(POS.offset(it)))) },
            "The full workbench must place all eleven old fake parts")
        helper.destroyBlock(POS)
        helper.assertTrue(Workbenches.offsets.all { helper.level.isEmptyBlock(helper.absolutePos(POS.offset(it))) },
            "Breaking the main block must remove the fake parts")
        helper.succeed()
    }

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(id)))

    /** A stack an ingredient accepts: its first item, with the components a component ingredient asks for. */
    private fun example(ingredient: Ingredient): ItemStack? {
        val custom = ingredient.customIngredient as? DataComponentIngredient
        val item = ingredient.items().findFirst().orElse(null) ?: return null
        return ItemStack(item).apply { custom?.let { applyComponents(it.components()) } }
    }
}
