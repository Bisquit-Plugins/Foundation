package host.bisquit.foundation.tool.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.tool.Footprint
import host.bisquit.foundation.tool.FootprintsPayload
import host.bisquit.foundation.tool.SensorGlassesItem
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent
import kotlin.math.cos
import kotlin.math.sin

/** A received print with its rotated quad corners (x, z pairs) and its light, sampled once per game tick. */
internal class ClientFootprint(val print: Footprint) {
    val corners = FloatArray(8).also { corners ->
        CORNER_ANGLES.forEachIndexed { index, angle ->
            val radians = Math.toRadians((angle - print.rotation).toDouble())
            corners[index * 2] = (sin(radians) * 0.5).toFloat()
            corners[index * 2 + 1] = (cos(radians) * 0.5).toFloat()
        }
    }
    private val lightPos = print.ground.above()
    private var lightTick = Long.MIN_VALUE
    private var light = 0

    fun light(level: ClientLevel): Int {
        if (lightTick != level.gameTime) {
            light = LightCoordsUtil.getLightCoords(level, lightPos)
            lightTick = level.gameTime
        }
        return light
    }
}

/** One chunk's prints and the box they occupy, used for frustum culling. */
internal class ChunkPrints(chunk: Long) {
    private val x = ChunkPos.getX(chunk) * 16.0
    private val z = ChunkPos.getZ(chunk) * 16.0
    val prints = ArrayList<ClientFootprint>()
    var bounds = AABB(x, 0.0, z, x, 0.0, z)
        private set

    fun apply(payload: FootprintsPayload) {
        if (payload.replace) prints.clear()
        payload.prints.mapTo(prints, ::ClientFootprint)
        if (payload.removed.isNotEmpty()) {
            val removed = payload.removed.toHashSet()
            prints.removeIf { it.print.ground in removed }
        }
        refit()
    }

    fun expire(time: Long) {
        if (prints.removeIf { it.print.expired(time) }) refit()
    }

    private fun refit() {
        if (prints.isEmpty()) return
        var low = Double.MAX_VALUE
        var high = -Double.MAX_VALUE
        for (print in prints) {
            low = minOf(low, print.print.position.y)
            high = maxOf(high, print.print.position.y)
        }
        bounds = AABB(x, low - 0.1, z, x + 16.0, high + 0.1, z + 16.0)
    }
}

private val CORNER_ANGLES = intArrayOf(45, 135, 225, 315)
private val CORNER_U = floatArrayOf(1f, 1f, 0f, 0f)
private val CORNER_V = floatArrayOf(1f, 0f, 0f, 1f)
private val FOOTPRINT_TEXTURE = Foundation.id("textures/misc/footprint.png")
private val FOOTPRINT_TYPE = RenderTypes.entityTranslucent(FOOTPRINT_TEXTURE)

internal fun renderFootprints(event: SubmitCustomGeometryEvent) {
    if (ToolClient.prints.isEmpty()) return
    val minecraft = Minecraft.getInstance()
    val level = minecraft.level ?: return
    val state = event.levelRenderState
    val frustum = state.cameraRenderState.cullFrustum
    val camera = state.cameraRenderState.pos
    val time = level.gameTime
    val partial = state.worldPartialTicks
    val glasses = minecraft.player?.getItemBySlot(EquipmentSlot.HEAD)?.item is SensorGlassesItem
    val visible = ToolClient.prints.filter { (key, chunk) ->
        chunk.prints.isNotEmpty() && frustum.isVisible(chunk.bounds) && level.hasChunk(ChunkPos.getX(key), ChunkPos.getZ(key))
    }.values
    if (visible.isEmpty()) return
    event.submitNodeCollector.submitCustomGeometry(event.poseStack, FOOTPRINT_TYPE) { pose, buffer ->
        for (chunk in visible) for (client in chunk.prints) {
            val print = client.print
            if (print.expired(time)) continue
            val light = if (glasses) LightCoordsUtil.FULL_BRIGHT else client.light(level)
            val fade = (1f - (time - print.created + partial) / Footprint.MAX_AGE).coerceIn(0f, 1f)
            val x = (print.position.x - camera.x).toFloat()
            val y = (print.position.y - camera.y).toFloat()
            val z = (print.position.z - camera.z).toFloat()
            for (corner in 0 until 4) {
                buffer.addVertex(pose, x + client.corners[corner * 2], y, z + client.corners[corner * 2 + 1])
                    .setColor(fade, fade, fade, fade).setUv(CORNER_U[corner], CORNER_V[corner])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0f, 1f, 0f)
            }
        }
    }
}
