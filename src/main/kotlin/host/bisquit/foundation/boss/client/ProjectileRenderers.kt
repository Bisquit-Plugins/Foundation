package host.bisquit.foundation.boss.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.BlockModelRenderState
import net.minecraft.client.renderer.block.model.BlockDisplayContext
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.TntMinecartRenderer
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.level.block.Blocks

class BlockProjectileRenderState : EntityRenderState() {
    val block = BlockModelRenderState()
    var flash = false
}

/** The queen's spinning cobweb ([web]) or the creeper boss's flashing TNT block. */
class BlockProjectileRenderer<T : Projectile>(context: EntityRendererProvider.Context, private val web: Boolean) :
    EntityRenderer<T, BlockProjectileRenderState>(context) {
    private val blocks = context.blockModelResolver
    private val display = BlockDisplayContext.create()

    init { shadowRadius = 0.5f }

    override fun createRenderState() = BlockProjectileRenderState()

    override fun extractRenderState(entity: T, state: BlockProjectileRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        blocks.update(state.block, (if (web) Blocks.COBWEB else Blocks.TNT).defaultBlockState(), display)
        state.flash = entity.tickCount % 2 == 0
    }

    override fun submit(state: BlockProjectileRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0f, 0.5f, 0f)
        if (web) {
            pose.rotateDegrees(Axis.YP, state.ageInTicks * 50)
            pose.scale(0.5f, 0.5f, 0.5f)
            pose.translate(-0.5f, -1f, -0.5f)
            state.block.submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor)
        } else {
            pose.translate(-0.5f, -0.5f, -0.5f)
            TntMinecartRenderer.submitWhiteSolidBlock(state.block, pose, collector, state.lightCoords, state.flash, state.outlineColor)
        }
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private companion object {
        const val FULL_BRIGHT = 15728880
    }
}
