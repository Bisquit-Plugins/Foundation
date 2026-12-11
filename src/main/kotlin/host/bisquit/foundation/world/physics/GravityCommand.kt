package host.bisquit.foundation.world.physics

import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.CommandPermissionLevels
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.event.RegisterCommandsEvent

/** `/gravity earth` gives the player Overworld gravity on every body; `/gravity default` gives them the body's own back. */
internal object GravityCommand {
    fun register(event: RegisterCommandsEvent) {
        event.dispatcher.register(
            Commands.literal("gravity").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("earth").executes { set(it, true) })
                .then(Commands.literal("default").executes { set(it, false) }),
        )
    }

    private fun set(context: CommandContext<CommandSourceStack>, earth: Boolean): Int {
        val player = context.source.playerOrException
        player.setData(Physics.earthGravity, earth)
        applyGravity(player, player.gravityEnvironment)
        context.source.sendSuccess({ Component.translatable("commands.foundation.gravity.${if (earth) "earth" else "default"}") }, false)
        return 1
    }
}
