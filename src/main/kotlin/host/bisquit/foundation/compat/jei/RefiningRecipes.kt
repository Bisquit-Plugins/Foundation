package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.refining.GasLiquefier
import host.bisquit.foundation.refining.MethaneSynthesizer
import host.bisquit.foundation.refining.Refinery
import host.bisquit.foundation.refining.WaterElectrolyzer
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.SimpleFluidContent

internal data class RefiningConversion(val oils: List<FluidStack>, val fuel: FluidStack)
internal data class LiquefyingConversion(val input: FluidStack, val output: FluidStack, val product: Int, val atmospheric: Boolean = false)
internal data class SynthesizingConversion(val hydrogen: FluidStack, val carbonDioxide: FluidStack, val methane: FluidStack, val fragments: Int)
internal data class ElectrolyzingConversion(val water: FluidStack, val oxygen: FluidStack, val hydrogen: FluidStack)

/** Nominal conversions, before partial fills or drains, shared with the dedicated-server coverage test. */
internal object RefiningRecipes {
    fun refining() = listOf(RefiningConversion(
        listOf(SpaceFluids.OIL, SpaceFluids.OIL_GC).map { FluidStack(it.source, Refinery.OIL_INPUT) },
        FluidStack(SpaceFluids.FUEL.source, Refinery.FUEL_OUTPUT),
    ))

    fun liquefying(): List<LiquefyingConversion> {
        val direct = GasLiquefier.products.mapIndexed { index, product -> LiquefyingConversion(
            FluidStack(GasLiquefier.gases[index].source, GasLiquefier.GAS_PER_LIQUID * GasLiquefier.MAX_LIQUID_OUTPUT),
            FluidStack(product.source, GasLiquefier.MAX_LIQUID_OUTPUT), index,
        ) }
        val atmosphere = GasLiquefier.products.mapIndexed { index, product -> LiquefyingConversion(
            FluidStack(GasLiquefier.gases[GasLiquefier.ATMOSPHERIC_GAS_INDEX].source,
                GasLiquefier.GAS_PER_LIQUID * GasLiquefier.MIN_LIQUID_OUTPUT),
            FluidStack(product.source, GasLiquefier.MIN_LIQUID_OUTPUT), index, atmospheric = true,
        ) }
        val containers = GasLiquefier.containerGases.map { (liquid, gas) ->
            val product = GasLiquefier.gases.indexOf(gas)
            LiquefyingConversion(
                FluidStack(liquid.source, GasLiquefier.GAS_PER_LIQUID * GasLiquefier.MAX_LIQUID_OUTPUT / GasLiquefier.LIQUID_TO_GAS_RATIO),
                FluidStack(GasLiquefier.products[product].source, GasLiquefier.MAX_LIQUID_OUTPUT), product,
            )
        }
        return direct + atmosphere + containers
    }

    fun synthesizing() = listOf(false, true).map { fragments ->
        val cycles = if (fragments) MethaneSynthesizer.CARBON_FRAGMENT_CYCLES else 1
        val methane = MethaneSynthesizer.METHANE_OUTPUT * cycles
        SynthesizingConversion(
            FluidStack(SpaceFluids.HYDROGEN.source, methane * MethaneSynthesizer.HYDROGEN_PER_METHANE),
            if (fragments) FluidStack.EMPTY else FluidStack(SpaceFluids.CARBON_DIOXIDE.source, MethaneSynthesizer.CARBON_DIOXIDE_INPUT),
            FluidStack(SpaceFluids.METHANE.source, methane), if (fragments) MethaneSynthesizer.CARBON_FRAGMENT_INPUT else 0,
        )
    }

    fun electrolyzing() = listOf(ElectrolyzingConversion(
        FluidStack(Fluids.WATER, WaterElectrolyzer.WATER_INPUT),
        FluidStack(SpaceFluids.OXYGEN.source, WaterElectrolyzer.OXYGEN_OUTPUT),
        FluidStack(SpaceFluids.HYDROGEN.source, WaterElectrolyzer.HYDROGEN_OUTPUT),
    ))

    fun canister(fluid: FluidStack): ItemStack {
        val entry = SpaceFluids.forCanister(fluid.fluid) ?: return ItemStack.EMPTY
        val id = entry.canisterId ?: return ItemStack.EMPTY
        return ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(id))).apply {
            set(CanisterItem.CONTENTS, SimpleFluidContent.copyOf(FluidStack(entry.source, fluid.amount)))
        }
    }
}
