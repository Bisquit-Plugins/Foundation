package host.bisquit.space.energy

import net.neoforged.neoforge.energy.IEnergyStorage
import java.util.Locale
import kotlin.math.roundToInt

/** FE per Galacticraft joule: 1.12 converted 1.6 gJ into 1 RF. Every figure taken from 1.12 goes through [gj]. */
const val FE_PER_GJ = 0.625f

/** A 1.12 energy figure in gJ, in FE. */
fun gj(value: Number): Int = (value.toFloat() * FE_PER_GJ).roundToInt()

fun formatEnergy(fe: Int): String = String.format(Locale.ROOT, "%,d FE", fe)

/**
 * Energy receivers that care about the tier of the power they get. A heavy wire network delivers tier 2 power,
 * which tier 2 machines turn into speed. Plain FE from other mods counts as tier 1.
 */
interface TieredEnergy {
    fun receiveTiered(amount: Int, simulate: Boolean, tier: Int): Int
}

/** An item energy store whose power arrives at a tier above 1 when a machine drains it. */
interface TieredSource {
    val energyTier: Int
}

fun IEnergyStorage.receive(amount: Int, tier: Int, simulate: Boolean = false): Int =
    if (this is TieredEnergy) receiveTiered(amount, simulate, tier) else receiveEnergy(amount, simulate)
