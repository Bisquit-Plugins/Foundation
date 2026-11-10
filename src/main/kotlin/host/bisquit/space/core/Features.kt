package host.bisquit.space.core

import host.bisquit.space.energy.EnergyFeature
import host.bisquit.space.machine.MachineFeature
import host.bisquit.space.oxygen.OxygenFeature
import host.bisquit.space.player.PlayerFeature
import host.bisquit.space.rocket.RocketFeature
import host.bisquit.space.space.SpaceFeature
import host.bisquit.space.world.WorldFeature

object Features {
    val all: List<Feature> = listOf(SpaceFeature, EnergyFeature, OxygenFeature, PlayerFeature, MachineFeature, RocketFeature, WorldFeature)
}
