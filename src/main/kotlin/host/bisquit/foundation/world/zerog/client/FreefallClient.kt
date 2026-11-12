package host.bisquit.foundation.world.zerog.client

import host.bisquit.foundation.world.physics.LIVING_GRAVITY
import host.bisquit.foundation.world.physics.GravityArmor
import host.bisquit.foundation.world.physics.livingGravityMultiplier
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.zerog.Body
import host.bisquit.foundation.world.zerog.Controls
import host.bisquit.foundation.world.zerog.Freefall
import host.bisquit.foundation.world.zerog.SpinSync
import host.bisquit.foundation.world.zerog.SpinView
import host.bisquit.foundation.world.zerog.loadedBlock
import host.bisquit.foundation.world.zerog.reachesSurface
import host.bisquit.foundation.world.zerog.standsOn
import host.bisquit.foundation.world.zerog.weightless
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.MoverType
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
        controls = Controls(input.forwardImpulse, input.jumping, input.shiftKeyDown)
        val level = player.level()
        val standing = standsOn(player.boundingBox, level::loadedBlock) { pos, found ->
            found.getShape(level, pos).max(Direction.Axis.Y)
        }
        if (standing) {
            player.setOnGround(true)
            val floor = BlockPos.containing(player.x, player.boundingBox.minY - 0.01, player.z)
            val top = floor.y + level.loadedBlock(floor).getShape(level, floor).max(Direction.Axis.Y)
            if (player.boundingBox.minY > top || !level.noCollision(player, player.boundingBox)) player.setPos(player.x, top, player.z)
        }
        state.before(player.deltaMovement, player.onGround(), standing)
        if (state.landingTicks > 0) {
            input.forwardImpulse *= 0.5f
            input.leftImpulse *= 0.5f
        }
        if (player.abilities.flying) return
        input.jumping = false
        input.shiftKeyDown = state.crouches(controls.sneak)
    }

    fun onTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? LocalPlayer ?: return
        val state = freefall ?: return
        val environment = player.level().weightless ?: return
        val spin = SpinSync.client?.takeIf { StationOrbit.forDimension(player.level().dimension()) != null }
        val free = state.freefall(controls) { reachesSurface(player.boundingBox, player.yRot, spin?.box, player.level()::loadedBlock) }
        val (push, collided) = if (free && spin != null) spinWith(player, spin) else Vec3.ZERO to !free
        val pull = if (spin != null && collided && !player.onGround()) spin.pull(player.x, player.z) else Vec3.ZERO
        val abilities = player.abilities
        val armorOverride = player.armorSlots.sumOf { stack ->
            val armor = stack.item as? GravityArmor ?: return@sumOf 0
            if (environment.gravity < 1f) armor.gravityOverrideIfLow(player) else armor.gravityOverrideIfHigh(player)
        }
        val gravity = LIVING_GRAVITY * livingGravityMultiplier(environment, armorOverride = armorOverride)
        val body = Body(player.onGround(), player.yRot, player.xRot, abilities.instabuild, abilities.flying, gravity)
        val step = state.after(player.deltaMovement, controls, body, free, push, pull)
        if (step.fly && !abilities.flying) {
            abilities.flying = true
            player.onUpdateAbilities()
        }
        player.deltaMovement = step.motion
        if (step.move != Vec3.ZERO) player.move(MoverType.SELF, step.move)
        val limbs = player.walkAnimation
        if (free) limbs.setSpeed(limbs.speed(0f) * 0.9f) else if (state.landingTicks > 0) limbs.setSpeed(0f)
    }

    /**
     * 1.12's `updatePlayerForSpin`: a weightless player on a spinning station is carried round its axis and turned with
     * it. Movement into a block is halved until it fits; the first such hit kicks the player back and lets the station's
     * gravity take hold. Returns that kick and whether it happened.
     */
    private fun spinWith(player: LocalPlayer, spin: SpinView): Pair<Vec3, Boolean> {
        if (spin.omega == 0.0) return Vec3.ZERO to false
        val level = player.level()
        var offset = spin.carry(player.x, player.z)
        var push = Vec3.ZERO
        var collided = false
        if (level.noCollision(player, player.boundingBox)) {
            while (!level.noCollision(player, player.boundingBox.expandTowards(offset))) {
                if (!collided) push = offset.reverse()
                collided = true
                offset = Vec3(halve(offset.x), 0.0, halve(offset.z))
            }
            player.setPos(player.position().add(offset))
        }
        player.yRot += spin.degrees.toFloat()
        player.yBodyRot += spin.degrees.toFloat()
        return push to collided
    }

    private fun halve(distance: Double) = (distance / 2).takeIf { it >= 0.01 || it <= -0.01 } ?: 0.0

    private fun active(player: LocalPlayer) = player.level().weightless != null && !player.isPassenger && !player.isSpectator
}
