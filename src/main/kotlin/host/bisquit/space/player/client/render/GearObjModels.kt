package host.bisquit.space.player.client.render

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.space.BisquitSpace
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.block.model.ItemOverrides
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.BlockModelRotation
import net.minecraft.util.FastColor
import net.minecraft.util.RandomSource
import net.neoforged.neoforge.client.model.geometry.StandaloneGeometryBakingContext
import net.neoforged.neoforge.client.model.data.ModelData
import net.neoforged.neoforge.client.model.obj.ObjLoader
import net.neoforged.neoforge.client.model.obj.ObjModel
import net.neoforged.neoforge.client.textures.UnitTextureAtlasSprite

internal object GearObjModels {
    private val parts = mutableMapOf<Pair<String, String>, List<BakedQuad>>()

    fun clear() = parts.clear()

    fun draw(model: String, group: String, pose: PoseStack, buffers: MultiBufferSource, light: Int, color: Int = -1) {
        val texture = BisquitSpace.id(when (model) {
            "frequency_module" -> "textures/model/frequency_module.png"
            else -> "textures/model/armor/$model.png"
        })
        val consumer = buffers.getBuffer(RenderType.entityTranslucent(texture))
        val brightness = floatArrayOf(1f, 1f, 1f, 1f)
        val lighting = intArrayOf(light, light, light, light)
        val red = FastColor.ARGB32.red(color) / 255f
        val green = FastColor.ARGB32.green(color) / 255f
        val blue = FastColor.ARGB32.blue(color) / 255f
        val alpha = FastColor.ARGB32.alpha(color) / 255f
        for (quad in parts.getOrPut(model to group) { bake(model, group) }) {
            consumer.putBulkData(pose.last(), quad, brightness, red, green, blue, alpha, lighting, OverlayTexture.NO_OVERLAY, true)
        }
    }

    /** OBJ geometry has no parent models; its bake method never uses the ModelBaker argument. */
    @Suppress("NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun bake(name: String, group: String): List<BakedQuad> {
        val location = BisquitSpace.id("models/obj/$name.obj")
        val model = ObjLoader.INSTANCE.loadModel(ObjModel.ModelSettings(location, false, true, true, false, null))
        require(group in model.configurableComponentNames) { "Missing OBJ group $group in $location" }
        val visible = Object2BooleanOpenHashMap<String>()
        model.configurableComponentNames.forEach { visible.put(it, it == group) }
        val context = StandaloneGeometryBakingContext.builder().withVisibleComponents(visible).build(location)
        val baked = model.bake(context, null, { UnitTextureAtlasSprite.INSTANCE }, BlockModelRotation.X0_Y0, ItemOverrides.EMPTY)
        return baked.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null)
    }
}
