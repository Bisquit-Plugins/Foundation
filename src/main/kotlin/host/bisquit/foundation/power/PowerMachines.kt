package host.bisquit.foundation.power

import host.bisquit.foundation.machine.MachineFamily

enum class PowerKind(val id: String, val capacity: Int = 16000, val maxOutput: Int = 200) {
    BASIC_SOLAR("basic_solar_panel"),
    ADVANCED_SOLAR("advanced_solar_panel", 30000),
    ARRAY_MODULE("solar_array_module", 0, 0),
    ARRAY_CONTROLLER("solar_array_controller", 50000, 1000),
    GEOTHERMAL("geothermal_generator"),
    SINGLE_SOLAR("single_solar_panel", 0, 0),
    MODERN_SINGLE_SOLAR("modern_single_solar_panel", 0, 0),
    MODERN_SOLAR("modern_solar_panel", 40000, 900),
    SOLAR_WIND("solar_wind_panel", 40000, 450),
    PANEL_CONTROLLER("panel_controller", 5000, 2000),
    WIND("wind_generator", 16000, 450),
    ADVANCED_WIND("advanced_wind_generator", 16000, 450);

    val collector get() = capacity == 0
    val wind get() = this == WIND || this == ADVANCED_WIND
    val animated get() = when (this) {
        BASIC_SOLAR, ADVANCED_SOLAR, MODERN_SOLAR, SOLAR_WIND, WIND, ADVANCED_WIND -> true
        else -> false
    }
    val screenHeight get() = when (this) {
        ARRAY_CONTROLLER -> 209
        PANEL_CONTROLLER -> 212
        else -> 201
    }
}

object PowerMachines : MachineFamily() {
    val types = PowerKind.entries.associateWith { kind -> blockEntity(kind.id, { pos, state -> PowerBlockEntity(kind, pos, state) }) }
    val menus = PowerKind.entries.associateWith { kind ->
        menu<PowerBlockEntity>(kind.id) {
            if (!kind.collector) slot(0, 152, if (kind.wind) 84 else if (kind == PowerKind.ARRAY_CONTROLLER) 91 else 83 + kind.screenHeight - 201)
            if (kind.wind) slot(1, 152, 22)
            playerInventory(if (kind.wind) 133 else if (kind == PowerKind.MODERN_SOLAR) 134 else kind.screenHeight - 82)
        }
    }
    val PART = blockEntity("power_multiblock_part", ::PowerPartBlockEntity, "multiblock_part")
}
