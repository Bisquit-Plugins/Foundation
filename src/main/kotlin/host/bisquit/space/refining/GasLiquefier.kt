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
            .take(ATMOSPHERIC_CONSTITUENTS).map { gas -> when (gas) {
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
        return if (gas == ATMOSPHERIC_GAS_INDEX) airProducts().any { it >= 0 && destination(it) != null }
        else gas in products.indices && destination(gas) != null
    }

    override fun tick() {
        if (gasIndex(gasTank.fluid) == ATMOSPHERIC_GAS_INDEX && airProducts().all { it < 0 }) gasTank.fluid = FluidStack.EMPTY
        if (isValve(inventory[1])) {
            if (airProducts().any { it >= 0 } && level?.getBlockState(worldPosition.above())?.isAir == true) {
                gasTank.fill(FluidStack(SpaceFluids.ATMOSPHERIC_GASES.source, ATMOSPHERIC_INPUT), FluidAction.EXECUTE)
            }
        } else supplyGas()
        fillLiquidContainer(2, liquidTank)
        fillLiquidContainer(3, liquidTank2)
        process(cycleTicks(energy.poweredByTier), -10, ::liquefy)
    }

    /** Methane condensate fills fuel containers, as the legacy liquefier's methane product did. */
    private fun fillLiquidContainer(slot: Int, tank: MachineTank) {
        if (!tank.fluid.fluid.isSame(SpaceFluids.LIQUID_METHANE.source.get()) || isValve(inventory[slot])) {
            fillContainer(slot, tank)
            return
        }
        val fuel = object : IFluidHandler by tank {
            override fun fill(resource: FluidStack, action: FluidAction) = 0
            override fun getFluidInTank(index: Int) = FluidStack(METHANE_CONTAINER_PRODUCT.source, tank.fluidAmount)
            override fun drain(maxDrain: Int, action: FluidAction) = FluidStack(METHANE_CONTAINER_PRODUCT.source, tank.drain(maxDrain, action).amount)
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
        val amount = minOf(contained.amount, gasTank.space / LIQUID_TO_GAS_RATIO)
        val offer = FluidStack(conversion.source, amount * LIQUID_TO_GAS_RATIO)
        if (amount <= 0 || gasTank.fill(offer, FluidAction.SIMULATE) != offer.amount) return
        val drained = handler.drain(contained.copyWithAmount(amount), FluidAction.EXECUTE)
        gasTank.fill(FluidStack(conversion.source, drained.amount * LIQUID_TO_GAS_RATIO), FluidAction.EXECUTE)
        inventory[1] = handler.container
    }

    private fun liquefy() {
        val gas = gasIndex(gasTank.fluid)
        if (gas == ATMOSPHERIC_GAS_INDEX) {
            val air = airProducts()
            var amount = minOf(gasTank.fluidAmount / GAS_PER_LIQUID,
                if (air.drop(1).any { it >= 0 }) MIXED_ATMOSPHERE_OUTPUT else MAX_LIQUID_OUTPUT).coerceAtLeast(MIN_LIQUID_OUTPUT)
            for (product in air) {
                if (product >= 0) addLiquid(product, minOf(amount, gasTank.fluidAmount / GAS_PER_LIQUID), GAS_PER_LIQUID)
                amount = (amount / ATMOSPHERIC_YIELD_DIVISOR).coerceAtLeast(MIN_LIQUID_OUTPUT)
            }
        } else if (gas in products.indices) {
            val ratio = if (gasTank.fluidAmount == RESIDUAL_GAS_INPUT) RESIDUAL_GAS_INPUT else GAS_PER_LIQUID
            addLiquid(gas, minOf(gasTank.fluidAmount / ratio, MAX_LIQUID_OUTPUT), ratio)
        }
    }

    private fun addLiquid(product: Int, amount: Int, ratio: Int) {
        val tank = destination(product) ?: return
        val filled = tank.fill(FluidStack(products[product].source, amount), FluidAction.EXECUTE)
        gasTank.drain(filled * ratio, FluidAction.EXECUTE)
    }

    fun liquefyingStatus() = fluidStatus(working = "liquefying")

    companion object {
        const val GAS_PER_LIQUID = 2
        const val LIQUID_TO_GAS_RATIO = 2
        const val RESIDUAL_GAS_INPUT = 1
        const val MIN_LIQUID_OUTPUT = 1
        const val MAX_LIQUID_OUTPUT = 3
        const val ATMOSPHERIC_INPUT = 4
        const val ATMOSPHERIC_GAS_INDEX = 4
        const val ATMOSPHERIC_CONSTITUENTS = 3
        const val MIXED_ATMOSPHERE_OUTPUT = 2
        const val ATMOSPHERIC_YIELD_DIVISOR = 2
        const val CYCLE_TIER_BASE = 4
        const val MIN_CYCLE_TICKS = 1

        val gases get() = listOf(SpaceFluids.METHANE, SpaceFluids.OXYGEN, SpaceFluids.NITROGEN, SpaceFluids.ARGON, SpaceFluids.ATMOSPHERIC_GASES)
        val products get() = listOf(SpaceFluids.LIQUID_METHANE, SpaceFluids.LIQUID_OXYGEN, SpaceFluids.LIQUID_NITROGEN, SpaceFluids.LIQUID_ARGON)
        val containerGases get() = listOf(SpaceFluids.LIQUID_OXYGEN to SpaceFluids.OXYGEN, SpaceFluids.LIQUID_NITROGEN to SpaceFluids.NITROGEN)
        val METHANE_CONTAINER_PRODUCT get() = SpaceFluids.FUEL

        fun cycleTicks(powerTier: Int) = (CYCLE_TIER_BASE - powerTier).coerceAtLeast(MIN_CYCLE_TICKS)

        private fun gasIndex(stack: FluidStack) = gases.indexOfFirst { stack.fluid.isSame(it.source.get()) }
        private fun liquidGas(stack: FluidStack) = containerGases.firstOrNull { stack.fluid.isSame(it.first.source.get()) }?.second
    }
}
