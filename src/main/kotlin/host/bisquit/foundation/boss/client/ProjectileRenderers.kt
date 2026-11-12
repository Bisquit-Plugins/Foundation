package host.bisquit.foundation.boss.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.TntMinecartRenderer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.client.model.data.ModelData

class BlockProjectileRenderer<T : Projectile>(context: EntityRendererProvider.Context, private val web: Boolean) : EntityRenderer<T>(context) {
    private val blocks = context.blockRenderDispatcher
    init { shadowRadius = 0.5f }
    override fun getTextureLocation(entity: T) = InventoryMenu.BLOCK_ATLAS
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(entity: T, yaw: Float, partial: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.translate(0f, 0.5f, 0f)
        if (web) {
            pose.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partial) * 50))
            pose.scale(0.5f, 0.5f, 0.5f)
            pose.translate(-0.5f, -1f, -0.5f)
            blocks.renderSingleBlock(Blocks.COBWEB.defaultBlockState(), pose, buffers, 15728880, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null)
        } else {
            pose.translate(-0.5f, -0.5f, -0.5f)
            TntMinecartRenderer.renderWhiteSolidBlock(blocks, Blocks.TNT.defaultBlockState(), pose, buffers, light, entity.tickCount % 2 == 0)
        }
        pose.popPose()
        super.render(entity, yaw, partial, pose, buffers, light)
    }
}

