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
import net.minecraft.client.Minecraft
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.core.Direction
import net.minecraft.resources.Identifier
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/** OBJ meshes read straight from their file, for models whose texture is not on the block atlas. */
internal object UtilityObj {
    private class Vertex(val x: Float, val y: Float, val z: Float, val u: Float, val v: Float, val nx: Float, val ny: Float, val nz: Float)
    private val meshes = mutableMapOf<String, List<Vertex>>()
    fun clear() = meshes.clear()

    fun submit(name: String, texture: Identifier, pose: PoseStack, collector: SubmitNodeCollector, light: Int) {
        val mesh = meshes.getOrPut(name) { read(name) }
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture)) { last, buffer ->
            for (v in mesh) buffer.addVertex(last, v.x, v.y, v.z).setColor(-1).setUv(v.u, v.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(last, v.nx, v.ny, v.nz)
        }
    }

    /** Every face as a quad, triangles repeating their last corner, with V flipped as the OBJ loader does. */
    private fun read(name: String): List<Vertex> {
        val positions = mutableListOf<FloatArray>()
        val uvs = mutableListOf<FloatArray>()
        val normals = mutableListOf<FloatArray>()
        val vertices = mutableListOf<Vertex>()
        val resource = Minecraft.getInstance().resourceManager.getResourceOrThrow(Foundation.id("models/obj/$name.obj"))
        resource.openAsReader().useLines { lines ->
            for (line in lines) {
                val parts = line.trim().split(Regex("\\s+"))
                fun floats() = FloatArray(parts.size - 1) { parts[it + 1].toFloat() }
                when (parts[0]) {
                    "v" -> positions += floats()
                    "vt" -> uvs += floats()
                    "vn" -> normals += floats()
                    "f" -> {
                        val corners = parts.drop(1).map { corner ->
                            val index = corner.split('/').map { it.toIntOrNull() }
                            val p = positions[checkNotNull(index[0]) - 1]
                            val t = index.getOrNull(1)?.let { uvs[it - 1] } ?: floatArrayOf(0f, 0f)
                            val n = index.getOrNull(2)?.let { normals[it - 1] } ?: floatArrayOf(0f, 1f, 0f)
                            Vertex(p[0], p[1], p[2], t[0], 1 - t[1], n[0], n[1], n[2])
                        }
                        vertices += (0 until 4).map { corners[minOf(it, corners.lastIndex)] }
                    }
                }
            }
        }
        return vertices
    }
}

internal class ArcLampRenderState : BlockEntityRenderState() {
    var rear = Direction.DOWN
    var rotation = 0
    var enabled = true
}

internal class ArcLampRenderer : BlockEntityRenderer<ArcLampBlockEntity, ArcLampRenderState> {
    override fun createRenderState() = ArcLampRenderState()

    override fun extractRenderState(lamp: ArcLampBlockEntity, state: ArcLampRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(lamp, state, partialTicks, camera, breakProgress)
        state.rear = lamp.rear
        state.rotation = lamp.rotation
        state.enabled = lamp.enabled
    }

    override fun submit(state: ArcLampRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0.5, 0.5, 0.5)
        var facing = state.rotation
        when (state.rear) {
            Direction.DOWN -> Unit
            Direction.UP -> { pose.rotateDegrees(Axis.XP, 180f); if (facing < 2) facing = facing xor 1 }
            Direction.NORTH -> { pose.rotateDegrees(Axis.XP, 90f); facing = facing xor 1 }
            Direction.SOUTH -> pose.rotateDegrees(Axis.XN, 90f)
            Direction.WEST -> { pose.rotateDegrees(Axis.ZN, 90f); facing = if (facing < 2) 3 - facing else facing - 2 }
            Direction.EAST -> { pose.rotateDegrees(Axis.ZP, 90f); facing = if (facing > 1) 3 - facing else facing + 2 }
        }
        pose.translate(0.0, -0.175, 0.0)
        pose.rotateDegrees(Axis.YP, when (facing) { 1 -> 180f; 2 -> 90f; 3 -> 270f; else -> 0f })
        pose.rotateDegrees(Axis.XN, 45f)
        pose.scale(0.048f, 0.048f, 0.048f)
        UtilityObj.submit("arclamp_metal", METAL, pose, collector, state.lightCoords)
        quad(pose, collector, LENS, if (state.enabled) -1 else 0xFF1A1A1A.toInt())
        pose.popPose()
    }

    private companion object {
        val METAL = Foundation.id("textures/misc/underoil.png")
        val LENS = floatArrayOf(-3.4331f, 2.3703f, 3.4331f, 3.4331f, 2.3703f, 3.4331f, 3.4331f, 2.3703f, -3.4331f, -3.4331f, 2.3703f, -3.4331f)
    }
}

