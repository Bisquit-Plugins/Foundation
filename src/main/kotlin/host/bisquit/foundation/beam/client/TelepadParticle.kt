package host.bisquit.foundation.beam.client

import host.bisquit.foundation.beam.Telepad
import host.bisquit.foundation.beam.TelepadStatus
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.PortalParticle
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.core.BlockPos
import net.minecraft.data.AtlasIds
import net.minecraft.resources.Identifier
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3

/** Portal particles take their changing color from the telepad's sending or receiving status. */
internal class TelepadParticle(level: ClientLevel, position: Vec3, motion: Vec3, sprite: TextureAtlasSprite, private val pad: Telepad,
    private val sending: Boolean) : PortalParticle(level, position.x, position.y, position.z, motion.x, motion.y, motion.z, sprite) {
    init { hasPhysics = false }

    override fun tick() {
        val f = random.nextFloat() * 0.6f + 0.4f
        val progress = minOf(1f, pad.teleportTime.toFloat() / Telepad.DELAY)
        when {
            sending && pad.targetStatus != TelepadStatus.VALID.ordinal || !sending && !pad.addressValid -> setColor(f, f * 0.3f, f * 0.3f)
            !pad.hasTeleportEnergy -> setColor(f, f * 0.6f, f * 0.3f)
            else -> setColor(f * 0.3f, f * (0.3f + progress * 0.7f), f * (1f - progress * 0.7f))
        }
        super.tick()
    }

    companion object {
        fun spawn(level: Level, pos: BlockPos, random: RandomSource) {
            if (level !is ClientLevel) return
            val pad = level.getBlockEntity(pos) as? Telepad ?: return
            val client = Minecraft.getInstance()
            val particles = client.atlasManager.getAtlasOrThrow(AtlasIds.PARTICLES)
            fun particle(x: Double, y: Double, z: Double, velocity: Double, sending: Boolean) {
                val sprite = particles.getSprite(Identifier.withDefaultNamespace("generic_${random.nextInt(8)}"))
                client.particleEngine.add(TelepadParticle(level, Vec3(pos.x + x, pos.y + y, pos.z + z), Vec3(0.0, velocity, 0.0), sprite, pad, sending))
            }
            repeat(6) {
                repeat(4) { particle(0.2 + random.nextDouble() * 0.6, 0.1, 0.2 + random.nextDouble() * 0.6, 1.4, false) }
                particle(random.nextDouble() * 0.2, 2.9, random.nextDouble(), -2.95, true)
                particle(0.8 + random.nextDouble() * 0.2, 2.9, random.nextDouble(), -2.95, true)
                particle(random.nextDouble(), 2.9, 0.2 + random.nextDouble() * 0.2, -2.95, true)
                particle(random.nextDouble(), 2.9, 0.8 + random.nextDouble() * 0.2, -2.95, true)
            }
        }
    }
}
