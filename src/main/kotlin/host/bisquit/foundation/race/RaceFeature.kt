package host.bisquit.foundation.race

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.race.client.RaceClient
import host.bisquit.foundation.race.test.RaceGameTests
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent

object RaceFeature : Feature {
    override fun register(modBus: IEventBus) {
        modBus.addListener(RaceNetwork::register)
        NeoForge.EVENT_BUS.addListener(SpaceRaces::login)
        NeoForge.EVENT_BUS.addListener(SpaceRaces::changedDimension)
        NeoForge.EVENT_BUS.addListener(SpaceRaces::respawned)
        NeoForge.EVENT_BUS.addListener(SpaceRaces::tick)
        NeoForge.EVENT_BUS.addListener(::commands)
        if (FMLEnvironment.getDist().isClient) RaceClient.register()
    }

    private fun commands(event: RegisterCommandsEvent) {
        val command = event.dispatcher.register(Commands.literal("joinspacerace").requires { it.hasPermission(0) }.executes { context ->
            val player = context.source.playerOrException
            if (SpaceRaces.data(player.serverLevel()).invitation(player.uuid) == null) {
                context.source.sendFailure(Component.translatable("race.chat.no_invite"))
                0
            } else {
                SpaceRaces.sync(player)
                SpaceRaces.status(player, RaceStatusPayload.JOIN)
                1
            }
        })
        event.dispatcher.register(Commands.literal("joinrace").executes(command.command).redirect(command))
    }

    override val gameTests = listOf(RaceGameTests::class.java)
}
