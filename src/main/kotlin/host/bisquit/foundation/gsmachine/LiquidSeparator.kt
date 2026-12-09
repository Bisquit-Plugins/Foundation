package host.bisquit.foundation.gsmachine

import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.*
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack

/**
 * Splits the fluid in [fluidTank] into [firstTank] and [secondTank], or joins them back while [reverse]. The main tank
 * is reached from the top, the first output from the right and the second from the left; [reverse] swaps which of
 * them take fluid in and which give it out.
 */
class LiquidSeparatorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.SEPARATOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), machinePower(45, 60))
    override val energyInput = Face.BOTTOM
    override val batterySlot = 0
    override val inventory = slots(batterySlot(), containerSlot(), containerSlot(), containerSlot(), *Array(4) { upgradeSlot() })
    override val menuType = GsFluidMachines.SEPARATOR_MENU
    override val fluidTank = tank(3000)
    val firstTank = tank(3000)
    val secondTank = tank(3000)
    var reverse by saved(false)
    var progress by saved(0)
    private val separating = ports(false)
    private val joining = ports(true)
    override val fluidPorts get() = if (reverse) joining else separating
    private val speed get() = (4..7).count { inventory[it].isItem("module_speed") }
    override val energyUsage get(): Int {
        val efficiency = (4..7).count { inventory[it].isItem("module_energy") }
        return machinePower(75 + 35 * speed - 15 * efficiency, 90 + 40 * speed - 20 * efficiency)
    }

    private fun ports(reverse: Boolean): List<MachineFluidPort> {
        fun port(tank: MachineTank, face: Face, input: Boolean) =
            MachineFluidPort(tank, if (input) setOf(face) else emptySet(), if (input) emptySet() else setOf(face))
        return listOf(port(fluidTank, Face.TOP, !reverse), port(firstTank, Face.RIGHT, reverse), port(secondTank, Face.LEFT, reverse))
    }

    private val memo = RecipeMemo<LiquidSeparatingRecipe>()

    private fun recipe(): LiquidSeparatingRecipe? {
        val level = level as? ServerLevel ?: return null
        return memo.get(level, emptyList(), listOf(fluidTank.fluid, firstTank.fluid, secondTank.fluid), reverse) { match(level) }
    }

    private fun match(level: ServerLevel) = level.recipes(GsFluidRecipes.LIQUID_SEPARATING.get()).firstOrNull { recipe ->
        if (!reverse) contains(fluidTank, recipe.input) && fits(firstTank, recipe.first) && fits(secondTank, recipe.second)
        else fits(fluidTank, recipe.input) && (contains(firstTank, recipe.first) && contains(secondTank, recipe.second) ||
            contains(firstTank, recipe.second) && contains(secondTank, recipe.first))
    }

    override fun shouldUseEnergy() = !disabled && recipe() != null

    fun toggleReverse() {
        reverse = !reverse
        progress = 0
        level?.invalidateCapabilities(worldPosition)
        setChanged()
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
            fluidTank.drain(recipe.input)
            firstTank.fill(recipe.first)
            secondTank.fill(recipe.second)
        } else {
            val swapped = !FluidStack.isSameFluidSameComponents(firstTank.fluid, recipe.first)
            firstTank.drain(if (swapped) recipe.second else recipe.first)
            secondTank.drain(if (swapped) recipe.first else recipe.second)
            fluidTank.fill(recipe.input)
        }
    }

    private fun contains(tank: MachineTank, stack: FluidStack) =
        FluidStack.isSameFluidSameComponents(tank.fluid, stack) && tank.fluidAmount >= stack.amount
    private fun fits(tank: MachineTank, stack: FluidStack) = tank.room(stack) == stack.amount
}
