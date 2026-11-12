package host.bisquit.space.core

import host.bisquit.space.devtour.DevTourFeature
import host.bisquit.space.fixture.FixtureFeature
import host.bisquit.space.tool.ToolFeature
import host.bisquit.space.weather.WeatherFeature
import host.bisquit.space.race.RaceFeature
import host.bisquit.space.display.DisplayFeature
import host.bisquit.space.admin.AdminFeature
import host.bisquit.space.suit.SuitFeature
import host.bisquit.space.gadget.GadgetFeature
import host.bisquit.space.miner.MinerFeature
import host.bisquit.space.utility.UtilityFeature
import host.bisquit.space.beam.BeamFeature
import host.bisquit.space.crafting.CraftingFeature
import host.bisquit.space.power.PowerFeature
import host.bisquit.space.gsmachine.GsMachineFeature
import host.bisquit.space.refining.RefiningFeature
import host.bisquit.space.logistics.LogisticsFeature
import host.bisquit.space.dungeon.DungeonFeature
import host.bisquit.space.progress.ProgressFeature
import host.bisquit.space.sky.SkyFeature
import host.bisquit.space.vehicle.VehicleFeature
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
        SkyFeature, VehicleFeature, DungeonFeature, ProgressFeature,
        CraftingFeature, PowerFeature, GsMachineFeature, RefiningFeature, LogisticsFeature,
        GadgetFeature, MinerFeature, UtilityFeature, BeamFeature,
        RaceFeature, DisplayFeature, AdminFeature, SuitFeature,
        FixtureFeature, ToolFeature, WeatherFeature, DevTourFeature,
    )
}
