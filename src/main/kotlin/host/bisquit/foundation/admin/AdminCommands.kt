package host.bisquit.foundation.admin

import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.map.CelestialMap
import host.bisquit.foundation.miner.MinerOwners
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.space.displayName
import host.bisquit.foundation.world.station.ServerStations
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.travel.Arrivals
import host.bisquit.foundation.world.travel.Journeys
import host.bisquit.foundation.world.travel.Lander
import host.bisquit.foundation.world.travel.RocketCargo
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.CommandPermissionLevels
import net.minecraft.commands.arguments.IdentifierArgument
import net.minecraft.commands.arguments.IntegerArgument
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.commands.suggestions.SuggestionContext
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.portal.TeleportTransition
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import java.util.Locale
import java.util.UUID

internal object AdminCommands {
    private const val LANDER = "lander_enabled"
    private val confirmation = mutableMapOf<UUID, Long>()
    private val unavailable = DynamicCommandExceptionType { Component.translatable("commands.foundation.destination_unavailable", it.toString()) }
    private val noStation = DynamicCommandExceptionType { Component.translatable("commands.foundation.no_station", it) }
    private val unknownPlayer = DynamicCommandExceptionType { Component.translatable("argument.player.unknown", it.toString()) }
    private val invalidCount = DynamicCommandExceptionType { Component.translatable("commands.foundation.invalid_miner_count", it.toString()) }

    fun register(event: RegisterCommandsEvent) {
        val dispatcher = event.dispatcher
        dispatcher.register(literal("dimensiontp").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
            .then(argument("body", IdentifierArgument.id())
                .suggests(SuggestionProviders.serverOnly { server, _, builder -> SuggestionContext.suggest(reachableBodies(server, ':' in builder.remaining), builder) })
                .executes { teleport(it, it.source.playerOrException) }
                .then(landerOption({ context, tier -> teleport(context, context.source.playerOrException, lander = true, tier) }) { tier ->
                    playerArgument().executes { teleport(it, named(it), lander = true, tier) }
                })
                .then(playerArgument().executes { teleport(it, named(it)) }
                    .then(landerOption({ context, tier -> teleport(context, named(context), lander = true, tier) })))))

        dispatcher.register(literal("emergencykit").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
            .executes { kit(it.source, it.source.playerOrException) }
            .then(playerArgument().executes { kit(it.source, target(it.source, StringArgument.getString(it, "player"))) }))

        val inventory = literal("gcinv").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
        for (operation in listOf("save", "restore", "drop", "clear")) {
            inventory.then(literal(operation).then(playerArgument().executes {
                inventory(it.source, operation, StringArgument.getString(it, "player"))
            }))
        }
        dispatcher.register(inventory)

        dispatcher.register(literal("houston").executes { houston(it.source, it.source.playerOrException, confirm = true) }
            .then(playerArgument().requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes {
                houston(it.source, target(it.source, StringArgument.getString(it, "player")), confirm = false)
            }))

        val miner = literal("astrominer").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
        for (operation in listOf("show", "reset")) {
            miner.then(literal(operation).executes { miner(it.source, it.source.playerOrException, if (operation == "reset") 0 else null) }
                .then(playerArgument().executes { miner(it.source, target(it.source, StringArgument.getString(it, "player")),
                    if (operation == "reset") 0 else null) }))
        }
        miner.then(literal("set").then(argument("count", IntegerArgument.integer(1))
            .executes { miner(it.source, it.source.playerOrException, IntegerArgument.getInteger(it, "count")) }
            .then(playerArgument().executes { miner(it.source, target(it.source, StringArgument.getString(it, "player")),
                IntegerArgument.getInteger(it, "count")) })))
        miner.then(argument("operation", StringArgument.word())
            .executes { miner(it.source, it.source.playerOrException, legacyCount(StringArgument.getString(it, "operation"))) }
            .then(playerArgument().executes { miner(it.source, target(it.source, StringArgument.getString(it, "player")),
                legacyCount(StringArgument.getString(it, "operation"))) }))
        dispatcher.register(miner)
    }

    /**
     * `lander_enabled`, optionally followed by the lander to come down in, `t1` to `t6`, running [run] with that tier
     * or null; [next] adds the arguments that may follow either form.
     */
    private fun landerOption(run: (CommandContext<CommandSourceStack>, Int?) -> Int,
                             next: ((Int?) -> ArgumentBuilder<CommandSourceStack, *>)? = null): LiteralArgumentBuilder<CommandSourceStack> {
        val option = literal(LANDER).executes { run(it, null) }
        next?.let { option.then(it(null)) }
        for (tier in 1..Lander.TIERS) {
            val choice = literal("t$tier").executes { run(it, tier) }
            next?.let { choice.then(it(tier)) }
            option.then(choice)
        }
        return option
    }

    private fun named(context: CommandContext<CommandSourceStack>) = target(context.source, StringArgument.getString(context, "player"))

    private fun playerArgument() = argument("player", StringArgument.word()).suggests(players)

    private val players = SuggestionProviders.serverOnly { server, _, builder -> SuggestionContext.suggest(server.playerList.playerNamesArray, builder) }

    private fun target(source: CommandSourceStack, name: String): ServerPlayer =
        source.player?.takeIf { it.scoreboardName.equals(name, ignoreCase = true) }
            ?: source.server.playerList.getPlayerByName(name) ?: throw unknownPlayer.create(name)

