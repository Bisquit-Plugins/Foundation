package host.bisquit.space.boss.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.space.BisquitSpace
import host.bisquit.space.boss.IceSpike
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.TntMinecartRenderer
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.Mth
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.level.block.Blocks

class BlockProjectileRenderer<T : Projectile>(context: EntityRendererProvider.Context, private val web: Boolean) : EntityRenderer<T>(context) {
    private val blocks = context.blockRenderDispatcher
    init { shadowRadius = 0.5f }
    override fun getTextureLocation(entity: T) = TextureAtlas.LOCATION_BLOCKS
    override fun render(entity: T, yaw: Float, partial: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.translate(0f, 0.5f, 0f)
        if (web) {
            pose.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partial) * 50))
            pose.scale(0.5f, 0.5f, 0.5f)
            pose.translate(-0.5f, -1f, -0.5f)
            blocks.renderSingleBlock(Blocks.COBWEB.defaultBlockState(), pose, buffers, 15728880, OverlayTexture.NO_OVERLAY)
        } else {
            pose.translate(-0.5f, -0.5f, -0.5f)
            TntMinecartRenderer.renderWhiteSolidBlock(blocks, Blocks.TNT.defaultBlockState(), pose, buffers, light, entity.tickCount % 2 == 0)
        }
        pose.popPose()
        super.render(entity, yaw, partial, pose, buffers, light)
    }
}

class IceSpikeRenderer(context: EntityRendererProvider.Context) : EntityRenderer<IceSpike>(context) {
    private val texture = BisquitSpace.id("textures/model/particles/ice_spike.png")
    override fun getTextureLocation(entity: IceSpike) = texture
    override fun render(entity: IceSpike, yaw: Float, partial: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, entity.yRotO, entity.yRot) - 90))
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, entity.xRotO, entity.xRot)))
        pose.mulPose(Axis.XP.rotationDegrees(45f))
        pose.scale(0.05625f, 0.05625f, 0.05625f)
        pose.translate(-4f, 0f, 0f)
        val vertices = buffers.getBuffer(RenderType.entityCutout(texture))
        for (reverse in listOf(false, true)) {
            val positions = listOf(-2f to -2f, -2f to 2f, 2f to 2f, 2f to -2f)
            val points = if (reverse) positions.reversed() else positions
            points.forEachIndexed { index, (y, z) ->
                vertex(pose.last(), vertices, -7f, y, z, if (index == 1 || index == 2) 0.15625f else 0f,
                    if (index >= 2) 0.3125f else 0.15625f, if (reverse) 1f else -1f, 0f, 0f)
            }
        }
        repeat(4) {
            pose.mulPose(Axis.XP.rotationDegrees(90f))
            vertex(pose.last(), vertices, -8f, -2f, 0f, 0f, 0f, 0f, 1f, 0f)
            vertex(pose.last(), vertices, 8f, -2f, 0f, 0.5f, 0f, 0f, 1f, 0f)
            vertex(pose.last(), vertices, 8f, 2f, 0f, 0.5f, 0.15625f, 0f, 1f, 0f)
            vertex(pose.last(), vertices, -8f, 2f, 0f, 0f, 0.15625f, 0f, 1f, 0f)
        }
        pose.popPose()
        super.render(entity, yaw, partial, pose, buffers, light)
    }

    private fun vertex(pose: PoseStack.Pose, vertices: VertexConsumer, x: Float, y: Float, z: Float,
        u: Float, v: Float, nx: Float, ny: Float, nz: Float) {
        vertices.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(15728880).setNormal(pose, nx, ny, nz)
    }
}
