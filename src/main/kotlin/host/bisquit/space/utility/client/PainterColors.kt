package host.bisquit.space.utility.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.core.blocks.SpaceGlassBlock
import host.bisquit.space.utility.PainterBlockEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent
import net.neoforged.neoforge.client.model.BakedModelWrapper
import net.neoforged.neoforge.client.model.data.ModelData
import java.util.concurrent.ConcurrentHashMap

/** Glass keeps the content models. Tinting is attached at bake time so content registrations need no changes. */
internal object PainterColors {
    private var colors = listOf(-1, -1, -1)
    private var panelColor = 0xF0F0E0

    fun setPanelColor(color: Int) {
        if (panelColor == color) return
        panelColor = color
        Minecraft.getInstance().levelRenderer.allChanged()
    }

    fun register(bus: IEventBus) {
        bus.addListener { event: ModelEvent.ModifyBakingResult ->
            val glassIds = paintableBlocks().map(BuiltInRegistries.BLOCK::getKey).toSet()
            event.models.replaceAll { id, model -> if (id.id() in glassIds) PaintedGlassModel(model) else model }
        }
        bus.addListener { event: RegisterColorHandlersEvent.Block ->
            event.register({ state, _, _, _ -> if (PainterBlockEntity.isLightingPanel(state.block)) panelColor else PainterBlockEntity.glassType(state.block)?.let(colors::get) ?: -1 }, *paintableBlocks().toTypedArray())
        }
        bus.addListener { event: RegisterColorHandlersEvent.Item ->
            event.register({ stack, _ -> stack.get(DataComponents.DYED_COLOR)?.rgb() ?: PainterBlockEntity.glassType(stack)?.let(colors::get) ?: panelColor }, *paintableBlocks().toTypedArray())
        }
    }

    private fun paintableBlocks() = BuiltInRegistries.BLOCK.filter { it is SpaceGlassBlock || PainterBlockEntity.isLightingPanel(it) }

    fun tick(client: Minecraft) {
        val level = client.level ?: return
        val player = client.player ?: return
        val painter = PainterBlockEntity.nearest(level, player.blockPosition())
        val next = (0..2).map { painter?.glassColor(it) ?: -1 }
        if (next == colors) return
        colors = next
        client.levelRenderer.allChanged()
    }
}

private class PaintedGlassModel(original: BakedModel) : BakedModelWrapper<BakedModel>(original) {
    private val quads = ConcurrentHashMap<BakedQuad, BakedQuad>()
    private fun tinted(source: List<BakedQuad>) = source.map { quad ->
        if (quad.sprite.contents().name().path.let { "glass" in it || "panel_light" in it && !it.endsWith("_off") }) quads.getOrPut(quad) {
            BakedQuad(quad.vertices, 0, quad.direction, quad.sprite, quad.isShade, quad.hasAmbientOcclusion())
        } else quad
    }
    override fun getQuads(state: BlockState?, side: Direction?, random: RandomSource) = tinted(originalModel.getQuads(state, side, random))
    override fun getQuads(state: BlockState?, side: Direction?, random: RandomSource, data: ModelData, renderType: RenderType?) = tinted(originalModel.getQuads(state, side, random, data, renderType))
    override fun getRenderPasses(stack: ItemStack, fabulous: Boolean) = listOf(this)
    override fun applyTransform(context: ItemDisplayContext, pose: PoseStack, leftHand: Boolean): BakedModel {
        originalModel.applyTransform(context, pose, leftHand)
        return this
    }
}
