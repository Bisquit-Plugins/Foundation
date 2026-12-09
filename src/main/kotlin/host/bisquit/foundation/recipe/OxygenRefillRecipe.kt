package host.bisquit.foundation.recipe

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.machine.transact
import host.bisquit.foundation.oxygen.OxygenMachine
import host.bisquit.foundation.survival.Protection
import net.minecraft.core.NonNullList
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CustomRecipe
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.level.Level
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler
import net.neoforged.neoforge.transfer.access.ItemAccess

/** One LOX canister fills one oxygen tank at 5 mB per 54 oxygen, retaining the unused liquid. */
object OxygenRefillRecipe : CustomRecipe() {
    val SERIALIZER = RecipeSerializer(MapCodec.unit(this), StreamCodec.unit(this))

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

    override fun assemble(input: CraftingInput): ItemStack {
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
            val holder = ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, supply.copyWithCount(1)))
            val handler = ItemAccess.forHandlerIndexStrict(holder, 0).getCapability(Capabilities.Fluid.ITEM)
                ?: return remaining
            val liquid = handler.getResource(0)
            if (!liquid.isEmpty) transact { handler.extract(0, liquid, minOf(available(supply), tank.damageValue * 5 / 54), it) }
            remaining[slot] = holder.getResource(0).toStack(holder.getAmountAsInt(0))
        }
        return remaining
    }

    override fun getSerializer() = SERIALIZER
}
