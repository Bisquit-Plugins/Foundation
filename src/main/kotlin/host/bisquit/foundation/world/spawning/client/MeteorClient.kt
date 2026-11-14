package host.bisquit.foundation.world.spawning.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.world.spawning.Meteor
import host.bisquit.foundation.world.spawning.Spawning
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent

object MeteorClient {
    private val layer = ModelLayerLocation(Foundation.id("meteor"), "main")

    fun register(bus: IEventBus) {
        bus.addListener(::layers)
        bus.addListener(::renderers)
    }

    private fun renderers(event: EntityRenderersEvent.RegisterRenderers) {
        event.registerEntityRenderer(Spawning.METEOR.get(), ::MeteorRenderer)
    }

    private fun layers(event: EntityRenderersEvent.RegisterLayerDefinitions) {
        event.registerLayerDefinition(layer) {
            val mesh = MeshDefinition()
            val cubes = CubeListBuilder.create().texOffs(0, 0).mirror()
                .addBox(0f, -7f, -13f, 2f, 4f, 4f)
                .addBox(-10f, -10f, -10f, 20f, 20f, 20f)
                .addBox(-5f, -8f, -12f, 5f, 9f, 1f)
                .addBox(0f, -6f, 11f, 4f, 13f, 1f)
                .addBox(-9f, 10f, -9f, 18f, 1f, 18f)
                .addBox(11f, 3f, -8f, 1f, 5f, 5f)
                .addBox(-7f, -8f, 10f, 7f, 12f, 2f)
                .addBox(-9f, -9f, 10f, 18f, 18f, 1f)
                .addBox(-11f, -9f, -9f, 1f, 18f, 18f)
                .addBox(10f, -9f, -9f, 1f, 18f, 18f)
                .addBox(-9f, -9f, -11f, 18f, 18f, 1f)
                .addBox(-9f, -9f, -11f, 18f, 18f, 1f)
                .addBox(-9f, -11f, -9f, 18f, 1f, 18f)
            mesh.root.addOrReplaceChild("meteor", cubes, PartPose.ZERO)
            LayerDefinition.create(mesh, 128, 64)
        }
    }

    private class MeteorRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Meteor>(context) {
        private val model = context.bakeLayer(layer)

        private companion object {
            val TEXTURE = Foundation.id("textures/model/meteor.png")
            val RENDER_TYPE: RenderType = RenderType.entityCutout(TEXTURE)
        }

        init {
            shadowRadius = 1f
        }

        override fun getTextureLocation(entity: Meteor) = TEXTURE

        override fun render(entity: Meteor, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
            pose.pushPose()
            pose.mulPose(Axis.YP.rotationDegrees(yaw))
            pose.mulPose(Axis.XP.rotationDegrees(yaw))
            val scale = entity.meteorSize * 0.8f
            pose.scale(scale, scale, scale)
            model.render(pose, buffers.getBuffer(RENDER_TYPE), light, OverlayTexture.NO_OVERLAY)
            pose.popPose()
            super.render(entity, yaw, partialTick, pose, buffers, light)
        }
    }
}
