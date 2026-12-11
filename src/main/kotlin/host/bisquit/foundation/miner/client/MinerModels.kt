package host.bisquit.foundation.miner.client

import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.oit.OitStage
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.Identifier
import net.minecraft.util.ARGB

/**
 * The miner and dock OBJ models, read once per resource reload into quads per object group. Their textures are whole
 * images, so they are drawn directly rather than baked into an atlas.
 */
internal object MinerModels {
    private class Vertex(val x: Float, val y: Float, val z: Float, val u: Float, val v: Float, val nx: Float, val ny: Float, val nz: Float)
    private class Part(val quads: List<Vertex>, val type: RenderType)

    /** The miner's glow, scan fans and lasers: unlit and added onto what lies behind, seen from both sides. */
    val EFFECT = EntityRenderPipelineVariant("foundation_astro_miner_effect", ColorTargetState(BlendFunction.LIGHTNING),
        DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false), EntityRenderPipelineVariant.Lighting.NONE,
        true, false, false, false, false, true, false, false, true)

    fun effectPipeline(stage: OitStage?): RenderPipeline = RenderPipelines.entity(RenderPipelines.EntityParameters(EFFECT, stage))

    private val parts = mutableMapOf<String, Map<String, Part>>()
    private val effects = mutableMapOf<Identifier, RenderType>()
    fun clear() { parts.clear() }

    fun effect(texture: Identifier): RenderType = effects.getOrPut(texture) {
        RenderType.create("astro_miner_effect", RenderSetup.builder(::effectPipeline).withTexture("Sampler0", texture).sortOnUpload().createRenderSetup())
    }

    fun draw(model: String, group: String, pose: PoseStack, collector: SubmitNodeCollector, light: Int, brightness: Float = 1f, alpha: Float = 1f) {
        val part = parts.getOrPut(model) { load(model) }[group] ?: error("Missing OBJ group $group in $model")
        val color = ARGB.colorFromFloat(alpha, brightness, brightness, brightness)
        collector.submitCustomGeometry(pose, part.type) { last, buffer ->
            for (vertex in part.quads) {
                buffer.addVertex(last, vertex.x, vertex.y, vertex.z).setColor(color).setUv(vertex.u, vertex.v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, vertex.nx, vertex.ny, vertex.nz)
            }
        }
    }

    private fun texture(model: String, group: String) = Foundation.id("textures/block/${when {
        model == "minerbase0" -> "minerbase"
        group == "Glow" -> "astro_miner_fx"
        model.endsWith("_off") -> "astro_miner_off"
        else -> "astro_miner"
    }}.png")

    /**
     * Reads `v`, `vt`, `vn`, `o` and `f` lines into quads per object; a triangle repeats its last corner. Texture
     * coordinates are flipped vertically as the OBJ loader did.
     */
    private fun load(model: String): Map<String, Part> {
        val positions = mutableListOf<FloatArray>()
        val uvs = mutableListOf<FloatArray>()
        val normals = mutableListOf<FloatArray>()
        val groups = linkedMapOf<String, MutableList<Vertex>>()
        var current = groups.getOrPut("") { mutableListOf() }
        val resource = Minecraft.getInstance().resourceManager.getResourceOrThrow(Foundation.id("models/obj/$model.obj"))
        resource.openAsReader().useLines { lines ->
            for (line in lines) {
                val words = line.trim().split(Regex("\\s+"))
                when (words[0]) {
                    "v" -> positions += FloatArray(3) { words[it + 1].toFloat() }
                    "vn" -> normals += FloatArray(3) { words[it + 1].toFloat() }
                    "vt" -> uvs += floatArrayOf(words[1].toFloat(), 1f - words[2].toFloat())
                    "o", "g" -> current = groups.getOrPut(words.getOrElse(1) { "" }) { mutableListOf() }
                    "f" -> {
                        val corners = words.drop(1).map { token ->
                            val indices = token.split('/').map { it.toIntOrNull()?.minus(1) }
                            val p = positions[checkNotNull(indices[0])]
                            val t = indices.getOrNull(1)?.let(uvs::get) ?: floatArrayOf(0f, 0f)
                            val n = indices.getOrNull(2)?.let(normals::get) ?: floatArrayOf(0f, 1f, 0f)
                            Vertex(p[0], p[1], p[2], t[0], t[1], n[0], n[1], n[2])
                        }
                        for (corner in 0..3) current += corners[minOf(corner, corners.lastIndex)]
                    }
                }
            }
        }
        return groups.mapValues { (group, quads) ->
            val texture = texture(model, group)
            Part(quads, if (group == "Glow") effect(texture) else RenderTypes.entityCutout(texture))
        }
    }
}