internal class EmergencyPostRenderState : BlockEntityRenderState() {
    val angles = FloatArray(4)
    var kit = false
}

/** Model parts are drawn after submission, so each one keeps its pose and the moving offsets go on the pose stack. */
internal class EmergencyPostRenderer : BlockEntityRenderer<EmergencyPostBlockEntity, EmergencyPostRenderState> {
    private val flap = part(32, 32, CubeListBuilder.create().mirror().addBox(-6f, -6f, 0f, 12f, 6f, 1f))
    private val plinth = part(16, 16, CubeListBuilder.create().mirror().addBox(-6f, -7f, -6f, 12f, 1f, 12f))
    private val mask = part(128, 64, CubeListBuilder.create().mirror().addBox(-8f, -4f, -8f, 16f, 16f, 16f, CubeDeformation(1f)))
    private val tank = part(128, 64, CubeListBuilder.create().texOffs(4, 0).mirror().addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(1f)))
    private val pack = part(256, 256, CubeListBuilder.create().texOffs(50, 50).mirror().addBox(-6f, -11f, -10f, 12f, 1f, 20f, CubeDeformation(1f)))

    override fun createRenderState() = EmergencyPostRenderState()

    override fun extractRenderState(post: EmergencyPostBlockEntity, state: EmergencyPostRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(post, state, partialTicks, camera, breakProgress)
        for (i in state.angles.indices) state.angles[i] = post.previousAngles[i] + (post.angles[i] - post.previousAngles[i]) * partialTicks
        state.kit = post.blockState.getValue(EmergencyPostBlock.KIT)
    }

    override fun submit(state: EmergencyPostRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        val light = state.lightCoords
        fun submit(part: ModelPart, texture: Identifier, y: Float = 0f) {
            pose.pushPose()
            pose.translate(0f, y / 16, 0f)
            collector.submitModelPart(part, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, null)
            pose.popPose()
        }
        fun flap(angle: Float) {
            pose.pushPose()
            pose.translate(0f, 6f / 16, -7f / 16)
            pose.rotateDegrees(Axis.XP, angle)
            submit(flap, FLAP)
            pose.popPose()
        }
        val height = state.angles.max() / 90f
        pose.pushPose()
        pose.translate(0.5, 0.5, 0.5)
        if (height > 0 && state.kit) {
            pose.pushPose()
            pose.scale(0.5f, 0.5f, 0.5f)
            submit(pack, PARACHUTE, height * 2)
            pose.popPose()
            pose.pushPose()
            pose.rotateDegrees(Axis.XP, 180f)
            pose.translate(0.0, 0.0, -0.07)
            pose.pushPose()
            pose.scale(1 / 3f, 1 / 3f, 1 / 3f)
            submit(mask, OXYGEN, -height * 3)
            pose.popPose()
            pose.translate(0.1, 0.11, 0.3)
            for (i in 0..1) {
                pose.pushPose()
                pose.scale(1 / 3f, 1 / 3f, 1 / 3f)
                submit(tank, PLAYER, -height * 3)
                pose.popPose()
                pose.translate(-0.2, 0.0, 0.0)
            }
            pose.popPose()
        }
        submit(plinth, BOX, height)
        for (i in 0..3) {
            flap(state.angles[i])
            pose.rotateDegrees(Axis.YP, 90f)
        }
        pose.rotateDegrees(Axis.YP, -90f)
        pose.rotateDegrees(Axis.XP, 180f)
        for (i in FLAP_ORDER) {
            flap(state.angles[i])
            pose.rotateDegrees(Axis.YP, 90f)
        }
        pose.popPose()
    }

    override fun getRenderBoundingBox(post: EmergencyPostBlockEntity) = AABB(post.blockPos).inflate(1.0)

    private companion object {
        val PARACHUTE = Foundation.id("textures/model/parachute/red.png")
        val OXYGEN = Foundation.id("textures/model/oxygen.png")
        val PLAYER = Foundation.id("textures/model/player.png")
        val BOX = Foundation.id("textures/block/emergency_box.png")
        val FLAP = Foundation.id("textures/block/emergency_box_flap.png")
        val FLAP_ORDER = intArrayOf(1, 0, 3, 2)
    }
}

internal class PlatformRenderState : BlockEntityRenderState() {
    var main = false
    var movingY = 0f
    var moving = false
    var lit = false
    var error = false
}

internal class PlatformRenderer : BlockEntityRenderer<PlatformBlockEntity, PlatformRenderState> {
    private val platform = part(128, 128, CubeListBuilder.create().mirror().addBox(-22f, -3.5f, -22f, 44f, 7f, 44f))

