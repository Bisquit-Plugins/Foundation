package host.bisquit.foundation.oxygen.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.oxygen.OxygenCollector
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.world.phys.AABB

/** Outlines the cube of blocks a collector scans for plants while its area is shown. */
object CollectorAreaRenderer : BlockEntityRenderer<OxygenCollector> {
    private val AREA = AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0).inflate(OxygenCollector.REACH.toDouble())

    override fun render(machine: OxygenCollector, partialTick: Float, poses: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (machine.areaVisible) LevelRenderer.renderLineBox(poses, buffers.getBuffer(RenderType.lines()), AREA, .43f, .67f, 1f, 1f)
    }

    override fun getRenderBoundingBox(machine: OxygenCollector) = AABB(machine.blockPos).inflate(OxygenCollector.REACH.toDouble())
    override fun shouldRenderOffScreen(machine: OxygenCollector) = true
}
