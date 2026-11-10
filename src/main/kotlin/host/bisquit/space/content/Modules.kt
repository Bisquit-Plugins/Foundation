package host.bisquit.space.content

import host.bisquit.space.boss.BossEggs
import host.bisquit.space.content.asteroids.asteroidsModules
import host.bisquit.space.content.core.blocks.coreBlockModules
import host.bisquit.space.content.core.items.coreItemModules
import host.bisquit.space.content.gs.blocks.gsBlockModules
import host.bisquit.space.content.gs.exo.gsExoModules
import host.bisquit.space.content.gs.items.gsItemModules
import host.bisquit.space.content.gs.solar.gsSolarModules
import host.bisquit.space.content.mars.marsModules
import host.bisquit.space.content.venus.venusModules
import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.mob.mobModules
import host.bisquit.space.creature.CreatureEggs

/** Every content module, in creative tab order. Each group list lives in a file owned by that group. */
object Modules {
    val all: List<ContentModule> =
        coreBlockModules + coreItemModules + marsModules + asteroidsModules + venusModules +
            gsBlockModules + gsItemModules + gsSolarModules + gsExoModules +
            mobModules + listOf(CreatureEggs, BossEggs)
}
