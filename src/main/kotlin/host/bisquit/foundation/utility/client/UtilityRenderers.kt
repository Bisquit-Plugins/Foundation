package host.bisquit.foundation.utility.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.PlatformCorner
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.utility.ArcLampBlockEntity
import host.bisquit.foundation.utility.CryogenicBlockEntity
import host.bisquit.foundation.utility.EmergencyPostBlock
import host.bisquit.foundation.utility.EmergencyPostBlockEntity
import host.bisquit.foundation.utility.PlatformBlockEntity
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.block.model.ItemOverrides
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.resources.model.BlockModelRotation
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.core.Direction
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.client.model.data.ModelData
import net.neoforged.neoforge.client.model.geometry.StandaloneGeometryBakingContext
import net.neoforged.neoforge.client.model.obj.ObjLoader
import net.neoforged.neoforge.client.model.obj.ObjModel
import net.neoforged.neoforge.client.textures.UnitTextureAtlasSprite

internal object UtilityObj {
    private val models = mutableMapOf<String, List<BakedQuad>>()
    fun clear() = models.clear()

    fun draw(name: String, texture: ResourceLocation, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture))
        for (quad in models.getOrPut(name) { bake(name) }) consumer.putBulkData(pose.last(), quad, 1f, 1f, 1f, 1f, light, overlay)
    }

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun bake(name: String): List<BakedQuad> {
        val location = Foundation.id("models/obj/$name.obj")
        val model = ObjLoader.INSTANCE.loadModel(ObjModel.ModelSettings(location, false, true, true, false, null))
        val visible = Object2BooleanOpenHashMap<String>()
        model.configurableComponentNames.forEach { visible.put(it, true) }
        val context = StandaloneGeometryBakingContext.builder().withVisibleComponents(visible).build(location)
        return model.bake(context, null, { UnitTextureAtlasSprite.INSTANCE }, BlockModelRotation.X0_Y0, ItemOverrides.EMPTY)
            .getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null)
    }
}

internal class ArcLampRenderer : BlockEntityRenderer<ArcLampBlockEntity> {
    override fun render(entity: ArcLampBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        pose.pushPose()
        pose.translate(0.5, 0.5, 0.5)
        var facing = entity.rotation
        when (entity.rear) {
            Direction.DOWN -> Unit
            Direction.UP -> { pose.mulPose(Axis.XP.rotationDegrees(180f)); if (facing < 2) facing = facing xor 1 }
            Direction.NORTH -> { pose.mulPose(Axis.XP.rotationDegrees(90f)); facing = facing xor 1 }
            Direction.SOUTH -> pose.mulPose(Axis.XN.rotationDegrees(90f))
            Direction.WEST -> { pose.mulPose(Axis.ZN.rotationDegrees(90f)); facing = if (facing < 2) 3 - facing else facing - 2 }
            Direction.EAST -> { pose.mulPose(Axis.ZP.rotationDegrees(90f)); facing = if (facing > 1) 3 - facing else facing + 2 }
        }
        pose.translate(0.0, -0.175, 0.0)
        pose.mulPose(Axis.YP.rotationDegrees(when (facing) { 1 -> 180f; 2 -> 90f; 3 -> 270f; else -> 0f }))
        pose.mulPose(Axis.XN.rotationDegrees(45f))
        pose.scale(0.048f, 0.048f, 0.048f)
        UtilityObj.draw("arclamp_metal", METAL, pose, buffers, light, overlay)
        val color = if (entity.enabled) -1 else 0xFF1A1A1A.toInt()
        quad(pose, buffers, LENS, color, overlay)
        pose.popPose()
    }

    private companion object {
        val METAL = Foundation.id("textures/misc/underoil.png")
        val LENS = floatArrayOf(-3.4331f, 2.3703f, 3.4331f, 3.4331f, 2.3703f, 3.4331f, 3.4331f, 2.3703f, -3.4331f, -3.4331f, 2.3703f, -3.4331f)
    }
}

