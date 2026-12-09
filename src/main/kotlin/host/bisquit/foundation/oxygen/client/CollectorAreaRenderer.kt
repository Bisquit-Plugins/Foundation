package host.bisquit.foundation.oxygen.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.oxygen.OxygenCollector
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.core.BlockPos
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.util.ARGB
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

class CollectorAreaRenderState : BlockEntityRenderState() {
    var visible = false
}

/** Outlines the cube of blocks a collector scans for plants while its area is shown. */
object CollectorAreaRenderer : BlockEntityRenderer<OxygenCollector, CollectorAreaRenderState> {
    private val COLOR = ARGB.colorFromFloat(1f, .43f, .67f, 1f)

    override fun createRenderState() = CollectorAreaRenderState()

    override fun extractRenderState(machine: OxygenCollector, state: CollectorAreaRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(machine, state, partialTicks, cameraPosition, breakProgress)
        state.visible = machine.areaVisible
    }

    override fun submit(state: CollectorAreaRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector, camera: CameraRenderState) {
        if (state.visible) Gizmos.cuboid(area(state.blockPos), GizmoStyle.stroke(COLOR))
    }

    private fun area(pos: BlockPos) = AABB(pos).inflate(OxygenCollector.REACH.toDouble())

    override fun getRenderBoundingBox(machine: OxygenCollector) = area(machine.blockPos)
    override fun shouldRenderOffScreen() = true
}
