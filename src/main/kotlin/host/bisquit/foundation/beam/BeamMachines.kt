package host.bisquit.foundation.beam

import host.bisquit.foundation.machine.MachineFamily

object BeamMachines : MachineFamily() {
    val REFLECTOR = blockEntity("beam_reflector", { pos, state -> BeamNode(false, pos, state) })
    val RECEIVER = blockEntity("beam_receiver", { pos, state -> BeamNode(true, pos, state) })
    val TELEPAD = blockEntity("short_range_telepad", ::Telepad)
    val TURRET = blockEntity("laser_turret", ::LaserTurret)
    val PART = blockEntity("short_range_telepad_part", ::TelepadPart)
    val TELEPAD_MENU = menu<Telepad>("short_range_telepad") {
        slot(0, 152, 105)
        playerInventory(127)
    }
    val TURRET_MENU = menu<LaserTurret>("laser_turret") {
        slot(0, 82, 103)
        playerInventory(137)
    }
}
