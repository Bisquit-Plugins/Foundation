package host.bisquit.foundation.devtour

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.crafting.SchematicPages
import host.bisquit.foundation.crafting.UnlockedSchematics
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.weather.StormState
import host.bisquit.foundation.weather.WeatherFeature
import host.bisquit.foundation.weather.WeatherKind
import host.bisquit.foundation.weather.WeatherState
import host.bisquit.foundation.world.station.ServerStations
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.station.StationPlatform
import net.minecraft.commands.CommandPermissionLevels
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.event.RegisterCommandsEvent

/**
 * The tour commands that change server state: `gear <slot>=<item>|empty ...`, `storm <kind> on|off`, `tame <type>`,
 * `schematics` and `station overworld|mars|venus` (opens a station in that orbit and puts the player 30 blocks above it; see the client's `TourDriver`). In single player the driver calls [run] directly; on a dedicated
 * server started with `-Dfoundation.tourCommands=true` it sends them as `/tour <line>`.
 */
object TourServer {
    val commands = setOf("gear", "storm", "tame", "schematics", "station")
    private const val USAGE = "gear <slot>=<item>|empty ... | storm <kind> on|off | tame <type> | schematics | station <orbit>"

    fun run(player: ServerPlayer, line: String) {
        val args = line.split(' ').filter(String::isNotEmpty)
        fun arg(index: Int) = requireNotNull(args.getOrNull(index)) { "missing argument ${index + 1}" }
        when (val command = arg(0)) {
            "gear" -> {
                val gear = PlayerGear.inventory(player)
                for ((slot, item) in args.drop(1).map { pair -> pair.split('=').also { require(it.size == 2) { "expected <slot>=<item>: $pair" } } }) {
                    gear[GearSlot.valueOf(slot.uppercase())] =
                        if (item == "empty") ItemStack.EMPTY else ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)))
                }
            }
            "storm" -> {
                val level = player.level()
                WeatherState.of(level)[WeatherKind.valueOf(arg(1).uppercase())] =
                    if (arg(2) == "on") StormState(active = true, remaining = 100000, intensity = 1f, targetIntensity = 1f) else StormState(untilNext = 100000)
                WeatherFeature.sync(level)
            }
            "tame" -> {
                val type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(arg(1)))
                player.level().getEntitiesOfClass(TamableAnimal::class.java, player.boundingBox.inflate(16.0)) { it.type == type }
                    .minByOrNull { it.distanceToSqr(player) }?.tame(player) ?: Foundation.LOGGER.warn("tour: no {} to tame", arg(1))
            }
            "schematics" -> SchematicPages.enabled.forEach { UnlockedSchematics.unlock(player, it) }
            "station" -> {
                val orbit = StationOrbit.valueOf(arg(1).uppercase())
                val server = player.level().server
                val level = checkNotNull(server.getLevel(orbit.dimension))
                val station = ServerStations.book(server).open(orbit, player.nameAndId())
                StationPlatform.place(level, station.center, orbit)
                player.teleportTo(level, station.center.x + .5, station.center.y + 30.0, station.center.z + .5, emptySet(), 0f, 0f, true)
            }
            else -> throw IllegalArgumentException("unknown tour server command $command")
        }
    }

    fun register(event: RegisterCommandsEvent) {
        event.dispatcher.register(Commands.literal("tour").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
            .then(Commands.argument("line", StringArgument.greedyString()).executes {
                val player = it.source.playerOrException
                try {
                    run(player, StringArgument.getString(it, "line"))
                    1
                } catch (e: RuntimeException) {
                    it.source.sendFailure(Component.literal("${e.message}. Usage: /tour $USAGE"))
                    0
                }
            }))
    }
}
