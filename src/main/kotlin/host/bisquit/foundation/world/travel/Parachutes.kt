package host.bisquit.foundation.world.travel

import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.tick.PlayerTickEvent

/**
 * Parachute: opened by an arrival that uses one, it holds the fall at half a block a tick, halves sideways speed
 * and spares the player fall damage until they touch the ground. It waits while the player floats through a cutscene.
 * The deployed state is synced to every client in sight.
 */
object Parachutes {
    fun deployed(player: Player) = player.getData(Travel.parachute)

    internal fun tick(event: PlayerTickEvent.Pre) {
        val player = event.entity
        if (!deployed(player) || player.isNoGravity) return
        if (player.level().isClientSide && !player.isLocalPlayer) return
        if (!player.abilities.flying && !player.isInWater) player.deltaMovement = Vec3(player.deltaMovement.x * 0.5, -0.5, player.deltaMovement.z * 0.5)
        player.resetFallDistance()
        if (!player.level().isClientSide && (player.onGround() || player.isPassenger)) player.setData(Travel.parachute, false)
    }
}
