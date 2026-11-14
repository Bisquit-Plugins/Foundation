package host.bisquit.foundation.world.zerog

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.zerog.client.ZeroGClient
import host.bisquit.foundation.world.zerog.test.ZeroGGameTests
import net.minecraft.server.level.ServerLevel
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent

/**
 * Weightlessness in zero-gravity dimensions: players drift in [Freefall], other things float ([drift]), and space
 * stations spin up with [SpinThrusterBlock]s ([ServerSpin]) into artificial gravity toward their outer walls.
 */
object ZeroG : Feature {
    override fun register(modBus: IEventBus) {
        modBus.addListener(SpinSync::register)
        NeoForge.EVENT_BUS.addListener { event: LevelTickEvent.Pre -> (event.level as? ServerLevel)?.let(ServerSpin::tick) }
        NeoForge.EVENT_BUS.addListener { event: LevelTickEvent.Post -> (event.level as? ServerLevel)?.let(ServerSpin::refreshPending) }
        NeoForge.EVENT_BUS.addListener(::afterEntityTick)
        NeoForge.EVENT_BUS.addListener(SpinSync::onPlayerTick)
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerChangedDimensionEvent -> SpinSync.forget(event) }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerRespawnEvent -> SpinSync.forget(event) }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedOutEvent -> SpinSync.forget(event) }
        NeoForge.EVENT_BUS.addListener(::breakSpeed)
        if (FMLEnvironment.dist.isClient) ZeroGClient.register()
    }

    /** Off the ground in zero gravity, slow digging is sped back up to the speed it has on the ground. */
    private fun breakSpeed(event: PlayerEvent.BreakSpeed) {
        val player = event.entity
        if (!AdminConfig.hardMode.get() && !player.onGround() && player.level()
            .weightless != null && event.originalSpeed < 5f) event.newSpeed = event.originalSpeed * 5f
    }

    override val gameTests = listOf(ZeroGGameTests::class.java)
}
