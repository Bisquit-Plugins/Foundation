package host.bisquit.foundation.gadget.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.Grapple
import host.bisquit.foundation.gadget.MeteorChunk
import host.bisquit.foundation.gadget.SmallAsteroid
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.block.model.ItemOverrides
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.BlockModelRotation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.Mth
import net.minecraft.util.RandomSource
import net.minecraft.world.inventory.InventoryMenu
import net.neoforged.neoforge.client.model.data.ModelData
import net.neoforged.neoforge.client.model.geometry.StandaloneGeometryBakingContext
import net.neoforged.neoforge.client.model.obj.ObjLoader
import net.neoforged.neoforge.client.model.obj.ObjModel
import net.neoforged.neoforge.client.textures.UnitTextureAtlasSprite
import org.joml.Vector3f

internal class MeteorChunkRenderer(context: EntityRendererProvider.Context) : EntityRenderer<MeteorChunk>(context) {
    private val model = context.bakeLayer(GadgetClient.METEOR)
    init { shadowRadius = 0.1f }
    override fun getTextureLocation(entity: MeteorChunk) = if (entity.hot) HOT_TEXTURE else TEXTURE

    private companion object {
        val TEXTURE = Foundation.id("textures/block/meteor_chunk.png")
        val HOT_TEXTURE = Foundation.id("textures/block/meteor_chunk_hot.png")
    }

    override fun render(entity: MeteorChunk, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.scale(0.3f, 0.3f, 0.3f)
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.yRot)))
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.xRot)))
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity))), light, OverlayTexture.NO_OVERLAY)
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }
}

internal class SmallAsteroidRenderer(context: EntityRendererProvider.Context) : EntityRenderer<SmallAsteroid>(context) {
    private val rock by lazy { BuiltInRegistries.BLOCK.getValue(Foundation.id("asteroid_rock")).defaultBlockState() }
    override fun getTextureLocation(entity: SmallAsteroid) = InventoryMenu.BLOCK_ATLAS
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(entity: SmallAsteroid, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.translate(0.0, 0.5, 0.0)
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.xRot)))
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.yRot)))
        pose.translate(-0.5, -0.5, -0.5)
        Minecraft.getInstance().blockRenderer.renderSingleBlock(rock, pose, buffers, light, OverlayTexture.NO_OVERLAY,
            ModelData.EMPTY, null)
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }
}

internal class GrappleRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Grapple>(context) {
    override fun getTextureLocation(entity: Grapple) = TEXTURE

    private companion object {
        val TEXTURE = Foundation.id("textures/model/grapple.png")
        /** Where the rope ties on: the far side of the ring at the tail, along the model's x axis. */
        const val RING_X = 0.17f
    }
    override fun shouldRender(entity: Grapple, camera: Frustum, x: Double, y: Double, z: Double) = entity.shouldRender(x, y, z)

    override fun render(entity: Grapple, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        val turn = Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.yRot) - 90)
            .mul(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.xRot) - 180))
            .mul(Axis.XP.rotationDegrees(Mth.lerp(partialTick, entity.previousRoll, entity.roll)))
        entity.shooter?.let { player ->
            val ring = turn.transform(Vector3f(RING_X, 0f, 0f))
            val delta = player.getRopeHoldPosition(partialTick).subtract(entity.getPosition(partialTick))
                .subtract(ring.x.toDouble(), ring.y.toDouble(), ring.z.toDouble())
            val consumer = buffers.getBuffer(RenderType.lineStrip())
            val transform = pose.last()
            for (segment in 0..16) {
                val fraction = segment / 16f
                val next = (segment + 1) / 16f
                val x = ring.x + delta.x.toFloat() * fraction
                val y = ring.y + delta.y.toFloat() * (fraction * fraction + fraction) * 0.5f
                val z = ring.z + delta.z.toFloat() * fraction
                val normal = Vector3f(delta.x.toFloat() / 16, delta.y.toFloat() * ((next * next + next) - (fraction * fraction + fraction)) * 0.5f,
                    delta.z.toFloat() / 16).normalize()
                consumer.addVertex(transform, x, y, z).setColor(203, 203, 192, 255)
                    .setNormal(transform, normal.x, normal.y, normal.z)
            }
        }
        pose.pushPose()
        pose.mulPose(turn)
        val consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)))
        for (quad in GrappleGeometry.quads()) {
            consumer.putBulkData(pose.last(), quad, 1f, 1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY)
        }
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }
}

internal object GrappleGeometry {
    private var cached: List<BakedQuad>? = null
    fun clear() { cached = null }
    fun quads(): List<BakedQuad> = cached ?: bake().also { cached = it }

    /** OBJ baking uses its geometry and materials directly and never reads the ModelBaker. */
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun bake(): List<BakedQuad> {
        val location = Foundation.id("models/obj/grapple.obj")
        val model = ObjLoader.INSTANCE.loadModel(ObjModel.ModelSettings(location, false, true, true, false, null))
        val context = StandaloneGeometryBakingContext.builder().build(location)
        val baked = model.bake(context, null, { UnitTextureAtlasSprite.INSTANCE }, BlockModelRotation.X0_Y0, ItemOverrides.EMPTY)
        return baked.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null)
    }
}