internal class EmergencyPostRenderer : BlockEntityRenderer<EmergencyPostBlockEntity> {
    private val flap = part(32, 32, CubeListBuilder.create().mirror().addBox(-6f, -6f, 0f, 12f, 6f, 1f), PartPose.offset(0f, 6f, -7f))
    private val plinth = part(16, 16, CubeListBuilder.create().mirror().addBox(-6f, -7f, -6f, 12f, 1f, 12f))
    private val mask = part(128, 64, CubeListBuilder.create().mirror().addBox(-8f, -4f, -8f, 16f, 16f, 16f, CubeDeformation(1f)))
    private val tank = part(128, 64, CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(1f)))
    private val pack = part(256, 256, CubeListBuilder.create().texOffs(50, 50).mirror().addBox(-6f, -11f, -10f, 12f, 1f, 20f, CubeDeformation(1f)))

    override fun render(entity: EmergencyPostBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val angles = entity.angles.indices.map { entity.previousAngles[it] + (entity.angles[it] - entity.previousAngles[it]) * partialTick }
        val height = angles.max() / 90f
        pose.pushPose()
        pose.translate(0.5, 0.5, 0.5)
        if (height > 0 && entity.blockState.getValue(EmergencyPostBlock.KIT)) {
            pose.pushPose()
            pose.scale(0.5f, 0.5f, 0.5f)
            pack.y = height * 2
            pack.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARACHUTE)), light, overlay)
            pose.popPose()
            pose.pushPose()
            pose.mulPose(Axis.XP.rotationDegrees(180f))
            pose.translate(0.0, 0.0, -0.07)
            pose.pushPose()
            pose.scale(1 / 3f, 1 / 3f, 1 / 3f)
            mask.y = -height * 3
            mask.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(OXYGEN)), light, overlay)
            pose.popPose()
            pose.translate(0.1, 0.11, 0.3)
            for (i in 0..1) {
                pose.pushPose()
                pose.scale(1 / 3f, 1 / 3f, 1 / 3f)
                tank.y = -height * 3
                tank.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PLAYER)), light, overlay)
                pose.popPose()
                pose.translate(-0.2, 0.0, 0.0)
            }
            pose.popPose()
        }
        plinth.y = height
        plinth.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(BOX)), light, overlay)
        val flaps = buffers.getBuffer(RenderType.entityCutoutNoCull(FLAP))
        for (i in 0..3) {
            flap.xRot = Math.toRadians(angles[i].toDouble()).toFloat()
            flap.render(pose, flaps, light, overlay)
            pose.mulPose(Axis.YP.rotationDegrees(90f))
        }
        pose.mulPose(Axis.YP.rotationDegrees(-90f))
        pose.mulPose(Axis.XP.rotationDegrees(180f))
        for (i in FLAP_ORDER) {
            flap.xRot = Math.toRadians(angles[i].toDouble()).toFloat()
            flap.render(pose, flaps, light, overlay)
            pose.mulPose(Axis.YP.rotationDegrees(90f))
        }
        pose.popPose()
    }
    override fun getRenderBoundingBox(entity: EmergencyPostBlockEntity) = AABB(entity.blockPos).inflate(1.0)

    private companion object {
        val PARACHUTE = Foundation.id("textures/model/parachute/red.png")
        val OXYGEN = Foundation.id("textures/model/oxygen.png")
        val PLAYER = Foundation.id("textures/model/player.png")
        val BOX = Foundation.id("textures/block/emergency_box.png")
        val FLAP = Foundation.id("textures/block/emergency_box_flap.png")
        val FLAP_ORDER = intArrayOf(1, 0, 3, 2)
    }
}

