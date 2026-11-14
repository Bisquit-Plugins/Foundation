package host.bisquit.foundation.refining

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineFluidPort
import host.bisquit.foundation.oxygen.OxygenAirBlock
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class GasLiquefier(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.LIQUEFIER.get(), pos, state, if (AdminConfig.hardMode.get()) 90 else 60) {
    override val tier = 2
    override val energyInput = Face.BOTTOM
    override val fluidTank = tank(4000) { gasIndex(it) >= 0 }
    val gasTank get() = fluidTank
    val liquidTank = tank(2000) { stack -> products.any { stack.fluid.isSame(it.source.get()) } }
    override val fluidPorts = listOf(
        MachineFluidPort(gasTank, inputs = setOf(Face.LEFT)),
        MachineFluidPort(liquidTank, outputs = setOf(Face.RIGHT), outputRate = 1),
    )
    override val inventory = slots(
        processingBatterySlot(), fluidContainer({ gasIndex(it) >= 0 || liquidGas(it) != null }, valve = true,
            automationAccepts = { it.fluid.isSame(SpaceFluids.METHANE.source.get()) }),
        fluidContainer({ true }, output = true, valve = true),
    )
    override val menuType = RefiningMachines.LIQUEFIER_MENU

    override fun automationSlots(side: Direction?) = if (side == Direction.UP) listOf(0) else listOf(0, 1, 2)

    override fun insertionOrder(stack: ItemStack): List<Int> {
        if (isValve(stack)) return listOf(1)
        val handler = stack.getCapability(Capabilities.FluidHandler.ITEM) ?: return super.insertionOrder(stack)
        val contained = handler.getFluidInTank(0)
        return if (contained.isEmpty || contained.amount < handler.getTankCapacity(0) && FluidStack.isSameFluidSameComponents(contained,
            liquidTank.fluid)) listOf(2)
            else listOf(1)
    }

    private var airLevel: Level? = null
    private var air = emptyList<Int>()

    /** First three atmospheric constituents, including unliquefiable gases in their original positions. */
    internal fun airProducts(): List<Int> {
        val world = level
        if (world == null || world !== airLevel) {
            airLevel = world
            air = findAirProducts()
        }
        return air
    }

    private fun findAirProducts(): List<Int> =
        (level?.celestialBody?.value()?.environment?.atmosphere?.gases ?: listOf(Atmosphere.Gas.NITROGEN, Atmosphere.Gas.OXYGEN))
            .take(ATMOSPHERIC_CONSTITUENTS).map { gas -> when (gas) {
                Atmosphere.Gas.METHANE -> 0
                Atmosphere.Gas.OXYGEN -> 1
                Atmosphere.Gas.NITROGEN -> 2
                Atmosphere.Gas.ARGON -> 3
                else -> -1
            } }

    private fun destination(product: Int) = listOf(liquidTank).firstOrNull {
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
            if (gasTank.space > 0 && airProducts().any { it >= 0 }) {
                val above = level?.getBlockState(worldPosition.above())
                if (above?.isAir == true && above.block !is OxygenAirBlock) {
                    gasTank.fill(FluidStack(SpaceFluids.ATMOSPHERIC_GASES.source, ATMOSPHERIC_INPUT), FluidAction.EXECUTE)
                }
            }
        } else supplyGas()
        fillContainer(2, liquidTank)
        process(cycleTicks(energy.poweredByTier), -10, ::liquefy)
    }

    private fun supplyGas() {
        if (inventory[1].isEmpty || gasTank.space <= 0) return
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
                if (product >= 0) addLiquid(product, amount, GAS_PER_LIQUID)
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

        val gases by lazy { listOf(SpaceFluids.METHANE, SpaceFluids.OXYGEN, SpaceFluids.NITROGEN, SpaceFluids.ARGON, SpaceFluids.ATMOSPHERIC_GASES) }
        val products by lazy { listOf(SpaceFluids.FUEL, SpaceFluids.LIQUID_OXYGEN, SpaceFluids.LIQUID_NITROGEN, SpaceFluids.LIQUID_ARGON) }
        val containerGases by lazy { listOf(SpaceFluids.LIQUID_OXYGEN to SpaceFluids.OXYGEN, SpaceFluids.LIQUID_NITROGEN to SpaceFluids.NITROGEN) }
        val METHANE_CONTAINER_PRODUCT get() = SpaceFluids.FUEL

        fun cycleTicks(powerTier: Int) = (CYCLE_TIER_BASE - powerTier).coerceAtLeast(MIN_CYCLE_TICKS)

        private fun gasIndex(stack: FluidStack) = gases.indexOfFirst { stack.fluid.isSame(it.source.get()) }
        private fun liquidGas(stack: FluidStack) = containerGases.firstOrNull { stack.fluid.isSame(it.first.source.get()) }?.second
    }
}
