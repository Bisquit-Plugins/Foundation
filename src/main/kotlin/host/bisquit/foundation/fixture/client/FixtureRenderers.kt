package host.bisquit.foundation.fixture.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.fixture.*
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.BlockModelRenderState
import net.minecraft.client.renderer.block.BlockModelResolver
import net.minecraft.client.renderer.block.model.BlockDisplayContext
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import org.joml.Vector2f
import org.joml.Vector3f
import kotlin.math.sin

internal class PanelRenderState : BlockEntityRenderState() {
    val base = BlockModelRenderState()
    var color = 0
    var corners = FloatArray(0)
}

internal class PanelRenderer(context: BlockEntityRendererProvider.Context) : BlockEntityRenderer<LightingPanelEntity, PanelRenderState> {
    private val blocks: BlockModelResolver = context.blockModelResolver()

    /** Block-space corners of each state's light rectangles, four vertices of three floats per rectangle. */
    private val geometry = HashMap<BlockState, FloatArray>()

    override fun createRenderState() = PanelRenderState()

    override fun extractRenderState(entity: LightingPanelEntity, state: PanelRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(entity, state, partialTicks, camera, breakProgress)
        blocks.update(state.base, entity.base, DISPLAY)
        val block = entity.blockState
        state.color = if (block.getValue(LightingPanelBlock.POWERED)) 0xFF181818.toInt() else entity.color or 0xFF000000.toInt()
        state.corners = geometry.getOrPut(block) { geometry(block) }
    }

    override fun submit(state: PanelRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        state.base.submitMultiLayer(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0)
        val corners = state.corners
        collector.submitCustomGeometry(pose, RenderTypes.debugQuads()) { last, buffer ->
            for (i in corners.indices step 3) buffer.addVertex(last, corners[i], corners[i + 1], corners[i + 2]).setColor(state.color)
        }
    }

    private fun geometry(state: BlockState): FloatArray {
        val facing = state.getValue(LightingPanelBlock.FACING)
        val id = BuiltInRegistries.BLOCK.getKey(state.block).path
        val pose = PoseStack()
        pose.translate(0.5, 0.5, 0.5)
        when (facing) {
            Direction.UP -> Unit
            Direction.DOWN -> pose.rotateDegrees(Axis.XP, 180f)
            Direction.SOUTH -> pose.rotateDegrees(Axis.XP, 90f)
            Direction.NORTH -> pose.rotateDegrees(Axis.XN, 90f)
            Direction.EAST -> pose.rotateDegrees(Axis.ZN, 90f)
            Direction.WEST -> pose.rotateDegrees(Axis.ZP, 90f)
        }
        val turn = state.getValue(LightingPanelBlock.TURN) + if (facing.axis == Direction.Axis.X) 1 else 0
        pose.rotateDegrees(Axis.YP, 90f * turn + if (id == "dark_diagonal_lighting_panel") 45f else 0f)
        pose.translate(-0.5, -0.5, -0.5)
        val corners = ArrayList<Float>()
        fun rect(a: Float, b: Float, c: Float, d: Float) {
            for ((x, z) in listOf(a to d, b to d, b to c, a to c)) {
                val point = pose.last().pose().transformPosition(Vector3f(x, 1.01f, z))
                corners += listOf(point.x, point.y, point.z)
            }
        }
        if (id == "dark_diagonal_lighting_panel") {
            pose.translate(0.239, 0.0, -0.345)
            rect(0.12f, 0.4f, 0.35f, 0.4f)
            pose.translate(0.23, 0.0, 0.233)
            rect(0.14f, 0.4f, 0.35f, 0.4f)
            pose.translate(-0.48, 0.0, 0.0)
            rect(0.14f, 0.4f, 0.35f, 0.4f)
        } else {
            val (a, b, c) = when (id) {
                "spotlight_lighting_panel" -> Triple(0.21f, 0.29f, 0.21f)
                "linear_lighting_panel" -> Triple(0.08f, 0.5f, 0.36f)
                "dark_lighting_panel" -> Triple(0.1f, 0.4f, 0.35f)
                else -> Triple(0.15f, 0.5f, 0.15f)
            }
            rect(a, b, c, b)
            rect(1 - a, 1 - b, c, b)
            rect(1 - a, 1 - b, 1 - c, 1 - b)
            rect(a, b, 1 - c, 1 - b)
        }
        return corners.toFloatArray()
    }

    private companion object {
        val DISPLAY: BlockDisplayContext = BlockDisplayContext.create()
    }
}

internal class CrystalRenderState : BlockEntityRenderState() {
    var facing = 0
    var hanging = false
}

internal class CrystalRenderer : BlockEntityRenderer<CrystalBlockEntity, CrystalRenderState> {
    private val model = CrystalModel.create()
    private val type = RenderTypes.entityTranslucent(Foundation.id("textures/model/enceladus_crystal.png"))

    override fun createRenderState() = CrystalRenderState()

    override fun extractRenderState(entity: CrystalBlockEntity, state: CrystalRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(entity, state, partialTicks, camera, breakProgress)
        state.facing = entity.blockState.getValue(FacingBlock.FACING).get2DDataValue()
        state.hanging = entity.level?.getBlockState(entity.blockPos.above())?.isSolidRender == true
    }