    override fun createRenderState() = PlatformRenderState()

    override fun extractRenderState(entity: PlatformBlockEntity, state: PlatformRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(entity, state, partialTicks, camera, breakProgress)
        state.main = entity.corner == PlatformCorner.NW
        state.movingY = entity.movingY
        state.moving = entity.moving
        state.lit = entity.lit
        state.error = entity.errorTicks > 0
    }

    override fun submit(state: PlatformRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        if (!state.main) return
        pose.pushPose()
        pose.translate(1.0, 0.79 + state.movingY, 1.0)
        pose.pushPose()
        val scale = 16 * 1.125f / 44
        pose.scale(scale, scale, scale)
        collector.submitModelPart(platform, pose, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null)
        pose.popPose()
        pose.translate(0.0, -0.79, 0.0)
        if (state.lit || state.moving) {
            val color = if (state.error) 0xFFFF7373.toInt() else 0xFF7DFF7D.toInt()
            for (i in 0..3) {
                quad(pose, collector, EDGE, color)
                pose.rotateDegrees(Axis.YP, 90f)
            }
        }
        if (state.moving) for (i in 0..3) {
            for (stripe in STRIPES) quad(pose, collector, stripe, 0xFFFFD641.toInt())
            pose.rotateDegrees(Axis.YP, 90f)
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
    override fun shouldRenderOffScreen() = true

    private companion object {
        val TEXTURE = Foundation.id("textures/model/platform_moving.png")
        val EDGE = floatArrayOf(-0.58f, 0.9376f, 0.72f, 0.58f, 0.9376f, 0.72f, 0.58f, 0.9376f, 0.7f, -0.58f, 0.9376f, 0.7f)
        val STRIPES = listOf(0.552f to 0.578f, 0.482f to 0.504666f).map { (a, b) ->
            floatArrayOf(-0.563f, a + 0.26f, 0.523f, -0.563f, b + 0.26f, 0.523f, -0.563f, b + 0.26f, -0.523f, -0.563f, a + 0.26f, -0.523f)
        }
    }
}

internal class CryogenicRenderState : BlockEntityRenderState() {
    var facing = Direction.SOUTH
}

/** The upper two legacy model sections are drawn by the main block; their collision parts stay invisible. */
internal class CryogenicRenderer : BlockEntityRenderer<CryogenicBlockEntity, CryogenicRenderState> {
    override fun createRenderState() = CryogenicRenderState()

    override fun extractRenderState(chamber: CryogenicBlockEntity, state: CryogenicRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(chamber, state, partialTicks, camera, breakProgress)
        state.facing = chamber.blockState.getValue(FacingBlock.FACING)
    }

    override fun submit(state: CryogenicRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0.5, 0.0, 0.5)
        pose.rotateDegrees(Axis.YP, when (state.facing) {
            Direction.NORTH -> 180f; Direction.EAST -> 270f; Direction.WEST -> 90f; else -> 0f
        })
        pose.translate(-0.5, 0.0, -0.5)
        for (model in MODELS) {
            models.submit(model, pose, collector, RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), state.lightCoords)
            pose.translate(0.0, 1.0, 0.0)
        }
        pose.popPose()
    }

    override fun getRenderBoundingBox(chamber: CryogenicBlockEntity) = AABB(chamber.blockPos).expandTowards(0.0, 2.0, 0.0)
    override fun shouldRenderOffScreen() = true

    companion object {
        private val MODELS = listOf("cryogenic_chamber", "gc/cryo_1", "utility/cryogenic_top")
        val models = StandaloneModels("block/", MODELS)
    }
}

private fun part(width: Int, height: Int, cubes: CubeListBuilder): ModelPart {
    val mesh = MeshDefinition()
    mesh.root.addOrReplaceChild("part", cubes, PartPose.ZERO)
    return LayerDefinition.create(mesh, width, height).bakeRoot().getChild("part")
}

private val lightTexture = Foundation.id("textures/misc/light.png")
private val quadU = floatArrayOf(0f, 1f, 1f, 0f)
private val quadV = floatArrayOf(1f, 1f, 0f, 0f)

/** Draws one full-bright quad from four corners packed as x, y, z. */
private fun quad(pose: PoseStack, collector: SubmitNodeCollector, corners: FloatArray, color: Int) {
    collector.submitCustomGeometry(pose, RenderTypes.entityCutout(lightTexture)) { last, buffer ->
        for (i in 0..3) {
            buffer.addVertex(last, corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2]).setColor(color).setUv(quadU[i], quadV[i])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(last, 0f, 1f, 0f)
        }
    }
}
