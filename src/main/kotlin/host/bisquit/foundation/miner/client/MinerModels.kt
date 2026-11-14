package host.bisquit.foundation.miner.client

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexFormat
import host.bisquit.foundation.Foundation
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderStateShard
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.block.model.ItemOverrides
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.BlockModelRotation
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.neoforged.neoforge.client.model.data.ModelData
import net.neoforged.neoforge.client.model.geometry.StandaloneGeometryBakingContext
import net.neoforged.neoforge.client.model.obj.ObjLoader
import net.neoforged.neoforge.client.model.obj.ObjModel
import net.neoforged.neoforge.client.textures.UnitTextureAtlasSprite

internal object MinerModels {
    private class Part(val quads: List<BakedQuad>, val type: RenderType)
    private val parts = mutableMapOf<String, MutableMap<String, Part>>()
    private val effects = mutableMapOf<ResourceLocation, RenderType>()
    fun clear() { parts.clear(); effects.clear() }

    @Suppress("INFERRED_INVISIBLE_RETURN_TYPE_WARNING")
    fun effect(texture: ResourceLocation): RenderType = effects.getOrPut(texture) {
        RenderType.create("astro_miner_effect", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, true,
            RenderType.CompositeState.builder()
                .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(RenderStateShard.TextureStateShard(texture, true, false))
                .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                .setCullState(RenderStateShard.NO_CULL)
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .createCompositeState(false))
    }

    fun draw(model: String, group: String, pose: PoseStack, buffers: MultiBufferSource, light: Int, brightness: Float = 1f, alpha: Float = 1f) {
        val part = parts.getOrPut(model, ::mutableMapOf).getOrPut(group) {
            val texture = Foundation.id("textures/block/${when {
                model == "minerbase0" -> "minerbase"
                group == "Glow" -> "astro_miner_fx"
                model.endsWith("_off") -> "astro_miner_off"
                else -> "astro_miner"
            }}.png")
            Part(bake(model, group), if (group == "Glow") effect(texture) else RenderType.entityCutoutNoCull(texture))
        }
        val consumer = buffers.getBuffer(part.type)
        for (quad in part.quads) consumer.putBulkData(pose.last(), quad, brightness, brightness, brightness, alpha, light, OverlayTexture.NO_OVERLAY)
    }

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun bake(name: String, group: String): List<BakedQuad> {
        val location = Foundation.id("models/obj/$name.obj")
        val model = ObjLoader.INSTANCE.loadModel(ObjModel.ModelSettings(location, false, false, true, false, null))
        require(group in model.configurableComponentNames) { "Missing OBJ group $group in $location" }
        val visible = Object2BooleanOpenHashMap<String>()
        model.configurableComponentNames.forEach { visible.put(it, it == group) }
        val context = StandaloneGeometryBakingContext.builder().withVisibleComponents(visible).build(location)
        return model.bake(context, null, { UnitTextureAtlasSprite.INSTANCE }, BlockModelRotation.X0_Y0, ItemOverrides.EMPTY)
            .getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null)
    }
}
