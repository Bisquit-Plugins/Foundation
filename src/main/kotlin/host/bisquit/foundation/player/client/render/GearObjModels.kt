package host.bisquit.foundation.player.client.render

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture

/**
 * The gear's OBJ models: triangles with positions, texture coordinates and normals, grouped by object, read once per
 * resource reload. Their textures are whole images, so they are drawn directly rather than baked into an atlas.
 */
internal object GearObjModels {
    private class Vertex(val x: Float, val y: Float, val z: Float, val u: Float, val v: Float, val nx: Float, val ny: Float, val nz: Float)

    private val models = mutableMapOf<String, Map<String, List<Vertex>>>()

    fun clear() = models.clear()

    fun draw(model: String, group: String, pose: PoseStack, collector: SubmitNodeCollector, light: Int, color: Int = -1) {
        val triangles = models.getOrPut(model) { load(model) }[group] ?: error("Missing OBJ group $group in $model")
        val texture = Foundation.id(if (model == "frequency_module") "textures/model/frequency_module.png" else "textures/model/armor/$model.png")
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(texture)) { last, buffer ->
            for (first in triangles.indices step 3) for (corner in 0..3) {
                val vertex = triangles[first + minOf(corner, 2)]
                buffer.addVertex(last, vertex.x, vertex.y, vertex.z).setColor(color).setUv(vertex.u, vertex.v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, vertex.nx, vertex.ny, vertex.nz)
            }
        }
    }

    /** Reads `v`, `vt`, `vn`, `o` and triangle `f v/vt/vn` lines; texture coordinates are flipped vertically as the OBJ loader did. */
    private fun load(model: String): Map<String, List<Vertex>> {
        val positions = mutableListOf<FloatArray>()
        val uvs = mutableListOf<FloatArray>()
        val normals = mutableListOf<FloatArray>()
        val objects = mutableMapOf<String, MutableList<Vertex>>()
        var current = objects.getOrPut("") { mutableListOf() }
        val resource = Minecraft.getInstance().resourceManager.getResourceOrThrow(Foundation.id("models/obj/$model.obj"))
        resource.openAsReader().useLines { lines ->
            for (line in lines) {
                val parts = line.trim().split(Regex("\\s+"))
                when (parts[0]) {
                    "v", "vn" -> (if (parts[0] == "v") positions else normals) += FloatArray(3) { parts[it + 1].toFloat() }
                    "vt" -> uvs += floatArrayOf(parts[1].toFloat(), 1f - parts[2].toFloat())
                    "o", "g" -> current = objects.getOrPut(parts.getOrElse(1) { "" }) { mutableListOf() }
                    "f" -> for (corner in parts.subList(1, 4)) {
                        val (p, t, n) = corner.split('/').map { it.toInt() - 1 }
                        val (x, y, z) = positions[p].toList()
                        val (u, v) = uvs[t].toList()
                        val (nx, ny, nz) = normals[n].toList()
                        current += Vertex(x, y, z, u, v, nx, ny, nz)
                    }
                }
            }
        }
        return objects
    }
}
