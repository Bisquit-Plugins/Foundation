package host.bisquit.foundation.world.travel.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.vehicle.client.VehicleObjModels
import host.bisquit.foundation.world.travel.ArrivalVehicle
import host.bisquit.foundation.world.travel.EntryPod
import host.bisquit.foundation.world.travel.Lander
import host.bisquit.foundation.world.travel.LandingBalloons
import host.bisquit.foundation.world.travel.Parachest
import host.bisquit.foundation.world.travel.ParachestBlock
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.Sheets
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.client.model.data.ModelData
import java.util.EnumMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val standaloneModels = HashMap<ResourceLocation, ModelResourceLocation>()

/** Draws one of the standalone OBJ models of [TravelModels], tinted by [shade]. Render thread only. */
@Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
private fun drawObj(id: ResourceLocation, pose: PoseStack, buffer: VertexConsumer, light: Int, shade: Float = 1f) {
    val minecraft = Minecraft.getInstance()
    val model = minecraft.modelManager.getModel(standaloneModels.getOrPut(id) { ModelResourceLocation.standalone(id) })
    minecraft.blockRenderer.modelRenderer.renderModel(pose.last(), buffer, null, model, shade, shade, shade, light, OverlayTexture.NO_OVERLAY,
        ModelData.EMPTY, null)
}

/** 1.12's sway of a vehicle that was just hit. */
private fun rock(vehicle: ArrivalVehicle, partialTick: Float, pose: PoseStack) {
    val time = vehicle.hitTime - partialTick
    if (time > 0) pose.mulPose(Axis.XP.rotationDegrees(sin(time) * time * 0.8f))
}

/** The lander of the rocket's tier, made by tools/landers, tilted by its pitch; its engines glow while they fire. */
internal class LanderRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Lander>(context) {
    override fun render(lander: Lander, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        shadowRadius = lander.bbWidth * 0.6f
        pose.pushPose()
        pose.translate(0.0, PIVOT, 0.0)
        pose.mulPose(Axis.YP.rotationDegrees(180f - yaw))
        pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, lander.xRotO, lander.xRot)))
        rock(lander, partialTick, pose)
        pose.translate(0.0, -PIVOT, 0.0)
        val model = lander.model
        val groups = VehicleObjModels.groups(model)
        fun draw(group: String, light: Int, translucent: Boolean = false) {
            if (group in groups) VehicleObjModels.draw(model, group, pose, buffers, light, translucent)
        }
        draw("body", light)
        draw("lights", LightTexture.FULL_BRIGHT)
        if (lander.burning) draw("burn", LightTexture.FULL_BRIGHT)
        draw("glass", light, translucent = true)
        pose.popPose()
        super.render(lander, yaw, partialTick, pose, buffers, light)
    }

    override fun getTextureLocation(lander: Lander): ResourceLocation = Foundation.id("textures/model/${lander.model}.png")

    private companion object {
        const val PIVOT = 1.5
    }
}

/** `RenderLandingBalloons`: the tumbling balloon cluster, with a parachute above it high in the sky. */
internal class BalloonsRenderer(context: EntityRendererProvider.Context) : EntityRenderer<LandingBalloons>(context) {
    private val canopy = context.bakeLayer(TravelModels.BALLOON_CANOPY)

    init {
        shadowRadius = 1.2f
    }

    override fun render(balloons: LandingBalloons, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.translate(0.0, 0.8, 0.0)
        pose.mulPose(Axis.YP.rotationDegrees(yaw))
        pose.mulPose(Axis.XP.rotationDegrees(180f))
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, balloons.xRotO, balloons.xRot)))
        rock(balloons, partialTick, pose)
        pose.scale(-0.5f, -0.5f, 0.5f)
        drawObj(TravelModels.BALLOON, pose, buffers.getBuffer(Sheets.cutoutBlockSheet()), light)
        pose.popPose()
        if (balloons.y >= 500) {
            pose.pushPose()
            pose.translate(-1.25, -0.93, -0.3)
            pose.scale(2.5f, 3f, 2.5f)
            canopy.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TravelModels.GRAY_CHUTE)), light, OverlayTexture.NO_OVERLAY)
            pose.popPose()
        }
        super.render(balloons, yaw, partialTick, pose, buffers, light)
    }

    override fun getTextureLocation(balloons: LandingBalloons): ResourceLocation = InventoryMenu.BLOCK_ATLAS
}

