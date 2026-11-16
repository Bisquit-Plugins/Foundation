package host.bisquit.foundation.fixture.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.fixture.*
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import org.joml.Vector2f
import org.joml.Vector3f
import kotlin.math.sin
import net.neoforged.neoforge.client.model.data.ModelData

internal class PanelRenderer : BlockEntityRenderer<LightingPanelEntity> {
    /** Block-space corners of each state's light rectangles, four vertices of three floats per rectangle. */
    private val geometry = HashMap<BlockState, FloatArray>()

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(entity: LightingPanelEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        Minecraft.getInstance().blockRenderer.renderSingleBlock(entity.base, pose, buffers, light, overlay, ModelData.EMPTY, null)
        val state = entity.blockState
        val color = if (state.getValue(LightingPanelBlock.POWERED)) 0xFF181818.toInt() else entity.color or 0xFF000000.toInt()
        val buffer = buffers.getBuffer(RenderType.debugQuads())
        val matrix = pose.last().pose()
        val corners = geometry.getOrPut(state) { geometry(state) }
        for (i in corners.indices step 3) buffer.addVertex(matrix, corners[i], corners[i + 1], corners[i + 2]).setColor(color)
    }

    private fun geometry(state: BlockState): FloatArray {
        val facing = state.getValue(LightingPanelBlock.FACING)
        val id = BuiltInRegistries.BLOCK.getKey(state.block).path
        val pose = PoseStack()
        pose.translate(0.5, 0.5, 0.5)
        when (facing) {
            Direction.UP -> Unit
            Direction.DOWN -> pose.mulPose(Axis.XP.rotationDegrees(180f))
            Direction.SOUTH -> pose.mulPose(Axis.XP.rotationDegrees(90f))
            Direction.NORTH -> pose.mulPose(Axis.XN.rotationDegrees(90f))
            Direction.EAST -> pose.mulPose(Axis.ZN.rotationDegrees(90f))
            Direction.WEST -> pose.mulPose(Axis.ZP.rotationDegrees(90f))
        }
        val turn = state.getValue(LightingPanelBlock.TURN) + if (facing.axis == Direction.Axis.X) 1 else 0
        pose.mulPose(Axis.YP.rotationDegrees(90f * turn + if (id == "dark_diagonal_lighting_panel") 45f else 0f))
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
}

internal class CrystalRenderer : BlockEntityRenderer<CrystalBlockEntity> {
    private val model = CrystalModel.create()
    private val texture = Foundation.id("textures/model/enceladus_crystal.png")
    override fun render(entity: CrystalBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        pose.pushPose()
        pose.translate(0.5, 1.8, 0.5)
        pose.scale(1.2f, 1.2f, 1.2f)
        val world = entity.level
        if (world != null && world.getBlockState(entity.blockPos.above()).isSolidRender(world, entity.blockPos.above())) pose.translate(0.0, -2.15, 0.0)
        else pose.mulPose(Axis.ZP.rotationDegrees(180f))
        pose.mulPose(Axis.YP.rotationDegrees(90f * entity.blockState.getValue(FacingBlock.FACING).get2DDataValue()))
        model.render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), 220, overlay, 0xCCFFFFFF.toInt())
        pose.popPose()
    }
}

internal class DishRenderer : BlockEntityRenderer<DishBlockEntity> {
    override fun render(entity: DishBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val ticks = entity.rotationTicks + partialTick
        val hour = ticks / 12f % 360f
        val elevation = (sin(ticks / 12f / 40f) + 1f) * 22.5f
        pose.pushPose()
        pose.translate(0.5, 1.0, 0.5)
        DishMeshes.draw("telesupport", pose, buffers, light, overlay)
        pose.mulPose(Axis.YN.rotationDegrees(hour))
        pose.translate(0.0, STAND_HEIGHT - FORK_BOTTOM * DISH_SCALE, 0.0)
        pose.scale(DISH_SCALE, DISH_SCALE, DISH_SCALE)
        DishMeshes.draw("telefork", pose, buffers, light, overlay)
        pose.translate(0.0, 2.3, 0.0)
        pose.mulPose(Axis.XP.rotationDegrees(elevation))
        pose.translate(0.0, -2.3, 0.0)
        DishMeshes.draw("teledish", pose, buffers, light, overlay)
        pose.popPose()
    }
    override fun getRenderBoundingBox(entity: DishBlockEntity) = AABB(entity.blockPos).inflate(3.0, 0.0, 3.0).expandTowards(0.0, 5.0, 0.0)
    override fun shouldRenderOffScreen(entity: DishBlockEntity) = true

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
    private class Mesh(val texture: ResourceLocation, val vertices: List<Vertex>)
    private val meshes = mutableMapOf<String, Mesh>()
    fun clear() = meshes.clear()

    fun draw(name: String, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val mesh = meshes.getOrPut(name) { Mesh(Foundation.id("textures/model/$name.png"), load(name)) }
        val consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(mesh.texture))
        for (vertex in mesh.vertices) {
            consumer.addVertex(pose.last().pose(), vertex.position.x, vertex.position.y, vertex.position.z).setColor(-1)
                .setUv(vertex.uv.x, 1f - vertex.uv.y).setOverlay(overlay).setLight(light).setNormal(pose.last(), vertex.normal.x, vertex.normal.y,
                    vertex.normal.z)
        }
    }

    private fun load(name: String): List<Vertex> {
        val positions = mutableListOf<Vector3f>()
        val uvs = mutableListOf<Vector2f>()
        val normals = mutableListOf<Vector3f>()
        val vertices = mutableListOf<Vertex>()
        Minecraft.getInstance().resourceManager.getResourceOrThrow(Foundation.id("models/obj/$name.obj")).open().bufferedReader().useLines { lines ->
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
