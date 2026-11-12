package host.bisquit.foundation.logistics

import host.bisquit.foundation.machine.MachineFamily

object LogisticsMachines : MachineFamily() {
    val CONTROLLER = blockEntity("launch_controller", ::LaunchController)
    val LOADER = blockEntity("cargo_loader", { pos, state -> CargoMachine(pos, state, unloading = false) })
    val UNLOADER = blockEntity("cargo_unloader", { pos, state -> CargoMachine(pos, state, unloading = true) })
    val CONTROLLER_MENU = menu<LaunchController>("launch_controller") {
        slot(0, 152, 105)
        playerInventory(127)
    }
    val LOADER_MENU = menu<CargoMachine>("cargo_loader") {
        slot(0, 10, 27)
        grid(1, 38, 27, columns = 7, rows = 2)
        playerInventory(124)
    }
    val UNLOADER_MENU = menu<CargoMachine>("cargo_unloader") {
        slot(0, 10, 27)
        grid(1, 38, 27, columns = 7, rows = 2)
        playerInventory(124)
    }
}

enum class AutoLaunch(val key: String, val delay: Int = 0) {
    CARGO_IS_UNLOADED("cargo_unloaded"), CARGO_IS_FULL("cargo_full"), ROCKET_IS_FUELED("fully_fueled"),
    INSTANT("instant", 12), TIME_10_SECONDS("ten_sec", 200), TIME_30_SECONDS("thirty_sec", 600),
    TIME_1_MINUTE("one_min", 1200), REDSTONE_SIGNAL("redstone_sig");
}
