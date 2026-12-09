package host.bisquit.foundation.world.zerog.client

import host.bisquit.foundation.mixin.ClientInputFreefallMixin
import host.bisquit.foundation.world.physics.LIVING_GRAVITY
import host.bisquit.foundation.world.physics.gravityArmorOverride
import host.bisquit.foundation.world.physics.livingGravityMultiplier
import host.bisquit.foundation.world.zerog.Body
import host.bisquit.foundation.world.zerog.Controls
import host.bisquit.foundation.world.zerog.Freefall
import host.bisquit.foundation.world.zerog.loadedBlock
import host.bisquit.foundation.world.zerog.floorUnder
import host.bisquit.foundation.world.zerog.reachesSurface
import host.bisquit.foundation.world.zerog.weightless
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.Direction
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.player.Input
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent

/**
 * Runs [Freefall] for the local player, inside vanilla's client-side movement as 1.12 did: the controls are read and
 * taken over when the game reads its input, and the motion corrected once the player has moved. The server receives
 * ordinary position updates, and finds nothing to reject: every move goes through vanilla collision, no axis exceeds
 * 1.2 blocks a tick, and the server's own gravity for a weightless player is zero, so it never counts them as floating.
 */
internal object FreefallClient {
    private var freefall: Freefall? = null
    private var controls = Controls()

    fun onInput(event: MovementInputUpdateEvent) {
        val player = event.entity as? LocalPlayer ?: return
        if (!active(player)) {
            freefall = null
            return
        }
        val state = freefall ?: Freefall().also { freefall = it }
        val input = event.input
        val keys = input.keyPresses
        controls = Controls((if (keys.forward) 1f else 0f) - (if (keys.backward) 1f else 0f), keys.jump, keys.shift)
        val level = player.level()
        val floor = floorUnder(player.boundingBox, level::loadedBlock) { pos, found -> found.getShape(level, pos).max(Direction.Axis.Y) }
        val standing = floor != null
        if (floor != null) {
            player.setOnGround(true)
            if (player.boundingBox.minY > floor || !level.noCollision(player, player.boundingBox)) player.setPos(player.x, floor, player.z)
        }
        state.before(player.deltaMovement, player.onGround(), standing)
        if (state.landingTicks > 0) (input as ClientInputFreefallMixin).`foundation$setMoveVector`(input.moveVector.scale(0.5f))
        if (player.abilities.flying) return
        input.keyPresses = Input(keys.forward, keys.backward, keys.left, keys.right, false, controls.sneak && !state.inFreefall, keys.sprint)
    }

    fun onTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? LocalPlayer ?: return
        val state = freefall ?: return
        val environment = player.weightless ?: return
        val free = state.freefall(controls) { reachesSurface(player.boundingBox, player.yRot, player.level()::loadedBlock) }
        val abilities = player.abilities
        val gravity = LIVING_GRAVITY * livingGravityMultiplier(environment, armorOverride = gravityArmorOverride(player, environment))
        val body = Body(player.onGround(), player.yRot, player.xRot, abilities.instabuild, abilities.flying, gravity)
        val step = state.after(player.deltaMovement, controls, body, free)
        if (step.fly && !abilities.flying) {
            abilities.flying = true
            player.onUpdateAbilities()
        }
        player.deltaMovement = step.motion
        if (step.move != Vec3.ZERO) player.move(MoverType.SELF, step.move)
        val limbs = player.walkAnimation
        if (free) limbs.setSpeed(limbs.speed(0f) * 0.9f) else if (state.landingTicks > 0) limbs.setSpeed(0f)
    }

    private fun active(player: LocalPlayer) = player.weightless != null && !player.isPassenger && !player.isSpectator
}
