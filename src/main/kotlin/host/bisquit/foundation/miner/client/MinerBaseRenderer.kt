package host.bisquit.foundation.miner.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.miner.MinerBase
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.core.Direction
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

internal class MinerBaseRenderer : BlockEntityRenderer<MinerBase> {
    override fun render(base: MinerBase, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        pose.pushPose()
        pose.translate(1.0, 1.0, 1.0)
        pose.scale(0.05f, 0.05f, 0.05f)
        val yaw = when (base.facing) { Direction.SOUTH -> 180f; Direction.WEST -> 90f; Direction.EAST -> 270f; else -> 0f }
        pose.mulPose(Axis.YP.rotationDegrees(yaw))
        var blockLight = 0
        var skyLight = 0
        val world = base.level
        if (world != null) for (x in 0..1) for (y in 0..1) for (z in 0..1) {
            val sample = LevelRenderer.getLightColor(world, base.blockPos.offset(x, y, z))
            blockLight += LightTexture.block(sample)
            skyLight += LightTexture.sky(sample)
        }
        MinerModels.draw("minerbase0", "dock.001", pose, buffers, if (world == null) light else LightTexture.pack(blockLight / 8, skyLight / 8))
        pose.popPose()
    }

    override fun getRenderBoundingBox(base: MinerBase) = AABB(Vec3.atLowerCornerOf(base.blockPos), Vec3.atLowerCornerOf(base.blockPos.offset(2, 2, 2)))
}
