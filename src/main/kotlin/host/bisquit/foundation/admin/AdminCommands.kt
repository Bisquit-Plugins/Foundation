package host.bisquit.foundation.admin

import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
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
import host.bisquit.foundation.world.travel.RocketCargo
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.ResourceLocationArgument
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.portal.DimensionTransition
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import java.util.Locale
import java.util.UUID

internal object AdminCommands {
    private val confirmation = mutableMapOf<UUID, Long>()
    private val unavailable = DynamicCommandExceptionType { Component.translatable("commands.foundation.destination_unavailable", it.toString()) }
    private val noStation = DynamicCommandExceptionType { Component.translatable("commands.foundation.no_station", it) }
    private val unknownPlayer = DynamicCommandExceptionType { Component.translatable("argument.player.unknown", it.toString()) }
    private val invalidCount = DynamicCommandExceptionType { Component.translatable("commands.foundation.invalid_miner_count", it.toString()) }

    fun register(event: RegisterCommandsEvent) {
        val dispatcher = event.dispatcher
        dispatcher.register(literal("dimensiontp").requires { it.hasPermission(2) }
            .then(argument("body", ResourceLocationArgument.id())
                .suggests { context, builder -> SharedSuggestionProvider.suggest(reachableBodies(context.source, ':' in builder.remaining), builder) }
                .executes { teleport(it.source, ResourceLocationArgument.getId(it, "body"), it.source.playerOrException) }
                .then(playerArgument().executes { teleport(it.source, ResourceLocationArgument.getId(it, "body"), target(it.source,
                    StringArgumentType.getString(it, "player"))) })))

        dispatcher.register(literal("gckit").requires { it.hasPermission(2) }
            .executes { kit(it.source, it.source.playerOrException) }
            .then(playerArgument().executes { kit(it.source, target(it.source, StringArgumentType.getString(it, "player"))) }))

        val inventory = literal("gcinv").requires { it.hasPermission(2) }
        for (operation in listOf("save", "restore", "drop", "clear")) {
            inventory.then(literal(operation).then(playerArgument().executes {
                inventory(it.source, operation, StringArgumentType.getString(it, "player"))
            }))
        }
        dispatcher.register(inventory)

        dispatcher.register(literal("gchouston").executes { houston(it.source, it.source.playerOrException, confirm = true) }
            .then(playerArgument().requires { it.hasPermission(2) }.executes {
                houston(it.source, target(it.source, StringArgumentType.getString(it, "player")), confirm = false)
            }))

        val miner = literal("gcastrominer").requires { it.hasPermission(2) }
        for (operation in listOf("show", "reset")) {
            miner.then(literal(operation).executes { miner(it.source, it.source.playerOrException, if (operation == "reset") 0 else null) }
                .then(playerArgument().executes { miner(it.source, target(it.source, StringArgumentType.getString(it, "player")),
                    if (operation == "reset") 0 else null) }))
        }
        miner.then(literal("set").then(argument("count", IntegerArgumentType.integer(1))
            .executes { miner(it.source, it.source.playerOrException, IntegerArgumentType.getInteger(it, "count")) }
            .then(playerArgument().executes { miner(it.source, target(it.source, StringArgumentType.getString(it, "player")),
                IntegerArgumentType.getInteger(it, "count")) })))
        miner.then(argument("operation", StringArgumentType.word())
            .executes { miner(it.source, it.source.playerOrException, legacyCount(StringArgumentType.getString(it, "operation"))) }
            .then(playerArgument().executes { miner(it.source, target(it.source, StringArgumentType.getString(it, "player")),
                legacyCount(StringArgumentType.getString(it, "operation"))) }))
        dispatcher.register(miner)
    }

    private fun playerArgument() = argument("player", StringArgumentType.word()).suggests { context, builder ->
        SharedSuggestionProvider.suggest(context.source.server.playerList.playerNamesArray, builder)
    }

    private fun target(source: CommandSourceStack, name: String): ServerPlayer =
        source.player?.takeIf { it.scoreboardName.equals(name, ignoreCase = true) }
            ?: source.server.playerList.getPlayerByName(name) ?: throw unknownPlayer.create(name)

    /** Ids of bodies with a loaded destination dimension, without the `foundation:` prefix unless [full]. */
    private fun reachableBodies(source: CommandSourceStack, full: Boolean) = source.registryAccess().celestialBodies.entrySet()
        .filter { (_, body) -> body.destination?.let { source.server.getLevel(it.dimension) } != null }
        .map { (key, _) -> key.location().let { if (!full && it.namespace == Foundation.ID) it.path else it.toString() } }

    private fun teleport(source: CommandSourceStack, id: ResourceLocation, player: ServerPlayer): Int {
        val bodies = source.registryAccess().celestialBodies
        val body = bodies.getHolder(id).orElse(null)
            ?: if (id.namespace == ResourceLocation.DEFAULT_NAMESPACE) bodies.getHolder(Foundation.id(id.path)).orElse(null) else null
        val destination = body?.value()?.destination ?: throw unavailable.create(id)
        val level = source.server.getLevel(destination.dimension) ?: throw unavailable.create(id)
        val landing = StationOrbit.forDimension(destination.dimension)?.let { ServerStations.landing(player, it) ?: throw noStation.create(it.planet.displayName) }
            ?: Arrivals.of(body.key()).landing(level, player.position(), player.random)
        Journeys.travel(player, RocketCargo(emptyList(), 0), landing)
        source.sendSuccess({ Component.translatable("commands.dimensionteleport", player.displayName, body.key().displayName) }, true)
        return 1
    }

    private fun kit(source: CommandSourceStack, player: ServerPlayer): Int {
        val kit = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("emergency_kit")))
        if (!player.addItem(kit)) player.drop(kit, false)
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
                        val stack = gear.removeItemNoUpdate(slot)
                        if (!stack.isEmpty) player.drop(stack, true, false)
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
                source.sendFailure(Component.translatable("commands.gchouston.fail"))
                return 0
            }
            val now = source.server.overworld().gameTime
            val until = confirmation.remove(player.uuid)
            if (until == null || now > until) {
                confirmation[player.uuid] = now + 250
                source.sendSuccess({ Component.translatable("commands.gchouston.confirm.1").append(" ")
                    .append(Component.translatable("commands.gchouston.confirm.2")) }, false)
                return 0
            }
        }
        confirmation.remove(player.uuid)
        val home = if (player.respawnDimension == Level.OVERWORLD) player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING)
            else DimensionTransition(source.server.overworld(), player, DimensionTransition.DO_NOTHING)
        player.stopRiding()
        player.closeContainer()
        CelestialMap.forget(player.uuid)
        player.changeDimension(home)
        source.sendSuccess({ Component.translatable("commands.gchouston.success", player.scoreboardName) }, true)
        return 1
    }

    private fun miner(source: CommandSourceStack, player: ServerPlayer, count: Int?): Int {
        if (count != null) MinerCounts.set(player, count)
        source.sendSuccess({ Component.translatable("command.gcastrominer.count", player.scoreboardName, player.getData(MinerOwners.DATA).count) }, false)
        return 1
    }

    private fun legacyCount(operation: String): Int = operation.takeIf { it.startsWith("set", ignoreCase = true) }
        ?.drop(3)?.toIntOrNull()?.takeIf { it > 0 } ?: throw invalidCount.create(operation)

    fun onLogout(event: PlayerEvent.PlayerLoggedOutEvent) {
        confirmation.remove(event.entity.uuid)
    }
}
