package host.bisquit.space.boss.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.space.BisquitSpace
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

