package host.bisquit.foundation.mob

import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.mob.client.MobClient
import host.bisquit.foundation.mob.test.MobGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment

object MobFeature : Feature {
    override val gameTests = listOf(MobGameTests::class.java)

    override fun register(modBus: IEventBus) {
        MobEntities.register.register(modBus)
        MobLoot.register.register(modBus)
        MobLoot.entries.register(modBus)
        if (MobEggs !in Modules.all) MobEggs.register(modBus)
        modBus.addListener(MobEntities::attributes)
        modBus.addListener(MobEntities::spawnPlacements)
        MobData.registerTags()
        if (FMLEnvironment.getDist().isClient) MobClient.register(modBus)
    }
}
