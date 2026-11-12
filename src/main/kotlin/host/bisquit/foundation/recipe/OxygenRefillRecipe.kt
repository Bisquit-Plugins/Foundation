package host.bisquit.foundation.recipe

import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.oxygen.OxygenMachine
import host.bisquit.foundation.survival.Protection
import net.minecraft.core.HolderLookup
import net.minecraft.core.NonNullList
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingBookCategory
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CustomRecipe
import net.minecraft.world.level.Level
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

/** One LOX canister fills one oxygen tank at 5 mB per 54 oxygen, retaining the unused liquid. */
class OxygenRefillRecipe(category: CraftingBookCategory) : CustomRecipe(category) {
    private fun contents(input: CraftingInput): Pair<ItemStack, ItemStack>? {
        var supply = ItemStack.EMPTY
        var tank = ItemStack.EMPTY
        for (slot in 0 until input.size()) {
            val stack = input.getItem(slot)
            if (stack.isEmpty) continue
            when {
                OxygenMachine.isSupply(stack) && supply.isEmpty -> supply = stack
                OxygenMachine.isTank(stack) && tank.isEmpty -> tank = stack
                else -> return null
            }
        }
        if (supply.isEmpty || tank.isEmpty || tank.damageValue <= 0 || available(supply) <= 0) return null
        return supply to tank
    }

    private fun available(supply: ItemStack) = if (supply.`is`(Protection.INFINITE_OXYGEN)) supply.maxDamage - supply.damageValue
        else supply.getOrDefault(CanisterItem.CONTENTS, SimpleFluidContent.EMPTY).amount

    override fun matches(input: CraftingInput, level: Level) = contents(input) != null

    override fun assemble(input: CraftingInput, registries: HolderLookup.Provider): ItemStack {
        val (supply, tank) = contents(input) ?: return ItemStack.EMPTY
        val needed = tank.damageValue * 5 / 54
        return tank.copyWithCount(1).apply { damageValue = if (available(supply) >= needed) 0 else (needed - available(supply)) * 54 / 5 }
    }

    override fun getRemainingItems(input: CraftingInput): NonNullList<ItemStack> {
        val remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY)
        val (supply, tank) = contents(input) ?: return remaining
        val slot = (0 until input.size()).first { input.getItem(it) === supply }
        if (supply.`is`(Protection.INFINITE_OXYGEN)) remaining[slot] = supply.copyWithCount(1)
        else {
            val handler = supply.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM) ?: return remaining
            handler.drain(minOf(available(supply), tank.damageValue * 5 / 54), FluidAction.EXECUTE)
            remaining[slot] = handler.container
        }
        return remaining
    }

    override fun canCraftInDimensions(width: Int, height: Int) = width * height >= 2
    override fun getSerializer() = RecipeFeature.OXYGEN_REFILL.get()
}