/** `RenderEntryPod` and `RenderEntryPodVenus`: the pod, and for Venus its entry flame high up and parachute near the ground. */
internal class EntryPodRenderer(context: EntityRendererProvider.Context) : EntityRenderer<EntryPod>(context) {
    private val canopy = context.bakeLayer(TravelModels.BALLOON_CANOPY)

    override fun render(pod: EntryPod, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(180f - yaw))
        pose.mulPose(Axis.ZP.rotationDegrees(180f - Mth.lerp(partialTick, pod.xRotO, pod.xRot)))
        pose.mulPose(Axis.YP.rotationDegrees(-yaw))
        rock(pod, partialTick, pose)
        pose.scale(-0.65f, -0.6f, 0.65f)
        drawObj(if (pod.venus) TravelModels.VENUS_POD else TravelModels.POD, pose, buffers.getBuffer(Sheets.cutoutBlockSheet()), light)
        if (pod.venus && pod.y > 382) flame(pod, partialTick, pose, buffers)
        val ground = pod.groundY
        if (pod.venus && ground != null && pod.y - ground > 5 && pod.y <= 242) {
            pose.pushPose()
            pose.translate(-1.4, 1.5, -0.3)
            pose.scale(2.5f, 3f, 2.5f)
            canopy.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TravelModels.GRAY_CHUTE)), light, OverlayTexture.NO_OVERLAY)
            pose.popPose()
        }
        pose.popPose()
        super.render(pod, yaw, partialTick, pose, buffers, light)
    }

    /** Two pulsing, turning shells of glowing plasma, fading as the pod slows. */
    private fun flame(pod: EntryPod, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource) {
        val fall = pod.y - pod.yo
        val shade = if (pod.y >= 790) 1f else max(min(1.0, -(fall + 0.6)), 0.0).toFloat()
        val buffer = buffers.getBuffer(RenderType.eyes(InventoryMenu.BLOCK_ATLAS))
        val age = pod.tickCount + partialTick
        val pulse = sin(pod.tickCount.toFloat()) / 20f + 0.5f
        pose.pushPose()
        pose.scale(1f, 1f + pulse, 1f)
        pose.mulPose(Axis.YP.rotationDegrees(age * 20f))
        drawObj(TravelModels.POD_FLAME, pose, buffer, FULL_BRIGHT, shade)
        pose.popPose()
        pose.pushPose()
        pose.scale(1f, 1f + pulse / 6f, 1f)
        pose.mulPose(Axis.YP.rotationDegrees(age * 5f))
        drawObj(TravelModels.POD_FLAME, pose, buffer, FULL_BRIGHT, shade)
        pose.popPose()
    }

    override fun getTextureLocation(pod: EntryPod): ResourceLocation = InventoryMenu.BLOCK_ATLAS

    private companion object {
        const val FULL_BRIGHT = 0xF000F0
    }
}

/** `RenderParaChest`: the parachest under an open canopy of its color. */
internal class ParachestRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Parachest>(context) {
    private val canopy = context.bakeLayer(TravelModels.PARACHEST_CANOPY)
    private val chestStates = EnumMap<DyeColor, BlockState>(DyeColor::class.java)

    init {
        shadowRadius = 1f
    }

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(chest: Parachest, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.translate(-0.5, 0.0, 0.0)
        canopy.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TravelModels.chuteTexture(chest.color))), light, OverlayTexture.NO_OVERLAY)
        pose.translate(1 / 16.0, -2 / 16.0, -7 / 16.0)
        val block = chestStates.getOrPut(chest.color) { BuiltInRegistries.BLOCK.get(ParachestBlock.ID).defaultBlockState().setValue(ParachestBlock.COLOR, chest.color) }
        Minecraft.getInstance().blockRenderer.renderSingleBlock(block, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null)
        pose.popPose()
        super.render(chest, yaw, partialTick, pose, buffers, light)
    }

    override fun getTextureLocation(chest: Parachest) = TravelModels.chuteTexture(chest.color)
}
