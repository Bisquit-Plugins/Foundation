package host.bisquit.space.world.station

import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.GameProfileArgument
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.event.RegisterCommandsEvent

/**
 * 1.12's station commands. Any player may run `/ssinvite <player> | +all | -all` and `/ssuninvite <player>` for the
 * stations they own; `/ssnewowner <station> <player>` needs permission level 2.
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
                Commands.argument("player", StringArgumentType.word())
                    .suggests { context, builder -> SharedSuggestionProvider.suggest(invitedNames(context), builder) }
                    .executes(::uninvite),
            ),
        )
        event.dispatcher.register(
            Commands.literal("ssnewowner").requires { it.hasPermission(2) }.then(
                Commands.argument("station", IntegerArgumentType.integer(1))
                    .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(::changeOwner)),
            ),
        )
    }

    private fun invite(context: CommandContext<CommandSourceStack>): Int {
        val owner = context.source.playerOrException
        val book = ServerStations.book(context.source.server)
        val guests = GameProfileArgument.getGameProfiles(context, "player")
        if (book.ownedBy(owner.uuid).isEmpty()) return notFound(context)
        for (guest in guests) {
            book.invite(owner.uuid, guest)
            context.source.server.playerList.getPlayer(guest.id)
                ?.sendSystemMessage(Component.translatable("gui.bisquitspace.station.added", owner.gameProfile.name))
            context.source.sendSuccess({ Component.translatable("gui.bisquitspace.station.add_success", guest.name) }, false)
        }
        return guests.size
    }

    private fun openToAll(context: CommandContext<CommandSourceStack>, open: Boolean): Int {
        val owner = context.source.playerOrException
        if (!ServerStations.book(context.source.server).setOpenToAll(owner.uuid, open)) return notFound(context)
        context.source.sendSuccess({ Component.translatable("gui.bisquitspace.station.allow_all_$open") }, false)
        return 1
    }

    private fun uninvite(context: CommandContext<CommandSourceStack>): Int {
        val owner = context.source.playerOrException
        val book = ServerStations.book(context.source.server)
        val name = StringArgumentType.getString(context, "player")
        if (book.ownedBy(owner.uuid).isEmpty()) return notFound(context)
        if (!book.uninvite(owner.uuid, name)) {
            context.source.sendFailure(Component.translatable("commands.bisquitspace.ssuninvite.no_player", "\"$name\""))
            return 0
        }
        context.source.sendSuccess({ Component.translatable("gui.bisquitspace.station.remove_success", name) }, false)
        return 1
    }

    private fun changeOwner(context: CommandContext<CommandSourceStack>): Int {
        val id = IntegerArgumentType.getInteger(context, "station")
        val owner = GameProfileArgument.getGameProfiles(context, "player").singleOrNull()
        val previous = owner?.let { ServerStations.book(context.source.server).changeOwner(id, it) }
        if (owner == null || previous == null) {
            context.source.sendFailure(Component.translatable("commands.bisquitspace.ssnewowner.wrong_usage", "/ssnewowner <station> <player>"))
            return 0
        }
        context.source.sendSuccess({ Component.translatable("gui.bisquitspace.station.change_success", previous.ownerName, owner.name) }, true)
        return 1
    }

    private fun notFound(context: CommandContext<CommandSourceStack>): Int {
        context.source.sendFailure(Component.translatable("commands.bisquitspace.ssinvite.not_found"))
        return 0
    }

    private fun invitedNames(context: CommandContext<CommandSourceStack>): List<String> {
        val player = context.source.player ?: return listOf()
        return ServerStations.book(context.source.server).ownedBy(player.uuid).flatMap { it.invited.values }.distinct()
    }
}
