package host.bisquit.foundation.tool.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent

internal fun finderModel(event: ModelEvent.ModifyBakingResult) {
    val id = ModelResourceLocation.inventory(Foundation.id("dungeon_finder"))
    val original = event.models[id] ?: return
    event.models[id] = object : BakedModel by original {
        override fun isCustomRenderer() = true
        override fun applyTransform(context: ItemDisplayContext, pose: PoseStack, leftHand: Boolean): BakedModel {
            original.applyTransform(context, pose, leftHand)
            return this
        }
    }
}

internal fun finderRenderer(event: RegisterClientExtensionsEvent) {
    event.registerItem(object : IClientItemExtensions {
        private val renderer by lazy { DungeonFinderRenderer() }
        override fun getCustomRenderer() = renderer
    }, BuiltInRegistries.ITEM.getValue(Foundation.id("dungeon_finder")))
}

/** Selects a compass frame from the original strip without replacing the item's model or display transforms. */
private class DungeonFinderRenderer : BlockEntityWithoutLevelRenderer(Minecraft.getInstance().blockEntityRenderDispatcher,
    Minecraft.getInstance().entityModels) {
    override fun renderByItem(stack: ItemStack, context: ItemDisplayContext, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val buffer = buffers.getBuffer(TYPE)
        val v = ToolClient.finderFrame / 32f
        val last = pose.last()
        for (corner in 0 until 4) {
            buffer.addVertex(last, CORNER_X[corner], CORNER_Y[corner], 0.5f).setColor(-1).setUv(CORNER_X[corner], v + CORNER_V[corner])
                .setOverlay(overlay).setLight(light).setNormal(last, 0f, 0f, 1f)
        }
    }

    private companion object {
        val TYPE: RenderType = RenderType.entityCutoutNoCull(Foundation.id("textures/item/dungeonfinder.png"))
        val CORNER_X = floatArrayOf(0f, 1f, 1f, 0f)
        val CORNER_Y = floatArrayOf(0f, 0f, 1f, 1f)
        val CORNER_V = floatArrayOf(1f / 32, 1f / 32, 0f, 0f)
    }
}
