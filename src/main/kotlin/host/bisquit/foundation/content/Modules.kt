package host.bisquit.foundation.content

import host.bisquit.foundation.boss.BossEggs
import host.bisquit.foundation.content.asteroids.AsteroidGameTests
import host.bisquit.foundation.content.asteroids.asteroidsModules
import host.bisquit.foundation.content.core.blocks.CoreBlockTests
import host.bisquit.foundation.content.core.blocks.coreBlockModules
import host.bisquit.foundation.content.core.items.RawOreTests
import host.bisquit.foundation.content.core.items.coreItemModules
import host.bisquit.foundation.content.gs.blocks.gsBlockModules
import host.bisquit.foundation.content.gs.exo.ExoGameTests
import host.bisquit.foundation.content.gs.exo.gsExoModules
import host.bisquit.foundation.content.gs.items.gsItemModules
import host.bisquit.foundation.content.gs.solar.SolarGameTests
import host.bisquit.foundation.content.gs.solar.gsSolarModules
import host.bisquit.foundation.content.mars.MarsGameTests
import host.bisquit.foundation.content.mars.marsModules
import host.bisquit.foundation.content.venus.VenusGameTests
import host.bisquit.foundation.content.venus.venusModules
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.creature.CreatureEggs
import host.bisquit.foundation.mob.mobModules

/** Every content module, in creative tab order. Each group list lives in a file owned by that group. */
object Modules {
    val all: List<ContentModule> =
        coreBlockModules + coreItemModules + marsModules + asteroidsModules + venusModules +
            gsBlockModules + gsItemModules + gsSolarModules + gsExoModules +
            mobModules + listOf(CreatureEggs, BossEggs)

    /** Game test classes of the content groups, registered with the features' tests. */
    val gameTests: List<Class<*>> = listOf(
        CoreBlockTests::class.java, RawOreTests::class.java, MarsGameTests::class.java, AsteroidGameTests::class.java,
        VenusGameTests::class.java, SolarGameTests::class.java, ExoGameTests::class.java,
    )
}
