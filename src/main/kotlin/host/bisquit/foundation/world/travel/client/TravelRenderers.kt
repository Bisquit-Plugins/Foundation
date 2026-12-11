package host.bisquit.foundation.world.travel.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.QuadInstance
import com.mojang.math.Axis
import host.bisquit.foundation.vehicle.client.VehicleObjModels
import host.bisquit.foundation.world.travel.ArrivalVehicle
import host.bisquit.foundation.world.travel.EntryPod
import host.bisquit.foundation.world.travel.Lander
import host.bisquit.foundation.world.travel.LandingBalloons
import host.bisquit.foundation.world.travel.Parachest
import host.bisquit.foundation.world.travel.ParachestBlock
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.Sheets
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.BlockModelRenderState
import net.minecraft.client.renderer.block.BlockModelResolver
import net.minecraft.client.renderer.block.dispatch.BlockStateModel
import net.minecraft.client.renderer.block.model.BlockDisplayContext
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.item.DyeColor
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Submits one of the standalone OBJ models of [TravelModels], every vertex colored by [shade]. Drawn from its quads
 * so the shade reaches models that carry no tint index.
 */
private fun submitObj(key: StandaloneModelKey<BlockStateModel>, pose: PoseStack, collector: SubmitNodeCollector, renderType: RenderType, light: Int,
    shade: Float = 1f) {
    val parts = TravelModels.parts(Minecraft.getInstance().modelManager, key)
    val instance = QuadInstance().apply {
        setColor(-1)
        scaleBrightness(shade)
        setLightCoords(light)
        setOverlayCoords(OverlayTexture.NO_OVERLAY)
    }
    collector.submitCustomGeometry(pose, renderType) { matrix, buffer ->
        for (part in parts) for (side in sides) for (quad in part.getQuads(side)) buffer.putBakedQuad(matrix, quad, instance)
    }
}

private val sides = Direction.entries + null

/** What every arrival vehicle needs to be drawn: its turn, its pitch and how far through a hit's sway it is. */
internal open class VehicleRenderState : EntityRenderState() {
    var yRot = 0f
    var xRot = 0f
    var hitTime = 0f
}

private fun VehicleRenderState.extract(vehicle: ArrivalVehicle, partialTick: Float) {
    yRot = vehicle.getYRot(partialTick)
    xRot = vehicle.getXRot(partialTick)
    hitTime = vehicle.hitTime - partialTick
}

/** 1.12's sway of a vehicle that was just hit. */
private fun rock(state: VehicleRenderState, pose: PoseStack) {
    val time = state.hitTime
    if (time > 0) pose.rotateDegrees(Axis.XP, sin(time) * time * 0.8f)
}

internal abstract class VehicleRenderer<T : ArrivalVehicle, S : VehicleRenderState>(context: EntityRendererProvider.Context) :
    EntityRenderer<T, S>(context) {
    override fun extractRenderState(entity: T, state: S, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.extract(entity, partialTicks)
    }

    override fun getBoundingBoxForCulling(entity: T, partialTicks: Float): AABB = super.getBoundingBoxForCulling(entity, partialTicks).inflate(2.0)
}

internal class LanderRenderState : VehicleRenderState() {
    var model = "lander_t1"
    var burning = false
}

/** The lander of the rocket's tier, made by tools/landers, tilted by its pitch; its engines glow while they fire. */
internal class LanderRenderer(context: EntityRendererProvider.Context) : VehicleRenderer<Lander, LanderRenderState>(context) {
    override fun createRenderState() = LanderRenderState()

    override fun extractRenderState(entity: Lander, state: LanderRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.model = entity.model
        state.burning = entity.burning
    }

    override fun getShadowRadius(state: LanderRenderState) = state.boundingBoxWidth * 0.6f

    override fun submit(state: LanderRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0.0, PIVOT, 0.0)
        pose.rotateDegrees(Axis.YP, 180f - state.yRot)
        pose.rotateDegrees(Axis.ZP, -state.xRot)
        rock(state, pose)
        pose.translate(0.0, -PIVOT, 0.0)
        val model = state.model
        val groups = VehicleObjModels.groups(model)
        fun draw(group: String, light: Int, translucent: Boolean = false) {
            if (group in groups) VehicleObjModels.draw(model, group, pose, collector, light, translucent)
        }
        draw("body", state.lightCoords)
        draw("lights", LightCoordsUtil.FULL_BRIGHT)
        if (state.burning) draw("burn", LightCoordsUtil.FULL_BRIGHT)
        draw("glass", state.lightCoords, translucent = true)
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private companion object {
        const val PIVOT = 1.5
    }
}

internal class BalloonsRenderState : VehicleRenderState() {
    var high = false
}

/** `RenderLandingBalloons`: the tumbling balloon cluster, with a parachute above it high in the sky. */
internal class BalloonsRenderer(context: EntityRendererProvider.Context) : VehicleRenderer<LandingBalloons, BalloonsRenderState>(context) {
    private val canopy = context.bakeLayer(TravelModels.BALLOON_CANOPY)

    init {
        shadowRadius = 1.2f
    }

    override fun createRenderState() = BalloonsRenderState()

    override fun extractRenderState(entity: LandingBalloons, state: BalloonsRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.high = entity.y >= 500
    }

