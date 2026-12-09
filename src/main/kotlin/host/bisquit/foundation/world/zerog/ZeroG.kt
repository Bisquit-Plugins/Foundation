package host.bisquit.foundation.world.zerog

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.zerog.client.ZeroGClient
import host.bisquit.foundation.world.zerog.test.ZeroGGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerEvent

/** Weightlessness in zero-gravity dimensions: players drift in [Freefall] and other things float ([drift]). */
object ZeroG : Feature {
    override fun register(modBus: IEventBus) {
        NeoForge.EVENT_BUS.addListener(::afterEntityTick)
        NeoForge.EVENT_BUS.addListener(::breakSpeed)
        if (FMLEnvironment.getDist().isClient) ZeroGClient.register(modBus)
    }

    /** Off the ground in zero gravity, slow digging is sped back up to the speed it has on the ground. */
    private fun breakSpeed(event: PlayerEvent.BreakSpeed) {
        val player = event.entity
        if (!AdminConfig.hardMode.get() && !player.onGround() && player.weightless != null && event.originalSpeed < 5f) event.newSpeed = event.originalSpeed * 5f
    }

    override val gameTests = listOf(ZeroGGameTests::class.java)
}
