package host.bisquit.foundation.gsmachine

import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.*
import host.bisquit.foundation.recipe.recipesOf
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*

/** The menu sends each extra tank's fluid id and amount through the kit's 32-bit data slots. */
class ExtraTankSync(private val tank: MachineTank) {
    private var receivedId = 0
    private var receivedAmount = 0
    var fluidId: Int
        get() = BuiltInRegistries.FLUID.getId(tank.fluid.fluid)
        set(value) { receivedId = value; apply() }
    var amount: Int
        get() = tank.fluidAmount
        set(value) { receivedAmount = value; apply() }

    private fun apply() {
        tank.fluid = if (receivedAmount <= 0) FluidStack.EMPTY
            else FluidStack(BuiltInRegistries.FLUID.byId(receivedId), receivedAmount)
    }
}

class LiquidSeparatorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.SEPARATOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), machinePower(45, 60))
    override val energyInput = Face.BOTTOM
    override val batterySlot = 0
    override val inventory = slots(batterySlot(), containerSlot(), containerSlot(), containerSlot(), *Array(4) { upgradeSlot() })
    override val menuType = GsFluidMachines.SEPARATOR_MENU
    override val fluidTank = tank(3000)
    val firstTank = tank(3000)
    val secondTank = tank(3000)
    val outputSync = listOf(ExtraTankSync(firstTank), ExtraTankSync(secondTank))
    var reverse by saved(false)
    var progress by saved(0)
    private val speed get() = (4..7).count { inventory[it].isItem("module_speed") }
    override val energyUsage get(): Int {
        val efficiency = (4..7).count { inventory[it].isItem("module_energy") }
        return machinePower(75 + 35 * speed - 15 * efficiency, 90 + 40 * speed - 20 * efficiency)
    }

    private val memo = RecipeMemo<LiquidSeparatingRecipe>()

    private fun recipe(): LiquidSeparatingRecipe? {
        val level = level ?: return null
        return memo.get(level, emptyList(), listOf(fluidTank.fluid, firstTank.fluid, secondTank.fluid), reverse) { match(level) }
    }

    private fun match(level: Level) = level.recipeManager.recipesOf(GsFluidRecipes.LIQUID_SEPARATING.get()).firstOrNull { holder ->
        val recipe = holder.value
        if (!reverse) contains(fluidTank, recipe.input) && fits(firstTank, recipe.first) && fits(secondTank, recipe.second)
        else fits(fluidTank, recipe.input) && (contains(firstTank, recipe.first) && contains(secondTank, recipe.second) ||
            contains(firstTank, recipe.second) && contains(secondTank, recipe.first))
    }?.value

    override fun shouldUseEnergy() = !disabled && recipe() != null

    fun toggleReverse() {
        reverse = !reverse
        progress = 0
        level?.invalidateCapabilities(worldPosition)
        setChanged()
    }

    fun sidedFluids(side: Direction?) = when (side) {
        null -> fluidTank
        Direction.UP -> fluidTank.view(!reverse, reverse)
        Face.RIGHT.of(facing) -> firstTank.view(reverse, !reverse)
        Face.LEFT.of(facing) -> secondTank.view(reverse, !reverse)
        else -> null
    }

    override fun tick() {
        inventory.transferContainer(2, fluidTank, !reverse)
        inventory.transferContainer(3, firstTank, reverse)
        inventory.transferContainer(1, secondTank, reverse)
        val recipe = recipe()
        if (disabled || recipe == null || !hasEnoughEnergyToRun) { progress = 0; return }
        energy.maxExtract = energyUsage
        progress += 2 + speed
        if (progress < 50) return
        progress = 0
        if (!reverse) {
            fluidTank.drain(recipe.input, EXECUTE)
            firstTank.fill(recipe.first, EXECUTE)
            secondTank.fill(recipe.second, EXECUTE)
        } else {
            val swapped = !FluidStack.isSameFluidSameComponents(firstTank.fluid, recipe.first)
            firstTank.drain(if (swapped) recipe.second else recipe.first, EXECUTE)
            secondTank.drain(if (swapped) recipe.first else recipe.second, EXECUTE)
            fluidTank.fill(recipe.input, EXECUTE)
        }
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.put("FirstTank", firstTank.writeToNBT(registries, CompoundTag()))
        tag.put("SecondTank", secondTank.writeToNBT(registries, CompoundTag()))
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        firstTank.readFromNBT(registries, tag.getCompound("FirstTank"))
        secondTank.readFromNBT(registries, tag.getCompound("SecondTank"))
    }

    private fun contains(tank: MachineTank, stack: FluidStack) =
        FluidStack.isSameFluidSameComponents(tank.fluid, stack) && tank.fluidAmount >= stack.amount
    private fun fits(tank: MachineTank, stack: FluidStack) = tank.fill(stack, SIMULATE) == stack.amount
}
