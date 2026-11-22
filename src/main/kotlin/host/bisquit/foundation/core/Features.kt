package host.bisquit.foundation.core

import host.bisquit.foundation.admin.AdminFeature
import host.bisquit.foundation.beam.BeamFeature
import host.bisquit.foundation.boss.BossFeature
import host.bisquit.foundation.crafting.CraftingFeature
import host.bisquit.foundation.cutscene.CutsceneFeature
import host.bisquit.foundation.creature.CreatureFeature
import host.bisquit.foundation.devtour.DevTourFeature
import host.bisquit.foundation.display.DisplayFeature
import host.bisquit.foundation.dungeon.DungeonFeature
import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.fixture.FixtureFeature
import host.bisquit.foundation.fluid.FluidFeature
import host.bisquit.foundation.gadget.GadgetFeature
import host.bisquit.foundation.gsmachine.GsMachineFeature
import host.bisquit.foundation.logistics.LogisticsFeature
import host.bisquit.foundation.machine.MachineFeature
import host.bisquit.foundation.map.MapFeature
import host.bisquit.foundation.miner.MinerFeature
import host.bisquit.foundation.mob.MobFeature
import host.bisquit.foundation.oxygen.OxygenFeature
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.power.PowerFeature
import host.bisquit.foundation.progress.ProgressFeature
import host.bisquit.foundation.race.RaceFeature
import host.bisquit.foundation.recipe.RecipeFeature
import host.bisquit.foundation.refining.RefiningFeature
import host.bisquit.foundation.rocket.RocketFeature
import host.bisquit.foundation.sky.SkyFeature
import host.bisquit.foundation.space.SpaceFeature
import host.bisquit.foundation.suit.SuitFeature
import host.bisquit.foundation.survival.SurvivalFeature
import host.bisquit.foundation.tool.ToolFeature
import host.bisquit.foundation.utility.UtilityFeature
import host.bisquit.foundation.vehicle.VehicleFeature
import host.bisquit.foundation.weather.WeatherFeature
import host.bisquit.foundation.world.WorldFeature

object Features {
    val all: List<Feature> = listOf(
        SpaceFeature, EnergyFeature, FluidFeature, OxygenFeature, PlayerFeature, SurvivalFeature, MachineFeature, MobFeature, BossFeature, CreatureFeature,
        RocketFeature, WorldFeature, RecipeFeature, MapFeature,
        SkyFeature, VehicleFeature, DungeonFeature, ProgressFeature,
        CraftingFeature, PowerFeature, GsMachineFeature, RefiningFeature, LogisticsFeature,
        GadgetFeature, MinerFeature, UtilityFeature, BeamFeature,
        RaceFeature, DisplayFeature, AdminFeature, SuitFeature,
        FixtureFeature, ToolFeature, WeatherFeature, DevTourFeature, CutsceneFeature,
    )
}
