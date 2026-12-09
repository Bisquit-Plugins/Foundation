package host.bisquit.foundation.energy

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import java.util.Locale
import kotlin.math.roundToInt

/** FE per Galacticraft joule: 1.6 gJ equals 1 FE. Energy figures in gJ go through [gj]. */
const val FE_PER_GJ = 0.625f

/** An energy figure in gJ, in FE. */
fun gj(value: Number): Int = (value.toFloat() * FE_PER_GJ).roundToInt()

fun formatEnergy(fe: Int): String = String.format(Locale.ROOT, "%,d FE", fe)

/**
 * Energy receivers that care about the tier of the power they get. A heavy wire network delivers tier 2 power,
 * which tier 2 machines turn into speed. Plain FE from other mods counts as tier 1.
 */
interface TieredEnergy {
    fun insertTiered(amount: Int, tier: Int, transaction: TransactionContext): Int
}

/** An item energy store whose power arrives at a tier above 1 when a machine drains it. */
interface TieredSource {
    val energyTier: Int
}

/** Inserts [amount] FE of power [tier]; a receiver that is not [TieredEnergy] takes it as plain FE. */
fun EnergyHandler.insert(amount: Int, tier: Int, transaction: TransactionContext): Int =
    if (this is TieredEnergy) insertTiered(amount, tier, transaction) else insert(amount, transaction)

/**
 * The FE handler of this stack on its own, for reading its charge or testing what it is. To move energy in or out of
 * an item that sits in an inventory, get the handler through that inventory instead (see `MachineInventory.energyAt`).
 */
val ItemStack.energyHandler: EnergyHandler?
    get() = if (isEmpty) null else ItemAccess.forStack(this).getCapability(Capabilities.Energy.ITEM)
