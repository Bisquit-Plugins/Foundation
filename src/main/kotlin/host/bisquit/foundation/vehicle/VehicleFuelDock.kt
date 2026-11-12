package host.bisquit.foundation.vehicle

import net.neoforged.neoforge.fluids.capability.IFluidHandler

/** A dock selects a compatible parked vehicle and exposes its tank to fuel loaders. */
interface VehicleFuelDock {
    val dockedVehicle: GroundVehicle?
    val fuelTank: IFluidHandler? get() = dockedVehicle?.takeIf { it.isAlive && accepts(it) }?.fuelTank
    fun accepts(vehicle: GroundVehicle): Boolean
}
