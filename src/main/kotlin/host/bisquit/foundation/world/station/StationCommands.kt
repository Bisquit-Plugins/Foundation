package host.bisquit.foundation.world.station

import com.mojang.brigadier.context.CommandContext
import host.bisquit.foundation.space.displayName
import host.bisquit.foundation.world.travel.Journeys
import host.bisquit.foundation.world.travel.RocketCargo
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.CommandPermissionLevels
import net.minecraft.commands.arguments.GameProfileArgument
import net.minecraft.commands.arguments.IntegerArgument
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.commands.suggestions.SuggestionContext
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.neoforged.neoforge.event.RegisterCommandsEvent
import java.util.UUID

/**
 * Any player may run `/ssinvite <player> | +all | -all` and `/ssuninvite <player>` for the
 * stations they own; `/ssnewowner <station> <player>` needs permission level 2. `/ssbuild <orbit>` builds the
 * player's station in that orbit for free while they are in creative mode, then takes them onto it.
 */
internal object StationCommands {
    fun register(event: RegisterCommandsEvent) {
        event.dispatcher.register(
            Commands.literal("ssinvite")
                .then(Commands.literal("+all").executes { openToAll(it, true) })
                .then(Commands.literal("-all").executes { openToAll(it, false) })
                .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(::invite)),
        )
        event.dispatcher.register(
            Commands.literal("ssuninvite").then(
                Commands.argument("player", StringArgument.word())
                    .suggests(SuggestionProviders.serverOnly { server, context, builder ->
                        SuggestionContext.suggest(invitedNames(server, context.source.entity()?.uuid), builder)
                    })
                    .executes(::uninvite),
            ),
        )
        event.dispatcher.register(
            Commands.literal("ssnewowner").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).then(
                Commands.argument("station", IntegerArgument.integer(1))
                    .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(::changeOwner)),
            ),
        )
        event.dispatcher.register(
            Commands.literal("ssbuild").then(
                Commands.argument("orbit", StringArgument.word())
                    .suggests(SuggestionProviders.serverOnly { _, _, builder ->
                        SuggestionContext.suggest(StationOrbit.entries.map { it.serializedName }, builder)
                    })
                    .executes(::build),
            ),
        )
    }

    private fun build(context: CommandContext<CommandSourceStack>): Int {
        val player = context.source.playerOrException
        val name = StringArgument.getString(context, "orbit")
        val orbit = StationOrbit.entries.find { it.serializedName == name }
            ?: return fail(context, Component.translatable("commands.foundation.ssbuild.unknown_orbit", name))
        if (!player.isCreative) return fail(context, Component.translatable("commands.foundation.ssbuild.not_creative"))
        val owned = ServerStations.book(context.source.server).ownedBy(player.uuid, orbit) != null
        if (!owned && !ServerStations.create(player, orbit.planet)) {
            return fail(context, Component.translatable("commands.foundation.ssbuild.refused", orbit.planet.displayName))
        }
        val landing = ServerStations.landing(player, orbit) ?: return notFound(context)
        Journeys.travel(player, RocketCargo(emptyList(), 0), landing)
        context.source.sendSuccess({ Component.translatable("commands.foundation.ssbuild.success", orbit.planet.displayName) }, false)
        return 1
    }

    private fun invite(context: CommandContext<CommandSourceStack>): Int {
        val owner = context.source.playerOrException
        val book = ServerStations.book(context.source.server)
        val guests = GameProfileArgument.getGameProfiles(context, "player")
        if (book.ownedBy(owner.uuid).isEmpty()) return notFound(context)
        for (guest in guests) {
            book.invite(owner.uuid, guest)
            context.source.server.playerList.getPlayer(guest.id)
                ?.sendSystemMessage(Component.translatable("gui.foundation.station.added", owner.gameProfile.name))
            context.source.sendSuccess({ Component.translatable("gui.foundation.station.add_success", guest.name) }, false)
        }
        return guests.size
    }

    private fun openToAll(context: CommandContext<CommandSourceStack>, open: Boolean): Int {
        val owner = context.source.playerOrException
        if (!ServerStations.book(context.source.server).setOpenToAll(owner.uuid, open)) return notFound(context)
        context.source.sendSuccess({ Component.translatable("gui.foundation.station.allow_all_$open") }, false)
        return 1
    }

    private fun uninvite(context: CommandContext<CommandSourceStack>): Int {
        val owner = context.source.playerOrException
        val book = ServerStations.book(context.source.server)
        val name = StringArgument.getString(context, "player")
        if (book.ownedBy(owner.uuid).isEmpty()) return notFound(context)
        if (!book.uninvite(owner.uuid, name)) {
            context.source.sendFailure(Component.translatable("commands.foundation.ssuninvite.no_player", "\"$name\""))
            return 0
        }
        context.source.sendSuccess({ Component.translatable("gui.foundation.station.remove_success", name) }, false)
        return 1
    }

    private fun changeOwner(context: CommandContext<CommandSourceStack>): Int {
        val id = IntegerArgument.getInteger(context, "station")
        val owner = GameProfileArgument.getGameProfiles(context, "player").singleOrNull()
        val previous = owner?.let { ServerStations.book(context.source.server).changeOwner(id, it) }
        if (owner == null || previous == null) {
            context.source.sendFailure(Component.translatable("commands.foundation.ssnewowner.wrong_usage", "/ssnewowner <station> <player>"))
            return 0
        }
        context.source.sendSuccess({ Component.translatable("gui.foundation.station.change_success", previous.ownerName, owner.name) }, true)
        return 1
    }

    private fun notFound(context: CommandContext<CommandSourceStack>) = fail(context, Component.translatable("commands.foundation.ssinvite.not_found"))

    private fun fail(context: CommandContext<CommandSourceStack>, message: Component): Int {
        context.source.sendFailure(message)
        return 0
    }

    private fun invitedNames(server: MinecraftServer, owner: UUID?): List<String> {
        if (owner == null) return listOf()
        return ServerStations.book(server).ownedBy(owner).flatMap { it.invited.values }.distinct()
    }
}
