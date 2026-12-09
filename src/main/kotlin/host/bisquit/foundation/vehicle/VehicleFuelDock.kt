package host.bisquit.foundation.vehicle

import host.bisquit.foundation.rocket.FuelTank

/** A dock selects a compatible parked vehicle and exposes its tank to fuel loaders. */
interface VehicleFuelDock {
    val dockedVehicle: GroundVehicle?
    val fuelTank: FuelTank? get() = dockedVehicle?.takeIf { it.isAlive && accepts(it) }?.fuelTank
    fun accepts(vehicle: GroundVehicle): Boolean
}