    /** Ids of bodies with a loaded destination dimension, without the `foundation:` prefix unless [full]. */
    private fun reachableBodies(server: MinecraftServer, full: Boolean) = server.registryAccess().celestialBodies.entrySet()
        .filter { (_, body) -> body.destination?.let { server.getLevel(it.dimension) } != null }
        .map { (key, _) -> key.identifier().let { if (!full && it.namespace == Foundation.ID) it.path else it.toString() } }

    /**
     * Sends [player] to the body of the command's `body` argument: onto a station in its orbit, else straight onto its
     * surface or, with [lander], down from the sky in the vehicle the body receives rockets in, as after a flight; a
     * lander is the one of [tier], or of tier 1.
     */
    private fun teleport(context: CommandContext<CommandSourceStack>, player: ServerPlayer, lander: Boolean = false, tier: Int? = null): Int {
        val source = context.source
        val id = IdentifierArgument.getId(context, "body")
        val bodies = source.server.registryAccess().celestialBodies
        val body = bodies.get(id).orElse(null)
            ?: if (id.namespace == Identifier.DEFAULT_NAMESPACE) bodies.get(Foundation.id(id.path)).orElse(null) else null
        val destination = body?.value()?.destination ?: throw unavailable.create(id)
        val level = source.server.getLevel(destination.dimension) ?: throw unavailable.create(id)
        val landing = StationOrbit.forDimension(destination.dimension)?.let { ServerStations.landing(player, it) ?: throw noStation.create(it.planet.displayName) }
            ?: Arrivals.of(body.key()).let { if (lander) it.landing(level, player.position(), player.random) else it.surface(level, player.position()) }
        Journeys.travel(player, RocketCargo(emptyList(), 0, tier ?: 1), landing)
        source.sendSuccess({ Component.translatable("commands.dimensionteleport", player.displayName, body.key().displayName) }, true)
        return 1
    }

    private fun kit(source: CommandSourceStack, player: ServerPlayer): Int {
        val kit = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("emergency_kit")))
        if (!player.addItem(kit)) player.createItemStackToDrop(kit, false, false)?.let { player.level().addFreshEntity(it) }
        source.sendSuccess({ Component.translatable("commands.emergencykit", player.scoreboardName) }, true)
        return 1
    }

    private fun inventory(source: CommandSourceStack, operation: String, name: String): Int {
        val saves = GearSaves.of(source.server)
        if (operation == "restore") {
            val player = runCatching { target(source, name) }.getOrNull()
            if (player != null) {
                if (!saves.restore(player)) {
                    source.sendFailure(Component.translatable("commands.foundation.gear_not_saved", player.scoreboardName))
                    return 0
                }
            } else if (name.lowercase(Locale.ROOT) in saves.inventories) {
                if (saves.held.remove(name.lowercase(Locale.ROOT))) saves.setDirty()
            }
            else throw unknownPlayer.create(name)
        } else {
            val player = target(source, name)
            val gear = player.getData(PlayerFeature.gear)
            when (operation) {
                "save" -> saves.save(player)
                "drop" -> {
                    for (slot in 0 until gear.containerSize) {
                        val drop = player.createItemStackToDrop(gear.removeItemNoUpdate(slot), true, false) ?: continue
                        player.captureDrops()?.add(drop) ?: player.level().addFreshEntity(drop)
                    }
                    gear.setChanged()
                }
                "clear" -> gear.clearContent()
            }
        }
        source.sendSuccess({ Component.translatable("commands.foundation.gear_$operation", name) }, true)
        return 1
    }

    private fun houston(source: CommandSourceStack, player: ServerPlayer, confirm: Boolean): Int {
        if (confirm) {
            if (!player.isCreative && (AdminConfig.challengeMode.get() || player.level().dimension() == Level.OVERWORLD || player.level()
                .celestialBody == null)) {
                source.sendFailure(Component.translatable("commands.houston.fail"))
                return 0
            }
            val now = source.server.overworld().gameTime
            val until = confirmation.remove(player.uuid)
            if (until == null || now > until) {
                confirmation[player.uuid] = now + 250
                source.sendSuccess({ Component.translatable("commands.houston.confirm.1").append(" ")
                    .append(Component.translatable("commands.houston.confirm.2")) }, false)
                return 0
            }
        }
        confirmation.remove(player.uuid)
        val home = if (ServerPlayer.RespawnConfig.getDimensionOrDefault(player.respawnConfig) == Level.OVERWORLD)
            player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING)
        else TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING)
        player.stopRiding()
        player.closeContainer()
        CelestialMap.forget(player.uuid)
        player.teleport(home)
        source.sendSuccess({ Component.translatable("commands.houston.success", player.scoreboardName) }, true)
        return 1
    }

    private fun miner(source: CommandSourceStack, player: ServerPlayer, count: Int?): Int {
        if (count != null) MinerCounts.set(player, count)
        source.sendSuccess({ Component.translatable("command.astrominer.count", player.scoreboardName, player.getData(MinerOwners.DATA).count) }, false)
        return 1
    }

    private fun legacyCount(operation: String): Int = operation.takeIf { it.startsWith("set", ignoreCase = true) }
        ?.drop(3)?.toIntOrNull()?.takeIf { it > 0 } ?: throw invalidCount.create(operation)

    fun onLogout(event: PlayerEvent.PlayerLoggedOutEvent) {
        confirmation.remove(event.entity.uuid)
    }
}