    override fun submit(state: CrystalRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0.5, 1.8, 0.5)
        pose.scale(1.2f, 1.2f, 1.2f)
        if (state.hanging) pose.translate(0.0, -2.15, 0.0) else pose.rotateDegrees(Axis.ZP, 180f)
        pose.rotateDegrees(Axis.YP, 90f * state.facing)
        collector.submitModelPart(model, pose, type, 220, OverlayTexture.NO_OVERLAY, null, 0xCCFFFFFF.toInt())
        pose.popPose()
    }
}

internal class DishRenderState : BlockEntityRenderState() {
    var ticks = 0f
}

internal class DishRenderer : BlockEntityRenderer<DishBlockEntity, DishRenderState> {
    override fun createRenderState() = DishRenderState()

    override fun extractRenderState(entity: DishBlockEntity, state: DishRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(entity, state, partialTicks, camera, breakProgress)
        state.ticks = entity.rotationTicks + partialTicks
    }

    override fun submit(state: DishRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        val hour = state.ticks / 12f % 360f
        val elevation = (sin(state.ticks / 12f / 40f) + 1f) * 22.5f
        val light = state.lightCoords
        pose.pushPose()
        pose.translate(0.5, 1.0, 0.5)
        DishMeshes.draw("telesupport", pose, collector, light)
        pose.rotateDegrees(Axis.YN, hour)
        pose.translate(0.0, STAND_HEIGHT - FORK_BOTTOM * DISH_SCALE, 0.0)
        pose.scale(DISH_SCALE, DISH_SCALE, DISH_SCALE)
        DishMeshes.draw("telefork", pose, collector, light)
        pose.translate(0.0, 2.3, 0.0)
        pose.rotateDegrees(Axis.XP, elevation)
        pose.translate(0.0, -2.3, 0.0)
        DishMeshes.draw("teledish", pose, collector, light)
        pose.popPose()
    }

    override fun getRenderBoundingBox(entity: DishBlockEntity) = AABB(entity.blockPos).inflate(3.0, 0.0, 3.0).expandTowards(0.0, 5.0, 0.0)
    override fun shouldRenderOffScreen() = true

    private companion object {
        /** Height of the telesupport pedestal above the base block, in blocks. */
        const val STAND_HEIGHT = 0.875
        /** Bottom of the telefork yoke in the dish's model units, where it rests on the pedestal. */
        const val FORK_BOTTOM = 1.8f
        const val DISH_SCALE = 1.35f
    }
}

/** The dish OBJs have no material library. Their UVs refer directly to their individual model textures. */
internal object DishMeshes {
    private data class Vertex(val position: Vector3f, val uv: Vector2f, val normal: Vector3f)
    private class Mesh(texture: Identifier, val vertices: List<Vertex>) {
        val type = RenderTypes.entityCutout(texture)
    }
    private val meshes = mutableMapOf<String, Mesh>()
    fun clear() = meshes.clear()

    fun draw(name: String, pose: PoseStack, collector: SubmitNodeCollector, light: Int) {
        val mesh = meshes.getOrPut(name) { Mesh(Foundation.id("textures/model/$name.png"), load(name)) }
        collector.submitCustomGeometry(pose, mesh.type) { last, buffer ->
            for (vertex in mesh.vertices) {
                buffer.addVertex(last, vertex.position.x, vertex.position.y, vertex.position.z).setColor(-1)
                    .setUv(vertex.uv.x, 1f - vertex.uv.y).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(last, vertex.normal.x, vertex.normal.y, vertex.normal.z)
            }
        }
    }

    private fun load(name: String): List<Vertex> {
        val positions = mutableListOf<Vector3f>()
        val uvs = mutableListOf<Vector2f>()
        val normals = mutableListOf<Vector3f>()
        val vertices = mutableListOf<Vertex>()
        Minecraft.getInstance().resourceManager.getResourceOrThrow(Foundation.id("models/obj/$name.obj")).openAsReader().useLines { lines ->
            lines.forEach { line ->
                val words = line.trim().split(Regex("\\s+"))
                when (words.first()) {
                    "v" -> positions += Vector3f(words[1].toFloat(), words[2].toFloat(), words[3].toFloat())
                    "vt" -> uvs += Vector2f(words[1].toFloat(), words[2].toFloat())
                    "vn" -> normals += Vector3f(words[1].toFloat(), words[2].toFloat(), words[3].toFloat())
                    "f" -> {
                        val face = words.drop(1).map { token ->
                            val indices = token.split('/')
                            Vertex(positions[indices[0].toInt() - 1], indices.getOrNull(1)?.toIntOrNull()?.let { uvs[it - 1] } ?: Vector2f(),
                                indices.getOrNull(2)?.toIntOrNull()?.let { normals[it - 1] } ?: Vector3f(0f, 1f, 0f))
                        }
                        if (face.size == 4) vertices += face
                        else for (i in 1 until face.lastIndex) vertices += listOf(face[0], face[i], face[i + 1], face[i + 1])
                    }
                }
            }
        }
        return vertices
    }
}
