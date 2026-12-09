package host.bisquit.foundation.utility.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.QuadInstance
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.dispatch.BlockStateModel
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.geometry.BakedQuad
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey

/**
 * Block models that block entity renderers draw on their own, `foundation:<prefix><name>`. Register them with
 * [register] and draw one with [submit].
 */
internal class StandaloneModels(prefix: String, names: List<String>) {
    private val keys = names.associateWith { name ->
        val id = Foundation.id(prefix + name)
        id to StandaloneModelKey<BlockStateModel> { id.toString() }
    }
    private val quads = HashMap<String, Pair<BlockStateModel, List<BakedQuad>>>()
    private val random = RandomSource.create()

    fun register(event: ModelEvent.RegisterStandalone) =
        keys.values.forEach { (id, key) -> event.register(key, SimpleUnbakedStandaloneModel.blockStateModel(id)) }

    /** The quads of model [name], refetched when a resource reload replaces the model. Render thread only. */
    fun quads(name: String): List<BakedQuad> {
        val model = Minecraft.getInstance().modelManager.getStandaloneModel(keys.getValue(name).second) ?: return emptyList()
        quads[name]?.takeIf { it.first === model }?.let { return it.second }
        random.setSeed(42L)
        val parts = ArrayList<BlockStateModelPart>().also { model.collectParts(random, it) }
        return parts.flatMap { part -> SIDES.flatMap(part::getQuads) }.also { quads[name] = model to it }
    }

    /** Submits model [name] with every vertex colored [color]. */
    fun submit(name: String, pose: PoseStack, collector: SubmitNodeCollector, renderType: RenderType, light: Int, color: Int = -1) {
        val quads = quads(name)
        val instance = QuadInstance().apply {
            setColor(color)
            setLightCoords(light)
            setOverlayCoords(OverlayTexture.NO_OVERLAY)
        }
        collector.submitCustomGeometry(pose, renderType) { matrix, buffer -> quads.forEach { buffer.putBakedQuad(matrix, it, instance) } }
    }

    private companion object {
        val SIDES = Direction.entries + null
    }
}