internal class PlatformRenderer : BlockEntityRenderer<PlatformBlockEntity> {
    private val platform = part(128, 128, CubeListBuilder.create().mirror().addBox(-22f, -3.5f, -22f, 44f, 7f, 44f))
    override fun render(entity: PlatformBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (entity.corner != PlatformCorner.NW) return
        pose.pushPose()
        pose.translate(1.0, 0.79 + entity.movingY, 1.0)
        pose.pushPose()
        val scale = 16 * 1.125f / 44
        pose.scale(scale, scale, scale)
        platform.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay)
        pose.popPose()
        pose.translate(0.0, -0.79, 0.0)
        if (entity.lit || entity.moving) {
            val color = if (entity.errorTicks > 0) 0xFFFF7373.toInt() else 0xFF7DFF7D.toInt()
            for (i in 0..3) {
                quad(pose, buffers, EDGE, color, overlay)
                pose.mulPose(Axis.YP.rotationDegrees(90f))
            }
        }
        if (entity.moving) for (i in 0..3) {
            for (stripe in STRIPES) quad(pose, buffers, stripe, 0xFFFFD641.toInt(), overlay)
            pose.mulPose(Axis.YP.rotationDegrees(90f))
        }
        pose.popPose()
    }

    /** Only the northwest corner draws: the two-by-two platform at its current height. */
    override fun getRenderBoundingBox(entity: PlatformBlockEntity): AABB {
        val pos = entity.blockPos
        if (entity.corner != PlatformCorner.NW) return AABB(pos)
        val y = pos.y + entity.movingY.toDouble()
        return AABB(pos.x.toDouble(), y, pos.z.toDouble(), pos.x + 2.0, y + 1.0, pos.z + 2.0)
    }
    override fun shouldRenderOffScreen(entity: PlatformBlockEntity) = entity.corner == PlatformCorner.NW

    private companion object {
        val TEXTURE = Foundation.id("textures/model/platform_moving.png")
        val EDGE = floatArrayOf(-0.58f, 0.9376f, 0.72f, 0.58f, 0.9376f, 0.72f, 0.58f, 0.9376f, 0.7f, -0.58f, 0.9376f, 0.7f)
        val STRIPES = listOf(0.552f to 0.578f, 0.482f to 0.504666f).map { (a, b) ->
            floatArrayOf(-0.563f, a + 0.26f, 0.523f, -0.563f, b + 0.26f, 0.523f, -0.563f, b + 0.26f, -0.523f, -0.563f, a + 0.26f, -0.523f)
        }
    }
}

/** The upper two legacy model sections are drawn by the main block; their collision parts stay invisible. */
internal class CryogenicRenderer : BlockEntityRenderer<CryogenicBlockEntity> {
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(entity: CryogenicBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val client = Minecraft.getInstance()
        pose.pushPose()
        pose.translate(0.5, 0.0, 0.5)
        pose.mulPose(Axis.YP.rotationDegrees(when (entity.blockState.getValue(FacingBlock.FACING)) {
            Direction.NORTH -> 180f; Direction.EAST -> 270f; Direction.WEST -> 90f; else -> 0f
        }))
        pose.translate(-0.5, 0.0, -0.5)
        for (model in models) {
            client.blockRenderer.modelRenderer.renderModel(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS)),
                null, client.modelManager.getModel(model), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, null)
            pose.translate(0.0, 1.0, 0.0)
        }
        pose.popPose()
    }
    override fun getRenderBoundingBox(entity: CryogenicBlockEntity) = AABB(entity.blockPos).expandTowards(0.0, 2.0, 0.0)
    override fun shouldRenderOffScreen(entity: CryogenicBlockEntity) = true
    companion object {
        val models = listOf("block/cryogenic_chamber", "block/gc/cryo_1", "block/utility/cryogenic_top")
            .map { ModelResourceLocation.standalone(Foundation.id(it)) }
    }
}

private fun part(width: Int, height: Int, cubes: CubeListBuilder, pose: PartPose = PartPose.ZERO): ModelPart {
    val mesh = MeshDefinition()
    mesh.root.addOrReplaceChild("part", cubes, pose)
    return LayerDefinition.create(mesh, width, height).bakeRoot().getChild("part")
}

private val lightTexture = Foundation.id("textures/misc/light.png")
private val quadU = floatArrayOf(0f, 1f, 1f, 0f)
private val quadV = floatArrayOf(1f, 1f, 0f, 0f)

/** Draws one full-bright quad from four corners packed as x, y, z. */
private fun quad(pose: PoseStack, buffers: MultiBufferSource, corners: FloatArray, color: Int, overlay: Int) {
    val buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(lightTexture))
    for (i in 0..3) {
        buffer.addVertex(pose.last(), corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2]).setColor(color).setUv(quadU[i], quadV[i])
            .setOverlay(overlay).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0f, 1f, 0f)
    }
}
