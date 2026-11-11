package host.bisquit.space.refining

import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.MachineFluidPort
import host.bisquit.space.machine.MachineTank
import host.bisquit.space.machine.batterySlot
import host.bisquit.space.space.Atmosphere
import host.bisquit.space.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidUtil
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class GasLiquefier(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.LIQUEFIER.get(), pos, state, if (host.bisquit.space.admin.AdminConfig.hardMode.get()) 90 else 60) {
    override val tier = 2
    override val energyInput = Face.BOTTOM
    override val fluidTank = tank(4000) { gasIndex(it) >= 0 }
    val gasTank get() = fluidTank
    val liquidTank = tank(2000) { stack -> products.any { stack.fluid.isSame(it.source.get()) } }
    val liquidTank2 = tank(2000) { stack -> products.any { stack.fluid.isSame(it.source.get()) } }
    override val fluidPorts = listOf(
        MachineFluidPort(gasTank, inputs = setOf(Face.LEFT)),
        MachineFluidPort(liquidTank, outputs = setOf(Face.RIGHT), outputRate = 1),
        MachineFluidPort(liquidTank2, outputs = setOf(Face.RIGHT), outputRate = 1),
    )
    override val inventory = slots(
        batterySlot(), fluidContainer({ gasIndex(it) >= 0 || liquidGas(it) != null }, valve = true),
        fluidContainer({ true }, output = true, valve = true), fluidContainer({ true }, output = true, valve = true),
    )
    override val menuType = RefiningMachines.LIQUEFIER_MENU

    /** First three atmospheric constituents, including unliquefiable gases in their original positions. */
    internal fun airProducts(): List<Int> =
        (level?.celestialBody?.value()?.environment?.atmosphere?.gases ?: listOf(Atmosphere.Gas.NITROGEN, Atmosphere.Gas.OXYGEN))
            .take(3).map { gas -> when (gas) {
                Atmosphere.Gas.METHANE -> 0
                Atmosphere.Gas.OXYGEN -> 1
                Atmosphere.Gas.NITROGEN -> 2
                Atmosphere.Gas.ARGON -> 3
                else -> -1
            } }

    private fun destination(product: Int) = listOf(liquidTank, liquidTank2).firstOrNull {
        it.space > 0 && (it.isEmpty || it.fluid.fluid.isSame(products[product].source.get()))
    }

    override fun canProcess(): Boolean {
        if (disabled || gasTank.isEmpty) return false
        val gas = gasIndex(gasTank.fluid)
        return if (gas == 4) airProducts().any { it >= 0 && destination(it) != null }
        else gas in products.indices && destination(gas) != null
    }

    override fun tick() {
        if (gasIndex(gasTank.fluid) == 4 && airProducts().all { it < 0 }) gasTank.fluid = FluidStack.EMPTY
        if (isValve(inventory[1])) {
            if (airProducts().any { it >= 0 } && level?.getBlockState(worldPosition.above())?.isAir == true) {
                gasTank.fill(FluidStack(SpaceFluids.ATMOSPHERIC_GASES.source, 4), FluidAction.EXECUTE)
            }
        } else supplyGas()
        fillLiquidContainer(2, liquidTank)
        fillLiquidContainer(3, liquidTank2)
        process((4 - energy.poweredByTier).coerceAtLeast(1), -10, ::liquefy)
    }

    /** Methane condensate fills fuel containers, as the legacy liquefier's methane product did. */
    private fun fillLiquidContainer(slot: Int, tank: MachineTank) {
        if (!tank.fluid.fluid.isSame(SpaceFluids.LIQUID_METHANE.source.get()) || isValve(inventory[slot])) {
            fillContainer(slot, tank)
            return
        }
        val fuel = object : IFluidHandler by tank {
            override fun fill(resource: FluidStack, action: FluidAction) = 0
            override fun getFluidInTank(index: Int) = FluidStack(SpaceFluids.FUEL.source, tank.fluidAmount)
            override fun drain(maxDrain: Int, action: FluidAction) = FluidStack(SpaceFluids.FUEL.source, tank.drain(maxDrain, action).amount)
            override fun drain(resource: FluidStack, action: FluidAction) = if (isFuel(resource)) drain(resource.amount, action) else FluidStack.EMPTY
        }
        val result = FluidUtil.tryFillContainer(inventory[slot], fuel, tank.fluidAmount, null, true)
        if (result.isSuccess) inventory[slot] = result.result
    }

    private fun supplyGas() {
        val item = inventory[1].copyWithCount(1)
        val handler = item.getCapability(Capabilities.FluidHandler.ITEM) ?: return
        val contained = handler.getFluidInTank(0)
        val conversion = liquidGas(contained)
        if (conversion == null) {
            emptyContainer(1, gasTank)
            return
        }
        val amount = minOf(contained.amount, gasTank.space / 2)
        val offer = FluidStack(conversion.source, amount * 2)
        if (amount <= 0 || gasTank.fill(offer, FluidAction.SIMULATE) != offer.amount) return
        val drained = handler.drain(contained.copyWithAmount(amount), FluidAction.EXECUTE)
        gasTank.fill(FluidStack(conversion.source, drained.amount * 2), FluidAction.EXECUTE)
        inventory[1] = handler.container
    }

    private fun liquefy() {
        val gas = gasIndex(gasTank.fluid)
        if (gas == 4) {
            val air = airProducts()
            var amount = minOf(gasTank.fluidAmount / 2, if (air.drop(1).any { it >= 0 }) 2 else 3).coerceAtLeast(1)
            for (product in air) {
                if (product >= 0) addLiquid(product, minOf(amount, gasTank.fluidAmount / 2), 2)
                amount = (amount / 2).coerceAtLeast(1)
            }
        } else if (gas in products.indices) {
            val ratio = if (gasTank.fluidAmount == 1) 1 else 2
            addLiquid(gas, minOf(gasTank.fluidAmount / ratio, 3), ratio)
        }
    }

    private fun addLiquid(product: Int, amount: Int, ratio: Int) {
        val tank = destination(product) ?: return
        val filled = tank.fill(FluidStack(products[product].source, amount), FluidAction.EXECUTE)
        gasTank.drain(filled * ratio, FluidAction.EXECUTE)
    }

    fun liquefyingStatus() = fluidStatus(working = "liquefying")

    companion object {
        private val gases get() = listOf(SpaceFluids.METHANE, SpaceFluids.OXYGEN, SpaceFluids.NITROGEN, SpaceFluids.ARGON, SpaceFluids.ATMOSPHERIC_GASES)
        private val products get() = listOf(SpaceFluids.LIQUID_METHANE, SpaceFluids.LIQUID_OXYGEN, SpaceFluids.LIQUID_NITROGEN, SpaceFluids.LIQUID_ARGON)
        private fun gasIndex(stack: FluidStack) = gases.indexOfFirst { stack.fluid.isSame(it.source.get()) }
        private fun liquidGas(stack: FluidStack) = when {
            stack.fluid.isSame(SpaceFluids.LIQUID_OXYGEN.source.get()) -> SpaceFluids.OXYGEN
            stack.fluid.isSame(SpaceFluids.LIQUID_NITROGEN.source.get()) -> SpaceFluids.NITROGEN
            else -> null
        }
    }
}
