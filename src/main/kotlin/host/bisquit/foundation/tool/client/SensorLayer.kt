package host.bisquit.foundation.tool.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.tool.SensorGlassesItem
import net.minecraft.client.Minecraft
import net.minecraft.client.model.EntityModel
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.client.event.EntityRenderersEvent

private val SENSOR_TYPE = RenderType.entityTranslucent(Foundation.id("textures/block/sensor_mobs.png"))

private class SensorLayer<T : LivingEntity, M : EntityModel<T>>(parent: RenderLayerParent<T, M>) : RenderLayer<T, M>(parent) {
    override fun render(pose: PoseStack, buffers: MultiBufferSource, light: Int, entity: T,
        limbSwing: Float, limbAmount: Float, partialTick: Float, age: Float, yaw: Float, pitch: Float) {
        val player = Minecraft.getInstance().player ?: return
        if (entity is Player || entity.isInvisible || player.getItemBySlot(EquipmentSlot.HEAD).item !is SensorGlassesItem) return
        pose.pushPose()
        pose.translate(0f, 0.045f, 0f)
        pose.scale(1.07f, 1.035f, 1.07f)
        parentModel.renderToBuffer(pose, buffers.getBuffer(SENSOR_TYPE), 15728880,
            OverlayTexture.NO_OVERLAY, -1)
        pose.popPose()
    }
}

internal fun sensorLayers(event: EntityRenderersEvent.AddLayers) {
    for (type in event.entityTypes) {
        val renderer = event.getRenderer<Entity, EntityRenderer<Entity>>(type)
        if (renderer is LivingEntityRenderer<*, *>) addSensorLayer(renderer)
    }
}

private fun <T : LivingEntity, M : EntityModel<T>> addSensorLayer(renderer: LivingEntityRenderer<T, M>) {
    renderer.addLayer(SensorLayer(renderer))
}
