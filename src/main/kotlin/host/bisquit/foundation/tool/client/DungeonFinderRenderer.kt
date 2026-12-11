package host.bisquit.foundation.tool.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import net.minecraft.client.core.registries.ClientRegistries
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.special.SpecialModelRenderer
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.registries.RegisterEvent
import org.joml.Vector3f
import org.joml.Vector3fc
import java.util.function.Consumer

internal fun finderRenderer(event: RegisterEvent) {
    event.register(ClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, Foundation.id("dungeon_finder")) { DungeonFinderRenderer.Unbaked.CODEC }
}

/** Draws the compass frame from the original strip; the item's base model keeps its display transforms. */
private object DungeonFinderRenderer : SpecialModelRenderer<Int> {
    private val TYPE: RenderType = RenderTypes.entityCutout(Foundation.id("textures/item/dungeonfinder.png"))
    private val CORNER_X = floatArrayOf(0f, 1f, 1f, 0f)
    private val CORNER_Y = floatArrayOf(0f, 0f, 1f, 1f)
    private val CORNER_V = floatArrayOf(1f / 32, 1f / 32, 0f, 0f)

    override fun extractArgument(stack: ItemStack) = ToolClient.finderFrame

    override fun getExtents(output: Consumer<Vector3fc>) {
        for (corner in 0 until 4) output.accept(Vector3f(CORNER_X[corner], CORNER_Y[corner], 0.5f))
    }

    override fun submit(frame: Int?, pose: PoseStack, collector: SubmitNodeCollector, light: Int, overlay: Int, hasFoil: Boolean,
        outlineColor: Int) {
        val v = (frame ?: 0) / 32f
        collector.submitCustomGeometry(pose, TYPE) { last, buffer ->
            for (corner in 0 until 4) {
                buffer.addVertex(last, CORNER_X[corner], CORNER_Y[corner], 0.5f).setColor(-1).setUv(CORNER_X[corner], v + CORNER_V[corner])
                    .setOverlay(overlay).setLight(light).setNormal(last, 0f, 0f, 1f)
            }
        }
    }

    object Unbaked : SpecialModelRenderer.Unbaked<Int> {
        val CODEC: MapCodec<Unbaked> = MapCodec.unit(this)
        override fun bake(context: SpecialModelRenderer.BakingContext) = DungeonFinderRenderer
        override fun type() = CODEC
    }
}
