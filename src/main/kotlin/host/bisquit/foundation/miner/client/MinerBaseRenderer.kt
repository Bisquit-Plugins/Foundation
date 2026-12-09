package host.bisquit.foundation.miner.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.miner.MinerBase
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.core.Direction
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

internal class MinerBaseRenderState : BlockEntityRenderState() {
    var yaw = 0f
}

internal class MinerBaseRenderer : BlockEntityRenderer<MinerBase, MinerBaseRenderState> {
    override fun createRenderState() = MinerBaseRenderState()

    /** Lights the dock with the average of the eight blocks it fills, since its own block is only one corner. */
    override fun extractRenderState(base: MinerBase, state: MinerBaseRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(base, state, partialTicks, camera, breakProgress)
        state.yaw = when (base.facing) { Direction.SOUTH -> 180f; Direction.WEST -> 90f; Direction.EAST -> 270f; else -> 0f }
        val world = base.level ?: return
        var blockLight = 0
        var skyLight = 0
        for (x in 0..1) for (y in 0..1) for (z in 0..1) {
            val sample = LightCoordsUtil.getLightCoords(world, base.blockPos.offset(x, y, z))
            blockLight += LightCoordsUtil.block(sample)
            skyLight += LightCoordsUtil.sky(sample)
        }
        state.lightCoords = LightCoordsUtil.pack(blockLight / 8, skyLight / 8)
    }

    override fun submit(state: MinerBaseRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(1.0, 1.0, 1.0)
        pose.scale(0.05f, 0.05f, 0.05f)
        pose.rotateDegrees(Axis.YP, state.yaw)
        MinerModels.draw("minerbase0", "dock.001", pose, collector, state.lightCoords)
        pose.popPose()
    }

    override fun getRenderBoundingBox(base: MinerBase) = AABB(Vec3.atLowerCornerOf(base.blockPos), Vec3.atLowerCornerOf(base.blockPos.offset(2, 2, 2)))
}
