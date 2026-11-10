package host.bisquit.space.mob

import host.bisquit.space.core.Feature
import host.bisquit.space.content.Modules
import host.bisquit.space.mob.client.MobClient
import host.bisquit.space.mob.test.MobGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment

/** Mobs, bosses and their renderers. */
object MobFeature : Feature {
    override val gameTests = listOf(MobGameTests::class.java)

    override fun register(modBus: IEventBus) {
        MobEntities.register.register(modBus)
        MobLoot.register.register(modBus)
        MobLoot.entries.register(modBus)
        if (MobEggs !in Modules.all) MobEggs.register(modBus)
        modBus.addListener(MobEntities::attributes)
        modBus.addListener(MobEntities::spawnPlacements)
        modBus.addListener(MobData::gather)
        if (FMLEnvironment.dist.isClient) MobClient.register(modBus)
    }
}
