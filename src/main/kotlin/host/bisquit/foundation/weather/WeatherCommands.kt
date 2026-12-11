package host.bisquit.foundation.weather

import net.minecraft.commands.CommandPermissionLevels
import net.minecraft.commands.Commands
import net.minecraft.commands.Commands.literal
import net.minecraft.network.chat.Component
import net.minecraft.util.RandomSource
import net.neoforged.neoforge.event.RegisterCommandsEvent

object WeatherCommands {
    val kinds = mapOf(
        "duststorm" to WeatherKind.DUST_STORM,
        "frozenstorm" to WeatherKind.FROZEN_STORM,
        "meteoricrain" to WeatherKind.METEORIC_RAIN,
    )

    fun register(event: RegisterCommandsEvent) {
        kinds.forEach { (name, kind) ->
            event.dispatcher.register(literal(name).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes {
                val level = it.source.level
                val profile = weatherProfile(level)
                if (profile != null && !profile.vanilla && profile.weather.any { description -> description.kind == kind }) {
                    toggle(WeatherState.of(level), kind, level.random)
                    WeatherFeature.sync(level)
                }
                it.source.sendSuccess({ Component.translatable("commands.foundation.downfall.success") }, true)
                1
            })
        }
    }

    fun toggle(data: WeatherState, kind: WeatherKind, random: RandomSource) {
        val description = when (kind) {
            WeatherKind.DUST_STORM -> WeatherTable.dust
            WeatherKind.FROZEN_STORM -> WeatherTable.frozen
            WeatherKind.METEORIC_RAIN -> WeatherTable.meteoric
            else -> return
        }
        data[kind] = toggleStorm(data.initialise(description, random))
    }
}
