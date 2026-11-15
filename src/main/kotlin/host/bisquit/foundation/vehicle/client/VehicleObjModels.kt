package host.bisquit.foundation.vehicle.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap
import net.minecraft.client.renderer.MultiBufferSource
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

/** OBJ models drawn group by group with their own texture, `textures/model/<model>.png` unless the buggy says otherwise. */
internal object VehicleObjModels {
    private class Part(val quads: List<BakedQuad>, val texture: ResourceLocation)
    private val parts = mutableMapOf<String, MutableMap<String, Part>>()
    private val models = mutableMapOf<String, ObjModel>()
    private val white = floatArrayOf(1f, 1f, 1f, 1f)

    fun clear() {
        parts.clear()
        models.clear()
    }

    fun groups(model: String): Set<String> = load(model).configurableComponentNames

    fun draw(model: String, group: String, pose: PoseStack, buffers: MultiBufferSource, light: Int, translucent: Boolean = false) {
        val part = parts.getOrPut(model, ::mutableMapOf).getOrPut(group) {
            Part(bake(model, group), Foundation.id("textures/model/${when {
                model != "buggy" -> model
                group.startsWith("Wheel_") -> "buggy_wheels"
                group.startsWith("Cargo") -> "buggy_storage"
                else -> "buggy_main"
            }}.png"))
        }
        val consumer = buffers.getBuffer(if (translucent) RenderType.entityTranslucent(part.texture) else RenderType.entityCutoutNoCull(part.texture))
        val lights = intArrayOf(light, light, light, light)
        for (quad in part.quads) consumer.putBulkData(pose.last(), quad, white, 1f, 1f, 1f, 1f, lights, OverlayTexture.NO_OVERLAY, true)
    }

    /** OBJ groups have no parent models and do not use the ModelBaker parameter. */
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun bake(name: String, group: String): List<BakedQuad> {
        val location = Foundation.id("models/obj/$name.obj")
        val model = load(name)
        require(group in model.configurableComponentNames) { "Missing OBJ group $group in $location" }
        val visible = Object2BooleanOpenHashMap<String>()
        model.configurableComponentNames.forEach { visible.put(it, it == group) }
        val context = StandaloneGeometryBakingContext.builder().withVisibleComponents(visible).build(location)
        return model.bake(context, null, { UnitTextureAtlasSprite.INSTANCE }, BlockModelRotation.X0_Y0, ItemOverrides.EMPTY)
            .getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null)
    }

    private fun load(name: String) = models.getOrPut(name) {
        ObjLoader.INSTANCE.loadModel(ObjModel.ModelSettings(Foundation.id("models/obj/$name.obj"), false, true, true, false, null))
    }
}
