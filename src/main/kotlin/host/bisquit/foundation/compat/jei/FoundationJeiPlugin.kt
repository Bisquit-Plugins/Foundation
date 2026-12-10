package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.crafting.Fabricators
import host.bisquit.foundation.crafting.CraftingFeature
import host.bisquit.foundation.crafting.RocketAssemblerRecipe
import host.bisquit.foundation.crafting.WorkbenchMenu
import host.bisquit.foundation.crafting.Workbenches
import host.bisquit.foundation.crafting.client.CircuitFabricatorScreen
import host.bisquit.foundation.crafting.client.WorkbenchScreen
import host.bisquit.foundation.fixture.FixtureMachines
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.gsmachine.GsFluidRecipes
import host.bisquit.foundation.gsmachine.GsProcessing
import host.bisquit.foundation.gsmachine.GsRecipes
import host.bisquit.foundation.gsmachine.client.*
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.compressor.Compressors
import host.bisquit.foundation.machine.compressor.client.CompressorScreen
import host.bisquit.foundation.machine.compressor.client.ElectricCompressorScreen
import host.bisquit.foundation.oxygen.client.ProcessorScreen
import host.bisquit.foundation.refining.client.ElectrolyzerScreen
import host.bisquit.foundation.refining.client.LiquefierScreen
import host.bisquit.foundation.refining.client.RefineryScreen
import host.bisquit.foundation.refining.client.SynthesizerScreen
import host.bisquit.foundation.utility.MagneticCraftingMenu
import host.bisquit.foundation.utility.UtilityRegistries
import host.bisquit.foundation.utility.client.MagneticCraftingScreen
import mezz.jei.api.IModPlugin
import mezz.jei.api.JeiPlugin
import mezz.jei.api.constants.RecipeTypes
import mezz.jei.api.gui.handlers.IGuiClickableArea
import mezz.jei.api.gui.handlers.IGuiContainerHandler
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter
import mezz.jei.api.ingredients.subtypes.UidContext
import mezz.jei.api.recipe.RecipeType
import net.minecraft.world.item.crafting.RecipeType as VanillaRecipeType
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo
import mezz.jei.api.registration.*
import mezz.jei.api.runtime.IJeiRuntime
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.CraftingMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeMap
import net.neoforged.bus.api.EventPriority
import net.neoforged.neoforge.client.event.RecipesReceivedEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.ModList
import net.neoforged.neoforge.fluids.SimpleFluidContent
import java.util.Optional

@JeiPlugin
class FoundationJeiPlugin : IModPlugin {
    private lateinit var machines: MachineCategories
    private lateinit var oxygen: OxygenCategories
    private lateinit var refining: RefiningCategories
    private var workbenches = emptyList<WorkbenchCategory>()

