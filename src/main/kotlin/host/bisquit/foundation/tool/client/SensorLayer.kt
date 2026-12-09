package host.bisquit.foundation.tool.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.tool.SensorGlassesItem
import net.minecraft.client.Minecraft
import net.minecraft.client.model.EntityModel
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.neoforged.neoforge.client.event.EntityRenderersEvent

private val SENSOR_TYPE = RenderTypes.entityTranslucent(Foundation.id("textures/block/sensor_mobs.png"))

private class SensorLayer<S : LivingEntityRenderState, M : EntityModel<in S>>(parent: RenderLayerParent<S, M>) : RenderLayer<S, M>(parent) {
    override fun submit(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: S, yRot: Float, xRot: Float) {
        val player = Minecraft.getInstance().player ?: return
        if (state.entityType == EntityTypes.PLAYER || state.isInvisible || player.getItemBySlot(EquipmentSlot.HEAD).item !is SensorGlassesItem) return
        pose.pushPose()
        pose.translate(0f, 0.045f, 0f)
        pose.scale(1.07f, 1.035f, 1.07f)
        collector.order(1).submitModel(parentModel, state, pose, SENSOR_TYPE, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1,
            null, state.outlineColor)
        pose.popPose()
    }
}

internal fun sensorLayers(event: EntityRenderersEvent.AddLayers) {
    for (type in event.entityTypes) {
        val renderer = event.getRenderer<Entity, EntityRenderer<Entity, *>>(type)
        if (renderer is LivingEntityRenderer<*, *, *>) addSensorLayer(renderer)
    }
}

private fun <T : LivingEntity, S : LivingEntityRenderState, M : EntityModel<in S>> addSensorLayer(renderer: LivingEntityRenderer<T, S, M>) {
    renderer.addLayer(SensorLayer(renderer))
}
