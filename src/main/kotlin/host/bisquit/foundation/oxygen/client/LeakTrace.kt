package host.bisquit.foundation.oxygen.client

import host.bisquit.foundation.oxygen.LeakTracePayload
import host.bisquit.foundation.oxygen.OxygenNetwork
import host.bisquit.foundation.tool.SensorGlassesItem
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.PortalParticle
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.common.NeoForge

object LeakTrace {
    /** The latest trace and its dimension, kept until the server replaces it, as the server only sends changes. */
    private var trace: LeakTracePayload? = null
    private var dimension: ResourceKey<Level>? = null

    fun register() {
        OxygenNetwork.receiveTrace = { payload ->
            dimension = Minecraft.getInstance().level?.dimension()
            trace = payload
        }
        NeoForge.EVENT_BUS.addListener(::tick)
        NeoForge.EVENT_BUS.addListener { _: ClientPlayerNetworkEvent.LoggingOut -> trace = null }
    }

    private fun tick(event: ClientTickEvent.Post) {
        val minecraft = Minecraft.getInstance()
        val level = minecraft.level
        val player = minecraft.player
        val payload = trace ?: return
        if (level == null || level.dimension() != dimension || player == null || minecraft.isPaused ||
            player.getItemBySlot(EquipmentSlot.HEAD).item !is SensorGlassesItem ||
            payload.sealer.distToCenterSqr(player.position()) >= OxygenNetwork.TRACE_RANGE * OxygenNetwork.TRACE_RANGE) return
        val route = payload.route.drop(1)
        for (i in route.indices.reversed()) {
            if (i == 1) continue
            val current = route[i].center
            val target = if (i > 1) route[i - 2 - if (i > 2 && level.random.nextInt(3) == 0) 1 else 0].center else current.add(0.0, -2.0, 0.0)
            val jitter = Vec3(level.random.nextDouble() / 2 - 0.25, level.random.nextDouble() / 2 - 0.25, level.random.nextDouble() / 2 - 0.25)
            minecraft.particleEngine.add(LeakOxygenParticle(level, current.add(jitter), target.subtract(current)))
        }
    }
}

/** Oxygen follows the legacy portal trajectory and pale-blue color without a registered particle type. */
private class LeakOxygenParticle(level: ClientLevel, private val start: Vec3, private val motion: Vec3) :
    PortalParticle(level, start.x, start.y, start.z, motion.x, motion.y, motion.z) {
    init {
        val atlas = Minecraft.getInstance().textureManager.getTexture(TextureAtlas.LOCATION_PARTICLES) as TextureAtlas
        setSprite(atlas.getSprite(ResourceLocation.withDefaultNamespace("generic_${random.nextInt(8)}")))
        setColor(0.7f, 0.7f, 1f)
        quadSize = 0.1f
        lifetime = 40 + random.nextInt(10)
        hasPhysics = false
    }

    override fun tick() {
        xo = x
        yo = y
        zo = z
        val progress = age.toDouble() / lifetime
        val distance = 1 - (-progress + progress * progress * 2)
        setPos(start.x + motion.x * distance, start.y + motion.y * distance + 1 - progress, start.z + motion.z * distance)
        if (age++ >= lifetime) remove()
    }
}
