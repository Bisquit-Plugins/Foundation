package host.bisquit.foundation.devtour

import com.mojang.brigadier.arguments.StringArgumentType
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
import net.minecraft.commands.Commands
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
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

    fun run(player: ServerPlayer, line: String) {
        val args = line.split(' ').filter(String::isNotEmpty)
        when (args[0]) {
            "gear" -> {
                val gear = PlayerGear.inventory(player)
                for ((slot, item) in args.drop(1).map { it.split('=') }) {
                    gear[GearSlot.valueOf(slot.uppercase())] =
                        if (item == "empty") ItemStack.EMPTY else ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)))
                }
            }
            "storm" -> {
                val level = player.serverLevel()
                WeatherState.of(level)[WeatherKind.valueOf(args[1].uppercase())] =
                    if (args[2] == "on") StormState(active = true, remaining = 100000, intensity = 1f, targetIntensity = 1f) else StormState(untilNext = 100000)
                WeatherFeature.sync(level)
            }
            "tame" -> {
                val type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(args[1]))
                player.serverLevel().getEntitiesOfClass(TamableAnimal::class.java, player.boundingBox.inflate(16.0)) { it.type == type }
                    .minByOrNull { it.distanceToSqr(player) }?.tame(player) ?: Foundation.LOGGER.warn("tour: no {} to tame", args[1])
            }
            "schematics" -> SchematicPages.enabled.forEach { UnlockedSchematics.unlock(player, it) }
            "station" -> {
                val orbit = StationOrbit.valueOf(args[1].uppercase())
                val level = checkNotNull(player.server.getLevel(orbit.dimension))
                val station = ServerStations.book(player.server).open(orbit, player.gameProfile)
                StationPlatform.place(level, station.center, orbit)
                player.teleportTo(level, station.center.x + .5, station.center.y + 30.0, station.center.z + .5, 0f, 0f)
            }
            else -> error("unknown tour server command ${args[0]}")
        }
    }

    fun register(event: RegisterCommandsEvent) {
        event.dispatcher.register(Commands.literal("tour").requires { it.hasPermission(2) }
            .then(Commands.argument("line", StringArgumentType.greedyString()).executes {
                run(it.source.playerOrException, StringArgumentType.getString(it, "line"))
                1
            }))
    }
}
