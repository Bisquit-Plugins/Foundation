package host.bisquit.foundation.display.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.display.DisplayBlockEntity
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.core.Direction
import net.minecraft.world.phys.AABB

internal class DisplayRenderer : BlockEntityRenderer<DisplayBlockEntity> {
    override fun getViewDistance() = DisplayBlockEntity.VIEW_DISTANCE

    override fun render(entity: DisplayBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (!entity.isCorner) return
        pose.pushPose()
        pose.translate(0.5, 0.5, 0.5)
        when (entity.facing) {
            Direction.NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180f))
            Direction.EAST -> pose.mulPose(Axis.YP.rotationDegrees(90f))
            Direction.WEST -> pose.mulPose(Axis.YP.rotationDegrees(270f))
            Direction.UP -> pose.mulPose(Axis.XP.rotationDegrees(-90f))
            Direction.DOWN -> pose.mulPose(Axis.XP.rotationDegrees(90f))
            Direction.SOUTH -> Unit
        }
        pose.translate(0.5f - entity.width, 0.5f, 0.46f)
        pose.scale(1f, -1f, 1f)
        val canvas = ScreenCanvas(pose, buffers, entity.width.toFloat(), entity.height.toFloat())
        canvas.fill(0xFF000000.toInt())
        val ticks = (entity.level?.gameTime ?: 0).toFloat() + partialTick
        SCREEN_CONTENTS[entity.channel].draw(canvas, entity, ticks)
        pose.popPose()
    }

    override fun getRenderBoundingBox(entity: DisplayBlockEntity): AABB {
        val right = if (entity.facing.axis.isHorizontal) entity.facing.clockWise else Direction.EAST
        return AABB(entity.blockPos).minmax(AABB(entity.blockPos.relative(right, entity.width - 1).below(entity.height - 1)))
    }
}