    override fun submit(state: BalloonsRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0.0, 0.8, 0.0)
        pose.rotateDegrees(Axis.YP, state.yRot)
        pose.rotateDegrees(Axis.XP, 180f)
        pose.rotateDegrees(Axis.ZP, state.xRot)
        rock(state, pose)
        pose.scale(-0.5f, -0.5f, 0.5f)
        submitObj(TravelModels.BALLOON, pose, collector, Sheets.cutoutBlockItemSheet(), state.lightCoords)
        pose.popPose()
        if (state.high) {
            pose.pushPose()
            pose.translate(-1.25, -0.93, -0.3)
            pose.scale(2.5f, 3f, 2.5f)
            collector.submitModelPart(canopy, pose, RenderTypes.entityCutout(TravelModels.GRAY_CHUTE), state.lightCoords, OverlayTexture.NO_OVERLAY,
                null)
            pose.popPose()
        }
        super.submit(state, pose, collector, camera)
    }
}

internal class EntryPodRenderState : VehicleRenderState() {
    var venus = false
    var flame = false
    var flameShade = 0f
    var parachute = false
    var age = 0f
    var tickCount = 0
}

/** `RenderEntryPod` and `RenderEntryPodVenus`: the pod, and for Venus its entry flame high up and parachute near the ground. */
internal class EntryPodRenderer(context: EntityRendererProvider.Context) : VehicleRenderer<EntryPod, EntryPodRenderState>(context) {
    private val canopy = context.bakeLayer(TravelModels.BALLOON_CANOPY)

    override fun createRenderState() = EntryPodRenderState()

    override fun extractRenderState(entity: EntryPod, state: EntryPodRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.venus = entity.venus
        state.flame = entity.venus && entity.y > 382
        state.flameShade = if (entity.y >= 790) 1f else max(min(1.0, -(entity.y - entity.yo + 0.6)), 0.0).toFloat()
        val ground = entity.groundY
        state.parachute = entity.venus && ground != null && entity.y - ground > 5 && entity.y <= 242
        state.age = entity.tickCount + partialTicks
        state.tickCount = entity.tickCount
    }

    override fun submit(state: EntryPodRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, 180f - state.yRot)
        pose.rotateDegrees(Axis.ZP, 180f - state.xRot)
        pose.rotateDegrees(Axis.YP, -state.yRot)
        rock(state, pose)
        pose.scale(-0.65f, -0.6f, 0.65f)
        submitObj(if (state.venus) TravelModels.VENUS_POD else TravelModels.POD, pose, collector, Sheets.cutoutBlockItemSheet(), state.lightCoords)
        if (state.flame) flame(state, pose, collector)
        if (state.parachute) {
            pose.pushPose()
            pose.translate(-1.4, 1.5, -0.3)
            pose.scale(2.5f, 3f, 2.5f)
            collector.submitModelPart(canopy, pose, RenderTypes.entityCutout(TravelModels.GRAY_CHUTE), state.lightCoords, OverlayTexture.NO_OVERLAY,
                null)
            pose.popPose()
        }
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    /** Two pulsing, turning shells of glowing plasma, fading as the pod slows. */
    private fun flame(state: EntryPodRenderState, pose: PoseStack, collector: SubmitNodeCollector) {
        val renderType = RenderTypes.eyes(TextureAtlas.LOCATION_BLOCKS)
        val pulse = sin(state.tickCount.toFloat()) / 20f + 0.5f
        pose.pushPose()
        pose.scale(1f, 1f + pulse, 1f)
        pose.rotateDegrees(Axis.YP, state.age * 20f)
        submitObj(TravelModels.POD_FLAME, pose, collector, renderType, LightCoordsUtil.FULL_BRIGHT, state.flameShade)
        pose.popPose()
        pose.pushPose()
        pose.scale(1f, 1f + pulse / 6f, 1f)
        pose.rotateDegrees(Axis.YP, state.age * 5f)
        submitObj(TravelModels.POD_FLAME, pose, collector, renderType, LightCoordsUtil.FULL_BRIGHT, state.flameShade)
        pose.popPose()
    }
}

internal class ParachestRenderState : EntityRenderState() {
    var color = DyeColor.WHITE
    val chest = BlockModelRenderState()
}

/** `RenderParaChest`: the parachest under an open canopy of its color. */
internal class ParachestRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Parachest, ParachestRenderState>(context) {
    private val canopy = context.bakeLayer(TravelModels.PARACHEST_CANOPY)
    private val blockModels: BlockModelResolver = context.blockModelResolver

    init {
        shadowRadius = 1f
    }

    override fun createRenderState() = ParachestRenderState()

    override fun extractRenderState(entity: Parachest, state: ParachestRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.color = entity.color
        val block = BuiltInRegistries.BLOCK.getValue(ParachestBlock.ID).defaultBlockState().setValue(ParachestBlock.COLOR, entity.color)
        blockModels.update(state.chest, block, DISPLAY)
    }

    override fun submit(state: ParachestRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(-0.5, 0.0, 0.0)
        collector.submitModelPart(canopy, pose, RenderTypes.entityCutout(TravelModels.chuteTexture(state.color)), state.lightCoords,
            OverlayTexture.NO_OVERLAY, null)
        pose.translate(1 / 16.0, -2 / 16.0, -7 / 16.0)
        state.chest.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor)
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private companion object {
        val DISPLAY: BlockDisplayContext = BlockDisplayContext.create()
    }
}
