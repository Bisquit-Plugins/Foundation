package host.bisquit.foundation.tool.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.tool.Footprint
import host.bisquit.foundation.tool.SensorGlassesItem
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.SectionPos
import net.minecraft.world.entity.EquipmentSlot
import net.neoforged.neoforge.client.event.RenderLevelStageEvent
import kotlin.math.cos
import kotlin.math.sin

internal fun renderFootprints(event: RenderLevelStageEvent) {
    if (event.stage != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return
    val minecraft = Minecraft.getInstance()
    val level = minecraft.level ?: return
    val prints = ToolClient.prints.values.flatten().filter {
        !it.expired(level.gameTime) && level.hasChunk(SectionPos.blockToSectionCoord(it.ground.x), SectionPos.blockToSectionCoord(it.ground.z))
    }
    if (prints.isEmpty()) return
    val pose = event.poseStack
    val camera = event.camera.position
    val buffers = minecraft.renderBuffers().bufferSource()
    val type = RenderType.entityTranslucent(Foundation.id("textures/misc/footprint.png"))
    val buffer = buffers.getBuffer(type)
    val partial = event.partialTick.getGameTimeDeltaPartialTick(false)
    for (print in prints) {
        val fade = (1f - (level.gameTime - print.created + partial) / Footprint.MAX_AGE).coerceIn(0f, 1f)
        pose.pushPose()
        pose.translate(print.position.x - camera.x, print.position.y - camera.y, print.position.z - camera.z)
        val light = if (minecraft.player?.getItemBySlot(EquipmentSlot.HEAD)?.item is SensorGlassesItem) 15728880
        else LevelRenderer.getLightColor(level, print.ground.above())
        listOf(45 to (1f to 1f), 135 to (1f to 0f), 225 to (0f to 0f), 315 to (0f to 1f)).forEach { (angle, uv) ->
            val radians = Math.toRadians((angle - print.rotation).toDouble())
            buffer.addVertex(pose.last(), (sin(radians) * 0.5).toFloat(), 0f, (cos(radians) * 0.5).toFloat())
                .setColor(fade, fade, fade, fade).setUv(uv.first,
                    uv.second).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0f, 1f, 0f)
        }
        pose.popPose()
    }
    buffers.endBatch(type)
}
