package host.bisquit.foundation.display.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.display.DisplayBlockEntity
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.core.Direction
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/** Only the top left tile of a screen draws; [screen] is null for the others. */
internal class DisplayRenderState : BlockEntityRenderState() {
    var screen: DisplayBlockEntity? = null
    var ticks = 0f
    var portrait: EntityRenderState? = null
}

internal class DisplayRenderer : BlockEntityRenderer<DisplayBlockEntity, DisplayRenderState> {
    override fun getViewDistance() = DisplayBlockEntity.VIEW_DISTANCE
    override fun createRenderState() = DisplayRenderState()

    override fun extractRenderState(entity: DisplayBlockEntity, state: DisplayRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(entity, state, partialTicks, cameraPosition, breakProgress)
        state.screen = entity.takeIf { it.isCorner }
        state.ticks = (entity.level?.gameTime ?: 0).toFloat() + partialTicks
        state.portrait = if (entity.isCorner && entity.channel == 4) TelemetryPreview.extract(entity, partialTicks) else null
    }

    override fun submit(state: DisplayRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        val entity = state.screen ?: return
        pose.pushPose()
        pose.translate(0.5, 0.5, 0.5)
        when (entity.facing) {
            Direction.NORTH -> pose.rotateDegrees(Axis.YP, 180f)
            Direction.EAST -> pose.rotateDegrees(Axis.YP, 90f)
            Direction.WEST -> pose.rotateDegrees(Axis.YP, 270f)
            Direction.UP -> pose.rotateDegrees(Axis.XP, -90f)
            Direction.DOWN -> pose.rotateDegrees(Axis.XP, 90f)
            Direction.SOUTH -> Unit
        }
        pose.translate(0.5f - entity.width, 0.5f, 0.46f)
        pose.scale(1f, -1f, 1f)
        val canvas = ScreenCanvas(pose, collector, camera, entity.width.toFloat(), entity.height.toFloat())
        canvas.fill(0xFF000000.toInt())
        SCREEN_CONTENTS[entity.channel].draw(canvas, entity, state)
        canvas.finish()
        pose.popPose()
    }

    override fun getRenderBoundingBox(entity: DisplayBlockEntity): AABB {
        val right = if (entity.facing.axis.isHorizontal) entity.facing.clockWise else Direction.EAST
        return AABB(entity.blockPos).minmax(AABB(entity.blockPos.relative(right, entity.width - 1).below(entity.height - 1)))
    }
}
