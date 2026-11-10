package host.bisquit.space.core

import host.bisquit.space.boss.BossFeature
import host.bisquit.space.creature.CreatureFeature
import host.bisquit.space.energy.EnergyFeature
import host.bisquit.space.fluid.FluidFeature
import host.bisquit.space.machine.MachineFeature
import host.bisquit.space.map.MapFeature
import host.bisquit.space.mob.MobFeature
import host.bisquit.space.oxygen.OxygenFeature
import host.bisquit.space.player.PlayerFeature
import host.bisquit.space.recipe.RecipeFeature
import host.bisquit.space.rocket.RocketFeature
import host.bisquit.space.space.SpaceFeature
import host.bisquit.space.survival.SurvivalFeature
import host.bisquit.space.world.WorldFeature

object Features {
    val all: List<Feature> = listOf(
        SpaceFeature, EnergyFeature, FluidFeature, OxygenFeature, PlayerFeature, SurvivalFeature, MachineFeature, MobFeature, BossFeature, CreatureFeature,
        RocketFeature, WorldFeature, RecipeFeature, MapFeature,
    )
}
