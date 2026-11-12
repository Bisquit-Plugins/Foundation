package host.bisquit.foundation.suit.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.gsmachine.SuitModule
import host.bisquit.foundation.suit.enabled
import host.bisquit.foundation.suit.energy
import host.bisquit.foundation.suit.modules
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

/** Sensor glasses illuminate visible mobs using their original full-bright overlay texture. */
private class SensorLayer<T : LivingEntity, M : EntityModel<T>>(parent: RenderLayerParent<T, M>) : RenderLayer<T, M>(parent) {
    override fun render(pose: PoseStack, buffers: MultiBufferSource, light: Int, entity: T,
        limbSwing: Float, limbAmount: Float, partialTick: Float, age: Float, yaw: Float, pitch: Float) {
        val player = Minecraft.getInstance().player ?: return
        if (entity is Player || entity.isInvisible) return
        val helmet = player.getItemBySlot(EquipmentSlot.HEAD)
        if (!enabled(helmet) || energy(helmet) < gj(2) || SuitModule.SENSOR !in modules(helmet)) return
        pose.pushPose()
        pose.translate(0f, 0.045f, 0f)
        pose.scale(1.07f, 1.035f, 1.07f)
        parentModel.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(Foundation.id("textures/block/sensor_mobs.png"))), 15728880,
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