    init {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST) { event: RecipesReceivedEvent -> received = event.recipeMap }
    }

    override fun getPluginUid(): Identifier = Identifier.fromNamespaceAndPath(Foundation.ID, "jei")

    override fun onRuntimeAvailable(jeiRuntime: IJeiRuntime) {
        JeiTour.runtime = jeiRuntime
    }

    override fun registerItemSubtypes(registration: ISubtypeRegistration) {
        BuiltInRegistries.ITEM.forEach { item ->
            val id = BuiltInRegistries.ITEM.getKey(item)
            if (item is CanisterItem) registration.registerSubtypeInterpreter(item, CanisterSubtype)
            else if (id.namespace == Foundation.ID && "oxygen_tank" in id.path && item.defaultInstance.isDamageableItem) {
                registration.registerSubtypeInterpreter(item, TankSubtype)
            }
        }
    }

    override fun registerCategories(registration: IRecipeCategoryRegistration) {
        val gui = registration.jeiHelpers.guiHelper
        machines = MachineCategories(gui)
        oxygen = OxygenCategories(gui)
        refining = RefiningCategories(gui)
        workbenches = workbenchCategories(gui)
        registration.addRecipeCategories(*machines.all.toTypedArray())
        registration.addRecipeCategories(*workbenches.map { it.category }.toTypedArray())
        registration.addRecipeCategories(oxygen.compressing, oxygen.decompressing, oxygen.refill)
        registration.addRecipeCategories(*refining.all.toTypedArray())
    }

    override fun registerRecipes(registration: IRecipeRegistration) {
        val level = checkNotNull(Minecraft.getInstance().level) { "JEI recipes require a client level" }
        val recipes = Minecraft.getInstance().singleplayerServer?.recipeManager?.recipeMap() ?: received
        registration.addRecipes(machines.compressing.recipeType, recipes.byType(Compressors.COMPRESSING.get()).toList())
        registration.addRecipes(machines.fabricating.recipeType, recipes.byType(Fabricators.RECIPES.get()).toList())
        registration.addRecipes(machines.assembling.recipeType, recipes.byType(GsRecipes.ASSEMBLING.get()).toList())
        registration.addRecipes(machines.rocketAssembling.recipeType, recipes.byType(GsRecipes.ROCKET_ASSEMBLING.get()).toList())
        registration.addRecipes(machines.recycling.recipeType, recipes.byType(GsRecipes.RECYCLING.get()).toList())
        registration.addRecipes(machines.generatorFuel.recipeType, recipes.byType(GsFluidRecipes.GENERATOR_FUEL.get()).toList())
        registration.addRecipes(machines.extracting.recipeType, recipes.byType(GsFluidRecipes.LIQUID_EXTRACTING.get()).toList())
        val separating = recipes.byType(GsFluidRecipes.LIQUID_SEPARATING.get()).toList()
        registration.addRecipes(machines.separating.recipeType, separating)
        registration.addRecipes(machines.combining.recipeType, separating)
        val nasaRecipes = recipes.byType(Workbenches.RECIPES.get())
        workbenches.forEach { category ->
            registration.addRecipes(category.category.recipeType, nasaRecipes.filter { it.value().page == category.page.id })
        }
        val compression = OxygenRecipes.compression()
        registration.addRecipes(oxygen.compressing.recipeType, compression)
        registration.addRecipes(oxygen.decompressing.recipeType, compression)
        registration.addRecipes(oxygen.refill.recipeType, OxygenRecipes.refill(recipes.byType(VanillaRecipeType.CRAFTING), level))
        registration.addRecipes(refining.refinery.recipeType, RefiningRecipes.refining())
        registration.addRecipes(refining.liquefier.recipeType, RefiningRecipes.liquefying())
        registration.addRecipes(refining.synthesizer.recipeType, RefiningRecipes.synthesizing())
        registration.addRecipes(refining.electrolyzer.recipeType, RefiningRecipes.electrolyzing())
        infoItems.forEach { (id, key) -> registration.addItemStackInfo(ItemStack(item(id)), jeiText("info.$key")) }
        if (ModList.get().isLoaded("ae2")) registration.addItemStackInfo(ItemStack(item("electric_compressor")), jeiText("info.electric_compressor.appeng"))
    }

    override fun registerRecipeCatalysts(registration: IRecipeCatalystRegistration) {
        fun catalysts(type: RecipeType<*>, vararg ids: String) = ids.forEach { registration.addRecipeCatalyst(item(it), type) }
        catalysts(machines.compressing.recipeType, "compressor", "electric_compressor", "advanced_compressor")
        catalysts(machines.fabricating.recipeType, "circuit_fabricator", "advanced_circuit_fabricator")
        catalysts(machines.assembling.recipeType, "assembly_machine")
        catalysts(machines.rocketAssembling.recipeType, "advanced_rocket_assembler")
        catalysts(machines.recycling.recipeType, "universal_recycler")
        catalysts(machines.generatorFuel.recipeType, "fuel_generator", "gas_generator")
        catalysts(machines.extracting.recipeType, "liquid_extractor")
        catalysts(machines.separating.recipeType, "liquid_separator")
        catalysts(machines.combining.recipeType, "liquid_separator")
        workbenches.forEach { catalysts(it.category.recipeType, "rocket_assembler", "compact_rocket_assembler") }
        catalysts(oxygen.compressing.recipeType, "oxygen_compressor")
        catalysts(oxygen.decompressing.recipeType, "oxygen_decompressor")
        registration.addRecipeCatalyst(Items.CRAFTING_TABLE, oxygen.refill.recipeType)
        catalysts(oxygen.refill.recipeType, "magnetic_crafting_table")
        catalysts(refining.refinery.recipeType, "refinery")
        catalysts(refining.liquefier.recipeType, "gas_liquefier")
        catalysts(refining.synthesizer.recipeType, "methane_synthesizer")
        catalysts(refining.electrolyzer.recipeType, "water_electrolyzer")
    }

    override fun registerGuiHandlers(registration: IGuiHandlerRegistration) {
        registration.addRecipeClickArea(CompressorScreen::class.java, 77, 36, 54, 17, machines.compressing.recipeType)
        registration.addRecipeClickArea(ElectricCompressorScreen::class.java, 77, 38, 54, 17, machines.compressing.recipeType)
        registration.addGuiContainerHandler(MachineScreen::class.java, object : IGuiContainerHandler<MachineScreen<*>> {
            override fun getGuiClickableAreas(screen: MachineScreen<*>, mouseX: Double, mouseY: Double) =
                if (screen.menu.type !== FixtureMachines.COMPRESSOR_MENU.get()) emptyList()
                else listOf(IGuiClickableArea.createBasic(77, 38, 54, 17, machines.compressing.recipeType))
        })
        registration.addRecipeClickArea(CircuitFabricatorScreen::class.java, 86, 19, 54, 14, machines.fabricating.recipeType)
        registration.addRecipeClickArea(RecyclerScreen::class.java, 44, 49, 41, 22, machines.recycling.recipeType)
        registration.addRecipeClickArea(FluidGeneratorScreen::class.java, 45, 40, 15, 15, machines.generatorFuel.recipeType)
        registration.addRecipeClickArea(LiquidSeparatorScreen::class.java, 110, 44, 26, 15, machines.separating.recipeType, machines.combining.recipeType)
        registration.addRecipeClickArea(LiquidSeparatorScreen::class.java, 35, 44, 26, 15, machines.separating.recipeType, machines.combining.recipeType)
        registration.addRecipeClickArea(MagneticCraftingScreen::class.java, 88, 30, 28, 23, oxygen.refill.recipeType, RecipeTypes.CRAFTING)
        registration.addRecipeClickArea(RefineryScreen::class.java, 153, 28, 16, 38, refining.refinery.recipeType)
        registration.addRecipeClickArea(LiquefierScreen::class.java, 132, 28, 37, 38, refining.liquefier.recipeType)
        registration.addRecipeClickArea(SynthesizerScreen::class.java, 153, 28, 16, 38, refining.synthesizer.recipeType)
        registration.addRecipeClickArea(ElectrolyzerScreen::class.java, 132, 28, 37, 38, refining.electrolyzer.recipeType)
        registration.addGuiContainerHandler(AssemblyScreen::class.java, object : IGuiContainerHandler<AssemblyScreen> {
            override fun getGuiClickableAreas(screen: AssemblyScreen, mouseX: Double, mouseY: Double) = listOf(
                if (screen.menu.machine.rocket) IGuiClickableArea.createBasic(101, 92, 50, 7, machines.rocketAssembling.recipeType)
                else IGuiClickableArea.createBasic(86, 38, 35, 15, machines.assembling.recipeType),
            )
        })
        registration.addGuiContainerHandler(ProcessorScreen::class.java, object : IGuiContainerHandler<ProcessorScreen> {
            override fun getGuiClickableAreas(screen: ProcessorScreen, mouseX: Double, mouseY: Double) = listOf(
                IGuiClickableArea.createBasic(113, 20, 54, 7,
                    if (screen.menu.machine.decompress) oxygen.decompressing.recipeType else oxygen.compressing.recipeType),
            )
        })
        registration.addGuiContainerHandler(WorkbenchScreen::class.java, object : IGuiContainerHandler<WorkbenchScreen> {
            override fun getGuiClickableAreas(screen: WorkbenchScreen, mouseX: Double, mouseY: Double): Collection<IGuiClickableArea> {
                val category = workbenches.find { it.page.id == screen.menu.page.id } ?: return emptyList()
                val result = category.page.result ?: return emptyList()
                return listOf(IGuiClickableArea.createBasic(result.x - 1, result.y - 1, 18, 18, category.category.recipeType))
            }
        })
    }

    override fun registerRecipeTransferHandlers(registration: IRecipeTransferRegistration) {
        registration.addRecipeTransferHandler(DirectMachineTransfer(machines.compressing.recipeType, mapOf(
            Compressors.COMPRESSOR_MENU.get() to 1..9, Compressors.ELECTRIC_COMPRESSOR_MENU.get() to 1..9,
            FixtureMachines.COMPRESSOR_MENU.get() to 1..9,
        )))
        registration.addRecipeTransferHandler(DirectMachineTransfer(machines.fabricating.recipeType, mapOf(
            Fabricators.BASIC_MENU.get() to 1..5, Fabricators.ADVANCED_MENU.get() to 1..5,
        )))
        registration.addRecipeTransferHandler(DirectMachineTransfer(machines.assembling.recipeType, mapOf(GsProcessing.ASSEMBLER_MENU.get() to 5..13)))
        registration.addRecipeTransferHandler(DirectMachineTransfer(machines.rocketAssembling.recipeType, mapOf(GsProcessing.ROCKET_MENU.get() to 6..17)))
        registration.addRecipeTransferHandler(DirectMachineTransfer(machines.recycling.recipeType, mapOf(GsProcessing.RECYCLER_MENU.get() to 5..5)))
        workbenches.filter { it.page.enabled }.forEach { registration.addRecipeTransferHandler(WorkbenchTransfer(it)) }
        registration.addRecipeTransferHandler(CraftingMenu::class.java, MenuType.CRAFTING, oxygen.refill.recipeType, 1, 9, 10, 36)
        registration.addRecipeTransferHandler(MagneticCraftingMenu::class.java, UtilityRegistries.CRAFTING_MENU.get(), oxygen.refill.recipeType, 1, 9, 10, 36)
    }

    private companion object {
        /** The recipes the server last sent, for when the client is not also running the server. */
        var received: RecipeMap = RecipeMap.EMPTY

        val infoItems = mapOf(
            "fluid_pipe" to "fluid_pipe", "fuel_loader" to "fuel_loader", "oxygen_collector" to "oxygen_collector",
            "oxygen_distributor" to "oxygen_distributor", "oxygen_sealer" to "oxygen_sealer", "electric_compressor" to "electric_compressor",
            "magnetic_crafting_table" to "magnetic_crafting", "arc_lamp" to "arc_lamp", "standard_wrench" to "wrench", "ice_bucket" to "ice_bucket",
        )
    }
}

