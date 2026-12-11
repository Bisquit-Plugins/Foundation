package host.bisquit.foundation.world.spawning.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.world.spawning.Meteor
import host.bisquit.foundation.world.spawning.Spawning
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent

object MeteorClient {
    private val layer = ModelLayerLocation(Foundation.id("meteor"), "main")

    fun register(bus: IEventBus) {
        bus.addListener(::layers)
        ClientRegistration.renderers(bus, ::renderers)
    }

    private fun renderers(event: ClientRegistration.Renderers) {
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

    private class MeteorState : EntityRenderState() {
        var yRot = 0f
        var size = 1
    }

    private class MeteorRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Meteor, MeteorState>(context) {
        private val model = context.bakeLayer(layer)

        private companion object {
            val RENDER_TYPE: RenderType = RenderTypes.entityCutout(Foundation.id("textures/model/meteor.png"))
        }

        init {
            shadowRadius = 1f
        }

        override fun createRenderState() = MeteorState()

        override fun extractRenderState(entity: Meteor, state: MeteorState, partialTick: Float) {
            super.extractRenderState(entity, state, partialTick)
            state.yRot = entity.getYRot(partialTick)
            state.size = entity.meteorSize
        }

        override fun submit(state: MeteorState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
            pose.pushPose()
            pose.rotateDegrees(Axis.YP, state.yRot)
            pose.rotateDegrees(Axis.XP, state.yRot)
            val scale = state.size * 0.8f
            pose.scale(scale, scale, scale)
            collector.submitModelPart(model, pose, RENDER_TYPE, state.lightCoords, OverlayTexture.NO_OVERLAY, null)
            pose.popPose()
            super.submit(state, pose, collector, camera)
        }
    }
}