private object TankSubtype : ISubtypeInterpreter<ItemStack> {
    override fun getSubtypeData(ingredient: ItemStack, context: UidContext) = if (ingredient.damageValue > 0) "needs_oxygen" else "full"
}

private object CanisterSubtype : ISubtypeInterpreter<ItemStack> {
    override fun getSubtypeData(ingredient: ItemStack, context: UidContext): String {
        val contents = ingredient.get(CanisterItem.CONTENTS)
        return contents?.let { "${BuiltInRegistries.FLUID.getKey(it.fluid.value())}:${it.amount}" } ?: "minecraft:empty:0"
    }
}

/** MachineMenu is shared by all machines, so a universal class registration must also check the actual menu type. */
private class DirectMachineTransfer<R : Any>(
    private val type: RecipeType<R>, private val inputs: Map<MenuType<*>, IntRange>,
) : IRecipeTransferInfo<MachineMenu<*>, R> {
    override fun getContainerClass() = MachineMenu::class.java
    override fun getMenuType(): Optional<MenuType<MachineMenu<*>>> = Optional.empty()
    override fun getRecipeType() = type
    override fun canHandle(menu: MachineMenu<*>, recipe: R) = menu.type in inputs
    override fun getRecipeSlots(menu: MachineMenu<*>, recipe: R) = checkNotNull(inputs[menu.type]).map(menu.slots::get)
    override fun getInventorySlots(menu: MachineMenu<*>, recipe: R) = menu.slots.takeLast(36)
}

private class WorkbenchTransfer(private val category: WorkbenchCategory) : IRecipeTransferInfo<WorkbenchMenu, RecipeHolder<RocketAssemblerRecipe>> {
    override fun getContainerClass() = WorkbenchMenu::class.java
    override fun getMenuType() = Optional.of(CraftingFeature.workbenchMenu.get())
    override fun getRecipeType() = category.category.recipeType
    override fun canHandle(menu: WorkbenchMenu, recipe: RecipeHolder<RocketAssemblerRecipe>) = menu.page.id == recipe.value().page
    override fun getRecipeSlots(menu: WorkbenchMenu, recipe: RecipeHolder<RocketAssemblerRecipe>) = menu.slots.subList(1, 1 + menu.page.slots.size)
    override fun getInventorySlots(menu: WorkbenchMenu, recipe: RecipeHolder<RocketAssemblerRecipe>) = menu.slots.takeLast(36)
}
